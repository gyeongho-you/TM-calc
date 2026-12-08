package net.g1project.tmcalc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 성장 기록 (폰 안 growthlog.json, 설정 > 만렙 성장률 예측에서 켬, 기본 꺼짐).
 * [계산]으로 소환수 정보 화면을 읽을 때마다 레벨·능력치를 개체별로 쌓는다.
 *
 * 개체 구분 (같은 이름·등급끼리만 봄):
 *  1. 어떤 개체의 마지막 기록과 레벨·능력치가 똑같으면 → 새로 쌓지 않고 그 개체의 촬영 시간만 지금으로 갱신.
 *  2. 똑같은 기록이 있는데 그 뒤에 이미 다음 레벨이 붙어 있으면 → 다시 찍힌 소환수는 새 개체.
 *  3. 레벨이 올랐고 마지막 촬영(갱신 포함) 5분 안이면 → 그 개체에 이어 붙임.
 *  4. 마지막 기록과 레벨은 같고 능력치가 하나만 다르며 5분 안이면 → 숫자를 잘못 읽은 것으로 보고 마지막 기록을 새 값으로 고침.
 *  후보가 여럿이면 가장 최근에 찍힌 개체를 고름. 해당 없으면 새 개체.
 */
object GrowthLog {
    /** 이어 붙이는 시간 한도 */
    const val CHAIN_MS = 5 * 60 * 1000L
    /** 전체 기록(장) 수 한도: 넘으면 오래된 개체부터 지움 */
    private const val MAX_RECS = 20000
    private fun file(c: Context) = File(c.filesDir, "growthlog.json")

    /** 개체 목록 [{name, grade, element, type, dexGrade?, init?, recs:[{t, level, breaks, stats, gameTotal?, growth?, screenGrades?}]}] */
    @Synchronized
    fun load(c: Context): JSONArray = runCatching { JSONArray(file(c).readText()) }.getOrNull() ?: JSONArray()

    @Synchronized
    private fun save(c: Context, a: JSONArray) {
        val f = file(c); val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(a.toString()); if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    /** 같은 소환수의 마지막 기록(레벨 [lastLv], 시각 [lastT])에 이어 붙일지: 레벨이 오르고 5분 안 */
    fun chains(lastLv: Int, lastT: Long, lv: Int, now: Long): Boolean = lv > lastLv && now - lastT in 0..CHAIN_MS

    /**
     * 같은 이름·등급 개체 하나의 상태: 마지막 기록 레벨·시각, 마지막 기록과 똑같은지, 마지막이 아닌 기록 중 똑같은 게 있는지,
     * 마지막 기록과 레벨·돌파는 같고 능력치가 딱 하나만 다른지 (숫자를 잘못 읽었을 때)
     */
    class Cand(val idx: Int, val lastLv: Int, val lastT: Long, val lastSame: Boolean, val earlierSame: Boolean, val lastOneDiff: Boolean = false)

    sealed class Decision {
        class Refresh(val idx: Int) : Decision()
        class Fix(val idx: Int) : Decision()
        class Chain(val idx: Int) : Decision()
        object New : Decision()
    }

    /** 위 규칙대로 고름 (후보가 여럿이면 가장 최근에 찍힌 개체) */
    fun decide(cands: List<Cand>, lv: Int, now: Long): Decision {
        cands.filter { it.lastSame }.maxByOrNull { it.lastT }?.let { return Decision.Refresh(it.idx) }
        if (cands.any { it.earlierSame }) return Decision.New
        cands.filter { it.lastOneDiff && now - it.lastT in 0..CHAIN_MS }.maxByOrNull { it.lastT }?.let { return Decision.Fix(it.idx) }
        cands.filter { chains(it.lastLv, it.lastT, lv, now) }.maxByOrNull { it.lastT }?.let { return Decision.Chain(it.idx) }
        return Decision.New
    }

    sealed class Added {
        /** 새 개체로 시작 */
        object New : Added()
        /** 같은 화면을 다시 찍음: 그 개체의 촬영 시간만 갱신 */
        object Refreshed : Added()
        /** 같은 개체에 이어 붙임 (이전 레벨 → 지금 레벨) */
        class Chained(val from: Int, val to: Int) : Added()
        /** 바로 전에 잘못 읽은 기록을 다시 읽은 값으로 고침 */
        class Fixed(val level: Int) : Added()
    }

    /** 기록 켜져 있으면 쌓는다. 안 쌓았으면 null */
    @Synchronized
    fun add(c: Context, p: ParsedScreen, now: Long = System.currentTimeMillis()): Added? {
        if (!AppPrefs.predOn(c) || !AppPrefs.growthLog(c)) return null
        val lv = p.level ?: return null
        val st = p.stats.map { it ?: return null }
        // 도감에는 전설만 있어서 유일·영웅 등은 화면에서 읽은 이름·등급으로 기록
        val sg = (p.grade ?: "").trim()
        val pet = p.pet?.takeIf { sg.isEmpty() || it.grade == sg }
        val name = pet?.name ?: p.nameRaw?.trim()?.takeIf { it.length >= 2 } ?: return null
        val grade = sg.ifEmpty { pet?.grade ?: "" }
        val breaks = p.breaks ?: 0

        val rec = JSONObject().put("t", now).put("level", lv).put("breaks", breaks).put("stats", JSONArray(st))
        p.gameTotal?.let { rec.put("gameTotal", it) }
        p.growthAvgs.takeIf { g -> g.any { it != null } }?.let { g -> rec.put("growth", JSONArray(g.map { it ?: JSONObject.NULL })) }
        p.screenGrades.takeIf { g -> g.any { it != null } }?.let { g -> rec.put("screenGrades", JSONArray(g.map { it ?: JSONObject.NULL })) }

        val a = load(c)
        fun sameAs(r: JSONObject?): Boolean {
            val ls = r?.optJSONArray("stats") ?: return false
            return r.optInt("level") == lv && r.optInt("breaks") == breaks && (0 until 4).all { ls.optInt(it) == st[it] }
        }
        fun oneDiff(r: JSONObject?): Boolean {
            val ls = r?.optJSONArray("stats") ?: return false
            return r.optInt("level") == lv && r.optInt("breaks") == breaks && (0 until 4).count { ls.optInt(it) != st[it] } == 1
        }
        val cands = ArrayList<Cand>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optString("name") != name || o.optString("grade") != grade) continue
            val r = o.optJSONArray("recs") ?: continue
            if (r.length() == 0) continue
            val last = r.optJSONObject(r.length() - 1)
            cands += Cand(i, last.optInt("level"), last.optLong("t"), sameAs(last), (0 until r.length() - 1).any { sameAs(r.optJSONObject(it)) }, oneDiff(last))
        }
        fun moveToEnd(idx: Int): JSONObject {
            val o = a.getJSONObject(idx)
            if (idx != a.length() - 1) { a.remove(idx); a.put(o) }
            return o
        }
        val result: Added
        when (val d = decide(cands, lv, now)) {
            is Decision.Refresh -> {
                val r = moveToEnd(d.idx).getJSONArray("recs"); val last = r.getJSONObject(r.length() - 1)
                if (!last.has("firstT")) last.put("firstT", last.optLong("t"))
                last.put("t", now)
                result = Added.Refreshed
            }
            is Decision.Fix -> {
                // 다시 읽은 값이 맞다고 보고 마지막 기록을 통째로 바꿈 (처음 찍은 시각은 남김)
                val r = moveToEnd(d.idx).getJSONArray("recs"); val last = r.getJSONObject(r.length() - 1)
                rec.put("firstT", last.optLong("firstT", last.optLong("t")))
                r.put(r.length() - 1, rec)
                result = Added.Fixed(lv)
            }
            is Decision.Chain -> {
                val r = moveToEnd(d.idx).getJSONArray("recs")
                val from = r.getJSONObject(r.length() - 1).optInt("level")
                r.put(rec)
                result = Added.Chained(from, lv)
            }
            Decision.New -> {
                val o = JSONObject().put("name", name).put("grade", grade)
                    .put("element", p.element ?: pet?.element ?: "").put("type", p.type ?: pet?.type ?: "")
                    .put("recs", JSONArray().put(rec))
                if (pet != null) o.put("dexGrade", pet.grade).put("init", JSONArray(pet.init.toList()))
                a.put(o)
                result = Added.New
            }
        }
        // 너무 많으면 오래된 개체부터 지움
        var total = (0 until a.length()).sumOf { a.optJSONObject(it)?.optJSONArray("recs")?.length() ?: 0 }
        while (total > MAX_RECS && a.length() > 1) { total -= a.optJSONObject(0)?.optJSONArray("recs")?.length() ?: 0; a.remove(0) }
        save(c, a)
        return result
    }

    class Summary(val name: String, val grade: String, val fromLv: Int, val toLv: Int, val shots: Int, val lastT: Long)

    /** 저장된 개체 요약 (최근 것부터) */
    @Synchronized
    fun summaries(c: Context): List<Summary> {
        val a = load(c); val out = ArrayList<Summary>()
        for (i in a.length() - 1 downTo 0) {
            val o = a.optJSONObject(i) ?: continue; val r = o.optJSONArray("recs") ?: continue
            if (r.length() == 0) continue
            val f = r.getJSONObject(0); val l = r.getJSONObject(r.length() - 1)
            out += Summary(o.optString("name"), o.optString("grade"), f.optInt("level"), l.optInt("level"), r.length(), l.optLong("t"))
        }
        return out
    }

    fun exportJson(c: Context): String = JSONObject().put("kind", "tmcalc-growth-log").put("v", 2).put("pets", load(c)).toString(1)

    @Synchronized
    fun clear(c: Context) { file(c).delete() }
}
