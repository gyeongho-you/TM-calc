package net.g1project.tmcalc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 성장 기록 (폰 안 growth.json): [계산]으로 소환수 정보 화면을 읽을 때마다 레벨·능력치를 자동으로 쌓는다.
 * 레벨업 1번에 얼마나 오르는지 분포, 유일 → 영웅 → 전설 업 때 무엇이 바뀌는지 분석용 (JSON 내보내기).
 * 같은 소환수(이름)의 마지막 기록과 레벨·능력치가 똑같으면 다시 쌓지 않음.
 */
object GrowthLog {
    private const val MAX = 5000
    /** 소환수 등급 순서 (업은 한 칸씩 위로) */
    private val GRADES = listOf("일반", "희귀", "유일", "영웅", "전설")
    private fun rank(g: String) = GRADES.indexOf(g.trim())
    private fun file(c: Context) = File(c.filesDir, "growth.json")

    @Synchronized
    fun load(c: Context): JSONArray = runCatching { JSONArray(file(c).readText()) }.getOrNull() ?: JSONArray()

    @Synchronized
    private fun save(c: Context, a: JSONArray) {
        val f = file(c); val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(a.toString()); if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    /** 기록 결과: null = 안 쌓음, 그 밖엔 쌓은 종류 ("new" 처음 / "levelup" 바로 앞 레벨에서 1 오름 / "grade" 등급 바뀜 / "other") */
    @Synchronized
    fun add(c: Context, p: ParsedScreen): String? {
        if (!AppPrefs.growthLog(c)) return null
        val lv = p.level ?: return null
        val st = p.stats.map { it ?: return null }
        // 도감에는 전설만 있어서 유일·영웅 등은 화면에서 읽은 이름·등급으로 기록 (도감 소환수와 등급이 다르면 도감 매칭은 버림)
        val sg = (p.grade ?: "").trim()
        val pet = p.pet?.takeIf { sg.isEmpty() || it.grade == sg }
        val name = pet?.name ?: p.nameRaw?.trim()?.takeIf { it.length >= 2 } ?: return null
        val grade = sg.ifEmpty { pet?.grade ?: "" }
        val a = load(c)
        var last: JSONObject? = null
        for (i in a.length() - 1 downTo 0) { val o = a.optJSONObject(i) ?: continue; if (o.optString("name") == name) { last = o; break } }
        if (last != null) {
            val ls = last.optJSONArray("stats")
            val same = last.optInt("level") == lv && last.optInt("breaks", -1) == (p.breaks ?: 0) &&
                ls != null && (0 until 4).all { ls.optInt(it) == st[it] } && last.optString("grade") == grade
            if (same) return null
        }
        // 등급 업: 이름이 바뀌고 레벨은 그대로 → 바로 직전 기록(30분 안)과 레벨이 같고 이름·도감 등급이 다르면 짝
        val prev = if (a.length() > 0) a.optJSONObject(a.length() - 1) else null
        val now = System.currentTimeMillis()
        val up = prev != null && prev.optString("name") != name && prev.optInt("level") == lv &&
            rank(grade) >= 0 && rank(grade) == rank(prev.optString("grade")) + 1 && now - prev.optLong("t") < 30 * 60 * 1000
        val o = JSONObject().put("t", now).put("name", name).put("grade", grade).put("level", lv).put("breaks", p.breaks ?: 0)
            .put("stats", JSONArray(st)).put("nameRaw", p.nameRaw ?: "")
            .put("element", p.element ?: pet?.element ?: "").put("type", p.type ?: pet?.type ?: "")
        if (pet != null) o.put("dexGrade", pet.grade).put("init", JSONArray(pet.init.toList()))
        p.growthAvgs.takeIf { g -> g.any { it != null } }?.let { g -> o.put("growth", JSONArray(g.map { it ?: JSONObject.NULL })) }
        p.screenGrades.takeIf { g -> g.any { it != null } }?.let { g -> o.put("screenGrades", JSONArray(g.map { it ?: JSONObject.NULL })) }
        p.gameTotal?.let { o.put("gameTotal", it) }
        if (up && prev != null) o.put("from", prev.optString("name")).put("fromGrade", prev.optString("grade"))
        a.put(o)
        // 너무 많으면 오래된 것부터 지움
        val out = if (a.length() > MAX) JSONArray().also { n -> for (i in a.length() - MAX until a.length()) n.put(a.get(i)) } else a
        save(c, out)
        return when {
            up -> "grade"
            last == null -> "new"
            last.optString("grade") != grade && grade.isNotEmpty() && last.optString("grade").isNotEmpty() -> "grade"
            lv > last.optInt("level") && last.optInt("breaks", 0) == (p.breaks ?: 0) -> "levelup:" + (lv - last.optInt("level"))
            else -> "other"
        }
    }

    /** (전체 기록 수, 레벨업 짝 수, 등급 업 짝 수, 소환수 수, 레벨업 짝이 담은 레벨 수) — 같은 이름의 가장 최근 기록과 묶음, 레벨이 내려가면 다른 개체로 새로 시작 */
    @Synchronized
    fun stats(c: Context): IntArray {
        val a = load(c); val last = HashMap<String, JSONObject>(); var lu = 0; var gu = 0; var lv = 0
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue; val n = o.optString("name"); val l = last[n]
            if (o.has("from")) gu++
            else if (l != null) {
                if (l.optString("grade").isNotEmpty() && o.optString("grade").isNotEmpty() && l.optString("grade") != o.optString("grade")) gu++
                else if (o.optInt("level") > l.optInt("level") && o.optInt("breaks") == l.optInt("breaks")) { lu++; lv += o.optInt("level") - l.optInt("level") }
            }
            last[n] = o
        }
        return intArrayOf(a.length(), lu, gu, last.size, lv)
    }

    fun exportJson(c: Context): String = JSONObject().put("kind", "tmcalc-growth-log").put("v", 1).put("records", load(c)).toString(1)

    @Synchronized
    fun clear(c: Context) { file(c).delete() }
}
