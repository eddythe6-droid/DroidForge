package ru.droidforge.data

import android.content.Context
import com.droidforge.apk.inspector.model.ApkInspectionReport
import org.json.JSONArray
import org.json.JSONObject

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("analysis_history", Context.MODE_PRIVATE)

    fun read(): List<HistoryItem> = runCatching {
        val array = JSONArray(prefs.getString("items", "[]"))
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            HistoryItem(item.getString("name"), item.getString("package"), item.getLong("time"), item.getString("sha"))
        }
    }.getOrDefault(emptyList())

    fun add(report: ApkInspectionReport) {
        val all = (listOf(HistoryItem(report.sourceName, report.packageName, System.currentTimeMillis(), report.sha256)) + read()).take(100)
        val array = JSONArray()
        all.forEach { item ->
            array.put(JSONObject().put("name", item.name).put("package", item.packageName).put("time", item.time).put("sha", item.sha))
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}

data class HistoryItem(val name: String, val packageName: String, val time: Long, val sha: String)
