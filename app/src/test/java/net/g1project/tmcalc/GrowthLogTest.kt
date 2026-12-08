package net.g1project.tmcalc

import net.g1project.tmcalc.GrowthLog.Cand
import net.g1project.tmcalc.GrowthLog.Decision
import org.junit.Assert.assertEquals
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

    @Test fun rule1SameScreenRefreshesTime() {
        // 50렙 찍고 10분 뒤 같은 화면 → 새로 쌓지 않고 시간 갱신
        val d = GrowthLog.decide(listOf(Cand(0, 50, 0, lastSame = true, earlierSame = false)), 50, 10 * min)
        assertTrue(d is Decision.Refresh && d.idx == 0)
    }

    @Test fun refreshedTimeLetsNextLevelChain() {
        // 시간 갱신 뒤(마지막 촬영 = 10분) 3분 안에 51렙 → 이어 붙임
        val d = GrowthLog.decide(listOf(Cand(0, 50, 10 * min, lastSame = false, earlierSame = false)), 51, 13 * min)
        assertTrue(d is Decision.Chain && d.idx == 0)
    }

    @Test fun rule2SameAsEarlierRecordIsNewPet() {
        // 50→51 이 이미 붙은 개체의 50렙 화면을 다시 찍음 → 새 개체
        val d = GrowthLog.decide(listOf(Cand(0, 51, 1 * min, lastSame = false, earlierSame = true)), 50, 2 * min)
        assertEquals(Decision.New, d)
    }

    @Test fun rule3PicksMostRecentCandidate() {
        val cands = listOf(
            Cand(0, 50, 1 * min, lastSame = false, earlierSame = false),
            Cand(1, 49, 3 * min, lastSame = false, earlierSame = false),
        )
        val d = GrowthLog.decide(cands, 51, 4 * min)
        assertTrue(d is Decision.Chain && d.idx == 1)
        val r = GrowthLog.decide(listOf(Cand(0, 50, 1 * min, true, false), Cand(1, 50, 2 * min, true, false)), 50, 3 * min)
        assertTrue(r is Decision.Refresh && r.idx == 1)
    }

    @Test fun farApartLevelsAreSeparate() {
        // 50렙 다음 한참 뒤 100렙 → 새 개체
        assertEquals(Decision.New, GrowthLog.decide(listOf(Cand(0, 50, 0, false, false)), 100, 60 * min))
    }

    @Test fun misreadOneStatIsFixedWithinFiveMinutes() {
        // 100렙 체력을 2352로 잘못 읽고 10초 뒤 2852로 다시 읽음 → 마지막 기록 고침
        val d = GrowthLog.decide(listOf(Cand(0, 100, 0, false, false, lastOneDiff = true)), 100, 10 * 1000L)
        assertTrue(d is Decision.Fix && d.idx == 0)
        // 5분 넘으면 고치지 않고 새 개체
        assertEquals(Decision.New, GrowthLog.decide(listOf(Cand(0, 100, 0, false, false, lastOneDiff = true)), 100, 6 * min))
        // 똑같은 기록이 앞에 이미 있으면(규칙 2) 고치지 않고 새 개체
        assertEquals(Decision.New, GrowthLog.decide(listOf(Cand(0, 100, 0, false, true, lastOneDiff = true)), 100, 10 * 1000L))
    }
}
