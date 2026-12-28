package com.fitfolio.app.gym

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

data class SetLog(val weightKg: Double, val reps: Int)

data class LastLift(val weightKg: Double, val reps: Int)

/** Local storage on the phone. Small JSON values in SharedPreferences, photos in app files. */
class GymStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("gym", Context.MODE_PRIVATE)

    fun completions(): Map<LocalDate, Int> {
        val raw = prefs.getString(KEY_COMPLETIONS, null) ?: return emptyMap()
        val obj = JSONObject(raw)
        return obj.keys().asSequence().associate { LocalDate.parse(it) to obj.getInt(it) }
    }

    fun completeSession(date: LocalDate, sessionNumber: Int) {
        val obj = JSONObject(prefs.getString(KEY_COMPLETIONS, "{}") ?: "{}")
        obj.put(date.toString(), sessionNumber)
        prefs.edit().putString(KEY_COMPLETIONS, obj.toString()).apply()
    }

    /** Share of planned sets that were logged when the workout was finished. Kept for analytics. */
    fun saveCompletionStats(date: LocalDate, doneSets: Int, totalSets: Int) {
        val obj = JSONObject(prefs.getString(KEY_STATS, "{}") ?: "{}")
        obj.put(date.toString(), JSONObject().put("done", doneSets).put("total", totalSets))
        prefs.edit().putString(KEY_STATS, obj.toString()).apply()
    }

    fun completionStats(date: LocalDate): Pair<Int, Int>? {
        val o = JSONObject(prefs.getString(KEY_STATS, "{}") ?: "{}").optJSONObject(date.toString()) ?: return null
        return o.getInt("done") to o.getInt("total")
    }

    fun skippedDate(): LocalDate? = prefs.getString(KEY_SKIPPED, null)?.let { LocalDate.parse(it) }

    fun setSkipped(date: LocalDate?) {
        prefs.edit().putString(KEY_SKIPPED, date?.toString()).apply()
    }

    /** The user answered "Yes, I went" today. Kept so the question is not asked again after reopening. */
    fun checkedInToday(today: LocalDate): Boolean = prefs.getString(KEY_CHECKIN, null) == today.toString()

    fun workoutLocation(today: LocalDate): WorkoutLocation? =
        if (prefs.getString(KEY_LOCATION_DATE, null) == today.toString()) {
            prefs.getString(KEY_LOCATION, null)?.let { runCatching { WorkoutLocation.valueOf(it) }.getOrNull() }
        } else null

    fun setWorkoutLocation(today: LocalDate, location: WorkoutLocation) {
        prefs.edit()
            .putString(KEY_LOCATION_DATE, today.toString())
            .putString(KEY_LOCATION, location.name)
            .apply()
        setCheckedIn(today)
    }

    fun setCheckedIn(date: LocalDate) {
        prefs.edit().putString(KEY_CHECKIN, date.toString()).apply()
    }

    /** One-time cleanup of photos saved by earlier versions, which no longer use them. */
    fun deleteOldPhotos() {
        File(context.filesDir, "gym_photos").deleteRecursively()
    }

    /** Every logged set, by date and exercise name. */
    fun history(): Map<LocalDate, Map<String, List<SetLog>>> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyMap()
        val obj = JSONObject(raw)
        return obj.keys().asSequence().associate { date ->
            val day = obj.getJSONObject(date)
            LocalDate.parse(date) to day.keys().asSequence().associate { name ->
                val arr = day.getJSONArray(name)
                name to (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    SetLog(o.getDouble("w"), o.getInt("r"))
                }
            }
        }
    }

    fun allCompletionStats(): Map<LocalDate, Pair<Int, Int>> {
        val raw = prefs.getString(KEY_STATS, null) ?: return emptyMap()
        val obj = JSONObject(raw)
        return obj.keys().asSequence().associate {
            val o = obj.getJSONObject(it)
            LocalDate.parse(it) to (o.getInt("done") to o.getInt("total"))
        }
    }

    /** Unfinished session inputs, so switching tabs or closing the app does not lose them. */
    fun saveDraft(date: LocalDate, json: String) {
        prefs.edit().putString(KEY_DRAFT_DATE, date.toString()).putString(KEY_DRAFT, json).apply()
    }

    fun loadDraft(date: LocalDate): String? =
        if (prefs.getString(KEY_DRAFT_DATE, null) == date.toString()) prefs.getString(KEY_DRAFT, null) else null

    fun clearDraft() {
        prefs.edit().remove(KEY_DRAFT).remove(KEY_DRAFT_DATE).apply()
    }

    fun lastLift(exercise: String): LastLift? {
        val obj = JSONObject(prefs.getString(KEY_LAST_LIFTS, "{}") ?: "{}")
        val o = obj.optJSONObject(exercise) ?: return null
        return LastLift(o.getDouble("w"), o.getInt("r"))
    }

    /** Saves the logged sets for a finished session and remembers the best set per exercise. */
    fun saveSets(date: LocalDate, logs: Map<String, List<SetLog>>) {
        val history = JSONObject(prefs.getString(KEY_HISTORY, "{}") ?: "{}")
        val last = JSONObject(prefs.getString(KEY_LAST_LIFTS, "{}") ?: "{}")
        val day = JSONObject()
        for ((name, sets) in logs) {
            val arr = JSONArray()
            sets.forEach { arr.put(JSONObject().put("w", it.weightKg).put("r", it.reps)) }
            day.put(name, arr)
            sets.filter { it.reps > 0 && it.weightKg.isFinite() && it.weightKg >= 0.0 }
                .maxByOrNull { it.weightKg * (1.0 + it.reps / 30.0) }?.let {
                last.put(name, JSONObject().put("w", it.weightKg).put("r", it.reps))
            }
        }
        history.put(date.toString(), day)
        prefs.edit().putString(KEY_HISTORY, history.toString()).putString(KEY_LAST_LIFTS, last.toString()).apply()
    }

    /**
     * Removes a finished workout: its completion, logged sets and stats. "Last lift" values are rebuilt
     * from the remaining history, so suggestions do not keep numbers from a deleted day.
     */
    fun deleteDay(date: LocalDate) {
        val key = date.toString()
        val completions = JSONObject(prefs.getString(KEY_COMPLETIONS, "{}") ?: "{}").apply { remove(key) }
        val history = JSONObject(prefs.getString(KEY_HISTORY, "{}") ?: "{}").apply { remove(key) }
        val stats = JSONObject(prefs.getString(KEY_STATS, "{}") ?: "{}").apply { remove(key) }
        prefs.edit()
            .putString(KEY_COMPLETIONS, completions.toString())
            .putString(KEY_HISTORY, history.toString())
            .putString(KEY_STATS, stats.toString())
            .putString(KEY_LAST_LIFTS, lastLiftsFrom(history).toString())
            .apply()
    }

    /** Best set per exercise from the most recent day each exercise was logged. */
    private fun lastLiftsFrom(history: JSONObject): JSONObject {
        val out = JSONObject()
        val dates = history.keys().asSequence().sorted().toList()
        for (date in dates) {
            val day = history.getJSONObject(date)
            for (name in day.keys()) {
                val arr = day.getJSONArray(name)
                var best: JSONObject? = null
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    if (s.getInt("r") <= 0 || !s.getDouble("w").isFinite() || s.getDouble("w") < 0.0) continue
                    val b = best
                    val score = s.getDouble("w") * (1.0 + s.getInt("r") / 30.0)
                    val bestScore = b?.let { it.getDouble("w") * (1.0 + it.getInt("r") / 30.0) }
                    if (bestScore == null || score > bestScore) best = s
                }
                best?.let { out.put(name, JSONObject().put("w", it.getDouble("w")).put("r", it.getInt("r"))) }
            }
        }
        return out
    }

    private companion object {
        const val KEY_COMPLETIONS = "completions"
        const val KEY_SKIPPED = "skipped"
        const val KEY_HISTORY = "history"
        const val KEY_LAST_LIFTS = "last_lifts"
        const val KEY_STATS = "completion_stats"
        const val KEY_CHECKIN = "checkin_date"
        const val KEY_LOCATION = "workout_location"
        const val KEY_LOCATION_DATE = "workout_location_date"
        const val KEY_DRAFT = "draft"
        const val KEY_DRAFT_DATE = "draft_date"
    }
}

