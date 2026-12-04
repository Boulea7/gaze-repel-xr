package io.github.boulea7.gazerepel.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.gazerepel.state.GameApp
import io.github.boulea7.gazerepel.tokens.GazeTokens
import io.github.boulea7.gazerepel.tokens.gazeGlassSurface
import io.github.boulea7.gazerepel.tokens.gazeHitTarget
import io.github.boulea7.gazerepel.tokens.scaledBy
import kotlinx.coroutines.delay

/** Original self-drawn vector icons (monochrome; tint via [Icon] tint). */
object GazeIcons {
    val Heart: ImageVector = ImageVector.Builder(
        name = "GazeHeart",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(fill = SolidColor(Color.Black)) {
        moveTo(12f, 21.35f)
        lineTo(10.55f, 20.03f)
        curveTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
        curveTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
        curveTo(9.24f, 3f, 10.91f, 3.81f, 12f, 5.09f)
        curveTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
        curveTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
        curveTo(22f, 12.28f, 18.6f, 15.36f, 13.45f, 20.03f)
        lineTo(12f, 21.35f)
        close()
    }.build()

    val Bolt: ImageVector = ImageVector.Builder(
        name = "GazeBolt",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(fill = SolidColor(Color.Black)) {
        moveTo(7f, 2f)
        lineTo(7f, 13f)
        lineTo(10f, 13f)
        lineTo(10f, 22f)
        lineTo(17f, 10f)
        lineTo(13f, 10f)
        lineTo(17f, 2f)
        close()
    }.build()
}

/** Warm hairline divider (low-alpha warm grey, never a dark solid rule). */
@Composable
fun GazeHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(GazeTokens.Hairline),
    )
}

/**
 * Generic segmented selector used by home difficulty, Hall tabs and settings.
 * The selected option is a raised white capsule with an accent dot, so the
 * selection is never conveyed by color alone. Every option is >= 60dp tall.
 */
@Composable
fun <T> GazeSegmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fontMultiplier: Float = 1f,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val opaque = GameApp.shared.settings.reduceTransparency
    Row(
        modifier = modifier
            .fillMaxWidth()
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusControl),
                fill = GazeTokens.GlassCard,
                opaque = opaque,
            )
            .padding(4.dp)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapSm),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val optionShape = RoundedCornerShape(GazeTokens.RadiusControl - 4.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = GazeTokens.HitMin)
                    .clip(optionShape)
                    .then(
                        if (isSelected) {
                            Modifier.background(
                                if (opaque) Color.White else GazeTokens.GlassCardHover,
                                optionShape,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .spatialHoverEffect()
                    .clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = { onSelect(value) },
                    )
                    .semantics { this.selected = isSelected },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(GazeTokens.Accent),
                    )
                    Box(modifier = Modifier.size(GazeTokens.GapSm))
                }
                Text(
                    text = label,
                    fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
                    fontWeight = if (isSelected) GazeTokens.WeightSemiBold else GazeTokens.WeightMedium,
                    color = if (isSelected) GazeTokens.InkPrimary else GazeTokens.InkMuted,
                )
            }
        }
    }
}

/**
 * Single primary clay-accent action button (PICO Button keeps the spatial pipeline).
 *
 * [containerColor] / [contentColor] override the brand pair for states that need
 * a deliberate non-accent look (e.g. the challenge dialog's empty-code CTA uses
 * the warm-grey disabled pair while staying `enabled = true` — the PICO Button
 * washes `enabled=false` with ~0.3 alpha via LocalDisableAlpha, which is exactly
 * the contrast bug this override avoids). The icon and label always take the
 * resolved [contentColor]; they must never hard-code [GazeTokens.InkOnAccent].
 */
@Composable
fun GazePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconContentDescription: String? = null,
    fontMultiplier: Float = 1f,
    containerColor: Color? = null,
    contentColor: Color? = null,
) {
    val container = containerColor ?: GazeTokens.Accent
    val fg = contentColor ?: GazeTokens.InkOnAccent
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.gazeHitTarget(),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = fg,
        ),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = iconContentDescription,
                tint = fg,
                modifier = Modifier.size(24.dp),
            )
            Box(modifier = Modifier.size(GazeTokens.GapSm))
        }
        Text(
            text = text,
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = fg,
        )
    }
}

/** Secondary glass button with warm ink text. */
@Composable
fun GazeGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconContentDescription: String? = null,
    fontMultiplier: Float = 1f,
    contentDescription: String? = null,
) {
    val opaque = GameApp.shared.settings.reduceTransparency
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .gazeHitTarget()
            // glass P08: the translucent fill alone had no readable edge on the
            // warm paper; a 1dp strong hairline pill gives every secondary glass
            // action (paste / close / got-it / settlement secondaries) a boundary.
            .border(1.dp, GazeTokens.HairlineStrong, RoundedCornerShape(GazeTokens.RadiusPill))
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        colors = ButtonDefaults.buttonColors(
            containerColor = if (opaque) Color.White else GazeTokens.GlassPill,
            contentColor = GazeTokens.InkPrimary,
        ),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = iconContentDescription,
                tint = GazeTokens.InkPrimary,
                modifier = Modifier.size(24.dp),
            )
            Box(modifier = Modifier.size(GazeTokens.GapSm))
        }
        Text(
            text = text,
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightMedium,
            color = GazeTokens.InkPrimary,
        )
    }
}

/** Top-center auto-dismissing toast driven by [GameApp.toast]. */
@Composable
fun GazeToastHost(modifier: Modifier = Modifier) {
    val app = GameApp.shared
    val toast = app.toast
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(GazeTokens.ToastAutoDismissMs)
            app.clearToast(toast.id)
        }
    }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn() + slideInVertically { -it / 4 },
            exit = fadeOut() + slideOutVertically { -it / 4 },
        ) {
            if (toast != null) {
                Row(
                    modifier = Modifier
                        .gazeGlassSurface(
                            shape = RoundedCornerShape(GazeTokens.RadiusToast),
                            fill = GazeTokens.GlassWindowStrong,
                            opaque = app.settings.reduceTransparency,
                        )
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GazeTokens.GapSm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(GazeTokens.Success),
                    )
                    Text(
                        text = toast.message,
                        fontSize = GazeTokens.MetaSize.scaledBy(app.settings.fontScale.multiplier),
                        fontWeight = GazeTokens.WeightMedium,
                        color = GazeTokens.InkPrimary,
                    )
                }
            }
        }
    }
}

/** Centered empty / error state card with an optional illustration slot. */
@Composable
fun GazeStateCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    illustration: @Composable () -> Unit = {},
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
    fontMultiplier: Float = 1f,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(GazeTokens.WindowPadding)
            .gazeGlassSurface(
                shape = RoundedCornerShape(GazeTokens.RadiusWindow),
                fill = GazeTokens.GlassWindow,
                opaque = GameApp.shared.settings.reduceTransparency,
            )
            .padding(GazeTokens.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GazeTokens.GapMin),
    ) {
        illustration()
        Text(
            text = title,
            fontSize = GazeTokens.TitleSmSize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightSemiBold,
            color = GazeTokens.InkPrimary,
        )
        Text(
            text = body,
            fontSize = GazeTokens.BodySize.scaledBy(fontMultiplier),
            fontWeight = GazeTokens.WeightRegular,
            color = GazeTokens.InkSecondary,
        )
        if (actionLabel != null && onAction != null) {
            GazePrimaryButton(text = actionLabel, onClick = onAction, fontMultiplier = fontMultiplier)
        }
        if (retryLabel != null && onRetry != null) {
            GazeGlassButton(text = retryLabel, onClick = onRetry, fontMultiplier = fontMultiplier)
        }
    }
}
