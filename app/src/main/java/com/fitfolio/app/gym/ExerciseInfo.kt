package com.fitfolio.app.gym

/** Primary muscle and swap options for each exercise. Used by analytics and the swap button. */
object ExerciseInfo {
    /** Weekly set targets per muscle (general guidance for muscle growth, about 8 to 12 hard sets). */
    val weeklyTargets: LinkedHashMap<String, Int> = linkedMapOf(
        "Quads" to 10, "Hamstrings" to 8, "Glutes" to 8, "Calves" to 8,
        "Chest" to 10, "Back" to 12, "Shoulders" to 8,
        "Biceps" to 6, "Triceps" to 8, "Core" to 6
    )

    private class Entry(val muscle: String, val alternatives: List<String>)

    private val table: Map<String, Entry> = mapOf(
        "Back squat" to Entry("Quads", listOf("Front squat", "Hack squat", "Smith machine squat")),
        "Romanian deadlift" to Entry("Hamstrings", listOf("Good morning", "Dumbbell Romanian deadlift")),
        "Leg press" to Entry("Quads", listOf("Hack squat", "Goblet squat")),
        "Walking lunge" to Entry("Quads", listOf("Reverse lunge", "Step-up")),
        "Standing calf raise" to Entry("Calves", listOf("Leg press calf raise", "Single-leg calf raise")),
        "Plank" to Entry("Core", listOf("Dead bug", "Ab wheel rollout")),
        "Barbell bench press" to Entry("Chest", listOf("Dumbbell bench press", "Machine chest press")),
        "Weighted pull-up or lat pulldown" to Entry("Back", listOf("Lat pulldown", "Assisted pull-up")),
        "Overhead press" to Entry("Shoulders", listOf("Dumbbell shoulder press", "Machine shoulder press")),
        "Barbell row" to Entry("Back", listOf("Dumbbell row", "Chest-supported row")),
        "Dips" to Entry("Triceps", listOf("Close-grip bench press", "Machine dip")),
        "Trap bar or conventional deadlift" to Entry("Hamstrings", listOf("Sumo deadlift", "Rack pull")),
        "Box jump" to Entry("Quads", listOf("Squat jump", "Broad jump")),
        "Hip thrust" to Entry("Glutes", listOf("Glute bridge", "Cable pull-through")),
        "Bulgarian split squat" to Entry("Quads", listOf("Split squat", "Reverse lunge")),
        "Hamstring curl" to Entry("Hamstrings", listOf("Nordic curl", "Stability ball curl")),
        "Seated calf raise" to Entry("Calves", listOf("Standing calf raise", "Donkey calf raise")),
        "Incline dumbbell press" to Entry("Chest", listOf("Incline machine press", "Incline barbell press")),
        "Seated cable row" to Entry("Back", listOf("Machine row", "T-bar row")),
        "Lateral raise" to Entry("Shoulders", listOf("Cable lateral raise", "Machine lateral raise")),
        "Face pull" to Entry("Shoulders", listOf("Reverse pec deck", "Band pull-apart")),
        "Barbell or dumbbell curl" to Entry("Biceps", listOf("Cable curl", "Hammer curl")),
        "Triceps rope pushdown" to Entry("Triceps", listOf("Overhead triceps extension", "Skull crusher")),
        "Hanging knee raise" to Entry("Core", listOf("Cable crunch", "Captain's chair leg raise")),
        "Farmer carry" to Entry("Core", listOf("Suitcase carry")),
        "Sled push or kettlebell swing" to Entry("Glutes", listOf("Kettlebell swing", "Sled push"))
    )

    private val muscleByName: Map<String, String> = buildMap {
        for ((name, e) in table) {
            put(name, e.muscle)
            e.alternatives.forEach { putIfAbsent(it, e.muscle) }
        }
    }

    fun muscleOf(exercise: String): String? = muscleByName[exercise]

    fun alternativesOf(exercise: String): List<String> = table[exercise]?.alternatives ?: emptyList()

    /** Top of a rep range such as "8-10" gives 10, "5" gives 5, "45-60 s" gives 60. */
    fun topReps(range: String): Int? =
        Regex("\\d+").findAll(range).lastOrNull()?.value?.toIntOrNull()

    /**
     * Suggested next weight. When every logged rep hit the top of the range last time, add 2.5 kg
     * (5 kg for lifts of 60 kg and up), otherwise repeat the last weight.
     */
    fun suggestedWeight(last: LastLift?, repRange: String): Double? {
        if (last == null || last.weightKg <= 0.0) return null
        val top = topReps(repRange) ?: return last.weightKg
        val step = if (last.weightKg >= 60.0) 5.0 else 2.5
        return if (last.reps >= top) last.weightKg + step else last.weightKg
    }
}
