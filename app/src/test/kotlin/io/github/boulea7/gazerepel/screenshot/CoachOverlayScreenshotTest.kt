package io.github.boulea7.gazerepel.screenshot

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.gazerepel.core.CoachStage
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.i18n.GazeCopy
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.ui.game.CoachBubble
import io.github.boulea7.gazerepel.ui.game.GamePlayingContent
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Visual evidence for candidate #3's three coach beats: the real driven
 * PLAYING scene from [StoreScreenFixtures.playingSample] (deterministic seed,
 * ~68% charge ring, combo banner, ultimate button) with the production
 * [CoachBubble] rendered at animate=false in the exact top=196dp slot used by
 * GameScreen (interaction I02 / U12), so the bubble sits below the top HUD /
 * milestone banner and never covers the charging target blob and ring band.
 *
 * Writes real-coach-<STAGE>-zh.png into the `store.screens.dir` property
 * (app/build/store-screens for plain runs; store/screens for recordStoreScreens).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
class CoachOverlayScreenshotTest {

    private val screensDir: File
        get() = File(System.getProperty("store.screens.dir") ?: "build/store-screens")

    @Test
    fun coachLockHintZh() = renderCoach(CoachStage.LOCK_HINT, "real-coach-LOCK_HINT-zh.png")

    @Test
    fun coachChargeHintZh() = renderCoach(CoachStage.CHARGE_HINT, "real-coach-CHARGE_HINT-zh.png")

    @Test
    fun coachSuccessZh() = renderCoach(CoachStage.SUCCESS, "real-coach-SUCCESS-zh.png")

    private fun renderCoach(stage: CoachStage, fileName: String) {
        StoreScreenFixtures.configureSharedSettings(LocaleTag.ZH)
        val sample = StoreScreenFixtures.playingSample(LocaleTag.ZH)
        val copy = GazeStrings.forLocale(LocaleTag.ZH)

        val dir = screensDir
        dir.mkdirs()
        val out = File(dir, fileName)
        captureRoboImage(out.absolutePath) {
            CoachHost(sample = sample, copy = copy, stage = stage)
        }

        assertTrue("coach screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue(
            "coach screenshot too small (${out.length()}B): ${out.absolutePath}",
            out.length() > 30_000L,
        )
        println("COACH_SCREEN $fileName ${out.length()}B -> ${out.absolutePath}")
    }

    @Composable
    private fun CoachHost(sample: PlayingSample, copy: GazeCopy, stage: CoachStage) {
        var stageSize by remember { mutableStateOf(Size.Zero) }
        Box(modifier = Modifier.fillMaxSize()) {
            // Same production playing tree + parameters as StoreScreenScreenshotTest.GameCaptureHost.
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

            // Mirrors GameScreen's coach slot: full-frame TopCenter box with the
            // bubble pushed down 196dp from the top and inset 24dp on each side,
            // clearing the score pill and the milestone banner.
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                CoachBubble(
                    stage = stage,
                    copy = copy,
                    fontMultiplier = 1f,
                    opaque = false,
                    onDismiss = { },
                    animate = false,
                    modifier = Modifier.padding(top = 196.dp, start = 24.dp, end = 24.dp),
                )
            }
        }
    }
}
