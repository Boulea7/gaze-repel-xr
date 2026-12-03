package io.github.boulea7.gazerepel.ui.hall

import android.os.Bundle
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.state.HallTab

/** Stable id of the independent second planar WindowContainer (SPEC §5). */
const val HALL_WINDOW_ID = "GazeRepelHall"

const val HALL_BUNDLE_TAB = "tab"
const val HALL_BUNDLE_DIFFICULTY = "difficulty"

/**
 * Opens the Hall window through the verified navigator pattern
 * (SPATIAL_API_NOTES §3.2 / pitfall #8: declaring a WindowContainer does not
 * open it). The app-level tab/difficulty state is set first so an already-open
 * Hall recomposes to the requested tab/difficulty in real time; the Bundle also
 * carries the initial selection for a fresh window.
 */
fun openGazeHall(
    navigator: SpatialNavigator,
    tab: HallTab = GameApp.shared.hallTab,
    difficulty: Difficulty = GameApp.shared.hallDifficulty,
) {
    val app = GameApp.shared
    app.selectHallTab(tab)
    app.selectHallDifficulty(difficulty)
    app.markHallOpened()
    runCatching {
        navigator.openWindowContainer(
            HALL_WINDOW_ID,
            HALL_WINDOW_ID,
            Bundle().apply {
                putString(HALL_BUNDLE_TAB, tab.name)
                putString(HALL_BUNDLE_DIFFICULTY, difficulty.id)
            },
        )
    }
}

/** Closes the Hall from its own content. */
fun closeGazeHall(navigator: SpatialNavigator) {
    runCatching {
        navigator.closeWindowContainer(HALL_WINDOW_ID, HALL_WINDOW_ID)
    }
    GameApp.shared.markHallClosed()
}

/** Applies the open-time Bundle to the shared Hall selection (first composition). */
fun applyHallBundle(bundle: Bundle?) {
    if (bundle == null) return
    val app = GameApp.shared
    bundle.getString(HALL_BUNDLE_TAB)?.let { name ->
        runCatching { HallTab.valueOf(name) }.getOrNull()?.let(app::selectHallTab)
    }
    bundle.getString(HALL_BUNDLE_DIFFICULTY)?.let { id ->
        app.selectHallDifficulty(Difficulty.fromId(id))
    }
}
