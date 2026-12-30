package com.dockpanel.android

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import com.dockpanel.android.core.ConnectionManager
import com.dockpanel.android.core.DeviceInfo
import com.dockpanel.android.core.PrefsStore

class MainActivity : Activity(), DockPanelView.Callbacks {

    private lateinit var panelView: DockPanelView
    private lateinit var connectionManager: ConnectionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveMode()

        val prefs = PrefsStore(applicationContext)
        val hw = DeviceInfo.readHardwareProfile(applicationContext)

        panelView = DockPanelView(this, this)
        setContentView(panelView)

        connectionManager = ConnectionManager(applicationContext, prefs, hw) { state ->
            panelView.render(state)
        }
        connectionManager.updateOrientation(currentOrientationLabel(resources.configuration))
        connectionManager.start()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
        if (::connectionManager.isInitialized) {
            connectionManager.updateScreenState(true)
        }
    }

    override fun onPause() {
        if (::connectionManager.isInitialized) {
            connectionManager.updateScreenState(false)
        }
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::connectionManager.isInitialized) {
            connectionManager.updateOrientation(currentOrientationLabel(newConfig))
        }
    }

    override fun onDestroy() {
        if (::connectionManager.isInitialized) {
            connectionManager.stop()
        }
        super.onDestroy()
    }

    override fun onPingClicked() {
        connectionManager.triggerPing()
    }

    override fun onActionClicked() {
        connectionManager.triggerTestAction()
    }

    override fun onReconnectClicked() {
        connectionManager.reconnectNow()
    }

    override fun onFpsMeasured(fps: Double) {
        connectionManager.updateRenderFps(fps)
    }

    private fun currentOrientationLabel(config: Configuration): String {
        return if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}
