package net.g1project.tmcalc

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthLogTest {
    private val min = 60 * 1000L

    @Test fun chainsWhenLevelUpWithinFiveMinutes() {
        assertTrue(GrowthLog.chains(50, 0, 51, 4 * min))
        assertTrue(GrowthLog.chains(50, 0, 53, 5 * min))
    }

    @Test fun newPetWhenTooLateOrNoLevelUp() {
        assertFalse(GrowthLog.chains(50, 0, 51, 5 * min + 1))   // 5분 넘음
        assertFalse(GrowthLog.chains(50, 0, 50, 1 * min))       // 레벨 그대로
        assertFalse(GrowthLog.chains(50, 0, 12, 1 * min))       // 레벨 내려감 (다른 개체)
    }
}
