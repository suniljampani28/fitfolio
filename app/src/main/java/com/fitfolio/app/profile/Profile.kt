package com.fitfolio.app.profile

import android.content.Context

enum class Experience(val label: String) { BEGINNER("Beginner"), INTERMEDIATE("Intermediate"), ADVANCED("Advanced") }

enum class Goal(val label: String, val description: String) {
    ATHLETIC("Athletic", "Strength, muscle and endurance together"),
    MUSCLE("Build muscle", "More size, moderate reps"),
    STRENGTH("Get stronger", "Heavier weights, lower reps"),
    FAT_LOSS("Lose fat", "Keep muscle, more conditioning")
}

enum class WeakArea(val label: String) { NONE("None"), LEGS("Legs"), UPPER("Upper body") }

/** What the plan is built from. */
data class PlanConfig(
    val daysPerWeek: Int,
    val goal: Goal,
    val experience: Experience,
    val weakArea: WeakArea
) {
    init {
        require(daysPerWeek in 3..6) { "daysPerWeek must be 3 to 6" }
    }
}

data class Profile(
    val name: String,
    val age: Int?,
    val heightCm: Double?,
    val plan: PlanConfig
)

class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)

    fun load(): Profile? {
        val name = prefs.getString("name", null) ?: return null
        return Profile(
            name = name,
            age = prefs.getInt("age", -1).takeIf { it > 0 },
            heightCm = prefs.getFloat("height", -1f).takeIf { it > 0 }?.toDouble(),
            plan = PlanConfig(
                daysPerWeek = prefs.getInt("days", 6).coerceIn(3, 6),
                goal = enumOr(prefs.getString("goal", null), Goal.ATHLETIC),
                experience = enumOr(prefs.getString("experience", null), Experience.INTERMEDIATE),
                weakArea = enumOr(prefs.getString("weak", null), WeakArea.NONE)
            )
        )
    }

    fun save(p: Profile) {
        prefs.edit()
            .putString("name", p.name.trim())
            .putInt("age", p.age ?: -1)
            .putFloat("height", p.heightCm?.toFloat() ?: -1f)
            .putInt("days", p.plan.daysPerWeek)
            .putString("goal", p.plan.goal.name)
            .putString("experience", p.plan.experience.name)
            .putString("weak", p.plan.weakArea.name)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
