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
 * Real-time OpenGL ES 2.0 multi-pass Liquid Glass renderer optimized for Mali-T860 (API 23).
 *
 * Pipeline (zero CPU-GPU readbacks, zero saveLayerAlpha):
 *   Pass 1: Procedural dynamic background OR optical refraction test grid -> FBO (bgTex)
 *   Pass 2: Shared separable 9-tap Gaussian blur H -> tmpFbo -> V -> blurTex
 *   Pass 3: Single-quad SDF rounded-rect glass compositor sampling bgTex & blurTex
 *           with analytic bevel normals, spatially varying refraction, optional chromatic
 *           dispersion, Fresnel specular rim highlight, and tint.
 *
 * Uses RENDERMODE_WHEN_DIRTY so static dashboards incur zero continuous GPU loop.
 */
class LiquidGlassView(context: Context) : GLSurfaceView(context) {

    @Volatile var shaderReady: Boolean = false
        private set
    @Volatile var lastCompileError: String = ""
        private set
    @Volatile var lastFrameTimeMs: Float = 0f
        private set
    @Volatile var backgroundMode: Int = BG_AURORA
    @Volatile var qualityMode: Int = Q_BALANCED
    @Volatile var refractionStrength: Float = 0.045f
    @Volatile var blurRadius: Float = 1.6f
    @Volatile var thickness: Float = 0.36f
    @Volatile var dispersion: Float = 0.011f
    @Volatile var highlight: Float = 0.78f
    @Volatile var glassOpacity: Float = 0.20f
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
            "pastel_silk" -> BG_PASTEL_SILK
            "sunset_prism" -> BG_SUNSET_PRISM
            else -> BG_AURORA
        }
        qualityMode = when (qualityName) {
            "high" -> Q_HIGH
            "eco" -> Q_ECO
            else -> Q_BALANCED
        }
        refractionStrength = refraction.coerceIn(0f, 0.12f)
        blurRadius = blur.coerceIn(0f, 4f)
        this.thickness = thickness.coerceIn(0.08f, 0.9f)
        this.dispersion = dispersion.coerceIn(0f, 0.04f)
        this.highlight = highlight.coerceIn(0f, 1.5f)
        glassOpacity = opacity.coerceIn(0.05f, 0.65f)
        requestRender()
    }

    companion object {
        const val BG_AURORA = 0
        const val BG_PASTEL_SILK = 1
        const val BG_SUNSET_PRISM = 2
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
        // Packed [cx, cy, halfW, halfH] in pixel coordinates (origin bottom-left for GL)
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
                GLES20.glClearColor(0.06f, 0.08f, 0.14f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                return
            }
            val t0 = SystemClock.elapsedRealtimeNanos()
            val q = owner.qualityMode
            if (q != lastQuality) {
                allocateTargets(q)
            }
            val timeSec = (SystemClock.uptimeMillis() - startMs) * 0.001f

            // Pass 1: Render background into offscreen bgFbo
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

            // Pass 2a: Separable Blur Horizontal (bgTex -> tmpFbo)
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

            // Pass 2b: Separable Blur Vertical (tmpTex -> blurFbo)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, blurFbo)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tmpTex)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(progBlur, "uDir"), 0f, owner.blurRadius / blurH.toFloat())
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            // Pass 3: Optical SDF Liquid Glass Composite -> Default Framebuffer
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
        // Controlled optical refraction test pattern: crisp checkerboard + lines + colored orbs
        float cell = 44.0;
        vec2 g = floor(px / cell);
        float chk = mod(g.x + g.y, 2.0);
        col = mix(vec3(0.08, 0.11, 0.18), vec3(0.22, 0.29, 0.42), chk);
        vec2 f = fract(px / cell);
        float line = step(0.92, f.x) + step(0.92, f.y);
        col = mix(col, vec3(0.45, 0.85, 1.0), clamp(line, 0.0, 1.0) * 0.7);
        // Bright colored reference stripes & circles spanning glass edges
        float d1 = length(px - vec2(uRes.x * 0.28, uRes.y * 0.58));
        float d2 = length(px - vec2(uRes.x * 0.72, uRes.y * 0.52));
        float d3 = length(px - vec2(uRes.x * 0.50, uRes.y * 0.28));
        col = mix(col, vec3(1.0, 0.30, 0.55), smoothstep(145.0, 138.0, d1));
        col = mix(col, vec3(0.20, 0.95, 0.70), smoothstep(155.0, 148.0, d2));
        col = mix(col, vec3(1.0, 0.78, 0.22), smoothstep(120.0, 113.0, d3));
    } else if (uMode == 1) {
        // Pastel Silk (light airy optical backdrop)
        float w1 = sin(uv.x * 3.8 + uv.y * 2.2) * 0.5 + 0.5;
        float w2 = cos(uv.y * 4.5 - uv.x * 2.5) * 0.5 + 0.5;
        col = mix(vec3(0.70, 0.84, 0.98), vec3(0.95, 0.78, 0.92), w1);
        col = mix(col, vec3(0.78, 0.96, 0.88), w2 * 0.55);
    } else if (uMode == 2) {
        // Sunset Prism
        float w = sin(uv.x * 3.2 - uv.y * 1.9) * 0.5 + 0.5;
        col = mix(vec3(0.14, 0.08, 0.32), vec3(0.96, 0.34, 0.38), smoothstep(0.0, 0.9, uv.y * 0.8 + w * 0.35));
        float orb = exp(-3.5 * length(uv - vec2(0.78, 0.66)));
        col += vec3(1.0, 0.68, 0.22) * orb * 0.95;
    } else {
        // Flowing Aurora (rich dark optical color field with crisp light ribbons)
        vec3 base = mix(vec3(0.04, 0.07, 0.16), vec3(0.11, 0.05, 0.22), uv.x);
        float r1 = exp(-4.8 * abs(uv.y - (0.62 + 0.14 * sin(uv.x * 4.2))));
        float r2 = exp(-5.2 * abs(uv.y - (0.34 + 0.12 * cos(uv.x * 3.6 + 1.2))));
        float r3 = exp(-3.8 * length(uv - vec2(0.22, 0.72)));
        float r4 = exp(-3.2 * length(uv - vec2(0.80, 0.30)));
        col = base
            + vec3(0.14, 0.78, 0.98) * r1 * 0.82
            + vec3(0.68, 0.30, 0.98) * r2 * 0.78
            + vec3(0.22, 0.96, 0.72) * r3 * 0.65
            + vec3(1.0, 0.36, 0.58) * r4 * 0.68;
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
    if (bestD > 1.5) {
        gl_FragColor = vec4(bg, 1.0);
        return;
    }

    // Analytic rounded-box SDF normal for curved glass bevel refraction
    float eps = 1.5;
    float gx = sdRoundBox(bestP + vec2(eps, 0.0), bestB, bestR) - sdRoundBox(bestP - vec2(eps, 0.0), bestB, bestR);
    float gy = sdRoundBox(bestP + vec2(0.0, eps), bestB, bestR) - sdRoundBox(bestP - vec2(0.0, eps), bestB, bestR);
    vec2 norm = normalize(vec2(gx, gy) + vec2(0.0001));

    // Optical thickness curve: strongest bending near the curved edge, gentle lens inside
    float bevelWidth = max(18.0, min(bestB.x, bestB.y) * uThick);
    float edgeFactor = 1.0 - smoothstep(-bevelWidth, 0.0, bestD);
    float bendProfile = pow(clamp(1.0 - edgeFactor, 0.0, 1.0), 1.65);

    vec2 refrOffset = -norm * bendProfile * uRefract * (1.0 + uThick * 0.4);
    vec2 uvBase = clamp(vUv + refrOffset, 0.002, 0.998);

    // Chromatic dispersion (R/G/B slightly shifted near curved edge)
    vec3 sharpRefr;
    vec3 blurRefr;
    if (uDispersion > 0.0001) {
        vec2 disp = norm * bendProfile * uDispersion;
        sharpRefr = vec3(
            texture2D(uSharpTex, clamp(uvBase + disp, 0.002, 0.998)).r,
            texture2D(uSharpTex, uvBase).g,
            texture2D(uSharpTex, clamp(uvBase - disp, 0.002, 0.998)).b
        );
        blurRefr = vec3(
            texture2D(uBlurTex, clamp(uvBase + disp * 0.6, 0.002, 0.998)).r,
            texture2D(uBlurTex, uvBase).g,
            texture2D(uBlurTex, clamp(uvBase - disp * 0.6, 0.002, 0.998)).b
        );
    } else {
        sharpRefr = texture2D(uSharpTex, uvBase).rgb;
        blurRefr = texture2D(uBlurTex, uvBase).rgb;
    }

    // Mix sharper optical refraction near edges with shared blurred glass interior
    vec3 glassCol = mix(blurRefr, sharpRefr, (uBgMode == 3) ? 0.72 : (0.28 + bendProfile * 0.45));

    // Tint slightly for legibility without washing out background refraction
    vec3 tint = (uBgMode == 1) ? vec3(1.0, 1.0, 1.0) : vec3(0.76, 0.86, 1.0);
    glassCol = mix(glassCol, tint, uOpacity);

    // Subtle dark scrim on busy aurora/optical modes so white text remains razor sharp
    if (uBgMode != 1) {
        glassCol *= 0.86;
    }

    // Fresnel specular rim highlight (top-left key light + softer bottom-right bounce)
    float rim = smoothstep(-3.6, 0.0, bestD) * (1.0 - smoothstep(0.0, 1.4, bestD));
    float keyLight = max(0.0, dot(norm, normalize(vec2(-0.62, 0.78))));
    float bounceLight = max(0.0, dot(norm, normalize(vec2(0.60, -0.78))));
    float spec = rim * (0.26 + 0.85 * pow(keyLight, 2.2) + 0.40 * pow(bounceLight, 3.0)) * uHighlight;
    glassCol += vec3(1.0) * spec;

    // Inner sheen across the curved bevel
    glassCol += vec3(1.0) * bendProfile * (0.06 + 0.08 * keyLight) * uHighlight;

    // Interactive touch optical ripple
    if (uTouch.z > 0.01) {
        float td = length(px - uTouch.xy);
        float glow = exp(-td * 0.018) * 0.20 * uTouch.z;
        glassCol += vec3(0.85, 0.95, 1.0) * glow;
    }

    // Crisp anti-aliased edge mask
    float mask = 1.0 - smoothstep(-0.8, 1.2, bestD);
    gl_FragColor = vec4(mix(bg, clamp(glassCol, 0.0, 1.0), mask), 1.0);
}
"""
