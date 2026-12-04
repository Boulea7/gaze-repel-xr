package io.github.boulea7.gazerepel.screenshot

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.gazerepel.core.Blob
import io.github.boulea7.gazerepel.core.BlobState
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.ui.game.GamePlayingContent
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Optional visual regression for ITEM 1 (SPEC §6 `keyboardTargetId` / U1-I09):
 * cycles the real playing fixture's engine with the keyboard path and renders
 * [GamePlayingContent] so the four-corner accent brackets can be eyeballed.
 *
 * The PNG is written under the module build directory
 * (`app/build/store-screens/`, gitignored) on purpose: the committed
 * `store/screens/` frames never drive keyboard cycling, so Item 1 must not
 * change tracked store assets.
 */
@RunWith(RobolectricTestRunner::class)
class CrosshairScreenshotTest {

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun keyboardCrosshairRendersFourCornerBrackets() {
        val sample = StoreScreenFixtures.playingSample(LocaleTag.ZH)
        val engine = sample.session.engine

        // The fixture's closest blob is TARGETED with the charge ring (which
        // correctly takes over); cycle until the dedicated marker slot lands
        // on a DRIFTING blob so the brackets are actually drawn.
        var markedBlob: Blob? = null
        var guard = 0
        while (guard < 12) {
            engine.cycleHoverTarget(forward = true)
            val markedId = engine.keyboardCrosshairId
            markedBlob = markedId?.let { id -> engine.allBlobs().firstOrNull { it.id == id } }
            if (markedBlob?.state == BlobState.DRIFTING) break
            guard++
        }
        assertTrue(
            "expected a DRIFTING blob under the keyboard crosshair, got $markedBlob",
            markedBlob?.state == BlobState.DRIFTING,
        )

        val out = File("build/store-screens/real-game-keyboard-crosshair-zh.png")
        out.parentFile.mkdirs()
        captureRoboImage(out.absolutePath) { CrosshairHost(sample) }

        assertTrue("crosshair screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue("crosshair screenshot too small: ${out.length()} bytes", out.length() > 30_000)
        println(
            "CROSSHAIR_SCREEN ${out.absolutePath} ${out.length()}B " +
                "markedId=${markedBlob?.id} depth=${markedBlob?.depth}",
        )
    }

    @Composable
    private fun CrosshairHost(sample: PlayingSample) {
        val copy = GazeStrings.forLocale(sample.locale)
        var stageSize by remember { mutableStateOf(Size.Zero) }
        Box(modifier = Modifier.fillMaxSize()) {
            GamePlayingContent(
                session = sample.session,
                fx = sample.fx,
                copy = copy,
                fontMultiplier = 1f,
                reducedMotion = true,
                stageSize = stageSize,
                frameTick = 1L,
                onStageSizeChanged = { stageSize = it },
                onOpenHall = { },
                onPause = { },
                onRepel = { },
                onUltimateClick = { },
            )
        }
    }
}
