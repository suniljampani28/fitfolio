package com.fitfolio.app.bca

import java.time.LocalDate

/** One value printed on an InBody report. scanLabels are regexes used to find it in OCR text (empty = manual only). */
enum class BcaField(
    val label: String,
    val unit: String,
    val min: Double,
    val max: Double,
    val scanLabels: List<String> = emptyList(),
    val decimals: Int = 1
) {
    SCORE("InBody score", "", 20.0, 100.0, listOf("InBody\\s*Score"), 0),
    WEIGHT("Weight", "kg", 20.0, 250.0, listOf("Weight")),
    SMM("Skeletal muscle mass", "kg", 10.0, 80.0, listOf("Skeletal\\s*Muscle\\s*Mass", "SMM")),
    BODY_FAT_KG("Body fat mass", "kg", 2.0, 100.0, listOf("Body\\s*Fat\\s*Mass")),
    PBF("Body fat", "%", 3.0, 60.0, listOf("Percent\\s*Body\\s*Fat", "PBF")),
    BMI("BMI", "", 10.0, 50.0, listOf("BMI")),
    TBW("Total body water", "L", 15.0, 80.0, listOf("Total\\s*Body\\s*Water")),
    PROTEIN("Protein", "kg", 3.0, 30.0, listOf("Protein")),
    MINERALS("Minerals", "kg", 1.0, 10.0, listOf("Minerals"), 2),
    FFM("Fat free mass", "kg", 15.0, 120.0, listOf("Fat\\s*Free\\s*Mass")),
    VISCERAL("Visceral fat level", "", 1.0, 30.0, listOf("Visceral\\s*Fat\\s*Level"), 0),
    WHR("Waist-hip ratio", "", 0.5, 1.5, listOf("Waist[\\s-]*Hip\\s*Ratio"), 2),
    BMR("Basal metabolic rate", "kcal", 800.0, 4000.0, listOf("Basal\\s*Metabolic\\s*Rate"), 0),
    MUSCLE_PCT("Muscle", "%", 10.0, 80.0),
    LEAN_RIGHT_ARM("Lean: right arm", "%", 40.0, 250.0),
    LEAN_LEFT_ARM("Lean: left arm", "%", 40.0, 250.0),
    LEAN_TRUNK("Lean: trunk", "%", 40.0, 250.0),
    LEAN_RIGHT_LEG("Lean: right leg", "%", 40.0, 250.0),
    LEAN_LEFT_LEG("Lean: left leg", "%", 40.0, 250.0);

    fun format(v: Double): String = String.format(java.util.Locale.US, "%.${decimals}f", v)
}

data class BcaReading(val date: LocalDate, val values: Map<BcaField, Double>)

/** Fields shown as trend charts, in display order. */
val chartFields = listOf(BcaField.WEIGHT, BcaField.PBF, BcaField.MUSCLE_PCT, BcaField.SMM)

/** Fields the user enters. Muscle % is worked out from muscle mass and weight. */
val formFields = listOf(BcaField.WEIGHT, BcaField.PBF, BcaField.SMM)

fun withMusclePct(values: Map<BcaField, Double>): Map<BcaField, Double> {
    val w = values[BcaField.WEIGHT]
    val m = values[BcaField.SMM]
    return if (w != null && m != null && w > 0) values + (BcaField.MUSCLE_PCT to m / w * 100.0) else values
}
