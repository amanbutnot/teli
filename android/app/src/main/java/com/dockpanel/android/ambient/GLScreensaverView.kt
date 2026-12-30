package com.dockpanel.android.ambient

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Single reusable OpenGL ES 2.0 screensaver surface supporting all 5 GPU flagships:
 *   1. liquid_metal   - Sculpted reflective chrome/gold/obsidian organic SDF metaball
 *   2. aurora         - Layered northern lights curtains + starfield
 *   3. earth          - Analytic 3D sphere Earth w/ FBM continents, terminator & city lights
 *   4. fluid_dynamics - Multi-octave curl-noise flowing ink (procedural approx., touch-reactive)
 *   5. rain_on_glass  - Blurred warm bokeh + refractive teardrop SDF droplets & trails
 *
 * Designed for sustained 24-30+ FPS on Mali-T860 (API 23) using reduced internal scaling.
 */
class GLScreensaverView(context: Context) : GLSurfaceView(context) {

    @Volatile var activeId: String = "liquid_metal"
    @Volatile var variantIdx: Int = 0
    @Volatile var qualityScale: Float = 0.65f
    @Volatile var touchX: Float = 0.5f
    @Volatile var touchY: Float = 0.5f
    @Volatile var touchActive: Float = 0f
    @Volatile var measuredFps: Double = 0.0
        private set
    @Volatile var lastFrameMs: Float = 0f
        private set
    @Volatile var lastCompileError: String = ""
        private set

    private val renderer = SaverGLRenderer(this)

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun select(id: String, variant: String, quality: String) {
        activeId = id
        variantIdx = when (variant) {
            "mercury", "violet_night", "ocean", "polar", "forest" -> 1
            "gold", "ocean_blue", "ink_paper", "mono", "dusk" -> 2
            "obsidian", "solar_sunset", "warm_pigment" -> 3
            "iridescent", "mono_mist", "mono_smoke" -> 4
            else -> 0
        }
        qualityScale = when (quality) {
            "eco" -> 0.45f
            "high" -> 0.85f
            else -> 0.65f
        }
    }

    private class SaverGLRenderer(private val owner: GLScreensaverView) : Renderer {
        private val quadBuf: FloatBuffer
        private val programs = HashMap<String, Int>(6)
        private var screenW = 1
        private var screenH = 1
        private var startMs = SystemClock.uptimeMillis()
        private var lastFrameNs = SystemClock.elapsedRealtimeNanos()
        private var fpsEma = 30.0
        private var fbo = 0
        private var fboTex = 0
        private var fboW = 0
        private var fboH = 0
        private var blitProg = 0

        init {
            val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
            quadBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            quadBuf.put(verts).position(0)
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            programs.clear()
            blitProg = buildProgram(VS_QUAD, FS_BLIT)
            programs["liquid_metal"] = buildProgram(VS_QUAD, FS_LIQUID_METAL)
            programs["aurora"] = buildProgram(VS_QUAD, FS_AURORA)
            programs["earth"] = buildProgram(VS_QUAD, FS_EARTH)
            programs["fluid_dynamics"] = buildProgram(VS_QUAD, FS_FLUID)
            programs["rain_on_glass"] = buildProgram(VS_QUAD, FS_RAIN_GLASS)
            programs["glass_orbits"] = buildProgram(VS_QUAD, FS_GLASS_ORBITS)
            programs["liquid_time"] = buildProgram(VS_QUAD, FS_LIQUID_TIME)
            startMs = SystemClock.uptimeMillis()
            fboW = 0; fboH = 0
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            screenW = width.coerceAtLeast(1)
            screenH = height.coerceAtLeast(1)
            fboW = 0; fboH = 0
        }

        override fun onDrawFrame(gl: GL10?) {
            val t0 = SystemClock.elapsedRealtimeNanos()
            val dtSec = ((t0 - lastFrameNs) / 1e9).coerceIn(0.004, 0.25)
            lastFrameNs = t0
            fpsEma = fpsEma * 0.9 + (1.0 / dtSec) * 0.1
            owner.measuredFps = fpsEma

            val id = owner.activeId
            val prog = programs[id] ?: programs["aurora"] ?: 0
            if (prog == 0) {
                GLES20.glClearColor(0.02f, 0.03f, 0.06f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                return
            }

            val tw = (screenW * owner.qualityScale).toInt().coerceAtLeast(160)
            val th = (screenH * owner.qualityScale).toInt().coerceAtLeast(90)
            if (tw != fboW || th != fboH || fbo == 0) {
                releaseFbo()
                createFbo(tw, th)
            }

            val timeSec = (SystemClock.uptimeMillis() - startMs) * 0.001f

            // Pass 1: Render shader into resolution-scaled FBO
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
            GLES20.glViewport(0, 0, fboW, fboH)
            GLES20.glUseProgram(prog)
            val aPos = GLES20.glGetAttribLocation(prog, "aPos")
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quadBuf)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), fboW.toFloat(), fboH.toFloat())
            GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), timeSec)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uVar"), owner.variantIdx)
            GLES20.glUniform3f(GLES20.glGetUniformLocation(prog, "uTouch"), owner.touchX, 1f - owner.touchY, owner.touchActive)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            // Pass 2: Smooth bilinear upscale to full screen
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, screenW, screenH)
            GLES20.glUseProgram(blitProg)
            val bPos = GLES20.glGetAttribLocation(blitProg, "aPos")
            GLES20.glEnableVertexAttribArray(bPos)
            GLES20.glVertexAttribPointer(bPos, 2, GLES20.GL_FLOAT, false, 0, quadBuf)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(blitProg, "uTex"), 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            owner.lastFrameMs = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000f
        }

        private fun createFbo(w: Int, h: Int) {
            val tex = IntArray(1); GLES20.glGenTextures(1, tex, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            val fb = IntArray(1); GLES20.glGenFramebuffers(1, fb, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fb[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[0], 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            fbo = fb[0]; fboTex = tex[0]; fboW = w; fboH = h
        }

        private fun releaseFbo() {
            if (fbo != 0) { GLES20.glDeleteFramebuffers(1, intArrayOf(fbo), 0); fbo = 0 }
            if (fboTex != 0) { GLES20.glDeleteTextures(1, intArrayOf(fboTex), 0); fboTex = 0 }
        }

        private fun buildProgram(vs: String, fs: String): Int {
            val v = compile(GLES20.GL_VERTEX_SHADER, vs)
            val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
            if (v == 0 || f == 0) return 0
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, v); GLES20.glAttachShader(p, f)
            GLES20.glLinkProgram(p)
            val st = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, st, 0)
            if (st[0] == 0) { owner.lastCompileError = GLES20.glGetProgramInfoLog(p); GLES20.glDeleteProgram(p); return 0 }
            GLES20.glDeleteShader(v); GLES20.glDeleteShader(f)
            return p
        }

        private fun compile(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src); GLES20.glCompileShader(s)
            val ok = IntArray(1); GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) { owner.lastCompileError = GLES20.glGetShaderInfoLog(s); GLES20.glDeleteShader(s); return 0 }
            return s
        }
    }
}

private const val VS_QUAD = """
attribute vec2 aPos;
varying vec2 vUv;
void main() { vUv = aPos * 0.5 + 0.5; gl_Position = vec4(aPos, 0.0, 1.0); }
"""

private const val FS_BLIT = """
precision mediump float;
varying vec2 vUv;
uniform sampler2D uTex;
void main() { gl_FragColor = texture2D(uTex, vUv); }
"""

// 12. LIQUID METAL — Sculpted reflective chrome/mercury/gold/obsidian/iridescent organic metaball
private const val FS_LIQUID_METAL = """
precision highp float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;

float smin(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}
float map(vec3 p) {
    float t = uTime * 0.55;
    vec3 c1 = vec3(sin(t) * 0.45, cos(t * 0.8) * 0.28, 0.0);
    vec3 c2 = vec3(-cos(t * 0.9) * 0.42, sin(t * 1.1) * 0.24, sin(t * 0.5) * 0.22);
    float d1 = length(p - c1) - (0.62 + 0.08 * sin(p.x * 4.0 + t * 2.0));
    float d2 = length(p - c2) - (0.50 + 0.06 * cos(p.y * 5.0 - t * 1.8));
    float d3 = length(p) - 0.56;
    return smin(smin(d1, d2, 0.48), d3, 0.40);
}
vec3 calcNormal(vec3 p) {
    float e = 0.012;
    return normalize(vec3(
        map(p + vec3(e,0,0)) - map(p - vec3(e,0,0)),
        map(p + vec3(0,e,0)) - map(p - vec3(0,e,0)),
        map(p + vec3(0,0,e)) - map(p - vec3(0,0,e))
    ));
}
vec3 studioEnv(vec3 r) {
    vec3 sky = mix(vec3(0.05, 0.06, 0.09), vec3(0.76, 0.82, 0.90), smoothstep(-0.3, 0.85, r.y));
    float band1 = smoothstep(0.65, 0.96, dot(r, normalize(vec3(-0.6, 0.7, 0.4))));
    float band2 = smoothstep(0.72, 0.98, dot(r, normalize(vec3(0.8, -0.2, 0.5))));
    vec3 env = sky + vec3(1.15) * band1 + vec3(0.85, 0.90, 1.0) * band2;
    if (uVar == 2) env *= vec3(1.15, 0.90, 0.48); // gold
    else if (uVar == 3) env *= vec3(0.28, 0.30, 0.38); // obsidian
    else if (uVar == 4) env *= 0.65 + 0.45 * cos(6.283 * (r.y * 0.5 + vec3(0.0, 0.33, 0.67))); // iridescent
    return env;
}
void main() {
    vec2 uv = (vUv - 0.5) * vec2(uRes.x / uRes.y, 1.0) * 2.0;
    vec3 ro = vec3(0.0, 0.0, 2.7);
    vec3 rd = normalize(vec3(uv, -1.6));
    float dist = 0.0;
    bool hit = false;
    for (int i = 0; i < 22; i++) {
        float d = map(ro + rd * dist);
        if (d < 0.015) { hit = true; break; }
        dist += d;
        if (dist > 5.0) break;
    }
    vec3 bg = vec3(0.03, 0.035, 0.05) + 0.03 * (1.0 - length(uv * 0.6));
    if (!hit) { gl_FragColor = vec4(bg, 1.0); return; }
    vec3 p = ro + rd * dist;
    vec3 n = calcNormal(p);
    vec3 refl = reflect(rd, n);
    float fres = pow(1.0 - max(dot(n, -rd), 0.0), 3.0);
    vec3 col = studioEnv(refl) * (0.45 + 0.55 * fres);
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

// 13. AURORA — Layered luminous northern lights curtains + quiet starfield
private const val FS_AURORA = """
precision mediump float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
void main() {
    vec2 uv = vUv;
    float t = uTime * 0.25;
    vec3 sky = mix(vec3(0.01, 0.02, 0.05), vec3(0.04, 0.08, 0.14), uv.y * 0.7);
    vec3 c1 = vec3(0.10, 0.92, 0.62);
    vec3 c2 = vec3(0.32, 0.45, 0.98);
    if (uVar == 1) { c1 = vec3(0.68, 0.34, 1.0); c2 = vec3(0.22, 0.75, 0.98); }
    else if (uVar == 2) { c1 = vec3(0.10, 0.76, 0.98); c2 = vec3(0.16, 0.34, 0.85); }
    else if (uVar == 3) { c1 = vec3(1.0, 0.46, 0.28); c2 = vec3(0.82, 0.22, 0.52); }
    else if (uVar == 4) { c1 = vec3(0.75, 0.80, 0.86); c2 = vec3(0.38, 0.44, 0.50); }

    vec3 col = sky;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float yWave = 0.42 + fi * 0.12 + 0.10 * sin(uv.x * (3.2 + fi * 0.8) + t * (1.0 + fi * 0.35) + fi);
        float d = uv.y - yWave;
        float ribbon = exp(-abs(d) * (9.0 - fi * 1.5)) * (0.45 + 0.55 * sin(uv.x * 14.0 + t * 1.8 + fi * 2.0));
        col += mix(c1, c2, fi * 0.45) * max(ribbon, 0.0) * (0.55 - fi * 0.10) * smoothstep(0.05, 0.35, uv.y);
    }
    // Restrained crisp stars
    vec2 sg = floor(uv * vec2(120.0, 68.0));
    float st = step(0.996, hash(sg)) * smoothstep(0.25, 0.85, uv.y);
    col += vec3(0.85, 0.92, 1.0) * st * (0.5 + 0.5 * sin(uTime * 1.5 + hash(sg) * 20.0));
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

// 14. EARTH — Analytic 3D sphere Earth w/ procedural FBM continents, day-night terminator, city lights & blue rim
private const val FS_EARTH = """
precision highp float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p); vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1,0)), f.x), mix(hash(i + vec2(0,1)), hash(i + vec2(1,1)), f.x), f.y);
}
float fbm(vec2 p) {
    float v = 0.0; float a = 0.5;
    for (int i = 0; i < 4; i++) { v += a * noise(p); p *= 2.03; a *= 0.5; }
    return v;
}
void main() {
    vec2 uv = (vUv - 0.5) * vec2(uRes.x / uRes.y, 1.0) * 2.0;
    float r = 0.78;
    float len = length(uv);
    vec3 col = vec3(0.01, 0.015, 0.03);
    // Faint background stars
    vec2 sg = floor(vUv * vec2(140.0, 80.0));
    col += vec3(0.75, 0.82, 0.95) * step(0.9965, hash(sg)) * 0.65;

    if (len > r) {
        // Subtle Rayleigh atmospheric halo outside limb
        float halo = exp(-(len - r) * 8.5) * 0.55;
        gl_FragColor = vec4(col + vec3(0.22, 0.56, 1.0) * halo, 1.0);
        return;
    }
    float z = sqrt(max(r * r - len * len, 0.0));
    vec3 n = normalize(vec3(uv.x, uv.y, z));
    // Axial tilt + continuous rotation
    float lon = atan(n.x, n.z) + uTime * 0.14;
    float lat = asin(clamp(n.y, -1.0, 1.0));
    vec2 sph = vec2(lon * 1.4, lat * 2.2);
    float land = fbm(sph * 1.8);
    float clouds = smoothstep(0.56, 0.80, fbm(sph * 2.4 + vec2(uTime * 0.06, 0.0)));

    vec3 oceanCol = vec3(0.05, 0.19, 0.42);
    vec3 landCol = mix(vec3(0.14, 0.34, 0.18), vec3(0.46, 0.42, 0.30), smoothstep(0.54, 0.74, land));
    if (abs(lat) > 1.12) landCol = vec3(0.84, 0.89, 0.94); // polar ice caps
    vec3 alb = mix(oceanCol, landCol, smoothstep(0.49, 0.54, land));
    if (uVar == 2) { float g = dot(alb, vec3(0.3, 0.59, 0.11)); alb = vec3(g); }

    vec3 sun = normalize(vec3(0.75, 0.25, 0.58));
    float diff = max(dot(n, sun), 0.0);
    float term = smoothstep(-0.08, 0.25, dot(n, sun));
    // Night side golden city lights on continents
    float city = step(0.54, land) * step(0.74, hash(floor(sph * 36.0))) * (1.0 - term);
    vec3 surf = alb * (0.06 + 1.05 * diff) + vec3(0.95, 0.97, 1.0) * clouds * term * 0.65 + vec3(1.0, 0.74, 0.32) * city * 0.85;
    float rim = pow(1.0 - max(n.z, 0.0), 3.2);
    surf += vec3(0.28, 0.66, 1.0) * rim * (0.25 + 0.75 * term);
    gl_FragColor = vec4(clamp(surf, 0.0, 1.0), 1.0);
}
"""

// 15. FLUID DYNAMICS — Multi-octave procedural curl-noise flowing ink (touch-reactive)
private const val FS_FLUID = """
precision mediump float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;
uniform vec3 uTouch;

void main() {
    vec2 p = (vUv - 0.5) * vec2(uRes.x / uRes.y, 1.0) * 2.4;
    if (uTouch.z > 0.05) {
        vec2 tp = (uTouch.xy - 0.5) * vec2(uRes.x / uRes.y, 1.0) * 2.4;
        vec2 d = p - tp;
        p += normalize(d + 0.001) * exp(-length(d) * 2.2) * 0.45;
    }
    float t = uTime * 0.35;
    for (int i = 1; i <= 4; i++) {
        float fi = float(i);
        p.x += 0.35 / fi * sin(fi * 2.1 * p.y + t * 1.1);
        p.y += 0.35 / fi * cos(fi * 2.0 * p.x - t * 0.9);
    }
    float w = 0.5 + 0.5 * sin(p.x + p.y);
    float w2 = 0.5 + 0.5 * cos(p.x - p.y * 0.8);
    vec3 col;
    if (uVar == 1) col = mix(vec3(0.02, 0.09, 0.22), vec3(0.18, 0.80, 0.86), w);
    else if (uVar == 2) col = mix(vec3(0.95, 0.93, 0.88), vec3(0.14, 0.14, 0.18), w * 0.78);
    else if (uVar == 3) col = mix(vec3(0.16, 0.06, 0.10), vec3(1.0, 0.54, 0.28), w) + vec3(0.28, 0.08, 0.20) * w2;
    else if (uVar == 4) col = vec3(0.08 + w * 0.72);
    else col = mix(vec3(0.04, 0.06, 0.18), vec3(0.94, 0.24, 0.62), w) * 0.8 + vec3(0.14, 0.78, 0.96) * w2 * 0.55;
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

// 16. RAIN ON GLASS — Warm blurred city bokeh + gravity-sliding refractive SDF raindrops
private const val FS_RAIN_GLASS = """
precision highp float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

vec3 bokehBg(vec2 uv) {
    vec3 base = (uVar == 1) ? vec3(0.04, 0.09, 0.07) : vec3(0.05, 0.07, 0.13);
    vec3 col = base;
    for (int i = 0; i < 8; i++) {
        float fi = float(i);
        vec2 c = vec2(hash(vec2(fi, 1.3)), 0.18 + hash(vec2(fi, 7.1)) * 0.68);
        float d = length((uv - c) * vec2(1.6, 1.0));
        float orb = exp(-d * d * 18.0);
        vec3 bc = (uVar == 1)
            ? mix(vec3(0.32, 0.72, 0.52), vec3(0.85, 0.95, 0.65), hash(vec2(fi, 3.0)))
            : mix(vec3(1.0, 0.58, 0.24), vec3(0.35, 0.74, 1.0), hash(vec2(fi, 3.0)));
        col += bc * orb * 0.45;
    }
    return col;
}

void main() {
    vec2 uv = vUv;
    vec2 aspect = vec2(uRes.x / uRes.y, 1.0);
    vec2 offset = vec2(0.0);
    float highlight = 0.0;

    // 2 layers of gravity-sliding teardrop SDF droplets
    for (int layer = 0; layer < 2; layer++) {
        float scale = (layer == 0) ? 10.0 : 18.0;
        vec2 st = uv * aspect * scale;
        float colId = floor(st.x);
        float spd = 0.45 + hash(vec2(colId, float(layer))) * 0.75;
        st.y += uTime * spd;
        vec2 cell = floor(st);
        vec2 f = fract(st) - 0.5;
        float rnd = hash(cell + float(layer) * 19.0);
        vec2 dropPos = vec2((rnd - 0.5) * 0.45, (fract(rnd * 13.7) - 0.5) * 0.35);
        vec2 d = f - dropPos;
        d.y *= 0.78;
        float r = (layer == 0) ? 0.16 : 0.11;
        float dl = length(d);
        if (dl < r) {
            vec2 n = d / r;
            float dome = sqrt(max(1.0 - dot(n, n), 0.0));
            offset += -n * dome * 0.045;
            highlight += pow(max(dot(vec3(n, dome), normalize(vec3(-0.4, 0.6, 0.7))), 0.0), 12.0) * 0.65;
        } else if (abs(f.x - dropPos.x) < 0.025 && f.y > dropPos.y && f.y < dropPos.y + 0.38) {
            // Subtle wet vertical streak behind falling drop
            offset += vec2((f.x - dropPos.x) * -0.15, -0.008);
        }
    }

    vec3 col = bokehBg(clamp(uv + offset, 0.002, 0.998));
    col += vec3(0.95, 0.97, 1.0) * highlight;
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private const val FS_GLASS_ORBITS = """
precision mediump float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;
uniform vec3 uTouch;

vec3 bgSilk(vec2 uv) {
    vec2 p = uv - 0.5;
    float wave = sin(uv.x * 3.8 + uTime * 0.22) * 0.12 + cos(uv.y * 4.2 - uTime * 0.18) * 0.10;
    vec3 a = (uVar == 1) ? vec3(0.06, 0.14, 0.22) : vec3(0.06, 0.08, 0.18);
    vec3 b = (uVar == 1) ? vec3(0.28, 0.62, 0.80) : vec3(0.42, 0.34, 0.72);
    vec3 c = (uVar == 1) ? vec3(0.86, 0.93, 0.98) : vec3(0.20, 0.58, 0.78);
    vec3 col = mix(a, b, smoothstep(-0.5, 0.6, p.x + p.y * 0.6 + wave));
    col += c * exp(-dot(uv - vec2(0.75 + sin(uTime * 0.18) * 0.1, 0.32), uv - vec2(0.75 + sin(uTime * 0.18) * 0.1, 0.32)) * 5.2) * 0.55;
    col += vec3(0.95, 0.55, 0.42) * exp(-dot(uv - vec2(0.24, 0.72 + cos(uTime * 0.16) * 0.08), uv - vec2(0.24, 0.72 + cos(uTime * 0.16) * 0.08)) * 6.0) * 0.28;
    // Subtle horizon lines behind lenses so refraction is unmistakable
    col += vec3(0.06) * smoothstep(0.015, 0.0, abs(fract(uv.y * 6.0 + wave) - 0.5));
    return col;
}

void main() {
    vec2 uv = vUv;
    float asp = uRes.x / uRes.y;
    vec2 p = (uv - 0.5) * vec2(asp, 1.0);
    vec2 refr = vec2(0.0);
    float spec = 0.0;
    float fres = 0.0;
    float tint = 0.0;

    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        vec2 c = vec2(
            sin(uTime * (0.24 + fi * 0.05) + fi * 1.7) * 0.52,
            cos(uTime * (0.19 + fi * 0.04) + fi * 2.1) * 0.24
        );
        if (uTouch.z > 0.5) {
            vec2 tp = (uTouch.xy - 0.5) * vec2(asp, 1.0);
            c = mix(c, tp, 0.12 / (1.0 + fi));
        }
        float rad = 0.16 + 0.045 * sin(fi * 2.4);
        vec2 d = p - c;
        float dist = length(d);
        if (dist < rad) {
            vec2 n = d / rad;
            float z = sqrt(max(1.0 - dot(n, n), 0.0));
            float rim = pow(1.0 - z, 2.8);
            refr += -n * (0.048 * rim + 0.018 * (1.0 - z)) * vec2(1.0 / asp, 1.0);
            float key = max(dot(vec3(n, z), normalize(vec3(-0.55, 0.65, 0.52))), 0.0);
            spec += pow(key, 18.0) * 0.62;
            fres += rim * 0.34;
            tint += 0.10;
        }
    }

    vec3 col = bgSilk(clamp(uv + refr, 0.002, 0.998));
    col = mix(col, vec3(0.92, 0.96, 1.0), clamp(tint + fres, 0.0, 0.42));
    col += vec3(1.0, 0.99, 0.97) * spec;
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private const val FS_LIQUID_TIME = """
precision mediump float;
varying vec2 vUv;
uniform vec2 uRes;
uniform float uTime;
uniform int uVar;

vec3 bgAtmo(vec2 uv) {
    float w = sin(uv.x * 3.1 + uTime * 0.14) * 0.09 + cos(uv.y * 2.6 - uTime * 0.11) * 0.07;
    vec3 a = vec3(0.05, 0.07, 0.14);
    vec3 b = vec3(0.24, 0.36, 0.62);
    vec3 c = vec3(0.72, 0.44, 0.66);
    vec3 col = mix(a, b, smoothstep(0.0, 1.0, uv.y + w));
    col = mix(col, c, smoothstep(0.35, 1.0, uv.x + w * 0.8) * 0.42);
    col += vec3(0.055) * smoothstep(0.012, 0.0, abs(fract((uv.y + w * 0.4) * 5.0) - 0.5));
    return col;
}

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    vec2 uv = vUv;
    float asp = uRes.x / uRes.y;
    vec2 p = (uv - 0.5) * vec2(asp, 1.0);
    float d = sdRoundBox(p, vec2(0.56, 0.24), 0.12);
    vec2 refr = vec2(0.0);
    float rimLight = 0.0;
    float body = 0.0;
    if (d < 0.0) {
        float bevel = smoothstep(-0.08, 0.0, d);
        vec2 n = normalize(p + vec2(0.0001));
        refr = -n * bevel * 0.042 * vec2(1.0 / asp, 1.0);
        float edge = smoothstep(-0.022, 0.0, d);
        rimLight = edge * (0.28 + 0.32 * max(dot(n, normalize(vec2(-0.6, 0.8))), 0.0));
        body = 0.09;
    }
    vec3 col = bgAtmo(clamp(uv + refr, 0.002, 0.998));
    col = mix(col, vec3(0.95, 0.97, 1.0), body);
    col += vec3(1.0) * rimLight;
    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""
