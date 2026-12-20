package com.example

import com.example.engine.LbwRuleEngine
import com.example.model.BatterHand
import com.example.model.ImpactZone
import com.example.model.LbwSettings
import com.example.model.LbwVerdict
import com.example.model.PitchingZone
import com.example.model.WicketResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LbwRuleEngineTest {

    private fun runScenario(id: String, hand: BatterHand = BatterHand.RIGHT) =
        LbwRuleEngine.runTestScenario(
            scenario = LbwRuleEngine.getTestScenarios(hand).first { it.id == id },
            ballNumber = 1,
            settings = LbwSettings(batterHand = hand)
        )

    @Test
    fun plumbMiddle_isOut() {
        val r = runScenario("plumb_middle", BatterHand.RIGHT)
        assertEquals(PitchingZone.IN_LINE, r.pitchingZone)
        assertEquals(ImpactZone.IN_LINE, r.impactZone)
        assertEquals(WicketResult.HITTING, r.wicketResult)
        assertEquals(LbwVerdict.OUT, r.verdict)
    }

    @Test
    fun pitchedOutsideLeg_isNotOut_evenIfHittingMiddle() {
        val r = runScenario("outside_leg", BatterHand.RIGHT)
        assertEquals(PitchingZone.OUTSIDE_LEG, r.pitchingZone)
        assertEquals(LbwVerdict.NOT_OUT, r.verdict)
    }

    @Test
    fun outsideOff_shotOffered_isNotOut() {
        val r = runScenario("outside_off_shot", BatterHand.RIGHT)
        assertEquals(ImpactZone.OUTSIDE_OFF, r.impactZone)
        assertEquals(LbwVerdict.NOT_OUT, r.verdict)
    }

    @Test
    fun outsideOff_noShot_isOut() {
        val r = runScenario("outside_off_no_shot", BatterHand.RIGHT)
        assertEquals(ImpactZone.OUTSIDE_OFF, r.impactZone)
        assertEquals(LbwVerdict.OUT, r.verdict)
    }

    @Test
    fun slidingDownLeg_isNotOut() {
        val r = runScenario("missing_leg", BatterHand.RIGHT)
        assertEquals(WicketResult.MISSING_LEG, r.wicketResult)
        assertEquals(LbwVerdict.NOT_OUT, r.verdict)
    }

    @Test
    fun goingOver_isNotOut() {
        val r = runScenario("going_over", BatterHand.RIGHT)
        assertEquals(WicketResult.MISSING_OVER, r.wicketResult)
        assertEquals(LbwVerdict.NOT_OUT, r.verdict)
    }

    @Test
    fun clippingEdge_isUmpiresCall() {
        val r = runScenario("umpires_call", BatterHand.RIGHT)
        assertEquals(WicketResult.UMPIRES_CALL, r.wicketResult)
        assertEquals(LbwVerdict.UMPIRES_CALL, r.verdict)
    }

    @Test
    fun leftHandBatter_mirrorsOffAndLegSidesCorrectly() {
        val legOut = runScenario("outside_leg", BatterHand.LEFT)
        assertEquals(PitchingZone.OUTSIDE_LEG, legOut.pitchingZone)
        assertEquals(LbwVerdict.NOT_OUT, legOut.verdict)

        val offNoShot = runScenario("outside_off_no_shot", BatterHand.LEFT)
        assertEquals(ImpactZone.OUTSIDE_OFF, offNoShot.impactZone)
        assertEquals(LbwVerdict.OUT, offNoShot.verdict)
    }

    @Test
    fun hueDistance_wrapsRedCorrectly() {
        assertTrue(LbwRuleEngine.hueDistance(355f, 5f) == 10f)
        assertTrue(LbwRuleEngine.hueDistance(10f, 190f) == 180f)
    }
}
