package com.fitfolio.app.bca

import android.content.Context
import android.graphics.Bitmap
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

class BcaStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("bca", Context.MODE_PRIVATE)

    fun readings(): List<BcaReading> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        val obj = JSONObject(raw)
        return obj.keys().asSequence().map { date ->
            val vals = obj.getJSONObject(date)
            val map = BcaField.entries.mapNotNull { f ->
                if (vals.has(f.name)) f to vals.getDouble(f.name) else null
            }.toMap()
            BcaReading(LocalDate.parse(date), withMusclePct(map))
        }.sortedBy { it.date }.toList()
    }

    /** One reading per date. Saving the same date again replaces it. */
    fun save(reading: BcaReading) {
        val obj = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        val vals = JSONObject()
        reading.values.forEach { (f, v) -> vals.put(f.name, v) }
        obj.put(reading.date.toString(), vals)
        prefs.edit().putString(KEY, obj.toString()).apply()
    }

    fun delete(date: LocalDate) {
        val obj = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        obj.remove(date.toString())
        prefs.edit().putString(KEY, obj.toString()).apply()
        reportFile(date).delete()
    }

    fun reportFile(date: LocalDate): File {
        val dir = File(context.filesDir, "bca_reports").apply { mkdirs() }
        return File(dir, "$date.jpg")
    }

    fun saveReportImage(date: LocalDate, bitmap: Bitmap) {
        FileOutputStream(reportFile(date)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private companion object {
        const val KEY = "readings"
    }
}
