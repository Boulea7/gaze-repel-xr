package io.github.boulea7.gazerepel

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import io.github.boulea7.gazerepel.spatial.ZeroHoverBuzzHapticConfiguration
import io.github.boulea7.gazerepel.ui.GazeMainRoot
import io.github.boulea7.gazerepel.ui.hall.HallScreen
import io.github.boulea7.gazerepel.ui.hall.HALL_WINDOW_ID
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.resize.ContainerResizeType

/**
 * Spatial window graph for Gaze Repel (SPEC §5):
 *  - [DefaultWindowContainer] is the main 1120x680dp Planar window hosted by
 *    [io.github.boulea7.gazerepel.platform.LaunchActivity] (manifest meta
 *    `pico.spatial.windowcontainer.id=MainPlanarWindow`); it hosts the home
 *    menu, the full-screen game stage + HUD and the settings Subwindow.
 *  - [HALL_WINDOW_ID] is the independent 960x720dp Planar Hall window
 *    (leaderboard + achievement wall), registered here and opened at runtime
 *    through `LocalSpatialNavigator.openWindowContainer(...)`. Both containers
 *    share [io.github.boulea7.gazerepel.state.GameApp.shared].
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    GazeMainRoot()
                }
            }
        }

        WindowContainer(
            id = HALL_WINDOW_ID,
            resizeType = ContainerResizeType.Automatic,
            defaultSize = WindowContainerSize(width = 960.dp, height = 720.dp, depth = 0.dp),
            form = Form.Planar,
            worldScale = WorldScale.Dynamic,
            enableMaterialBackground = true,
        ) {
            val hallBundle = bundle
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    HallScreen(bundle = hallBundle)
                }
            }
        }
    }
