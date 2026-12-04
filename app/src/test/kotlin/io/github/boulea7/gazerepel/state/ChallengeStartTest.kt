package io.github.boulea7.gazerepel.state

import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GameRepository
import io.github.boulea7.gazerepel.core.WaveDirector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Wiring tests for [GameApp.startChallenge] / [GameApp.startRound] with the
 * repository injected by reflection (same pattern as [GameAppPersistenceTest]):
 * a decoded challenge must start a session whose engine seed and plan match the
 * challenger's deterministic [WaveDirector], invalid codes must leave HOME, and
 * ordinary rounds draw a positive seed whose code still parses.
 */
class ChallengeStartTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun GameApp.injectRepository(repo: GameRepository) {
        val field = GameApp::class.java.getDeclaredField("repository")
        field.isAccessible = true
        field.set(this, repo)
    }

    @Test
    fun startChallengeStartsExactSameSeedRound() {
        val app = GameApp()
        app.injectRepository(GameRepository(tempDir.root))

        val code = ChallengeCode.encode(Difficulty.HARD, 123456L)
        val challenge = app.startChallenge(code)

        assertNotNull("valid challenge should return the decoded challenge", challenge)
        assertEquals(Difficulty.HARD, challenge!!.difficulty)
        assertEquals(123456L, challenge.seed)

        val session = app.session
        assertNotNull("startChallenge must create a session", session)
        assertEquals(Difficulty.HARD, session!!.difficulty)
        assertEquals(123456L, session.engine.seed)
        assertEquals(
            "the engine plan must be byte-for-byte the WaveDirector plan for the code seed",
            WaveDirector(Difficulty.HARD, 123456L).plan(),
            session.engine.plan,
        )
    }

    @Test
    fun invalidCodeReturnsNullAndLeavesNoSession() {
        val app = GameApp()
        app.injectRepository(GameRepository(tempDir.root))
        assertNull(app.session)

        assertNull(app.startChallenge("GR-0000-0000"))
        assertNull("invalid code must not start a session", app.session)

        assertNull(app.startChallenge("GR-7K2P-9X"))
        assertNull(app.session)

        assertNull(app.startChallenge("not-a-challenge-code"))
        assertNull(app.session)
    }

    @Test
    fun startRoundDrawsPositiveSeedWhoseCodeParses() {
        val app = GameApp()
        app.injectRepository(GameRepository(tempDir.root))

        app.startRound(Difficulty.EASY)
        val session = app.session
        assertNotNull(session)
        assertTrue("fresh round seed must be positive, was ${session!!.engine.seed}", session.engine.seed > 0L)

        val code = ChallengeCode.encode(session.difficulty, session.engine.seed)
        val parsed = ChallengeCode.parse(code)
        assertNotNull("code for a fresh round seed must parse: $code", parsed)
        assertEquals(Difficulty.EASY, parsed!!.difficulty)
        assertEquals(session.engine.seed, parsed.seed)
    }
}
