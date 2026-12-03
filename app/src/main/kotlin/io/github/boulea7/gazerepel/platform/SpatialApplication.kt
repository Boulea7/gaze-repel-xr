package io.github.boulea7.gazerepel.platform

import android.app.Application
import io.github.boulea7.gazerepel.mainApp
import io.github.boulea7.gazerepel.state.HelloStarterController
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HelloStarterController.shared.restoreAppearance(
            getSharedPreferences(HelloStarterController.PREFS_NAME, MODE_PRIVATE),
        )
        launch(::mainApp)
    }
}
