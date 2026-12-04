package io.github.boulea7.gazerepel.state

import android.app.Application
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.EndReason
import io.github.boulea7.gazerepel.core.GameRepository
import io.github.boulea7.gazerepel.core.RoundResult
import io.github.boulea7.gazerepel.core.RoundStats
import io.github.boulea7.gazerepel.core.TitleEvaluator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric coverage for the share-card save path's bitmap lifecycle found in
 * the 30-minute stability audit: [GameApp.saveShareCard] renders a 1080x1350
 * ARGB_8888 bitmap and must recycle it on every exit path (including a throw
 * from the MediaStore write), and the `shareBusy` guard must always be released.
 *
 * MediaStore may be unavailable inside Robolectric (the saver then returns
 * null and the outcome is [ShareSaveOutcome.Failure]); either outcome is
 * accepted here. The contract asserted is that repeated saves never throw and
 * never leave the busy guard stuck — the structural `finally { recycle() }` is
 * what guarantees no native bitmap accumulation across a long session of
 * repeated share saves on the device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class GameAppShareCardLifecycleTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun newApp(): GameApp {
        val app = GameApp()
        GameApp::class.java.getDeclaredField("repository").apply {
            isAccessible = true
            set(app, GameRepository(tempDir.root))
        }
        GameApp::class.java.getDeclaredField("appContext").apply {
            isAccessible = true
            set(app, RuntimeEnvironment.getApplication())
        }
        return app
    }

    private fun sampleResult(id: String): RoundResult = RoundResult(
        sessionId = id,
        difficulty = Difficulty.NORMAL,
        stats = RoundStats(
            score = 2860,
            repelled = 14,
            maxCombo = 10,
            perfectCount = 10,
            escaped = 2,
            calm = 88,
            durationMs = 75_000L,
            endedReason = EndReason.TIME_UP,
        ),
        titleId = TitleEvaluator.ZEN.id,
        achievedAtEpochMs = 1_764_800_000_000L,
        seed = 20261204L,
    )

    @Test
    fun repeatedShareCardSavesNeverThrowAndAlwaysReleaseBusy() {
        val app = newApp()

        repeat(5) { i ->
            val outcome = app.saveShareCard(sampleResult("share-lifecycle-$i"))
            assertNotNull("saveShareCard must return an outcome on call $i", outcome)
            assertFalse("shareBusy must be reset after call $i", app.shareBusy)
        }
    }
}
