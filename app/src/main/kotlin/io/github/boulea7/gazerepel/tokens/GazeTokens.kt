package io.github.boulea7.gazerepel.tokens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Gaze Repel design tokens — the white liquid-glass language ported from
 * `pico-design-lab/glass/v1/compose/GlassTokens.kt` (warm milk paper, reflective
 * gradient rims, concentric radii, calm spatial type scale) extended with the
 * original macaron worry-blob palette from SPEC §9.
 *
 * Every screen in every window must take colors / radii / spacing / type from
 * this object instead of hard-coding hexes. There are NO black or dark-grey
 * solid borders: edges are the [RimLight] white→transparent gradient brush and
 * dividers use [Hairline] low-alpha warm grey.
 */
object GazeTokens {

    // ------------------------------------------------------------------
    // 1. Spatial ergonomics geometry (SPEC §9 / SP-ERG)
    // ------------------------------------------------------------------
    val HitMin: Dp = 60.dp          // every interactive target >= 60dp
    val GapSm: Dp = 8.dp
    val GapMin: Dp = 16.dp          // adjacent controls
    val DestructiveGap: Dp = 24.dp  // separation before abandon/reset actions
    val SectionGap: Dp = 24.dp
    val WindowPadding: Dp = 24.dp
    val CardPadding: Dp = 20.dp
    val SubwindowWidth: Dp = 360.dp

    // Concentric radii: window 32 -> panel 22 -> control 16 -> pill 999.
    val RadiusWindow: Dp = 32.dp
    val RadiusPanel: Dp = 22.dp
    val RadiusRow: Dp = 18.dp
    val RadiusControl: Dp = 16.dp
    val RadiusIcon: Dp = 14.dp
    val RadiusToast: Dp = 20.dp
    val RadiusPill: Dp = 999.dp
    val RimWidth: Dp = 1.dp

    // ------------------------------------------------------------------
    // 2. Warm paper / ink palette (GlassTokens light tier)
    // ------------------------------------------------------------------
    val Paper: Color = Color(0xFFFAF8F3)        // lightest milk white page
    val PaperBright: Color = Color(0xFFFFFDF8)  // brightest paper (modal)
    val SolidSurface: Color = Color(0xFFFEFDFB) // reduce-transparency solid fill

    val InkPrimary: Color = Color(0xFF23201A)    // warm near-black text (never used as border)
    val InkSecondary: Color = Color(0xFF4C463C)
    val InkMuted: Color = Color(0xFF6B6354)      // >= 4.5:1 on glass
    val InkOnAccent: Color = Color(0xFFFFF8F2)

    // Explicit disabled-CTA pair for buttons that stay enabled=true and swap
    // their own colors (the PICO Button applies a ~0.3 disable-alpha wash via
    // LocalDisableAlpha when enabled=false, which destroyed the old contrast).
    // #4C463C on #E8E1D6 measures ~7.2:1 by the WCAG relative-luminance formula.
    val DisabledButtonContainer: Color = Color(0xFFE8E1D6) // warm grey soft fill
    val DisabledButtonContent: Color = Color(0xFF4C463C)  // warm ink on that fill

    // Single clay-orange brand accent (GlassTokens AccentLight).
    val Accent: Color = Color(0xFFC05F3C)
    val AccentStrong: Color = Color(0xFFA84E2E)
    val AccentSoft: Color = Color(0x1FC05F3C)
    val AccentHairline: Color = Color(0x55C05F3C)

    val Success: Color = Color(0xFF3F7A5B)
    val SuccessStrong: Color = Color(0xFF336349)
    val SuccessSoft: Color = Color(0x213F7A5B)

    val Warning: Color = Color(0xFFB07D2B)
    val WarningSoft: Color = Color(0x24B07D2B)

    val Danger: Color = Color(0xFFB2402F)
    val DangerStrong: Color = Color(0xFF96392F)
    val DangerSoft: Color = Color(0x1FB2402F)
    val DangerInk: Color = Color(0xFF96392F)

    // ------------------------------------------------------------------
    // 3. Glass surface fills (ARGB from GlassTokens light tiers)
    // ------------------------------------------------------------------
    val GlassWindow: Color = Color(0xDBFCFAF5)       // ~86% warm milk, main window card
    val GlassWindowStrong: Color = Color(0xF0FDFBF7) // ~94%, modal / settlement / pause
    val GlassCard: Color = Color(0xB8FFFDF8)         // ~72%, in-panel cards / rows
    val GlassCardHover: Color = Color(0xEBFFFEFA)    // ~92%, hovered card
    val GlassPill: Color = Color(0xCCFDFBF7)        // ~80%, HUD pills / ornament chrome
    val GlassPillSoft: Color = Color(0x85FFFFFF)    // ~52%, light ornament
    val GlassInput: Color = Color(0xA8FFFFFF)
    val GlassScrim: Color = Color(0x423A3226)       // warm scrim for modal overlays

    // Warm low-alpha hairlines / tracks — never black borders.
    val Hairline: Color = Color(0x245E5240)
    val HairlineStrong: Color = Color(0x385E5240)
    val Track: Color = Color(0x215E5240)

    // ------------------------------------------------------------------
    // 4. Lighting brushes (upper-left softbox + warm lower-right bounce,
    //    and the reflective gradient rim — the replacement for borders)
    // ------------------------------------------------------------------
    val FaceLight: Brush = Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.90f),
        0.42f to Color.White.copy(alpha = 0.10f),
        0.56f to Color.Transparent,
        1.00f to Color(0x40FFF0DB),
    )

    val RimLight: Brush = Brush.linearGradient(
        0.00f to Color(0xFAFFFFFF),
        0.14f to Color(0xB8FFFFFF),
        0.38f to Color(0x2EFFFFFF),
        0.52f to Color(0x0DFFFFFF),
        0.74f to Color(0x4DFFFFFF),
        1.00f to Color(0xD1FFFFFF),
    )

    val ShadowTint: Color = Color(0x4D423626)

    // Game stage backdrop: calm warm paper fading into a faint macaron lavender.
    val StageSky: Brush = Brush.verticalGradient(
        0.00f to Color(0xFFFFFDF8),
        0.55f to Color(0xFFF7F4FB),
        1.00f to Color(0xFFEFEAF7),
    )

    // ------------------------------------------------------------------
    // 5. Original macaron worry-blob palette (SPEC §9, exact hexes)
    //    fill = rounded body; ink = same-family dark features (never black).
    // ------------------------------------------------------------------
    object Blob {
        val OvertimeFill: Color = Color(0xFFC9B8F0)  // 加班团子 · lavender
        val OvertimeInk: Color = Color(0xFF5E548E)
        val UnreadFill: Color = Color(0xFFB8E6D0)    // 未读消息 · mint
        val UnreadInk: Color = Color(0xFF2F6B57)
        val DeadlineFill: Color = Color(0xFFF7C6D0)  // 催更 · peach
        val DeadlineInk: Color = Color(0xFFB05A4E)
        val AlarmFill: Color = Color(0xFFF7E3A1)     // 闹钟 · cream
        val AlarmInk: Color = Color(0xFF9A6B1F)
        val MondayFill: Color = Color(0xFFBBD9F5)   // 周一例会 · sky blue
        val MondayInk: Color = Color(0xFF3F6480)

        fun fill(type: io.github.boulea7.gazerepel.core.BlobType): Color = when (type) {
            io.github.boulea7.gazerepel.core.BlobType.OVERTIME -> OvertimeFill
            io.github.boulea7.gazerepel.core.BlobType.UNREAD -> UnreadFill
            io.github.boulea7.gazerepel.core.BlobType.DEADLINE -> DeadlineFill
            io.github.boulea7.gazerepel.core.BlobType.ALARM -> AlarmFill
            io.github.boulea7.gazerepel.core.BlobType.MONDAY -> MondayFill
        }

        fun ink(type: io.github.boulea7.gazerepel.core.BlobType): Color = when (type) {
            io.github.boulea7.gazerepel.core.BlobType.OVERTIME -> OvertimeInk
            io.github.boulea7.gazerepel.core.BlobType.UNREAD -> UnreadInk
            io.github.boulea7.gazerepel.core.BlobType.DEADLINE -> DeadlineInk
            io.github.boulea7.gazerepel.core.BlobType.ALARM -> AlarmInk
            io.github.boulea7.gazerepel.core.BlobType.MONDAY -> MondayInk
        }
    }

    // ------------------------------------------------------------------
    // 6. Typography scale (arm's-length spatial reading; min 15sp meta,
    //    body 17sp Medium). Multiply by FontScale.multiplier for a11y.
    // ------------------------------------------------------------------
    val DisplaySize: TextUnit = 34.sp
    val TitleSize: TextUnit = 24.sp
    val TitleSmSize: TextUnit = 19.sp
    val BodySize: TextUnit = 17.sp
    val MetaSize: TextUnit = 15.sp
    val BigNumberSize: TextUnit = 64.sp

    val WeightRegular: FontWeight = FontWeight.Normal
    val WeightMedium: FontWeight = FontWeight.Medium
    val WeightSemiBold: FontWeight = FontWeight.SemiBold
    val WeightBold: FontWeight = FontWeight.Bold

    // ------------------------------------------------------------------
    // 7. Motion (GlassTokens durations / easings + no-bouncy content spring)
    // ------------------------------------------------------------------
    val EaseOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut: Easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    const val DurFastMs: Int = 150
    const val DurBaseMs: Int = 260
    const val DurSlowMs: Int = 460
    const val DurEnterMs: Int = 520
    const val ToastAutoDismissMs: Long = 2600L
    const val MilestoneBannerMs: Long = 1400L

    fun <T> contentSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/** Scale a base spatial text size by the user's font-tier multiplier. */
fun TextUnit.scaledBy(fontMultiplier: Float): TextUnit = this * fontMultiplier

/**
 * White liquid-glass surface in the Gaze Tokens language: warm translucent fill,
 * upper-left softbox / warm bounce face light and the 1dp reflective gradient
 * rim (a light edge, never a black border), plus a warm elevation shadow.
 *
 * When [opaque] is true (Reduce transparency setting) the surface becomes a
 * near-solid warm white with no gradient rim, matching the scaffold-verified
 * accessibility pattern.
 */
fun Modifier.gazeGlassSurface(
    shape: Shape = RoundedCornerShape(GazeTokens.RadiusPanel),
    fill: Color = GazeTokens.GlassWindow,
    opaque: Boolean = false,
    rim: Brush = GazeTokens.RimLight,
    faceLight: Brush = GazeTokens.FaceLight,
    elevation: Dp = 2.dp,
): Modifier {
    if (opaque) {
        return this
            .clip(shape)
            .background(GazeTokens.SolidSurface)
    }
    return this
        .shadow(elevation, shape, clip = false, ambientColor = GazeTokens.ShadowTint, spotColor = GazeTokens.ShadowTint)
        .clip(shape)
        .background(fill)
        .background(faceLight)
        .border(width = GazeTokens.RimWidth, brush = rim, shape = shape)
}

/** Enforces the 60.dp x 60.dp eye-gaze + pinch minimum hit target. */
fun Modifier.gazeHitTarget(): Modifier =
    this.sizeIn(minWidth = GazeTokens.HitMin, minHeight = GazeTokens.HitMin)
