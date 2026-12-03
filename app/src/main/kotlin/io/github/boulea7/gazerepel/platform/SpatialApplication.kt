package io.github.boulea7.gazerepel.platform

import android.app.Application
import io.github.boulea7.gazerepel.mainApp
import io.github.boulea7.gazerepel.state.GameApp
import com.pico.spatial.ui.foundation.dsl.launch

/**
 * Process entry: boot the shared [GameApp] state (Settings SharedPreferences +
 * the two atomic JSON stores under filesDir) before building the Spatial window
 * graph. The singleton only holds applicationContext, never an Activity.
 */
class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        GameApp.shared.bootstrap(applicationContext)
        launch(::mainApp)
    }
}
