package io.github.boulea7.gazerepel.screenshot

import android.app.Application
import androidx.compose.foundation.background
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
import io.github.boulea7.gazerepel.core.ChallengeCode
import io.github.boulea7.gazerepel.core.Difficulty
import io.github.boulea7.gazerepel.core.FontScale
import io.github.boulea7.gazerepel.core.LocaleTag
import io.github.boulea7.gazerepel.i18n.GazeStrings
import io.github.boulea7.gazerepel.state.HallTab
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.ui.GazeBottomCapsuleContent
import io.github.boulea7.gazerepel.ui.game.GameCanvas
import io.github.boulea7.gazerepel.ui.game.GamePlayingContent
import io.github.boulea7.gazerepel.ui.game.SettlementCard
import io.github.boulea7.gazerepel.ui.hall.HallScreenContent
import io.github.boulea7.gazerepel.ui.home.HomeScreenContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream

/**
 * Renders the app's REAL Compose window content on the JVM (Robolectric NATIVE
 * graphics + Roborazzi) and writes the store screenshots to the directory in
 * the `store.screens.dir` system property (set by the Gradle test tasks):
 *
 *   real-home-zh.png               main 1120x680dp, HOME panel content (all sections fit)
 *   real-home-en.png               same HOME in English
 *   real-game-playing-zh.png       main 1120x680dp, overlapping wave + ~68% charge ring + combo banner, ultimate charging at ~70%
 *   real-game-playing-en.png       same playing scene in English with the energy-full READY ultimate CTA
 *   real-settlement-zh.png         main 1120x680dp, settlement card over the dimmed stage
 *   real-hall-leaderboard-zh.png   Hall 960x720dp, NORMAL Top10 seeded through the repository
 *   real-hall-achievements-zh.png  Hall 960x720dp, achievement wall with unlocked + locked tiles
 *
 * The Spatial SDK panel/scene hosts (`DefaultWindowContainer`, `WindowContainer`,
 * `Augment`, `Subwindow`, navigator/haptic/audio CompositionLocals) are
 * intentionally not rendered; the tests target the extracted inner content
 * composables ([HomeScreenContent] alone for HOME — the bottom capsule is a
 * separate Augment; [GamePlayingContent] + [GazeBottomCapsuleContent],
 * [SettlementCard], [HallScreenContent]) — the exact trees inside the Spatial
 * panels. Panel sizes come from the AndroidManifest meta-data (main 1120x680dp)
 * and `Main.kt` (Hall 960x720dp) at xhdpi (density 2.0 -> e.g. 2240x1360 px).
 *
 * Run via `./gradlew :app:recordStoreScreens` to write directly into
 * store/screens/.
 */
@RunWith(RobolectricTestRunner::class)
class StoreScreenScreenshotTest {

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realHomeChinese() {
        StoreScreenFixtures.emptyHomeState(LocaleTag.ZH)
        captureStorePng("real-home-zh.png") { HomeCaptureHost(LocaleTag.ZH) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realHomeEnglish() {
        StoreScreenFixtures.emptyHomeState(LocaleTag.EN)
        captureStorePng("real-home-en.png") { HomeCaptureHost(LocaleTag.EN) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realHomeDailyChinese() {
        // ITEM 2 evidence frame: the menu with the 每日挑战 entry showing
        // today's date and the persisted best score.
        StoreScreenFixtures.dailyHomeSample(LocaleTag.ZH)
        captureStorePng("real-home-daily-zh.png") { HomeCaptureHost(LocaleTag.ZH) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realHomeExtraLargeChinese() {
        // ITEM 2 / U07 resilience frame: the EXTRA_LARGE font tier (1.32x)
        // must keep every card label legible via the two-line sublines and the
        // two-line fallback strip; the panel Column scrolls for the overflow.
        StoreScreenFixtures.configureSharedSettings(LocaleTag.ZH, FontScale.EXTRA_LARGE)
        captureStorePng("real-home-xl-zh.png") { HomeCaptureHost(LocaleTag.ZH) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun homeCapsuleOverlayChinese() {
        // ITEM 2 / I04 + U10 regression frame: the real HOME bottom capsule
        // (status dot + ready line + language toggle only — the duplicate
        // settings capsule button was removed) composited over the HOME panel
        // with the same BottomCenter + 14dp slot GameCaptureHost uses, so the
        // 96dp scroll-tail reserve and any overlap can be eyeballed.
        StoreScreenFixtures.emptyHomeState(LocaleTag.ZH)
        captureStorePng("real-home-capsule-overlay-zh.png") { HomeCapsuleOverlayHost(LocaleTag.ZH) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realDailySettlementChinese() {
        val sample = StoreScreenFixtures.dailySettlementSample(LocaleTag.ZH)
        val png = captureStorePng("real-daily-settlement-zh.png") { SettlementCaptureHost(sample) }
        assertAchievementChecksVisible(png)
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realGamePlayingChinese() {
        val sample = StoreScreenFixtures.playingSample(LocaleTag.ZH)
        captureStorePng("real-game-playing-zh.png") { GameCaptureHost(sample) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realGamePlayingEnglish() {
        // The English playing frame uses the energy-full READY sample so the
        // store game set also shows the strong clay ultimate CTA; the Chinese
        // frame keeps the ~70% charging state and exercises the legible
        // always-clickable charging button.
        val sample = StoreScreenFixtures.playingSample(LocaleTag.EN, ready = true)
        captureStorePng("real-game-playing-en.png") { GameCaptureHost(sample) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realGamePlayingExtraLargeChinese() {
        // glass P04 + I12 HUD regression: the 1.32x EXTRA_LARGE tier renders
        // the unified single-line top-bar pills (score label+value on one row,
        // tabular numerals) and the bottom capsule without overflow/clipping.
        val sample = StoreScreenFixtures.playingSample(LocaleTag.ZH)
        val png = captureStorePng("real-game-playing-xl-zh.png") {
            GameCaptureHost(sample, fontMultiplier = FontScale.EXTRA_LARGE.multiplier)
        }
        val (width, height) = readPngDimensions(png)
        assertEquals("XL game frame must keep the 1120x680dp xhdpi panel size", 2240, width)
        assertEquals(1360, height)
        assertTrue("XL game PNG must be a substantive render: ${png.length()} bytes", png.length() > 30_000)
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realSettlementChinese() {
        val sample = StoreScreenFixtures.settlementSample(LocaleTag.ZH)
        val png = captureStorePng("real-settlement-zh.png") { SettlementCaptureHost(sample) }
        // The fixture hero uses GAME_SEED, so the production code path must
        // print the same GR-JBGW-WXKQ code as the committed share-card frame.
        val code = ChallengeCode.codeFor(sample.recorded.result)
        assertTrue("settlement challenge code must use the GR prefix: $code", code.startsWith("GR-"))
        println("SETTLEMENT_CODE $code")
        assertAchievementChecksVisible(png)
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.HALL_QUALIFIERS, application = Application::class)
    fun realHallLeaderboardChinese() {
        StoreScreenFixtures.hallSample(HallTab.LEADERBOARD, Difficulty.NORMAL, LocaleTag.ZH)
        captureStorePng("real-hall-leaderboard-zh.png") { HallCaptureHost(LocaleTag.ZH) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.HALL_QUALIFIERS, application = Application::class)
    fun realHallAchievementsChinese() {
        StoreScreenFixtures.hallSample(HallTab.ACHIEVEMENTS, Difficulty.NORMAL, LocaleTag.ZH)
        captureStorePng("real-hall-achievements-zh.png") { HallCaptureHost(LocaleTag.ZH) }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.HALL_QUALIFIERS, application = Application::class)
    fun realHallAchievementsEnglish() {
        StoreScreenFixtures.hallSample(HallTab.ACHIEVEMENTS, Difficulty.NORMAL, LocaleTag.EN)
        captureStorePng("real-hall-achievements-en.png") { HallCaptureHost(LocaleTag.EN) }
    }

    private fun captureStorePng(fileName: String, content: @Composable () -> Unit): File {
        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, fileName)
        // roborazzi.test.record=true is set by the Gradle Test tasks; without
        // it Roborazzi defaults to task type None and silently no-ops.
        captureRoboImage(out.absolutePath) { content() }

        assertTrue("screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue("screenshot too small: ${out.absolutePath} (${out.length()} bytes)", out.length() > 30_000)
        // Read dimensions straight from the PNG IHDR chunk. BitmapFactory.decodeFile
        // trips Robolectric's FileDescriptor interceptor on JDK 21 module access.
        val (width, height) = readPngDimensions(out)
        assertTrue("screenshot has no decodable dimensions: ${out.absolutePath}", width > 0 && height > 0)
        println("STORE_SCREEN $fileName ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
        return out
    }

    /**
     * Pixel guard for the compact achievement chips: the Success-green
     * `CheckCircle` glyphs of every visible chip must be rasterized in the
     * settlement PNG. The previous full-row layout placed the achievement
     * rows below the scroll viewport clip line and the bottom fade washed the
     * few peeking glyph pixels out, so the matching count was 0; the compact
     * three-per-row chip grid (15dp checks in 20dp tiles at xhdpi density 2,
     * tightened from the brief's 16/22 to make both the 5- and 6-achievement
     * frames fit without the fade) yields roughly 900-1100 matching pixels.
     * Pixels are decoded by [PngPixelProbe]
     * (pure JDK PNG inflate/defilter): javax.imageio is absent from the
     * Android unit-test compile classpath and BitmapFactory trips the
     * Robolectric/JDK 21 FileDescriptor interceptor.
     */
    private fun assertAchievementChecksVisible(png: File) {
        val greenPixels = PngPixelProbe.countSuccessGreenPixels(png)
        println("ACHIEVEMENT_GREEN_PIXELS ${png.name}=$greenPixels")
        assertTrue(
            "achievement check icons missing or clipped in ${png.name}: only $greenPixels " +
                "Success-green pixels (expected >= 300 from the compact chip grid)",
            greenPixels >= 300,
        )
    }

    /** Parses the PNG IHDR width/height (big-endian uint32 at bytes 16..23). */
    private fun readPngDimensions(png: File): Pair<Int, Int> {
        DataInputStream(FileInputStream(png)).use { input ->
            val signature = ByteArray(8)
            input.readFully(signature)
            check(signature.contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            )) {
                "not a PNG: ${png.absolutePath}"
            }
            input.readInt() // IHDR chunk length
            val type = ByteArray(4)
            input.readFully(type)
            check(type.contentEquals("IHDR".toByteArray())) { "missing IHDR: ${png.absolutePath}" }
            val width = input.readInt()
            val height = input.readInt()
            return width to height
        }
    }

    @Composable
    private fun HomeCaptureHost(locale: LocaleTag) {
        val copy = GazeStrings.forLocale(locale)
        // Warm paper backdrop standing in for the MainPlanarWindow material
        // background behind the inset glass window card. The production bottom
        // status capsule is a separate Spatial Augment
        // (GazeMainRoot.GazeBottomAugment, anchored to the window Bottom with a
        // -24dp offset and its own material background), NOT part of the
        // 1120x680 panel document flow. Compositing GazeBottomCapsuleContent as
        // a bottom overlay inside this same frame stacked it on the How-to cards
        // and let the ~80% GlassPill fill ghost their icons, so the home store
        // frames render the panel content alone. The capsule's playing branch
        // is still rendered by GameCaptureHost; the HOME overlay relationship
        // is covered separately by HomeCapsuleOverlayHost.
        Box(modifier = Modifier.fillMaxSize().background(GazeTokens.Paper)) {
            HomeScreenContent(
                copy = copy,
                onStart = { },
                onOpenHall = { },
                onOpenSettings = { },
                onSelectDifficulty = { },
            )
        }
    }

    @Composable
    private fun HomeCapsuleOverlayHost(locale: LocaleTag) {
        val copy = GazeStrings.forLocale(locale)
        Box(modifier = Modifier.fillMaxSize().background(GazeTokens.Paper)) {
            HomeScreenContent(
                copy = copy,
                onStart = { },
                onOpenHall = { },
                onOpenSettings = { },
                onSelectDifficulty = { },
            )
            // Exact overlay slot pattern from GameCaptureHost (BottomCenter +
            // 14dp bottom padding); hud=null selects the HOME capsule branch.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            ) {
                GazeBottomCapsuleContent(
                    copy = copy,
                    fontMultiplier = 1f,
                    opaque = false,
                    hud = null,
                    onToggleLocale = { },
                    onOpenSettings = { },
                )
            }
        }
    }

    @Composable
    private fun GameCaptureHost(sample: PlayingSample, fontMultiplier: Float = 1f) {
        val copy = GazeStrings.forLocale(sample.locale)
        var stageSize by remember { mutableStateOf(Size.Zero) }
        Box(modifier = Modifier.fillMaxSize()) {
            GamePlayingContent(
                session = sample.session,
                fx = sample.fx,
                copy = copy,
                fontMultiplier = fontMultiplier,
                reducedMotion = true,
                stageSize = stageSize,
                frameTick = 1L,
                onStageSizeChanged = { stageSize = it },
                onOpenHall = { },
                onPause = { },
                onRepel = { },
                onUltimateClick = { },
            )
            // Real bottom status capsule (target charge + ultimate energy).
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            ) {
                GazeBottomCapsuleContent(
                    copy = copy,
                    fontMultiplier = fontMultiplier,
                    opaque = false,
                    hud = sample.session.hud,
                    onToggleLocale = { },
                    onOpenSettings = { },
                )
            }
        }
    }

    @Composable
    private fun SettlementCaptureHost(sample: SettlementSample) {
        val copy = GazeStrings.forLocale(LocaleTag.ZH)
        Box(modifier = Modifier.fillMaxSize()) {
            // The settled stage behind the modal scrim (same GameCanvas tree
            // GameScreen keeps mounted under the SettlementCard).
            GameCanvas(
                engine = sample.backdrop.session.engine,
                fx = sample.backdrop.fx,
                frameTick = 1L,
                reducedMotion = true,
                onSizeChanged = { },
                modifier = Modifier.fillMaxSize(),
            )
            SettlementCard(
                recorded = sample.recorded,
                isNewRecord = sample.isNewRecord,
                copy = copy,
                fontMultiplier = 1f,
                shareBusy = false,
                dailyStrip = sample.dailyStrip,
                // Mirror GameScreen's production wiring: the code encodes the
                // recorded round's seed (the fixture hero now sets GAME_SEED).
                challengeCode = ChallengeCode.codeFor(sample.recorded.result),
                onSaveShare = { },
                onReplay = { },
                onViewHall = { },
                onViewAchievements = { },
                onHome = { },
            )
        }
    }

    @Composable
    private fun HallCaptureHost(locale: LocaleTag) {
        val copy = GazeStrings.forLocale(locale)
        // Warm paper backdrop for the 24dp outer margin around the Hall glass card
        // (the real WindowContainer has enableMaterialBackground = true).
        Box(modifier = Modifier.fillMaxSize().background(GazeTokens.Paper)) {
            HallScreenContent(
                copy = copy,
                onClose = { },
                onSelectTab = { },
                onSelectDifficulty = { },
                onRetry = { },
            )
        }
    }
}
