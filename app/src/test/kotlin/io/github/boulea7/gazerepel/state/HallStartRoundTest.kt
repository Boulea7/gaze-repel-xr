package io.github.boulea7.gazerepel.state

import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wiring for the Hall leaderboard U5① closed loop: the new
 *「用当前难度开一局」CTA calls `GameApp.startRound(GameApp.shared.hallDifficulty)`
 * and then closes the Hall window (see HallScreen.HallScreen). The main window
 * observes the new session and switches to the countdown, so the round must be
 * created at the Hall-selected difficulty and already be in an active phase.
 */
class HallStartRoundTest {

    @Test
    fun startRoundWithTheHallSelectedDifficultyEntersCountdownOrPlaying() {
        val app = GameApp.shared
        // Pick a non-default tier so the assertion proves the CTA follows the
        // Hall difficulty selector rather than the settings default.
        app.selectHallDifficulty(Difficulty.HARD)

        // Exact production CTA call shape (HallScreen.onStartRound).
        app.startRound(app.hallDifficulty)

        val session = app.session
        assertNotNull("startRound must publish a session for the main window", session)
        assertEquals(
            "session engine difficulty must match the Hall-selected difficulty",
            app.hallDifficulty,
            session!!.engine.difficulty,
        )
        assertTrue(
            "new round must start in COUNTDOWN or PLAYING, was ${session.engine.phase}",
            session.engine.phase == GamePhase.COUNTDOWN || session.engine.phase == GamePhase.PLAYING,
        )
    }

    @Test
    fun startRoundWithDefaultHallDifficultyAlsoStartsAnActiveSession() {
        val app = GameApp.shared
        app.selectHallDifficulty(Difficulty.NORMAL)

        app.startRound(app.hallDifficulty)

        val session = app.session
        assertNotNull(session)
        assertEquals(Difficulty.NORMAL, session!!.engine.difficulty)
        assertTrue(session.engine.phase == GamePhase.COUNTDOWN || session.engine.phase == GamePhase.PLAYING)
    }
}
