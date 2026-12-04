package io.github.boulea7.gazerepel.screenshot

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.DailyChallenge
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.EndReason
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.core.RoundResult
import io.github.boulea7.gazerepel.core.RoundStats
import io.github.boulea7.gazerepel.core.TitleEvaluator
import io.github.boulea7.gazerepel.data.ShareCardRenderer
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.ui.home.ChallengeCodeDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Visual evidence for candidate #1's offline social loop:
 *  - the real 1080x1350 [ShareCardRenderer] output for a seed=20261204 hero
 *    round now carries the `GR-XXXX-XXXX` challenge code above the stats panel;
 *  - the real [ChallengeCodeDialog] Compose tree rasterizes via Roborazzi.
 *
 * PNGs land in the `store.screens.dir` system property (app/build/store-screens
 * for plain test runs; store/screens for `:app:recordStoreScreens`).
 */
@RunWith(RobolectricTestRunner::class)
class ChallengeShareCardRenderTest {

    private val screensDir: File
        get() = File(System.getProperty("store.screens.dir") ?: "build/store-screens")

    private fun fixedEpochMs(): Long =
        LocalDateTime.of(2026, 12, 4, 20, 30)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun rendersChallengeShareCardPng() {
        StoreScreenFixtures.configureSharedSettings(LocaleTag.ZH)

        val stats = RoundStats(
            score = 2860,
            repelled = 14,
            maxCombo = 10,
            perfectCount = 10,
            escaped = 2,
            calm = 88,
            durationMs = 75_000L,
            endedReason = EndReason.TIME_UP,
        )
        val title = TitleEvaluator.evaluate(
            stats = stats,
            overtimeRepelled = 6,
            unreadRepelled = 3,
        )
        val result = RoundResult(
            sessionId = "challenge-hero-normal-20261204",
            difficulty = Difficulty.NORMAL,
            stats = stats,
            titleId = title.id,
            achievedAtEpochMs = fixedEpochMs(),
            seed = 20261204L,
        )
        val code = ChallengeCode.codeFor(result)

        val bitmap = ShareCardRenderer.render(result, LocaleTag.ZH, isNewRecord = true)
        assertEquals("share card width", ShareCardRenderer.WIDTH, bitmap.width)
        assertEquals("share card height", ShareCardRenderer.HEIGHT, bitmap.height)

        val dir = screensDir
        dir.mkdirs()
        val out = File(dir, "real-share-card-challenge-zh.png")
        FileOutputStream(out).use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                "PNG compression failed for ${out.absolutePath}"
            }
        }
        bitmap.recycle()

        assertTrue("share card PNG was not written: ${out.absolutePath}", out.exists())
        assertTrue(
            "share card PNG too small (${out.length()}B): ${out.absolutePath}",
            out.length() > 100_000L,
        )
        println("CHALLENGE_SHARE_CARD $code ${bitmap.width}x${bitmap.height} ${out.length()}B -> ${out.absolutePath}")
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun rendersDailyShareCardPng() {
        StoreScreenFixtures.configureSharedSettings(LocaleTag.ZH)

        val today = LocalDate.now()
        val key = DailyChallenge.dateKey(today)
        val seed = DailyChallenge.seedForDate(today)
        val best = 3240
        val stats = RoundStats(
            score = best,
            repelled = 16,
            maxCombo = 12,
            perfectCount = 12,
            escaped = 1,
            calm = 92,
            durationMs = DailyChallenge.DAILY_DIFFICULTY.durationMs,
            endedReason = EndReason.TIME_UP,
            ultimateCount = 1,
        )
        val title = TitleEvaluator.evaluate(
            stats = stats,
            overtimeRepelled = 7,
            unreadRepelled = 4,
        )
        val result = RoundResult(
            sessionId = "daily-share-$key",
            difficulty = DailyChallenge.DAILY_DIFFICULTY,
            stats = stats,
            titleId = title.id,
            achievedAtEpochMs = LocalDateTime.of(today.year, today.monthValue, today.dayOfMonth, 20, 30)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli(),
            seed = seed,
        )

        val bitmap = ShareCardRenderer.render(
            result = result,
            locale = LocaleTag.ZH,
            isNewRecord = true,
            daily = ShareCardRenderer.DailyCardInfo(dateKey = key, bestScore = best),
        )
        assertEquals("share card width", ShareCardRenderer.WIDTH, bitmap.width)
        assertEquals("share card height", ShareCardRenderer.HEIGHT, bitmap.height)

        val dir = screensDir
        dir.mkdirs()
        val out = File(dir, "real-share-card-daily-zh.png")
        FileOutputStream(out).use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                "PNG compression failed for ${out.absolutePath}"
            }
        }
        bitmap.recycle()

        assertTrue("daily share card PNG was not written: ${out.absolutePath}", out.exists())
        assertTrue(
            "daily share card PNG too small (${out.length()}B): ${out.absolutePath}",
            out.length() > 100_000L,
        )
        println("DAILY_SHARE_CARD $key seed=$seed ${out.length()}B -> ${out.absolutePath}")
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun rendersChallengeCodeDialogPng() {
        StoreScreenFixtures.configureSharedSettings(LocaleTag.ZH)
        val copy = GazeStrings.forLocale(LocaleTag.ZH)

        val dir = screensDir
        dir.mkdirs()
        val out = File(dir, "real-challenge-dialog-zh.png")
        // Warm paper backdrop stands in for the HOME panel behind the scrim,
        // matching HomeCaptureHost / the production overlay context.
        captureRoboImage(out.absolutePath) {
            Box(modifier = Modifier.fillMaxSize().background(GazeTokens.Paper)) {
                ChallengeCodeDialog(
                    copy = copy,
                    fontMultiplier = 1f,
                    onDismiss = { },
                    onSubmit = { false },
                )
            }
        }

        assertTrue("dialog PNG was not written: ${out.absolutePath}", out.exists())
        assertTrue(
            "dialog PNG too small (${out.length()}B): ${out.absolutePath}",
            out.length() > 30_000L,
        )

        // Item 1 / glass P01 regression guard: with an empty input the CTA is
        // the always-enabled warm-grey disabled pair. The #E8E1D6 container
        // must form a large flat fill (>= 200 near-color pixels); the old
        // enabled=false PICO disable-alpha wash (#E8C9BC-ish clay) must not
        // reappear as a fill.
        val disabledContainer = PngPixelProbe.Rgb(0xE8, 0xE1, 0xD6)
        val oldWashedContainer = PngPixelProbe.Rgb(0xE8, 0xC9, 0xBC)
        val newContainerPixels = PngPixelProbe.countNearColorPixels(out, disabledContainer, tolerance = 10)
        val oldWashPixels = PngPixelProbe.countNearColorPixels(out, oldWashedContainer, tolerance = 10)
        println(
            "CHALLENGE_DIALOG_COLORS new#E8E1D6=$newContainerPixels " +
                "oldWash#E8C9BC=$oldWashPixels -> ${out.absolutePath}",
        )
        assertTrue(
            "disabled CTA container #E8E1D6 missing in dialog PNG: only $newContainerPixels " +
                "near-color pixels (expected >= 200)",
            newContainerPixels >= 200,
        )
        assertTrue(
            "old PICO disable-alpha wash #E8C9BC reappeared as a CTA fill: $oldWashPixels " +
                "near-color pixels (expected < 200)",
            oldWashPixels < 200,
        )
        println("CHALLENGE_DIALOG ${out.length()}B -> ${out.absolutePath}")
    }
}
