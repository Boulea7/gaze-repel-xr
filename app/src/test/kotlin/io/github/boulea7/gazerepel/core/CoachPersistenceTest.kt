package io.github.boulea7.gazerepel.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Persistence contract for the coach completion flag: [GameRepository.markCoachCompleted]
 * writes profile.json and the flag survives reopening the same data directory;
 * [CoreJson] decodes old profile JSON without the field as false and round-trips
 * the true value.
 */
class CoachPersistenceTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun markCoachCompletedPersistsAndSurvivesRepositoryReopen() {
        val dataDir = tempDir.root
        val repository = GameRepository(dataDir)

        assertFalse(repository.loadProfile().coachCompleted)

        val updated = repository.markCoachCompleted()
        assertTrue(updated.coachCompleted)
        assertTrue(repository.loadProfile().coachCompleted)

        // Simulate an app restart: a new repository over the same filesDir.
        val reopened = GameRepository(File(dataDir.absolutePath))
        assertTrue(reopened.loadProfile().coachCompleted)
    }

    @Test
    fun oldProfileJsonWithoutCoachFieldDecodesAsFalse() {
        val legacyJson = """
            {
              "version": 1,
              "totals": {
                "rounds": 3, "repelled": 20, "ultimates": 1, "perfects": 4,
                "shares": 0, "timeUpByDifficulty": { "normal": 1 }
              },
              "achievements": { "first_repel": 1700000000000 },
              "titlesSeen": ["zen"]
            }
        """.trimIndent()

        val profile = CoreJson.decodeProfile(legacyJson)
        assertFalse("missing coachCompleted must default to false", profile.coachCompleted)
        assertEquals(3, profile.totals.rounds)
        assertEquals(1, profile.totals.timeUpByDifficulty["normal"])
    }

    @Test
    fun encodeDecodeRoundTripsCoachCompletedTrue() {
        val profile = Profile(coachCompleted = true)
        val decoded = CoreJson.decodeProfile(CoreJson.encodeProfile(profile))
        assertTrue(decoded.coachCompleted)
    }
}
