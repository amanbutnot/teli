package com.dockpanel.android.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager

data class HardwareProfile(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val abi: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val densityDpi: Int,
    val density: Float,
    val totalRamMb: Long,
    val availRamMb: Long,
    val glesVersion: String,
    val glesRenderer: String,
    val glesVendor: String,
    val appVersion: String
)

data class BatterySnapshot(
    val percent: Int,
    val charging: Boolean,
    val tempC: Float,
    val voltageMv: Int
)

object DeviceInfo {
    const val APP_VERSION = "0.1.0"

    fun readHardwareProfile(context: Context): HardwareProfile {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)

        val abi = if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else "unknown"
        val gl = probeGLES20()

        return HardwareProfile(
            model = Build.MODEL ?: "unknown",
            manufacturer = Build.MANUFACTURER ?: "unknown",
            androidVersion = Build.VERSION.RELEASE ?: "unknown",
            sdkInt = Build.VERSION.SDK_INT,
            abi = abi,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
            densityDpi = dm.densityDpi,
            density = dm.density,
            totalRamMb = mi.totalMem / (1024L * 1024L),
            availRamMb = mi.availMem / (1024L * 1024L),
            glesVersion = gl.first,
            glesRenderer = gl.second,
            glesVendor = gl.third,
            appVersion = APP_VERSION
        )
    }

    fun readBattery(context: Context): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return BatterySnapshot(-1, false, 0f, 0)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        return BatterySnapshot(pct, charging, tempTenths / 10f, voltage)
    }

    fun readAppPssMb(): Double {
        return try {
            val memInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memInfo)
            memInfo.totalPss / 1024.0
        } catch (_: Throwable) {
            val rt = Runtime.getRuntime()
            (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0)
        }
    }

    fun uptimeSeconds(): Long = SystemClock.elapsedRealtime() / 1000L

    /**
     * Probes actual runtime OpenGL ES 2.0 renderer/version using a tiny 1x1 offscreen EGL14 pbuffer.
     */
    private fun probeGLES20(): Triple<String, String, String> {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return Triple("unavailable", "no-display", "")
            val vers = IntArray(2)
            if (!EGL14.eglInitialize(display, vers, 0, vers, 1)) {
                return Triple("unavailable", "egl-init-failed", "")
            }
            val cfgAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, cfgAttribs, 0, configs, 0, 1, numConfigs, 0) ||
                numConfigs[0] <= 0 || configs[0] == null
            ) {
                return Triple("unavailable", "no-gles2-config", "")
            }
            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) {
                return Triple("unavailable", "ctx-failed", "")
            }
            val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfAttribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE) {
                return Triple("unavailable", "surf-failed", "")
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                return Triple("unavailable", "makecurrent-failed", "")
            }
            val glVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: "unknown"
            val glRenderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "unknown"
            val glVendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "unknown"
            Triple(glVersion, glRenderer, glVendor)
        } catch (t: Throwable) {
            Triple("error", t.javaClass.simpleName, "")
        } finally {
            try {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                    EGL14.eglTerminate(display)
                }
            } catch (_: Throwable) {
            }
        }
    }
}
