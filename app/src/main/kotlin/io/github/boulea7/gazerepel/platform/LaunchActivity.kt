package io.github.boulea7.gazerepel.platform

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.boulea7.gazerepel.state.GameApp
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * Spatial entry Activity wired with the Android 13+/16 [OnBackInvokedCallback]
 * so PICO 6DoF controller Y/B and the system back gesture follow the Gaze
 * Repel hierarchy (SPEC §4.2): settings Subwindow → game pause/resume or
 * settlement→home → HOME root (finish the activity). The actual layer logic lives
 * in [GameApp.handleBackNavigation] and the GameScreen-registered handler.
 */
class LaunchActivity : SpatialLaunchActivity() {
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                val handled = GameApp.shared.handleBackNavigation()
                if (!handled) {
                    finish()
                }
            }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }
    }

    /**
     * Routes physical keyboard / `adb shell input keyevent` keys through the
     * same controller as the Compose key path, so headless stability scripts
     * can drive a full round without gaze focus. Only ACTION_DOWN game keys are
     * consumed; everything else reaches the spatial Compose hierarchy.
     *
     * KEYCODE_ESCAPE follows the same back hierarchy as the Android 13+
     * OnBackInvoked path (settings → Hall → pause/resume/settled → HOME); at
     * the root it is not consumed and falls through to the default handling.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_ESCAPE &&
                GameApp.shared.handleBackNavigation()
            ) {
                return true
            }
            if (GameApp.shared.handleGameKeyCode(event.keyCode)) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // Ignore if dispatcher already detached.
                }
            }
            backCallback = null
        }
        super.onDestroy()
    }
}
