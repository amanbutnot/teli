package com.dockpanel.android.render

import android.content.Context
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Refined OpenGL ES 2.0 real-time optical Liquid Glass renderer (Mali-T860 / API 23).
 *
 * Session 06.5 art-direction upgrades:
 * - Calm, muted "Twilight Silk" atmospheric default background (NO loud neon blobs).
 * - Diagnostic checkerboard/orb "optical_grid" isolated strictly for developer verification.
 * - Zero rainbow neon borders: chromatic dispersion defaults to 0.0.
 * - Whisper-thin directional Fresnel sheen (top-left key glint fading to 0 on neutral edges).
 * - Intentional restraint: only focused optical surfaces + floating bottom nav capsule refract.
 */
class LiquidGlassView(context: Context) : GLSurfaceView(context) {

    @Volatile var shaderReady: Boolean = false
        private set
    @Volatile var lastCompileError: String = ""
        private set
    @Volatile var lastFrameTimeMs: Float = 0f
        private set
    @Volatile var backgroundMode: Int = BG_TWILIGHT_SILK
    @Volatile var qualityMode: Int = Q_BALANCED
    @Volatile var refractionStrength: Float = 0.028f
    @Volatile var blurRadius: Float = 1.9f
    @Volatile var thickness: Float = 0.28f
    @Volatile var dispersion: Float = 0.0f
    @Volatile var highlight: Float = 0.52f
    @Volatile var glassOpacity: Float = 0.14f
    @Volatile var touchX: Float = -10f
    @Volatile var touchY: Float = -10f
    @Volatile var touchActive: Float = 0f

    private val renderer = GlassRenderer(this)

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun setGlassRects(rects: List<RectF>, radiiPx: FloatArray, viewW: Float, viewH: Float) {
        renderer.updateRects(rects, radiiPx, viewW, viewH)
        requestRender()
    }

    fun configure(
        backgroundName: String,
        qualityName: String,
        refraction: Float,
        blur: Float,
        thickness: Float,
        dispersion: Float,
        highlight: Float,
        opacity: Float
    ) {
        backgroundMode = when (backgroundName) {
            "optical_grid" -> BG_OPTICAL_GRID
            "alpine_mist", "pastel_silk" -> BG_ALPINE_MIST
            "sunset_prism" -> BG_DUSK_SLATE
            else -> BG_TWILIGHT_SILK
        }
        qualityMode = when (qualityName) {
            "high" -> Q_HIGH
            "eco" -> Q_ECO
            else -> Q_BALANCED
        }
        refractionStrength = refraction.coerceIn(0f, 0.10f)
        blurRadius = blur.coerceIn(0f, 4f)
        this.thickness = thickness.coerceIn(0.08f, 0.85f)
        this.dispersion = dispersion.coerceIn(0f, 0.03f)
        this.highlight = highlight.coerceIn(0f, 1.2f)
        glassOpacity = opacity.coerceIn(0.04f, 0.55f)
        requestRender()
    }

    companion object {
        const val BG_TWILIGHT_SILK = 0
        const val BG_ALPINE_MIST = 1
        const val BG_DUSK_SLATE = 2
        const val BG_OPTICAL_GRID = 3

        const val Q_ECO = 0
        const val Q_BALANCED = 1
        const val Q_HIGH = 2

        const val MAX_PANELS = 12
    }

    private class GlassRenderer(private val owner: LiquidGlassView) : Renderer {
        private var quadBuf: FloatBuffer
        private var screenW = 1
        private var screenH = 1
        private var fboW = 0
        private var fboH = 0
        private var blurW = 0
        private var blurH = 0
        private var lastQuality = -1

        private var progBg = 0
        private var progBlur = 0
        private var progGlass = 0

        private var bgFbo = 0
        private var bgTex = 0
        private var tmpFbo = 0
        private var tmpTex = 0
        private var blurFbo = 0
        private var blurTex = 0

        private val lock = Any()
        private var panelCount = 0
        private val panelRects = FloatArray(MAX_PANELS * 4)
        private val panelRadii = FloatArray(MAX_PANELS)

        private val startMs = SystemClock.uptimeMillis()

        init {
            val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
            quadBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            quadBuf.put(verts).position(0)
        }

        fun updateRects(rects: List<RectF>, radiiPx: FloatArray, viewW: Float, viewH: Float) {
            synchronized(lock) {
                val n = rects.size.coerceAtMost(MAX_PANELS)
                panelCount = n
                for (i in 0 until n) {
                    val r = rects[i]
                    panelRects[i * 4 + 0] = r.centerX()
                    panelRects[i * 4 + 1] = viewH - r.centerY()
                    panelRects[i * 4 + 2] = r.width() * 0.5f
                    panelRects[i * 4 + 3] = r.height() * 0.5f
                    panelRadii[i] = if (i < radiiPx.size) radiiPx[i] else 24f
                }
            }
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            val p1 = buildProgram(VERT_SHADER, FRAG_BG)
            val p2 = buildProgram(VERT_SHADER, FRAG_BLUR)
            val p3 = buildProgram(VERT_SHADER, FRAG_GLASS)
            progBg = p1
            progBlur = p2
            progGlass = p3
            owner.shaderReady = (p1 != 0 && p2 != 0 && p3 != 0)
            lastQuality = -1
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            screenW = width.coerceAtLeast(1)
            screenH = height.coerceAtLeast(1)
            allocateTargets(owner.qualityMode)
        }

        private fun allocateTargets(q: Int) {
            releaseFbos()
            val bgScale = when (q) { Q_HIGH -> 0.75f; Q_ECO -> 0.35f; else -> 0.50f }
            val blScale = when (q) { Q_HIGH -> 0.38f; Q_ECO -> 0.20f; else -> 0.25f }
            fboW = (screenW * bgScale).toInt().coerceAtLeast(64)
            fboH = (screenH * bgScale).toInt().coerceAtLeast(64)
            blurW = (screenW * blScale).toInt().coerceAtLeast(32)
            blurH = (screenH * blScale).toInt().coerceAtLeast(32)

            val b1 = createFbo(fboW, fboH); bgFbo = b1.first; bgTex = b1.second
            val b2 = createFbo(blurW, blurH); tmpFbo = b2.first; tmpTex = b2.second
            val b3 = createFbo(blurW, blurH); blurFbo = b3.first; blurTex = b3.second
            lastQuality = q
        }

        override fun onDrawFrame(gl: GL10?) {
            if (!owner.shaderReady) {
                GLES20.glClearColor(0.05f, 0.07f, 0.11f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                return
            }
            val t0 = SystemClock.elapsedRealtimeNanos()
            val q = owner.qualityMode
            if (q != lastQuality) allocateTargets(q)
            val timeSec = (SystemClock.uptimeMillis() - startMs) * 0.001f

            // Pass 1: Background -> bgFbo
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, bgFbo)
            GLES20.glViewport(0, 0, fboW, fboH)
            GLES20.glUseProgram(progBg)
            val aPosBg = GLES20.glGetAttribLocation(progBg, "aPos")
            GLES20.glEnableVertexAttribArray(aPosBg)
            GLES20.glVertexAttribPointer(aPosBg, 2, GLES20.GL_FLOAT, false, 0, quadBuf)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(progBg, "uRes"), screenW.toFloat(), screenH.toFloat())
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progBg, "uTime"), timeSec)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progBg, "uMode"), owner.backgroundMode)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            // Pass 2a: Separable Blur H
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, tmpFbo)
            GLES20.glViewport(0, 0, blurW, blurH)
            GLES20.glUseProgram(progBlur)
            val aPosBl = GLES20.glGetAttribLocation(progBlur, "aPos")
            GLES20.glEnableVertexAttribArray(aPosBl)
            GLES20.glVertexAttribPointer(aPosBl, 2, GLES20.GL_FLOAT, false, 0, quadBuf)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bgTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progBlur, "uTex"), 0)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(progBlur, "uDir"), owner.blurRadius / blurW.toFloat(), 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            // Pass 2b: Separable Blur V
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFbo)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tmpTex)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(progBlur, "uDir"), 0f, owner.blurRadius / blurH.toFloat())
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            // Pass 3: Refined Optical Glass Composite
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, screenW, screenH)
            GLES20.glUseProgram(progGlass)
            val aPosGl = GLES20.glGetAttribLocation(progGlass, "aPos")
            GLES20.glEnableVertexAttribArray(aPosGl)
            GLES20.glVertexAttribPointer(aPosGl, 2, GLES20.GL_FLOAT, false, 0, quadBuf)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bgTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progGlass, "uSharpTex"), 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, blurTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progGlass, "uBlurTex"), 1)

            GLES20.glUniform2f(GLES20.glGetUniformLocation(progGlass, "uRes"), screenW.toFloat(), screenH.toFloat())
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progGlass, "uRefract"), owner.refractionStrength)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progGlass, "uThick"), owner.thickness)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progGlass, "uDispersion"), if (q == Q_ECO) 0f else owner.dispersion)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progGlass, "uHighlight"), owner.highlight)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(progGlass, "uOpacity"), owner.glassOpacity)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(progGlass, "uBgMode"), owner.backgroundMode)
            GLES20.glUniform3f(GLES20.glGetUniformLocation(progGlass, "uTouch"), owner.touchX, screenH - owner.touchY, owner.touchActive)

            synchronized(lock) {
                GLES20.glUniform1i(GLES20.glGetUniformLocation(progGlass, "uCount"), panelCount)
                GLES20.glUniform4fv(GLES20.glGetUniformLocation(progGlass, "uPanels"), MAX_PANELS, panelRects, 0)
                GLES20.glUniform1fv(GLES20.glGetUniformLocation(progGlass, "uRadii"), MAX_PANELS, panelRadii, 0)
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            owner.lastFrameTimeMs = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000f
        }

        private fun createFbo(w: Int, h: Int): Pair<Int, Int> {
            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val fbo = IntArray(1)
            GLES20.glGenFramebuffers(1, fbo, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[0], 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            return Pair(fbo[0], tex[0])
        }

        private fun releaseFbos() {
            val fbos = intArrayOf(bgFbo, tmpFbo, blurFbo).filter { it != 0 }.toIntArray()
            val texs = intArrayOf(bgTex, tmpTex, blurTex).filter { it != 0 }.toIntArray()
            if (fbos.isNotEmpty()) GLES20.glDeleteFramebuffers(fbos.size, fbos, 0)
            if (texs.isNotEmpty()) GLES20.glDeleteTextures(texs.size, texs, 0)
            bgFbo = 0; bgTex = 0; tmpFbo = 0; tmpTex = 0; blurFbo = 0; blurTex = 0
        }

        private fun buildProgram(vs: String, fs: String): Int {
            val v = compile(GLES20.GL_VERTEX_SHADER, vs)
            val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
            if (v == 0 || f == 0) return 0
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, v)
            GLES20.glAttachShader(p, f)
            GLES20.glLinkProgram(p)
            val status = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                owner.lastCompileError = GLES20.glGetProgramInfoLog(p)
                GLES20.glDeleteProgram(p)
                return 0
            }
            GLES20.glDeleteShader(v)
            GLES20.glDeleteShader(f)
            return p
        }

        private fun compile(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
            val ok = IntArray(1)
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) {
                owner.lastCompileError = GLES20.glGetShaderInfoLog(s)
                GLES20.glDeleteShader(s)
                return 0
            }
            return s
        }
    }
}

private const val VERT_SHADER = """
attribute vec2 aPos;
varying vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

private const val FRAG_BG = """
precision mediump float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uMode;

void main() {
    vec2 uv = vUv;
    vec2 px = uv * uRes;
    vec3 col;
    if (uMode == 3) {
        // Diagnostic optical refraction test ONLY (never default production background)
        float cell = 44.0;
        vec2 g = floor(px / cell);
        float chk = mod(g.x + g.y, 2.0);
        col = mix(vec3(0.08, 0.11, 0.18), vec3(0.22, 0.29, 0.42), chk);
        vec2 f = fract(px / cell);
        float line = step(0.92, f.x) + step(0.92, f.y);
        col = mix(col, vec3(0.45, 0.85, 1.0), clamp(line, 0.0, 1.0) * 0.7);
        float d1 = length(px - vec2(uRes.x * 0.28, uRes.y * 0.58));
        float d2 = length(px - vec2(uRes.x * 0.72, uRes.y * 0.52));
        float d3 = length(px - vec2(uRes.x * 0.50, uRes.y * 0.28));
        col = mix(col, vec3(1.0, 0.30, 0.55), smoothstep(145.0, 138.0, d1));
        col = mix(col, vec3(0.20, 0.95, 0.70), smoothstep(155.0, 148.0, d2));
        col = mix(col, vec3(1.0, 0.78, 0.22), smoothstep(120.0, 113.0, d3));
    } else if (uMode == 1) {
        // Alpine Mist (calm pearl-slate light backdrop)
        float h = smoothstep(0.0, 1.0, uv.y);
        col = mix(vec3(0.82, 0.86, 0.90), vec3(0.92, 0.93, 0.95), h);
        float sheen = exp(-2.8 * length((uv - vec2(0.76, 0.22)) * vec2(1.0, 1.4)));
        col += vec3(0.08, 0.09, 0.11) * sheen;
    } else if (uMode == 2) {
        // Dusk Slate (muted warm horizon for evening desk use)
        float h = smoothstep(0.0, 1.0, uv.y);
        col = mix(vec3(0.06, 0.07, 0.10), vec3(0.14, 0.13, 0.17), h);
        float warm = exp(-3.4 * length((uv - vec2(0.82, 0.78)) * vec2(0.9, 1.5)));
        col += vec3(0.24, 0.16, 0.14) * warm;
    } else {
        // Twilight Silk (refined macOS Tahoe-inspired calm dark optical atmosphere)
        float diag = clamp(uv.x * 0.45 + uv.y * 0.55, 0.0, 1.0);
        vec3 deep = vec3(0.047, 0.063, 0.106);     // deep obsidian indigo
        vec3 mid  = vec3(0.098, 0.165, 0.224);     // muted slate-teal
        vec3 dusk = vec3(0.173, 0.149, 0.216);     // quiet dusky plum
        col = mix(deep, mid, smoothstep(0.0, 0.65, diag));
        col = mix(col, dusk, smoothstep(0.45, 1.0, uv.x * 0.7 + (1.0 - uv.y) * 0.3));
        // Subtle architectural light band (gives genuine refraction something serene to bend!)
        float band1 = exp(-7.5 * abs((uv.y - 0.30) - 0.14 * sin(uv.x * 2.8 + 0.5)));
        float band2 = exp(-9.0 * abs((uv.y - 0.72) + 0.10 * cos(uv.x * 2.4 - 0.3)));
        col += vec3(0.12, 0.22, 0.30) * band1 * 0.68;
        col += vec3(0.22, 0.18, 0.28) * band2 * 0.45;
        // Whisper-soft top-right key illumination
        float glow = exp(-2.8 * length((uv - vec2(0.78, 0.18)) * vec2(0.85, 1.3)));
        col += vec3(0.14, 0.20, 0.26) * glow * 0.55;
    }
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private const val FRAG_BLUR = """
precision mediump float;
varying vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uDir;

void main() {
    vec3 sum = texture2D(uTex, vUv).rgb * 0.227027;
    sum += texture2D(uTex, vUv + uDir * 1.384615).rgb * 0.316216;
    sum += texture2D(uTex, vUv - uDir * 1.384615).rgb * 0.316216;
    sum += texture2D(uTex, vUv + uDir * 3.230769).rgb * 0.070270;
    sum += texture2D(uTex, vUv - uDir * 3.230769).rgb * 0.070270;
    gl_FragColor = vec4(sum, 1.0);
}
"""

private const val FRAG_GLASS = """
precision highp float;
varying vec2 vUv;
uniform sampler2D uSharpTex;
uniform sampler2D uBlurTex;
uniform vec2 uRes;
uniform float uRefract;
uniform float uThick;
uniform float uDispersion;
uniform float uHighlight;
uniform float uOpacity;
uniform int uBgMode;
uniform vec3 uTouch;
uniform int uCount;
uniform vec4 uPanels[12];
uniform float uRadii[12];

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    vec2 px = vUv * uRes;
    float bestD = 99999.0;
    vec2 bestP = vec2(0.0);
    vec2 bestB = vec2(1.0);
    float bestR = 1.0;

    for (int i = 0; i < 12; i++) {
        if (i >= uCount) break;
        vec2 lp = px - uPanels[i].xy;
        vec2 b = uPanels[i].zw;
        float r = uRadii[i];
        float d = sdRoundBox(lp, b, r);
        if (d < bestD) {
            bestD = d;
            bestP = lp;
            bestB = b;
            bestR = r;
        }
    }

    vec3 bg = texture2D(uSharpTex, vUv).rgb;
    if (bestD > 2.5) {
        // Soft natural contact shadow just outside glass edge
        gl_FragColor = vec4(bg, 1.0);
        return;
    }

    // Subtle grounded contact shadow beneath glass plane
    float shadowMask = (1.0 - smoothstep(0.0, 2.5, bestD)) * step(0.0, bestD);
    if (bestD > 0.0) {
        vec3 shadowed = bg * (1.0 - shadowMask * (uBgMode == 1 ? 0.08 : 0.22));
        gl_FragColor = vec4(shadowed, 1.0);
        return;
    }

    // Continuous smooth analytic SDF normal for physically inspired bevel lensing
    float eps = 1.6;
    float gx = sdRoundBox(bestP + vec2(eps, 0.0), bestB, bestR) - sdRoundBox(bestP - vec2(eps, 0.0), bestB, bestR);
    float gy = sdRoundBox(bestP + vec2(0.0, eps), bestB, bestR) - sdRoundBox(bestP - vec2(0.0, eps), bestB, bestR);
    vec2 norm = normalize(vec2(gx, gy) + vec2(0.0001));

    // Smooth cosine bevel curve (no harsh step or plastic rim ring)
    float bevelWidth = max(22.0, min(bestB.x, bestB.y) * uThick);
    float t = clamp(-bestD / bevelWidth, 0.0, 1.0);
    float bendProfile = pow(1.0 - t, 2.1);

    vec2 refrOffset = -norm * bendProfile * uRefract;
    vec2 uvBase = clamp(vUv + refrOffset, 0.002, 0.998);

    // Optional dispersion (0.0 by default = ZERO rainbow neon artifacts!)
    vec3 sharpRefr;
    vec3 blurRefr;
    if (uDispersion > 0.0002) {
        vec2 disp = norm * bendProfile * uDispersion;
        sharpRefr = vec3(
            texture2D(uSharpTex, clamp(uvBase + disp, 0.002, 0.998)).r,
            texture2D(uSharpTex, uvBase).g,
            texture2D(uSharpTex, clamp(uvBase - disp, 0.002, 0.998)).b
        );
        blurRefr = vec3(
            texture2D(uBlurTex, clamp(uvBase + disp * 0.5, 0.002, 0.998)).r,
            texture2D(uBlurTex, uvBase).g,
            texture2D(uBlurTex, clamp(uvBase - disp * 0.5, 0.002, 0.998)).b
        );
    } else {
        sharpRefr = texture2D(uSharpTex, uvBase).rgb;
        blurRefr = texture2D(uBlurTex, uvBase).rgb;
    }

    float sharpMix = (uBgMode == 3) ? 0.78 : (0.14 + bendProfile * 0.42);
    vec3 glassCol = mix(blurRefr, sharpRefr, sharpMix);

    // Subtle material tint + gentle adaptive scrim
    vec3 tint = (uBgMode == 1) ? vec3(0.98, 0.99, 1.0) : vec3(0.78, 0.86, 0.96);
    glassCol = mix(glassCol, tint, uOpacity);
    if (uBgMode != 1 && uBgMode != 3) {
        // Gentle elevation sheen over deep obsidian twilight
        glassCol += vec3(0.032, 0.042, 0.060);
    }

    // Whisper-thin DIRECTIONAL Fresnel specular glint (top-left key light ONLY — NO uniform border!)
    float rim = smoothstep(-2.4, -0.3, bestD) * (1.0 - smoothstep(-0.3, 0.6, bestD));
    float keyLight = max(0.0, dot(norm, normalize(vec2(-0.48, 0.88))));
    float bounceLight = max(0.0, dot(norm, normalize(vec2(0.55, -0.84))));
    float spec = rim * (0.04 + 0.58 * pow(keyLight, 2.8) + 0.16 * pow(bounceLight, 3.8)) * uHighlight;
    glassCol += vec3(0.96, 0.98, 1.0) * spec;

    // Subtle inner bevel refraction luminance
    glassCol += vec3(1.0) * bendProfile * (0.025 + 0.065 * keyLight) * uHighlight;

    // Soft interactive touch sheen
    if (uTouch.z > 0.01) {
        float td = length(px - uTouch.xy);
        float glow = exp(-td * 0.020) * 0.14 * uTouch.z;
        glassCol += vec3(0.92, 0.96, 1.0) * glow;
    }

    float mask = 1.0 - smoothstep(-0.8, 0.9, bestD);
    gl_FragColor = vec4(mix(bg, clamp(glassCol, 0.0, 1.0), mask), 1.0);
}
"""
