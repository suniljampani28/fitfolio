package com.fitfolio.app.gym

import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Short form cues per exercise. General guidance, not a substitute for a coach. */
object ExerciseCues {
    private val cues: Map<String, List<String>> = mapOf(
        "Back squat" to listOf("Bar on upper back, brace your core", "Knees track over toes", "Hips just below knees, drive up"),
        "Front squat" to listOf("Elbows high, bar on front shoulders", "Stay upright", "Sit straight down"),
        "Hack squat" to listOf("Feet shoulder width on the plate", "Control the way down", "Don't lock knees at the top"),
        "Smith machine squat" to listOf("Feet slightly in front of the bar", "Brace, then sit down", "Push through mid-foot"),
        "Goblet squat" to listOf("Hold the weight at your chest", "Elbows inside knees at the bottom", "Chest up"),
        "Romanian deadlift" to listOf("Soft knees, push hips back", "Bar close to your legs", "Stop when hamstrings are stretched"),
        "Dumbbell Romanian deadlift" to listOf("Soft knees, push hips back", "Dumbbells close to legs", "Flat back throughout"),
        "Good morning" to listOf("Bar on upper back", "Hinge at the hips, flat back", "Light weight, slow tempo"),
        "Leg press" to listOf("Feet mid-platform, shoulder width", "Lower until knees near 90 degrees", "Keep lower back on the pad"),
        "Walking lunge" to listOf("Long step, upright torso", "Back knee nearly touches the floor", "Push through the front heel"),
        "Reverse lunge" to listOf("Step back, torso upright", "Front knee over the ankle", "Drive up through the front heel"),
        "Step-up" to listOf("Whole foot on the box", "Push through the top leg only", "Control the step down"),
        "Standing calf raise" to listOf("Full stretch at the bottom", "Pause at the top", "Slow on the way down"),
        "Seated calf raise" to listOf("Pads on lower thighs", "Full range of motion", "Pause at the top"),
        "Leg press calf raise" to listOf("Balls of feet on the platform edge", "Knees straight, not locked", "Full stretch each rep"),
        "Single-leg calf raise" to listOf("Hold something for balance", "Full range of motion", "Slow down"),
        "Donkey calf raise" to listOf("Hinge forward, back flat", "Full stretch", "Pause at the top"),
        "Plank" to listOf("Elbows under shoulders", "Squeeze glutes, ribs down", "Straight line head to heel"),
        "Dead bug" to listOf("Lower back pressed to the floor", "Opposite arm and leg move", "Breathe out as you extend"),
        "Ab wheel rollout" to listOf("Start on knees", "Keep hips in line, don't sag", "Roll only as far as you control"),
        "Barbell bench press" to listOf("Shoulder blades squeezed back", "Bar to lower chest", "Feet planted, press up and back"),
        "Dumbbell bench press" to listOf("Shoulder blades back", "Elbows about 45 degrees from body", "Press together at the top"),
        "Machine chest press" to listOf("Handles at mid-chest", "Shoulders down and back", "Don't lock elbows"),
        "Weighted pull-up or lat pulldown" to listOf("Pull elbows down to your sides", "Chest toward the bar", "Full stretch at the top"),
        "Lat pulldown" to listOf("Lean back slightly", "Pull bar to upper chest", "Control the way up"),
        "Assisted pull-up" to listOf("Full hang at the bottom", "Chin over the bar", "Slow lowering"),
        "Overhead press" to listOf("Squeeze glutes, ribs down", "Press bar in a straight line", "Head through at the top"),
        "Dumbbell shoulder press" to listOf("Elbows slightly in front", "Don't arch your lower back", "Press up and slightly in"),
        "Machine shoulder press" to listOf("Seat so handles are at shoulder height", "Back on the pad", "Don't lock elbows"),
        "Barbell row" to listOf("Hinge to about 45 degrees", "Pull to the lower ribs", "No jerking with the hips"),
        "Dumbbell row" to listOf("Hand and knee on the bench", "Pull elbow to the hip", "Don't twist"),
        "Chest-supported row" to listOf("Chest on the pad", "Squeeze shoulder blades", "Slow lowering"),
        "Dips" to listOf("Lean slightly forward", "Lower until shoulders are at elbow height", "Don't shrug"),
        "Close-grip bench press" to listOf("Hands shoulder width", "Elbows close to the body", "Bar to lower chest"),
        "Machine dip" to listOf("Upright torso", "Full range of motion", "Don't shrug"),
        "Trap bar or conventional deadlift" to listOf("Bar over mid-foot, flat back", "Push the floor away", "Stand tall, don't lean back"),
        "Sumo deadlift" to listOf("Wide stance, toes out", "Knees push out", "Hips close to the bar"),
        "Rack pull" to listOf("Bar just below the knees", "Flat back", "Lock out with the glutes"),
        "Box jump" to listOf("Swing arms, jump up", "Land softly, knees out", "Step down, don't jump down"),
        "Squat jump" to listOf("Quarter squat, jump high", "Land softly", "Reset each rep"),
        "Broad jump" to listOf("Swing arms, jump forward", "Land with knees bent", "Stick the landing"),
        "Hip thrust" to listOf("Upper back on the bench", "Chin tucked, ribs down", "Squeeze glutes at the top"),
        "Glute bridge" to listOf("Feet close to hips", "Drive through heels", "Squeeze glutes at the top"),
        "Cable pull-through" to listOf("Face away from the cable", "Hinge at the hips", "Squeeze glutes to stand"),
        "Bulgarian split squat" to listOf("Back foot on the bench", "Torso upright", "Front knee over the ankle"),
        "Split squat" to listOf("Long stance", "Lower straight down", "Drive through the front heel"),
        "Hamstring curl" to listOf("Knees lined up with the pivot", "Curl fully", "Slow on the way back"),
        "Nordic curl" to listOf("Anchor your ankles", "Lower as slowly as you can", "Push up with hands to reset"),
        "Stability ball curl" to listOf("Hips up throughout", "Roll ball in with heels", "Slow out"),
        "Incline dumbbell press" to listOf("Bench at about 30 degrees", "Dumbbells over upper chest", "Control the stretch"),
        "Incline machine press" to listOf("Handles at upper chest", "Shoulders back", "Slow lowering"),
        "Incline barbell press" to listOf("Bench at about 30 degrees", "Bar to upper chest", "Elbows slightly tucked"),
        "Seated cable row" to listOf("Tall chest", "Pull handle to the belly", "Squeeze shoulder blades"),
        "Machine row" to listOf("Chest on the pad", "Pull elbows back", "Slow return"),
        "T-bar row" to listOf("Flat back, hinge forward", "Pull to the chest", "No jerking"),
        "Lateral raise" to listOf("Slight bend in elbows", "Raise to shoulder height", "Lead with the elbows"),
        "Cable lateral raise" to listOf("Cable behind your body", "Raise to shoulder height", "Slow lowering"),
        "Machine lateral raise" to listOf("Pads on outer arms", "Raise to shoulder height", "Don't shrug"),
        "Face pull" to listOf("Rope at face height", "Pull to the forehead, elbows high", "Rotate hands back"),
        "Reverse pec deck" to listOf("Arms slightly bent", "Open wide", "Squeeze upper back"),
        "Band pull-apart" to listOf("Arms straight in front", "Pull band to the chest", "Squeeze shoulder blades"),
        "Barbell or dumbbell curl" to listOf("Elbows at your sides", "No swinging", "Slow on the way down"),
        "Cable curl" to listOf("Elbows fixed", "Squeeze at the top", "Slow lowering"),
        "Hammer curl" to listOf("Thumbs up grip", "Elbows at your sides", "No swinging"),
        "Triceps rope pushdown" to listOf("Elbows pinned to your sides", "Spread the rope at the bottom", "Slow return"),
        "Overhead triceps extension" to listOf("Elbows point forward", "Full stretch behind the head", "Don't flare elbows"),
        "Skull crusher" to listOf("Lower to the forehead", "Elbows stay still", "Light weight, controlled"),
        "Hanging knee raise" to listOf("Dead hang, no swinging", "Curl knees to the chest", "Lower slowly"),
        "Cable crunch" to listOf("Kneel facing the cable", "Curl ribs to hips", "Don't pull with the arms"),
        "Captain's chair leg raise" to listOf("Back on the pad", "Raise knees to the chest", "Lower slowly"),
        "Farmer carry" to listOf("Heavy weights at your sides", "Tall posture", "Short quick steps"),
        "Suitcase carry" to listOf("Weight in one hand", "Don't lean to the side", "Switch hands each set"),
        "Sled push or kettlebell swing" to listOf("Sled: low body, drive with legs", "Swing: hinge, snap the hips", "Arms relaxed"),
        "Kettlebell swing" to listOf("Hinge, don't squat", "Snap hips forward", "Bell floats to chest height"),
        "Sled push" to listOf("Arms straight, body low", "Drive with the legs", "Short powerful steps"),
        "Zone 2 run, bike or rower" to listOf("Easy pace, you can still talk", "Heart rate about 60 to 70% of max", "Keep it steady"),
        "Mobility flow" to listOf("Hips, ankles, thoracic spine", "Slow and controlled", "Breathe through each position"),
        "Intervals: sprint or bike" to listOf("Warm up first", "30 seconds hard", "90 seconds easy to recover")
    )

    fun forExercise(name: String): List<String> = cues[name] ?: emptyList()
}

/** Plain-text summary of a finished workout, for sharing. */
object WorkoutText {
    private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

    fun summary(date: LocalDate, sessionTitle: String?, sets: Map<String, List<SetLog>>, done: Int?, total: Int?): String = buildString {
        append("Fitfolio workout, ").append(date.format(dateFmt))
        if (sessionTitle != null) append(": ").append(sessionTitle)
        append('\n')
        if (done != null && total != null && total > 0) {
            append("$done of $total sets (${done * 100 / total}%)\n")
        }
        val volume = sets.values.sumOf { list -> list.sumOf { it.weightKg * it.reps } }
        if (volume > 0) append("Volume: ${volume.toInt()} kg\n")
        append('\n')
        for ((name, list) in sets) {
            append(name).append(": ")
            append(list.joinToString(", ") { s -> if (s.weightKg > 0) "${fmt(s.weightKg)}x${s.reps}" else "${s.reps}" })
            append('\n')
        }
    }.trimEnd()

    fun share(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, "Share workout"))
    }

    private fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
}
