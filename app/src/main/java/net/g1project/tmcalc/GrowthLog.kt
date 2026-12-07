package net.g1project.tmcalc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 성장 기록 (폰 안 growthlog.json, 설정 > 만렙 성장률 예측에서 켬, 기본 꺼짐).
 * [계산]으로 소환수 정보 화면을 읽을 때마다 레벨·능력치를 개체별로 쌓는다.
 *
 * 개체 구분: 같은 소환수(이름) + 레벨이 올랐고 + 마지막으로 찍은 지 5분 안이면 같은 개체에 이어 붙임.
 * 그 밖에는 새 개체로 시작 (같은 레벨·같은 능력치를 다시 찍은 건 건너뜀).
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

    sealed class Added {
        /** 새 개체로 시작 */
        object New : Added()
        /** 같은 개체에 이어 붙임 (이전 레벨 → 지금 레벨) */
        class Chained(val from: Int, val to: Int) : Added()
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
        // 같은 이름·등급의 가장 최근 개체
        var idx = -1
        for (i in a.length() - 1 downTo 0) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optString("name") == name && o.optString("grade") == grade) { idx = i; break }
        }
        val pet0 = if (idx >= 0) a.getJSONObject(idx) else null
        val last = pet0?.optJSONArray("recs")?.let { r -> if (r.length() > 0) r.optJSONObject(r.length() - 1) else null }
        if (last != null) {
            val ls = last.optJSONArray("stats")
            val same = last.optInt("level") == lv && last.optInt("breaks") == breaks && ls != null && (0 until 4).all { ls.optInt(it) == st[it] }
            if (same) return null   // 같은 화면을 다시 읽음
        }
        val result: Added
        if (pet0 != null && last != null && chains(last.optInt("level"), last.optLong("t"), lv, now)) {
            pet0.getJSONArray("recs").put(rec)
            // 이어 붙인 개체를 맨 뒤로 (최근 순)
            if (idx != a.length() - 1) { a.remove(idx); a.put(pet0) }
            result = Added.Chained(last.optInt("level"), lv)
        } else {
            val o = JSONObject().put("name", name).put("grade", grade)
                .put("element", p.element ?: pet?.element ?: "").put("type", p.type ?: pet?.type ?: "")
                .put("recs", JSONArray().put(rec))
            if (pet != null) o.put("dexGrade", pet.grade).put("init", JSONArray(pet.init.toList()))
            a.put(o)
            result = Added.New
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
