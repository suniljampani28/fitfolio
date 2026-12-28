package com.fitfolio.app.analytics

import com.fitfolio.app.gym.ExerciseInfo
import com.fitfolio.app.gym.PlanEngine
import com.fitfolio.app.gym.SetLog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

typealias History = Map<LocalDate, Map<String, List<SetLog>>>

enum class DayMark { TRAINED, REST, MISSED, NONE }

data class PersonalRecord(val exercise: String, val weightKg: Double, val reps: Int, val date: LocalDate)

data class WeekBar(val weekStart: LocalDate, val value: Double)

object Analytics {
    fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Logged sets per muscle in the week that contains [anyDayInWeek]. Exercises with no muscle are skipped. */
    fun setsByMuscle(history: History, anyDayInWeek: LocalDate): Map<String, Int> {
        val start = weekStart(anyDayInWeek)
        val end = start.plusDays(6)
        val out = LinkedHashMap<String, Int>()
        ExerciseInfo.weeklyTargets.keys.forEach { out[it] = 0 }
        for ((date, day) in history) {
            if (date < start || date > end) continue
            for ((name, sets) in day) {
                val muscle = ExerciseInfo.muscleOf(name) ?: continue
                if (muscle in out) out[muscle] = out.getValue(muscle) + sets.size
            }
        }
        return out
    }

    /** Total kg lifted (weight x reps) per week for the last [weeks] weeks, oldest first. */
    fun weeklyVolume(history: History, today: LocalDate, weeks: Int): List<WeekBar> {
        val thisWeek = weekStart(today)
        return (weeks - 1 downTo 0).map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            val total = history.filterKeys { it >= start && it <= start.plusDays(6) }
                .values.sumOf { day -> day.values.sumOf { sets -> sets.sumOf { it.weightKg * it.reps } } }
            WeekBar(start, total)
        }
    }

    /** Average completion percent of the workouts finished in each week, oldest first. 0 when none. */
    fun weeklyCompletion(stats: Map<LocalDate, Pair<Int, Int>>, today: LocalDate, weeks: Int): List<WeekBar> {
        val thisWeek = weekStart(today)
        return (weeks - 1 downTo 0).map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            val pcts = stats.filterKeys { it >= start && it <= start.plusDays(6) }
                .values.filter { it.second > 0 }.map { it.first * 100.0 / it.second }
            WeekBar(start, if (pcts.isEmpty()) 0.0 else pcts.average())
        }
    }

    fun overallCompletion(stats: Map<LocalDate, Pair<Int, Int>>): Double {
        val pcts = stats.values.filter { it.second > 0 }.map { it.first * 100.0 / it.second }
        return if (pcts.isEmpty()) 0.0 else pcts.average()
    }

    /** Best set per exercise by estimated one-rep max (Epley). Only sets with a weight count. */
    fun personalRecords(history: History): List<PersonalRecord> {
        val best = HashMap<String, Pair<Double, PersonalRecord>>()
        for ((date, day) in history) {
            for ((name, sets) in day) {
                for (s in sets) {
                    if (s.weightKg <= 0.0 || s.reps <= 0) continue
                    val e1rm = s.weightKg * (1 + s.reps / 30.0)
                    val cur = best[name]
                    if (cur == null || e1rm > cur.first) {
                        best[name] = e1rm to PersonalRecord(name, s.weightKg, s.reps, date)
                    }
                }
            }
        }
        return best.values.map { it.second }.sortedByDescending { it.weightKg * (1 + it.reps / 30.0) }
    }

    fun longestStreak(completions: Map<LocalDate, Int>, engine: PlanEngine): Int {
        if (completions.isEmpty()) return 0
        var day = completions.keys.min()
        val last = completions.keys.max().plusDays(1)
        var run = 0
        var best = 0
        while (!day.isAfter(last)) {
            if (completions.containsKey(day) || engine.isRestDay(day, completions)) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
            day = day.plusDays(1)
        }
        return best
    }

    fun markFor(day: LocalDate, today: LocalDate, completions: Map<LocalDate, Int>, engine: PlanEngine): DayMark {
        if (completions.containsKey(day)) return DayMark.TRAINED
        if (day.isAfter(today)) return DayMark.NONE
        if (engine.isRestDay(day, completions)) return DayMark.REST
        val first = completions.keys.minOrNull() ?: return DayMark.NONE
        return if (day.isBefore(first) || day == today) DayMark.NONE else DayMark.MISSED
    }
}
