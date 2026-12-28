package com.fitfolio.app.gym

enum class WorkoutLocation { GYM, HOME }

/**
 * Converts the planned gym session into a no-equipment, bodyweight-only session.
 * Session structure and muscle-group intent are retained while exercise choices change.
 */
object HomeWorkoutAdapter {
    private val substitutions = mapOf(
        "Back squat" to Exercise("Bodyweight squat", 3, "15-20", "Controlled tempo; pause at the bottom", LogKind.BODYWEIGHT),
        "Romanian deadlift" to Exercise("Single-leg hip hinge", 3, "10-12 each side", "Bodyweight balance and hip hinge", LogKind.BODYWEIGHT),
        "Leg press" to Exercise("Reverse lunge", 3, "10-12 each side", "Bodyweight only", LogKind.BODYWEIGHT),
        "Walking lunge" to Exercise("Alternating reverse lunge", 3, "12 each side", "Bodyweight only", LogKind.BODYWEIGHT),
        "Standing calf raise" to Exercise("Single-leg calf raise", 3, "15-20 each side", "Use a controlled full range", LogKind.BODYWEIGHT),
        "Plank" to Exercise("Plank", 3, "30-60 s", log = LogKind.TIMED, unit = "sec"),
        "Barbell bench press" to Exercise("Push-up", 4, "8-15", "Use knee push-ups if needed", LogKind.BODYWEIGHT),
        "Weighted pull-up or lat pulldown" to Exercise("Prone W raise", 3, "12-15", "Squeeze shoulder blades; no equipment", LogKind.BODYWEIGHT),
        "Overhead press" to Exercise("Pike push-up", 3, "6-12", "Keep hips high; scale with a smaller range", LogKind.BODYWEIGHT),
        "Barbell row" to Exercise("Prone Y-T-W raise", 3, "8 each position", "Lift arms with control", LogKind.BODYWEIGHT),
        "Dips" to Exercise("Close-grip push-up", 3, "8-12", "Keep elbows close to your sides", LogKind.BODYWEIGHT),
        "Trap bar or conventional deadlift" to Exercise("Single-leg glute bridge", 3, "12 each side", "Keep hips level", LogKind.BODYWEIGHT),
        "Box jump" to Exercise("Squat jump", 3, "5-8", "Land softly; use regular squats if impact is unsuitable", LogKind.BODYWEIGHT),
        "Hip thrust" to Exercise("Glute bridge", 3, "15-20", "Pause and squeeze at the top", LogKind.BODYWEIGHT),
        "Bulgarian split squat" to Exercise("Split squat", 3, "10-12 each side", "No bench or support required", LogKind.BODYWEIGHT),
        "Hamstring curl" to Exercise("Hamstring walkout", 3, "8-12", "Walk heels out and back from a glute bridge", LogKind.BODYWEIGHT),
        "Seated calf raise" to Exercise("Bent-knee calf raise", 3, "15-20", "Bodyweight only", LogKind.BODYWEIGHT),
        "Incline dumbbell press" to Exercise("Decline push-up", 3, "8-12", "If too difficult, use regular push-ups", LogKind.BODYWEIGHT),
        "Seated cable row" to Exercise("Reverse snow angel", 3, "12-15", "Keep chest lightly lifted", LogKind.BODYWEIGHT),
        "Lateral raise" to Exercise("Prone T raise", 3, "12-15", "Raise arms out to the sides without weights", LogKind.BODYWEIGHT),
        "Face pull" to Exercise("Prone W raise", 3, "12-15", "Squeeze upper back", LogKind.BODYWEIGHT),
        "Barbell or dumbbell curl" to Exercise("Self-resisted biceps curl", 3, "10-12 each arm", "Use the opposite hand for resistance", LogKind.BODYWEIGHT),
        "Triceps rope pushdown" to Exercise("Diamond push-up", 3, "6-12", "Use knee variation if needed", LogKind.BODYWEIGHT),
        "Hanging knee raise" to Exercise("Reverse crunch", 3, "12-15", log = LogKind.BODYWEIGHT),
        "Farmer carry" to Exercise("Bear crawl", 4, "20-30 steps", "Move slowly with a stable trunk", LogKind.BODYWEIGHT),
        "Sled push or kettlebell swing" to Exercise("Mountain climber", 4, "30-40 s", log = LogKind.TIMED, unit = "sec"),
        "Intervals: sprint or bike" to Exercise("High-knee intervals", 8, "30 s hard, 90 s easy", log = LogKind.TIMED, unit = "sec"),
        "Zone 2 run, bike or rower" to Exercise("Brisk walk or easy jog", 1, "40-60 min", "Keep a conversational pace", LogKind.TIMED, "min"),
        "Mobility flow" to Exercise("Bodyweight mobility flow", 1, "10 min", log = LogKind.TIMED, unit = "min")
    )

    fun adapt(session: SessionPlan): SessionPlan = session.copy(
        exercises = session.exercises.map { planned ->
            substitutions[planned.name] ?: planned.copy(
                note = listOf(planned.note, "Bodyweight only; no equipment").filter { it.isNotBlank() }.joinToString(" | "),
                log = LogKind.BODYWEIGHT
            )
        }
    )
}
