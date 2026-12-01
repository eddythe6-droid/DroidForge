package ru.droidforge.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("analysis_history", Context.MODE_PRIVATE)
    fun read(): List<HistoryItem> = runCatching {
        val array = JSONArray(prefs.getString("items", "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            HistoryItem(o.getString("name"), o.getString("package"), o.getLong("time"), o.getString("sha"))
        }
    }.getOrDefault(emptyList())

    fun add(report: ApkReport) {
        val all = (listOf(HistoryItem(report.fileName, report.packageName, System.currentTimeMillis(), report.sha256)) + read()).take(100)
        val array = JSONArray()
        all.forEach { array.put(JSONObject().put("name", it.name).put("package", it.packageName).put("time", it.time).put("sha", it.sha256)) }
        prefs.edit().putString("items", array.toString()).apply()
    }
}
data class HistoryItem(val name: String, val packageName: String, val time: Long, val sha: String)
