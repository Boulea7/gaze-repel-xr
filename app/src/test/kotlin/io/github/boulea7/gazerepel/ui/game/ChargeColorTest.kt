package io.github.boulea7.gazerepel.ui.game

import io.github.boulea7.gazerepel.tokens.GazeTokens
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Color linkage between the bottom-capsule charge percentage and the charge ring
 * arc drawn by [drawChargeRing] (glass upgrade point 1 "charge color spectrum"
 * / P05): below the full threshold the number must use the same mid-charge
 * indigo as the ring arc ([GazeTokens.Blob.OvertimeInk] #5E548E), and at/above
 * the shared `0.99f` full threshold it must switch to the deep terracotta
 * [GazeTokens.AccentStrong] (#A84E2E), matching the ring's full-charge clay state.
 */
class ChargeColorTest {

    @Test
    fun midChargePercentageUsesOvertimeIndigoLikeTheRingArc() {
        assertEquals(GazeTokens.Blob.OvertimeInk, chargePercentColor(0.68f))
        assertEquals(GazeTokens.Blob.OvertimeInk, chargePercentColor(0.01f))
        // Just below the full threshold still reads as charging indigo.
        assertEquals(GazeTokens.Blob.OvertimeInk, chargePercentColor(0.989f))
    }

    @Test
    fun fullChargePercentageTurnsTerracottaAtTheSharedThreshold() {
        // The threshold must stay identical to GameCanvas' `blob.charge >= 0.99f`.
        assertEquals(GazeTokens.AccentStrong, chargePercentColor(0.99f))
        assertEquals(GazeTokens.AccentStrong, chargePercentColor(1f))
    }
}
