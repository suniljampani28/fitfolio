package com.fitfolio.app.gym

import com.fitfolio.app.profile.Experience
import com.fitfolio.app.profile.Goal
import com.fitfolio.app.profile.PlanConfig
import com.fitfolio.app.profile.WeakArea
import java.time.LocalDate

enum class SessionType(val title: String, val muscles: List<String>, val isLower: Boolean = false, val isUpper: Boolean = false) {
    LOWER_STRENGTH("Lower: Strength", listOf("Quads", "Glutes", "Calves", "Core"), isLower = true),
    UPPER_STRENGTH("Upper: Strength", listOf("Chest", "Back", "Shoulders", "Triceps"), isUpper = true),
    ENDURANCE("Endurance", listOf("Heart and lungs", "Legs (light)", "Mobility")),
    LOWER_POWER("Lower: Power", listOf("Hamstrings", "Glutes", "Quads", "Calves"), isLower = true),
    UPPER_MUSCLE("Upper: Muscle", listOf("Back", "Shoulders", "Biceps", "Triceps", "Chest"), isUpper = true),
    CONDITIONING("Conditioning", listOf("Full body", "Heart and lungs", "Core")),
    FULL_BODY_A("Full body A", listOf("Quads", "Chest", "Back", "Core")),
    FULL_BODY_B("Full body B", listOf("Hamstrings", "Shoulders", "Back", "Glutes")),
    FULL_BODY_C("Full body C", listOf("Quads", "Chest", "Arms", "Heart and lungs"))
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

/** Builds the year plan from a [PlanConfig] and decides what each day is from the completion log. */
class PlanEngine(private val config: PlanConfig) {
    private val days = config.daysPerWeek

    private val rotation: List<SessionType> = when (days) {
        6 -> listOf(
            SessionType.LOWER_STRENGTH, SessionType.UPPER_STRENGTH, SessionType.ENDURANCE,
            SessionType.LOWER_POWER, SessionType.UPPER_MUSCLE, SessionType.CONDITIONING
        )
        5 -> listOf(
            SessionType.LOWER_STRENGTH, SessionType.UPPER_STRENGTH,
            if (config.goal == Goal.MUSCLE || config.goal == Goal.STRENGTH) SessionType.FULL_BODY_C else SessionType.CONDITIONING,
            SessionType.LOWER_POWER, SessionType.UPPER_MUSCLE
        )
        4 -> listOf(SessionType.LOWER_STRENGTH, SessionType.UPPER_STRENGTH, SessionType.LOWER_POWER, SessionType.UPPER_MUSCLE)
        else -> listOf(SessionType.FULL_BODY_A, SessionType.FULL_BODY_B, SessionType.FULL_BODY_C)
    }

    /** Rest days after each session of the week. Each pattern adds up to 7 days. */
    private val restAfter: IntArray = when (days) {
        6 -> intArrayOf(0, 0, 0, 0, 0, 1)
        5 -> intArrayOf(0, 1, 0, 0, 1)
        4 -> intArrayOf(0, 1, 0, 2)
        else -> intArrayOf(1, 1, 2)
    }

    private val focusCycle: List<BlockFocus> = when (config.goal) {
        Goal.ATHLETIC -> listOf(BlockFocus.MUSCLE, BlockFocus.STRENGTH, BlockFocus.POWER_ENDURANCE)
        Goal.MUSCLE -> listOf(BlockFocus.MUSCLE, BlockFocus.MUSCLE, BlockFocus.STRENGTH)
        Goal.STRENGTH -> listOf(BlockFocus.STRENGTH, BlockFocus.MUSCLE, BlockFocus.STRENGTH)
        Goal.FAT_LOSS -> listOf(BlockFocus.MUSCLE, BlockFocus.POWER_ENDURANCE, BlockFocus.MUSCLE)
    }

    /** sessionIndex is zero based: the number of sessions already completed. */
    fun blockInfo(sessionIndex: Int): BlockInfo {
        val week = (sessionIndex / days + 1).coerceAtMost(MAX_WEEKS)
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

    fun sessionTypeFor(sessionIndex: Int): SessionType = rotation[sessionIndex % days]

    fun sessionFor(sessionIndex: Int): SessionPlan {
        val type = sessionTypeFor(sessionIndex)
        val block = blockInfo(sessionIndex)
        return SessionPlan(type, block, exercisesFor(type, block))
    }

    private data class Scheme(val sets: Int, val reps: String)

    private enum class Kind { MAIN, ACCESSORY, POWER }

    private fun scheme(focus: BlockFocus, kind: Kind, deload: Boolean, boost: Boolean): Scheme {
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
        when (config.experience) {
            Experience.BEGINNER -> sets -= 1
            Experience.INTERMEDIATE -> Unit
            Experience.ADVANCED -> if (kind == Kind.MAIN) sets += 1
        }
        if (boost) sets += 1
        if (deload) sets /= 2
        return Scheme(sets.coerceAtLeast(2), base.reps)
    }

    private fun exercisesFor(type: SessionType, block: BlockInfo): List<Exercise> {
        // The first block adds a set to the user's weak area.
        val boost = block.blockNumber == 1 && when (config.weakArea) {
            WeakArea.LEGS -> type.isLower
            WeakArea.UPPER -> type.isUpper
            WeakArea.NONE -> false
        }
        fun ex(name: String, kind: Kind, note: String = "", log: LogKind = LogKind.WEIGHTED): Exercise {
            val s = scheme(block.focus, kind, block.isDeload, boost)
            return Exercise(name, s.sets, s.reps, note, log)
        }
        val plank = Exercise("Plank", 3, "45-60 s", log = LogKind.TIMED, unit = "sec")
        val intervals = Exercise("Intervals: sprint or bike", if (block.isDeload) 4 else 8, "30 s hard, 90 s easy", log = LogKind.CHECK)
        return when (type) {
            SessionType.LOWER_STRENGTH -> listOf(
                ex("Back squat", Kind.MAIN),
                ex("Romanian deadlift", Kind.ACCESSORY),
                ex("Leg press", Kind.ACCESSORY),
                ex("Walking lunge", Kind.ACCESSORY),
                ex("Standing calf raise", Kind.ACCESSORY),
                plank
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
                intervals,
                Exercise("Farmer carry", 4, "30-40 m"),
                Exercise("Sled push or kettlebell swing", 4, "20 m or 15 reps"),
                Exercise("Hanging knee raise", 3, "12-15", log = LogKind.BODYWEIGHT)
            )
            SessionType.FULL_BODY_A -> listOf(
                ex("Back squat", Kind.MAIN),
                ex("Barbell bench press", Kind.MAIN),
                ex("Barbell row", Kind.ACCESSORY),
                ex("Standing calf raise", Kind.ACCESSORY),
                plank
            )
            SessionType.FULL_BODY_B -> listOf(
                ex("Trap bar or conventional deadlift", Kind.MAIN),
                ex("Overhead press", Kind.MAIN),
                ex("Weighted pull-up or lat pulldown", Kind.ACCESSORY),
                ex("Hip thrust", Kind.ACCESSORY),
                Exercise("Hanging knee raise", 3, "12-15", log = LogKind.BODYWEIGHT)
            )
            SessionType.FULL_BODY_C -> buildList {
                add(ex("Leg press", Kind.MAIN))
                add(ex("Incline dumbbell press", Kind.MAIN))
                add(ex("Seated cable row", Kind.ACCESSORY))
                add(ex("Barbell or dumbbell curl", Kind.ACCESSORY))
                add(ex("Triceps rope pushdown", Kind.ACCESSORY))
                if (config.goal == Goal.FAT_LOSS || config.goal == Goal.ATHLETIC) add(intervals)
            }
        }
    }

    /**
     * Decides what today is, from the completion log.
     * completions: date to 1-based session number completed that day.
     * skippedToday: user answered "no" today.
     */
    fun statusFor(today: LocalDate, completions: Map<LocalDate, Int>, skippedToday: Boolean): DayStatus {
        val done = completions.size
        if (completions.containsKey(today)) {
            val idx = (completions.getValue(today) - 1).coerceAtLeast(0)
            return DayStatus(DayKind.DONE, sessionFor(idx), idx + 1)
        }
        val next = sessionFor(done)
        if (isRestDay(today, completions)) return DayStatus(DayKind.REST, next, done + 1)
        val kind = if (skippedToday) DayKind.SKIPPED else DayKind.TRAINING
        return DayStatus(kind, next, done + 1)
    }

    /** A rest day falls within the planned rest after the most recent session. */
    fun isRestDay(day: LocalDate, completions: Map<LocalDate, Int>): Boolean {
        if (completions.containsKey(day)) return false
        for (back in 1..MAX_REST) {
            val n = completions[day.minusDays(back.toLong())] ?: continue
            return back <= restAfter[(n - 1).mod(days)]
        }
        return false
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

    companion object {
        const val WEEKS_PER_BLOCK = 5 // 4 load weeks + 1 deload week
        const val MAX_WEEKS = 52
        private const val MAX_REST = 2

        /** Used before onboarding finishes. */
        val DEFAULT_CONFIG = PlanConfig(6, Goal.ATHLETIC, Experience.INTERMEDIATE, WeakArea.NONE)

        fun forProfile(profile: com.fitfolio.app.profile.Profile?): PlanEngine =
            PlanEngine(profile?.plan ?: DEFAULT_CONFIG)
    }
}
