package com.fitfolio.app.gym

import java.time.LocalDate

enum class SessionType(val title: String, val muscles: List<String>) {
    LOWER_STRENGTH("Lower: Strength", listOf("Quads", "Glutes", "Calves", "Core")),
    UPPER_STRENGTH("Upper: Strength", listOf("Chest", "Back", "Shoulders", "Triceps")),
    ENDURANCE("Endurance", listOf("Heart and lungs", "Legs (light)", "Mobility")),
    LOWER_POWER("Lower: Power", listOf("Hamstrings", "Glutes", "Quads", "Calves")),
    UPPER_MUSCLE("Upper: Muscle", listOf("Back", "Shoulders", "Biceps", "Triceps", "Chest")),
    CONDITIONING("Conditioning", listOf("Full body", "Heart and lungs", "Core"))
}

enum class BlockFocus(val title: String) {
    MUSCLE("Build muscle"),
    STRENGTH("Build strength"),
    POWER_ENDURANCE("Power and endurance")
}

data class BlockInfo(
    val weekNumber: Int,
    val blockNumber: Int,
    val weekInBlock: Int,
    val focus: BlockFocus,
    val isDeload: Boolean
)

enum class LogKind { WEIGHTED, BODYWEIGHT, TIMED, CHECK }

data class Exercise(
    val name: String,
    val sets: Int,
    val reps: String,
    val note: String = "",
    val log: LogKind = LogKind.WEIGHTED,
    val unit: String = "reps"
)

data class SessionPlan(
    val type: SessionType,
    val block: BlockInfo,
    val exercises: List<Exercise>
)

enum class DayKind { TRAINING, REST, DONE, SKIPPED }

data class DayStatus(
    val kind: DayKind,
    val session: SessionPlan,
    val sessionNumber: Int
)

object PlanEngine {
    const val SESSIONS_PER_WEEK = 6
    const val WEEKS_PER_BLOCK = 5 // 4 load weeks + 1 deload week
    const val MAX_WEEKS = 52

    private val rotation = listOf(
        SessionType.LOWER_STRENGTH,
        SessionType.UPPER_STRENGTH,
        SessionType.ENDURANCE,
        SessionType.LOWER_POWER,
        SessionType.UPPER_MUSCLE,
        SessionType.CONDITIONING
    )

    private val focusCycle = listOf(
        BlockFocus.MUSCLE,
        BlockFocus.STRENGTH,
        BlockFocus.POWER_ENDURANCE
    )

    /** sessionIndex is zero based: the number of sessions already completed. */
    fun blockInfo(sessionIndex: Int): BlockInfo {
        val week = (sessionIndex / SESSIONS_PER_WEEK + 1).coerceAtMost(MAX_WEEKS)
        val blockIdx = (week - 1) / WEEKS_PER_BLOCK
        val weekInBlock = (week - 1) % WEEKS_PER_BLOCK + 1
        return BlockInfo(
            weekNumber = week,
            blockNumber = blockIdx + 1,
            weekInBlock = weekInBlock,
            focus = focusCycle[blockIdx % focusCycle.size],
            isDeload = weekInBlock == WEEKS_PER_BLOCK
        )
    }

    fun sessionTypeFor(sessionIndex: Int): SessionType = rotation[sessionIndex % SESSIONS_PER_WEEK]

    fun sessionFor(sessionIndex: Int): SessionPlan {
        val type = sessionTypeFor(sessionIndex)
        val block = blockInfo(sessionIndex)
        return SessionPlan(type, block, exercisesFor(type, block))
    }

    private data class Scheme(val sets: Int, val reps: String)

    private fun scheme(focus: BlockFocus, kind: Kind, deload: Boolean, legBoost: Boolean): Scheme {
        val base = when (focus) {
            BlockFocus.MUSCLE -> when (kind) {
                Kind.MAIN -> Scheme(4, "8-10")
                Kind.ACCESSORY -> Scheme(3, "10-12")
                Kind.POWER -> Scheme(3, "5")
            }
            BlockFocus.STRENGTH -> when (kind) {
                Kind.MAIN -> Scheme(5, "3-5")
                Kind.ACCESSORY -> Scheme(3, "6-8")
                Kind.POWER -> Scheme(4, "3")
            }
            BlockFocus.POWER_ENDURANCE -> when (kind) {
                Kind.MAIN -> Scheme(4, "5-6")
                Kind.ACCESSORY -> Scheme(3, "12-15")
                Kind.POWER -> Scheme(4, "4-5")
            }
        }
        var sets = base.sets
        if (legBoost) sets += 1
        if (deload) sets = (sets / 2).coerceAtLeast(2)
        return Scheme(sets, base.reps)
    }

    private enum class Kind { MAIN, ACCESSORY, POWER }

    private fun exercisesFor(type: SessionType, block: BlockInfo): List<Exercise> {
        // Block 1 adds one set to lower-body work because legs read "Under" on the first InBody report.
        val isLower = type == SessionType.LOWER_STRENGTH || type == SessionType.LOWER_POWER
        val boost = isLower && block.blockNumber == 1
        fun ex(name: String, kind: Kind, note: String = "", log: LogKind = LogKind.WEIGHTED): Exercise {
            val s = scheme(block.focus, kind, block.isDeload, boost)
            return Exercise(name, s.sets, s.reps, note, log)
        }
        return when (type) {
            SessionType.LOWER_STRENGTH -> listOf(
                ex("Back squat", Kind.MAIN),
                ex("Romanian deadlift", Kind.ACCESSORY),
                ex("Leg press", Kind.ACCESSORY),
                ex("Walking lunge", Kind.ACCESSORY),
                ex("Standing calf raise", Kind.ACCESSORY),
                Exercise("Plank", 3, "45-60 s", log = LogKind.TIMED, unit = "sec")
            )
            SessionType.UPPER_STRENGTH -> listOf(
                ex("Barbell bench press", Kind.MAIN),
                ex("Weighted pull-up or lat pulldown", Kind.MAIN),
                ex("Overhead press", Kind.ACCESSORY),
                ex("Barbell row", Kind.ACCESSORY),
                ex("Dips", Kind.ACCESSORY)
            )
            SessionType.ENDURANCE -> listOf(
                Exercise("Zone 2 run, bike or rower", 1, "40-60 min", "Keep heart rate in zone 2, able to talk", LogKind.TIMED, "min"),
                Exercise("Mobility flow", 1, "10 min", log = LogKind.TIMED, unit = "min")
            )
            SessionType.LOWER_POWER -> listOf(
                ex("Trap bar or conventional deadlift", Kind.MAIN),
                ex("Box jump", Kind.POWER, log = LogKind.BODYWEIGHT),
                ex("Hip thrust", Kind.ACCESSORY),
                ex("Bulgarian split squat", Kind.ACCESSORY),
                ex("Hamstring curl", Kind.ACCESSORY),
                ex("Seated calf raise", Kind.ACCESSORY)
            )
            SessionType.UPPER_MUSCLE -> listOf(
                ex("Incline dumbbell press", Kind.MAIN),
                ex("Seated cable row", Kind.MAIN),
                ex("Lateral raise", Kind.ACCESSORY),
                ex("Face pull", Kind.ACCESSORY),
                ex("Barbell or dumbbell curl", Kind.ACCESSORY),
                ex("Triceps rope pushdown", Kind.ACCESSORY)
            )
            SessionType.CONDITIONING -> listOf(
                Exercise("Intervals: sprint or bike", if (block.isDeload) 4 else 8, "30 s hard, 90 s easy", log = LogKind.CHECK),
                Exercise("Farmer carry", 4, "30-40 m"),
                Exercise("Sled push or kettlebell swing", 4, "20 m or 15 reps"),
                Exercise("Hanging knee raise", 3, "12-15", log = LogKind.BODYWEIGHT)
            )
        }
    }

    /**
     * Decides what today is, from the completion log.
     * completions: date to 1-based session number completed that day.
     * skippedToday: user answered "no" today.
     */
    fun statusFor(today: LocalDate, completions: Map<LocalDate, Int>, skippedToday: Boolean): DayStatus {
        val done = completions.size
        val doneToday = completions.containsKey(today)
        if (doneToday) {
            val idx = (completions.getValue(today) - 1).coerceAtLeast(0)
            return DayStatus(DayKind.DONE, sessionFor(idx), idx + 1)
        }
        val next = sessionFor(done)
        if (isRestDay(today, completions)) {
            return DayStatus(DayKind.REST, next, done + 1)
        }
        val kind = if (skippedToday) DayKind.SKIPPED else DayKind.TRAINING
        return DayStatus(kind, next, done + 1)
    }

    /** The day after a 6th session of a week is a rest day. */
    fun isRestDay(day: LocalDate, completions: Map<LocalDate, Int>): Boolean {
        if (completions.containsKey(day)) return false
        val prev = completions[day.minusDays(1)] ?: return false
        return prev % SESSIONS_PER_WEEK == 0
    }

    /** Consecutive days that were either trained or a scheduled rest day, ending today or yesterday. */
    fun streak(today: LocalDate, completions: Map<LocalDate, Int>): Int {
        var day = today
        if (!completions.containsKey(day) && !isRestDay(day, completions)) day = day.minusDays(1)
        var count = 0
        while (completions.containsKey(day) || isRestDay(day, completions)) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}


