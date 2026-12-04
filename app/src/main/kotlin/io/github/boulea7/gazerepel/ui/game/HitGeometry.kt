package io.github.boulea7.gazerepel.ui.game

import io.github.boulea7.gazerepel.core.Blob

/**
 * Pure hit-box geometry / ordering for [BlobHitLayer] (interaction I05 stacking
 * order + I06 ring-outer-edge coverage).
 *
 * The Canvas draws blobs sorted depth-ascending (far first, near last so the
 * near blob paints on top). Compose lays out the hit-layer children in the same
 * iteration order inside its Box, and later children win hit-testing / hover
 * dispatch, so [placementOrder] must be depth-ascending too: the nearest blob's
 * hit node is added last and is therefore the topmost interactive node, exactly
 * matching the Canvas stacking. (The I05 report's prose suggested descending
 * traversal "near added last" — that direction was inverted; descending would
 * add the near blob first and make far boxes win overlaps.)
 */
object HitGeometry {

    /**
     * Side length in dp of the square hit box for a blob whose visual body
     * radius is [visualRadiusDp]. The box must cover the charge ring's outer
     * edge: the ring is drawn at `ringR = r * 1.32` with stroke
     * `r * 0.13`, so its outer edge is `1.32r + 0.065r = 1.385r`; the
     * `+2dp` is a small tolerance beyond that. The [hitMinDp] floor keeps
     * every target at the SPEC §9 / token 60 dp minimum touch size even for
     * far small blobs.
     */
    fun hitSizeDp(visualRadiusDp: Float, hitMinDp: Float = 60f): Float =
        maxOf(hitMinDp, 2f * (visualRadiusDp * 1.385f + 2f))

    /**
     * Hit-node order aligned with [GameCanvas]'s paint order: depth ascending
     * (far → near), ties broken by id ascending for a stable, deterministic
     * order. The last element is the nearest blob and gets the topmost hit node.
     */
    fun placementOrder(blobs: List<Blob>): List<Blob> =
        blobs.sortedWith(compareBy<Blob> { it.depth }.thenBy { it.id })
}
