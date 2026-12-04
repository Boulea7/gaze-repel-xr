package io.github.boulea7.gazerepel.ui.game

import io.github.boulea7.gazerepel.core.Blob
import io.github.boulea7.gazerepel.core.BlobType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the hit-box expansion and stacking order introduced for interaction
 * I05 (hit stacking order) + I06 (charge-ring outer edge outside the hit box).
 */
class HitGeometryTest {

    private fun blob(id: Long, depth: Float): Blob = Blob(
        id = id,
        type = BlobType.OVERTIME,
        wave = 1,
        laneX = 0.5f,
        depth = depth,
        speed = 1f,
        wobblePhase = 0f,
        travelMs = 10_000L,
        bornAtMs = 0L,
    )

    @Test
    fun hitSizeCoversNearBlobRingOuterEdge() {
        // Review pixel estimate: near ordinary blob r ≈ 49 dp; the charge ring
        // outer edge is 1.385r ≈ 67.9 dp from center. The old hit half-width
        // (visual diameter + 16 dp)/2 ≈ 57 dp missed the ring arc.
        val size = HitGeometry.hitSizeDp(49f)
        assertTrue("near hit side must be >= 136 dp, was $size", size >= 136f)
        // The square half-side must reach at least the ring outer radius.
        assertTrue(
            "half hit side ${size / 2f} must cover ring outer edge ${49f * 1.385f}",
            size / 2f >= 49f * 1.385f,
        )
    }

    @Test
    fun hitSizeCoversFastSmallishBlobRing() {
        // Fast variant r ≈ 40 dp (task estimate r ≈ 40.1): ring outer ≈ 55.5 dp.
        val size = HitGeometry.hitSizeDp(40.1f)
        assertTrue("fast-blob hit side must be >= 111 dp, was $size", size >= 111f)
        assertTrue(size / 2f >= 40.1f * 1.385f)
    }

    @Test
    fun farSmallBlobIsClampedToMinimumHitSize() {
        // Far blob r ≈ 17 dp needs only ~51 dp side; the 60 dp floor wins.
        assertEquals(60f, HitGeometry.hitSizeDp(17f), 0.001f)
        assertEquals(60f, HitGeometry.hitSizeDp(0f), 0.001f)
        // An explicit smaller floor is honored when the expansion is below it.
        assertEquals(40f, HitGeometry.hitSizeDp(0f, hitMinDp = 40f), 0.001f)
    }

    @Test
    fun placementOrderIsDepthAscendingWithIdTieBreak() {
        // Deliberately shuffled input: depth groups and same-depth id ties.
        val input = listOf(
            blob(id = 10, depth = 0.9f),
            blob(id = 5, depth = 0.5f),
            blob(id = 1, depth = 0.1f),
            blob(id = 9, depth = 0.5f),
            blob(id = 2, depth = 0.5f),
            blob(id = 7, depth = 0.0f),
        )

        val ordered = HitGeometry.placementOrder(input)

        // Far (small depth) first -> near (large depth) last, matching the
        // GameCanvas far→near paint order so the near hit node is the topmost
        // Compose child and wins overlap hit-testing.
        assertEquals(listOf(7L, 1L, 2L, 5L, 9L, 10L), ordered.map { it.id })
        assertEquals(0.0f, ordered.first().depth, 0f)
        assertEquals(0.9f, ordered.last().depth, 0f)

        // Same-depth group is id ascending.
        val midGroup = ordered.filter { it.depth == 0.5f }.map { it.id }
        assertEquals(listOf(2L, 5L, 9L), midGroup)

        // The helper returns a new list and never reorders the caller's list.
        assertEquals(listOf(10L, 5L, 1L, 9L, 2L, 7L), input.map { it.id })
    }

    @Test
    fun placementOrderHandlesEmptyAndSingleBlob() {
        assertTrue(HitGeometry.placementOrder(emptyList()).isEmpty())
        val single = blob(id = 3, depth = 0.4f)
        assertEquals(listOf(3L), HitGeometry.placementOrder(listOf(single)).map { it.id })
    }
}
