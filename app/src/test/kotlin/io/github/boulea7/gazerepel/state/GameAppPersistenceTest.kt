package io.github.boulea7.gazerepel.state

import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GameRepository
import io.github.boulea7.gazerepel.core.RoundResult
import io.github.boulea7.gazerepel.core.RoundStats
import io.github.boulea7.gazerepel.core.EndReason
import io.github.boulea7.gazerepel.core.TitleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Review finding #8: settlement persistence runs on the frame path and used to
 * let IOException escape into the LaunchedEffect loop. [GameApp.recordSettlement]
 * must isolate storage failures and still expose the engine result for the card.
 *
 * GameApp is an Android/Compose singleton holder; the repository is injected via
 * reflection here because the production bootstrap owns the Context-backed setup.
 */
class GameAppPersistenceTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun roundResult(id: String = "s1") = RoundResult(
        sessionId = id,
        difficulty = Difficulty.NORMAL,
        stats = RoundStats(
            score = 123,
            repelled = 4,
            maxCombo = 3,
            perfectCount = 1,
            calm = 80,
            durationMs = Difficulty.NORMAL.durationMs,
            endedReason = EndReason.TIME_UP,
        ),
        titleId = TitleEvaluator.ZEN.id,
        achievedAtEpochMs = 1_700_000_000_000L,
    )

    private fun GameApp.injectRepository(repo: GameRepository) {
        val field = GameApp::class.java.getDeclaredField("repository")
        field.isAccessible = true
        field.set(this, repo)
    }

    @Test
    fun successfulRecordUpdatesSettlementState() {
        val app = GameApp()
        app.injectRepository(GameRepository(tempDir.root))

        val recorded = app.recordSettlement(roundResult("ok"))
        assertNotNull(recorded)
        assertEquals("ok", app.lastSettlement?.result?.sessionId)
        assertEquals(1, app.board.entries.size)
        assertEquals(1, app.profile.totals.rounds)
        assertNull(app.dataError)
    }

    @Test
    fun storageFailureDoesNotThrowAndKeepsResultForSettlementCard() {
        // A regular FILE where the gazerepel data directory should be makes
        // JsonFileStore's mkdirs() fail and every save throw IOException.
        val blocker = tempDir.newFile("blocker")
        val failingFilesDir = File(blocker, "not-a-directory-parent")
        val app = GameApp()
        app.injectRepository(GameRepository(failingFilesDir))

        // Must not propagate into the frame-loop coroutine.
        val recorded = app.recordSettlement(roundResult("fail-1"))
        assertNull("failed persistence returns null to the UI", recorded)

        // The settlement card still gets a RecordedRound carrying the result.
        val fallback = app.lastSettlement
        assertNotNull(fallback)
        assertEquals("fail-1", fallback!!.result.sessionId)
        assertEquals(123, fallback.result.stats.score)
        assertTrue("fallback carries no phantom achievements", fallback.newAchievements.isEmpty())
        assertNotNull("dataError is set for the Hall error/retry path", app.dataError)

        // A second settlement attempt also stays isolated (loop keeps running).
        val second = app.recordSettlement(roundResult("fail-2"))
        assertNull(second)
        assertEquals("fail-2", app.lastSettlement?.result?.sessionId)
    }
}
