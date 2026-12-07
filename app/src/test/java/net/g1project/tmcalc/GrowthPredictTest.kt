package net.g1project.tmcalc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthPredictTest {
    // 축복의 천사 (도감) — 60레벨 실제 기록, 최종 표시 103
    private val angel = Pet("축복의 천사", "전설", "불", "비행", intArrayOf(10, 7, 15, 119), doubleArrayOf(0.0, 0.0, 0.0, 0.0), intArrayOf(401, 293, 570, 4443))

    @Test fun maxLevelGivesNothing() {
        assertNull(GrowthPredict.predict("전설", 150, intArrayOf(1, 1, 1, 1), intArrayOf(1, 1, 1, 1)))
        assertNull(GrowthPredict.predict("유일", 60, intArrayOf(1, 1, 1, 1), intArrayOf(1, 1, 1, 1)))
        assertNull(GrowthPredict.predict(null, 30, intArrayOf(1, 1, 1, 1), intArrayOf(1, 1, 1, 1)))
        // 전설보다 낮은 등급은 예측 안 함
        assertNull(GrowthPredict.predict("영웅", 80, intArrayOf(200, 150, 160, 2000), intArrayOf(200, 150, 160, 2000)))
        assertNull(GrowthPredict.predict("일반", 5, intArrayOf(20, 15, 16, 200), intArrayOf(20, 15, 16, 200)))
    }

    @Test fun probabilitiesSumToOne() {
        val r = GrowthPredict.predict("전설", 130, intArrayOf(200, 150, 160, 2000), intArrayOf(200, 150, 160, 2000))!!
        assertEquals(150, r.maxLevel); assertEquals(20, r.remaining)
        assertEquals(1.0, r.dist.values.sum(), 1e-9)
        // 지금 딱 도감값이면 만렙 표시는 99~100 근처
        assertTrue(r.mean in 98.5..100.5)
    }

    @Test fun highGrowthPetLeansHigh() {
        // 지금 104% 수준인 개체는 남은 레벨이 평범해도 100 이상이 거의 확실
        val st = intArrayOf(167, 130, 242, 1926) // 실제 기록 (화면 104%)
        val b = IntArray(4) { (angel.init[it] + (angel.maxS[it] - angel.init[it]) * 59 / 149.0).toInt() }
        val r = GrowthPredict.predict("전설", 60, st, b, angel)!!
        assertTrue(r.atLeast(100) > 0.9)
        // 1렙부터 계속 약 104% → 고성장 개체로 보고 103 이상 쪽이 절반 넘음 (실제 103)
        assertTrue(r.atLeast(103) > 0.5)
    }

    @Test fun normalPetNotTreatedAsRare() {
        // 딱 도감값으로 큰 개체는 103 이상이 거의 없음
        val L = 60
        val st = IntArray(4) { Math.round(angel.init[it] + (angel.maxS[it] - angel.init[it]) * (L - 1) / 149.0).toInt() }
        val r = GrowthPredict.predict("전설", L, st, st, angel)!!
        assertTrue(r.atLeast(103) < 0.01)
    }

    @Test fun accuracyBadge() {
        assertEquals(0, GrowthPredict.accuracy(30, 150).second)
        assertEquals(1, GrowthPredict.accuracy(100, 150).second)
        assertEquals(2, GrowthPredict.accuracy(135, 150).second)
        assertEquals(3, GrowthPredict.accuracy(145, 150).second)
        assertEquals(1, GrowthPredict.accuracy(80, 100).second) // 영웅 80 = 전설 105 정도
    }
}
