package net.g1project.tmcalc

import kotlin.math.floor
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * 지금 등급의 만렙(일반 10 · 희귀 30 · 유일 60 · 영웅 100 · 전설 150)에서 게임에 보일 성장률(인게임 표시) 확률.
 *
 * 성장 기록(전설 1→150 19마리)으로 확인한 규칙:
 *  - 레벨업마다 능력치별로 기준치 s 의 0.69~1.31배가 고르게 무작위로 오른다 (능력치·레벨끼리 독립, 종 차이 없음).
 *  - 화면 표시 = 버림( 평균( 능력치별 버림(능력치 ÷ 도감값 × 100) ) ).
 * 그래서 지금 능력치에 남은 레벨 무작위 합의 분포를 더하고, 표시식을 그대로 적용해 확률을 바로 계산한다.
 * 기준치 s: 도감(전설)에 있으면 (만렙S − 초기치) ÷ 149, 없으면 화면 도감값 ÷ (레벨 − 1 + 4) 로 어림
 * (도감 초기치가 기준치의 약 4배라서. 19마리 검증에서 두 방식 결과가 거의 같음).
 *
 * 전설 기록으로 더 맞춘 것:
 *  - 흔들림 폭은 레벨업 무작위만으로 계산한 것의 1.05배 (두 기록 74마리 합계로 맞춤, 아래 NARROW).
 *  - 아주 드물게(약 300마리 중 1마리) 네 능력치가 모두 약 4% 더 크는 개체가 있음 (축복의 천사 103).
 *    지금까지 오른 폭이 그쪽에 가까울수록 그 경우를 확률에 섞는다 (도감에 있는 전설만).
 */
object GrowthPredict {
    val MAX_LV = mapOf("일반" to 10, "희귀" to 30, "유일" to 60, "영웅" to 100, "전설" to 150)

    /** 한 번 오르는 폭: 기준치의 1 ± 0.31배 (고른 분포) */
    private const val SPREAD = 0.31
    /** 평균 배수. 30마리 검증(30·50·100·130렙 한 장)에서 1.000이 치우침 없이 가장 잘 맞음 (예전 19마리 기준 1.003) */
    private const val MEAN = 1.0
    /**
     * 실제 흔들림 ÷ 레벨업 무작위만의 흔들림.
     * 1렙부터 키운 30마리는 0.8, 12/08 기록(50·100·150렙 44마리)은 1.3 쪽이 맞아서 두 기록 합계가 가장 좋은 1.05
     */
    private const val NARROW = 1.05
    /** 고성장 개체: 빈도, 평균 성장 배율, 배율의 개체 차이 */
    private const val RARE_P = 1.0 / 300
    private const val RARE_MEAN = 1.04
    private const val RARE_SD = 0.01
    /** 보통 개체의 네 능력치 평균 배율 흔들림 (개체 차이) */
    private const val NORMAL_SD = 0.004
    /** 도감 초기치 ÷ 기준치 (도감 없을 때 기준치 어림용) */
    private const val INIT_STEPS = 4.0

    class Result(
        val maxLevel: Int,
        val remaining: Int,
        /** 표시 성장률(%) → 확률 */
        val dist: Map<Int, Double>,
    ) {
        val mean: Double get() = dist.entries.sumOf { it.key * it.value }
        val top: Int get() = dist.maxByOrNull { it.value }!!.key
        fun atLeast(v: Int): Double = dist.filterKeys { it >= v }.values.sum()
    }

    /** 정확도 이름(낮음·보통·높음·매우 높음)과 단계 0~3. 만렙이 짧은 등급은 남은 비율을 전설 기준 레벨로 바꿔서 고른다 */
    fun accuracy(level: Int, maxLevel: Int): Pair<String, Int> {
        val rest = (maxLevel - level).coerceAtLeast(0).toDouble()
        val eq = 150 - rest * (150.0 / maxLevel) * (150.0 / maxLevel)
        return when {
            eq >= 140 -> "매우 높음" to 3
            eq >= 130 -> "높음" to 2
            eq >= 60 -> "보통" to 1
            else -> "낮음" to 0
        }
    }

    /**
     * [grade] 등급, [level] 레벨, 능력치 [stats], 화면 도감값(현재 레벨 기준) [base].
     * [pet] 이 전설 도감에 있으면 그 기준치를 쓴다. 만렙이거나 모르는 등급이면 null.
     */
    fun predict(grade: String?, level: Int, stats: IntArray, base: IntArray, pet: Pet? = null): Result? {
        // 전설만: 짧은 등급은 레벨 하나 운의 비중이 커서 1업마다 결과가 크게 흔들리고, 검증 데이터도 전설뿐
        if (grade != "전설") return null
        val mx = MAX_LV[grade] ?: return null
        if (level < 1 || level >= mx || stats.size != 4 || base.size != 4 || base.any { it <= 0 }) return null
        val k = mx - level
        val useDex = pet != null && grade == "전설" && pet.maxS.all { it > 0 } && (0..3).all { pet.maxS[it] > pet.init[it] }
        val s = DoubleArray(4) { i ->
            if (useDex) (pet!!.maxS[i] - pet.init[i]) / 149.0 else base[i] / (level - 1 + INIT_STEPS)
        }
        // 만렙 때 도감값: 전설이면 도감 만렙S, 아니면 화면 도감값에서 남은 레벨만큼 늘린 값
        val bMax = DoubleArray(4) { i -> if (useDex) pet!!.maxS[i].toDouble() else base[i] + k * s[i] }
        val sd = DoubleArray(4) { NARROW * sqrt(k.toDouble()) * SPREAD * s[it] / sqrt(3.0) }
        val spread = NARROW * SPREAD
        // 고성장 개체일 확률과 그때의 배율 (지금까지 오른 폭 r 로 판단, 도감 초기치가 있어야 함)
        var pRare = 0.0; var mRare = RARE_MEAN
        if (useDex && level >= 2) {
            val r = (0..3).map { (stats[it] - pet!!.init[it]) / ((level - 1) * s[it]) }.average()
            val noise = SPREAD * SPREAD / 3 / (4 * (level - 1))
            val vn = noise + NORMAL_SD * NORMAL_SD; val vr = noise + RARE_SD * RARE_SD
            val ln = Math.exp(-(r - 1) * (r - 1) / (2 * vn)) / sqrt(vn)
            val lr = Math.exp(-(r - RARE_MEAN) * (r - RARE_MEAN) / (2 * vr)) / sqrt(vr)
            pRare = RARE_P * lr / (RARE_P * lr + (1 - RARE_P) * ln)
            if (pRare.isNaN()) pRare = 0.0
            val w = RARE_SD * RARE_SD / (RARE_SD * RARE_SD + noise)
            mRare = RARE_MEAN + w * (r - RARE_MEAN)
        }
        // 무작위로 굴리지 않고 확률을 바로 계산 (같은 입력이면 항상 같은 결과)
        val dist = HashMap<Int, Double>()
        fun addCase(m: Double, weight: Double) {
            if (weight <= 0) return
            // 능력치별 버림(최종 ÷ 만렙 도감 × 100) 의 분포
            val per = (0..3).map { i ->
                val cdf: (Double) -> Double = if (k >= 12) {
                    val mu = k * s[i] * m; { g -> normCdf((g - mu) / sd[i]) }
                } else {
                    val lo = k * s[i] * (m - spread); val w = 2 * spread * s[i]; { g -> irwinHall((g - lo) / w, k) }
                }
                val (gLo, gHi) = if (k >= 12) (k * s[i] * m - 8 * sd[i]) to (k * s[i] * m + 8 * sd[i])
                    else (k * s[i] * (m - spread)) to (k * s[i] * (m + spread))
                val out = HashMap<Int, Double>()
                for (v in floor(stats[i] + gLo).toInt()..(stats[i] + gHi).toInt() + 1) {
                    // 최종값 반올림 = v 인 범위
                    val p = cdf(v + 0.5 - stats[i]) - cdf(v - 0.5 - stats[i])
                    if (p <= 0) continue
                    val pct = floor(v * 100.0 / bMax[i] + 1e-9).toInt()
                    out[pct] = (out[pct] ?: 0.0) + p
                }
                out
            }
            // 네 능력치 합의 분포 → 버림(합 ÷ 4)
            var sums = mapOf(0 to 1.0)
            for (d in per) {
                val next = HashMap<Int, Double>()
                for ((a, pa) in sums) for ((b, pb) in d) next[a + b] = (next[a + b] ?: 0.0) + pa * pb
                sums = next
            }
            for ((sum, p) in sums) { val shown = Math.floorDiv(sum, 4); dist[shown] = (dist[shown] ?: 0.0) + weight * p }
        }
        addCase(MEAN, 1 - pRare)
        addCase(mRare, pRare)
        val keep = dist.filterValues { it >= 1e-6 }
        val total = keep.values.sum()
        return Result(mx, k, keep.mapValues { it.value / total }.toSortedMap())
    }

    /** 표준정규 누적확률 (오차 1e-7 수준) */
    private fun normCdf(z: Double): Double {
        val x = abs(z) / sqrt(2.0)
        val t = 1 / (1 + 0.3275911 * x)
        val y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return if (z >= 0) 0.5 * (1 + y) else 0.5 * (1 - y)
    }

    /** 0~1 고른 수 n개 합의 누적확률 (n ≤ 11) */
    private fun irwinHall(x: Double, n: Int): Double {
        if (x <= 0) return 0.0
        if (x >= n) return 1.0
        var acc = 0.0; var c = 1.0; var f = 1.0
        for (j in 1..n) f *= j
        for (j in 0..floor(x).toInt()) {
            acc += (if (j % 2 == 0) 1 else -1) * c * (x - j).pow(n)
            c = c * (n - j) / (j + 1)
        }
        return (acc / f).coerceIn(0.0, 1.0)
    }
}
