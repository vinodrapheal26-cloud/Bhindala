package com.example.util

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class DailyHealthPlan(
    val heightCm: Double,
    val weightKg: Double,
    val age: Long,
    val gender: String = "UNSPECIFIED",
    val bmi: Double,
    val bmiCategoryEn: String,
    val bmiCategoryHi: String,
    val healthyWeightMinKg: Int,
    val healthyWeightMaxKg: Int,
    val recommendedWaterMl: Long,
    val recommendedWaterGlasses: Int,
    val recommendedProteinG: Long,
    val recommendedMilkMl: Long,
    val recommendedCalories: Int,
    val recommendedSleepHours: String,
    val recommendedExerciseMin: Int,
    val recommendedSteps: Int,
    val dietTipEn: String,
    val dietTipHi: String,
    val waterTipEn: String,
    val waterTipHi: String,
    val proteinTipEn: String,
    val proteinTipHi: String,
    val milkTipEn: String,
    val milkTipHi: String,
    val sleepTipEn: String,
    val sleepTipHi: String,
    val exerciseTipEn: String,
    val exerciseTipHi: String,
    val genderTipEn: String = "",
    val genderTipHi: String = ""
) {
    val bmiFormatted: String
        get() = String.format(Locale.US, "%.1f", bmi)
}

object HealthRecommendationEngine {

    fun calculate(
        heightCm: Double,
        weightKg: Double,
        age: Long,
        gender: String = "UNSPECIFIED"
    ): DailyHealthPlan {
        val safeHeight = heightCm.coerceIn(50.0, 260.0)
        val safeWeight = weightKg.coerceIn(15.0, 300.0)
        val safeAge = age.coerceIn(5L, 120L)
        val normGender = when (gender.trim().uppercase()) {
            "MALE" -> "MALE"
            "FEMALE" -> "FEMALE"
            else -> "UNSPECIFIED"
        }

        val hMeters = safeHeight / 100.0
        val bmi = safeWeight / (hMeters * hMeters)

        val healthyMin = (18.5 * hMeters * hMeters).roundToInt().coerceAtLeast(25)
        val healthyMax = (24.9 * hMeters * hMeters).roundToInt().coerceAtLeast(healthyMin + 5)

        // Daily Water: Male ~36 ml/kg, Female ~33 ml/kg, Unspecified ~35 ml/kg
        val waterFactor = when (normGender) {
            "MALE" -> 36.5
            "FEMALE" -> 33.5
            else -> 35.0
        }
        val rawWater = (safeWeight * waterFactor).coerceIn(1500.0, 4500.0)
        val waterMl = ((rawWater / 50.0).roundToLong() * 50L).coerceIn(1500L, 4500L)
        val waterGlasses = (waterMl / 250L).toInt().coerceAtLeast(6)

        // Daily Protein: adjusts slightly for Male vs Female lean-mass needs + BMI
        val baseProteinFactor = when {
            bmi < 18.5 -> 1.15
            bmi >= 25.0 -> 1.05
            else -> 1.0
        }
        val genderProteinDelta = when (normGender) {
            "MALE" -> 0.08
            "FEMALE" -> -0.05
            else -> 0.0
        }
        val proteinG = (safeWeight * (baseProteinFactor + genderProteinDelta)).roundToLong().coerceIn(35L, 165L)

        // Daily Milk / Calcium guidance (higher calcium emphasis for Female)
        val milkMl = when {
            safeAge < 18L || bmi < 18.5 -> 350L
            normGender == "FEMALE" && bmi < 25.0 -> 300L
            bmi >= 25.0 -> 200L
            else -> 250L
        }

        // Daily Calorie estimate: Mifflin-St Jeor (+5 Male, -161 Female, -78 Neutral) * 1.375
        val bmrOffset = when (normGender) {
            "MALE" -> 5.0
            "FEMALE" -> -161.0
            else -> -78.0
        }
        val bmr = (10.0 * safeWeight) + (6.25 * safeHeight) - (5.0 * safeAge) + bmrOffset
        val maintenance = (bmr * 1.375).roundToInt().coerceIn(1200, 3500)
        val calories = when {
            bmi < 18.5 -> (maintenance + 300).coerceAtMost(3600)
            bmi >= 30.0 -> (maintenance - 400).coerceAtLeast(1250)
            bmi >= 25.0 -> (maintenance - 300).coerceAtLeast(1300)
            else -> maintenance
        }

        // Daily Sleep recommendation by age
        val sleepHours = when {
            safeAge < 18L -> "8.5 – 9.5 hrs"
            safeAge >= 65L -> "7 – 8 hrs"
            else -> "7.5 – 8 hrs"
        }

        // Daily Exercise & Steps by BMI
        val (exerciseMin, steps) = when {
            bmi < 18.5 -> 30 to 6500
            bmi < 25.0 -> 35 to 8000
            bmi < 30.0 -> 45 to 9500
            else -> 45 to 10000
        }

        val (catEn, catHi) = when {
            bmi < 18.5 -> "Underweight" to "कम वज़न"
            bmi < 25.0 -> "Healthy Weight" to "स्वस्थ वज़न"
            bmi < 30.0 -> "Overweight" to "अधिक वज़न"
            else -> "Needs Care (High BMI)" to "वज़न नियंत्रण ज़रूरी"
        }

        val (dietEn, dietHi) = when {
            bmi < 18.5 -> "Aim for ~$calories kcal/day with nutrient-rich meals: paneer, dal, soaked nuts, banana shake, and 3 full meals + 2 healthy snacks." to
                "रोज़ाना ~$calories kcal लें: पनीर, दाल, भीगे मेवे, केला शेक और 3 समय पूरा भोजन + 2 हेल्दी स्नैक्स।"
            bmi < 25.0 -> "Maintain ~$calories kcal/day with a balanced plate: half vegetables/salad, quarter protein (dal/paneer/curd), quarter whole grains." to
                "रोज़ाना ~$calories kcal संतुलित भोजन लें: आधी प्लेट सब्ज़ी/सलाद, चौथाई प्रोटीन (दाल/पनीर/दही), चौथाई रोटी/अनाज।"
            else -> "Target ~$calories kcal/day focusing on high-fiber salads, sprouts, dal, paneer, and cutting down sugary drinks & fried snacks." to
                "रोज़ाना ~$calories kcal लक्ष्य रखें: सलाद, अंकुरित, दाल, पनीर बढ़ाएं और तला-भुना व मीठा कम करें।"
        }

        val (exEn, exHi) = when {
            bmi < 18.5 -> "$exerciseMin min light strength training / Surya Namaskar + $steps steps daily to build healthy muscle." to
                "रोज़ाना $exerciseMin मिनट हल्का व्यायाम / सूर्य नमस्कार और $steps कदम चलें।"
            bmi < 25.0 -> "$exerciseMin min brisk walk, yoga, or home workout + $steps steps daily to stay fit & energetic." to
                "स्वस्थ रहने के लिए रोज़ाना $exerciseMin मिनट तेज़ चाल/योग और $steps कदम चलें।"
            else -> "$exerciseMin min brisk walk or low-impact cardio + light stretching + $steps steps daily for steady fat loss." to
                "रोज़ाना $exerciseMin मिनट तेज़ चाल/कार्डियो, स्ट्रेचिंग और $steps कदम चलें।"
        }

        val waterEn = "For ${safeWeight.roundToInt()} kg body weight, drink ~$waterMl ml ($waterGlasses glasses) of water spread through the day."
        val waterHi = "${safeWeight.roundToInt()} kg वज़न के लिए रोज़ाना ~$waterMl ml ($waterGlasses गिलास) पानी पिएं।"

        val proteinEn = "Target ~$proteinG g protein daily (dal, paneer, curd, soya, sprouts, milk, nuts) for muscle & energy."
        val proteinHi = "रोज़ाना ~$proteinG g प्रोटीन लें (दाल, पनीर, दही, सोया, अंकुरित, दूध, मेवे)।"

        val milkEn = if (bmi >= 25.0) "Take ~$milkMl ml toned/low-fat milk daily for calcium without excess fat."
        else "Take ~$milkMl ml warm milk daily for calcium, strength & better sleep."
        val milkHi = if (bmi >= 25.0) "रोज़ाना ~$milkMl ml टोन्ड/लो-फैट दूध लें (कैल्शियम के लिए बेहतर)।"
        else "रोज़ाना ~$milkMl ml दूध पिएं (हड्डियों और ताक़त के लिए)।"

        val sleepEn = "At age $safeAge, sleep $sleepHours nightly with a consistent bedtime and no screens 30 min before bed."
        val sleepHi = "$safeAge वर्ष की उम्र में रोज़ाना $sleepHours गहरी नींद लें और सोने से 30 मिनट पहले फ़ोन बंद रखें।"

        val (genderTipEn, genderTipHi) = when (normGender) {
            "FEMALE" -> "👩 Female Wellness Focus: Prioritize iron (spinach, chana, jaggery, dates), calcium (milk/curd), hydration during MD days, and gentle stretching." to
                "👩 महिला स्वास्थ्य टिप: आयरन (पालक, चना, गुड़, खजूर), कैल्शियम (दूध/दही), MD के दिनों में पर्याप्त पानी और हल्का योग ज़रूर रखें।"
            "MALE" -> "👨 Male Wellness Focus: Prioritize steady protein across meals, 3–4 days strength/core training, heart-healthy fiber, and consistent sleep." to
                "👨 पुरुष स्वास्थ्य टिप: हर भोजन में संतुलित प्रोटीन, हफ्ते में 3-4 दिन स्ट्रेंथ/वॉक, फाइबर और समय पर गहरी नींद रखें।"
            else -> "✨ Select Male or Female in Profile for personalized BMR calories, wellness tips, and tailored dashboard shortcuts." to
                "✨ पर्सनलाइज़्ड कैलोरी, स्वास्थ्य टिप्स और मेल/फीमेल डैशबोर्ड के लिए प्रोफ़ाइल में Male या Female चुनें।"
        }

        return DailyHealthPlan(
            heightCm = safeHeight,
            weightKg = safeWeight,
            age = safeAge,
            gender = normGender,
            bmi = bmi,
            bmiCategoryEn = catEn,
            bmiCategoryHi = catHi,
            healthyWeightMinKg = healthyMin,
            healthyWeightMaxKg = healthyMax,
            recommendedWaterMl = waterMl,
            recommendedWaterGlasses = waterGlasses,
            recommendedProteinG = proteinG,
            recommendedMilkMl = milkMl,
            recommendedCalories = calories,
            recommendedSleepHours = sleepHours,
            recommendedExerciseMin = exerciseMin,
            recommendedSteps = steps,
            dietTipEn = dietEn,
            dietTipHi = dietHi,
            waterTipEn = waterEn,
            waterTipHi = waterHi,
            proteinTipEn = proteinEn,
            proteinTipHi = proteinHi,
            milkTipEn = milkEn,
            milkTipHi = milkHi,
            sleepTipEn = sleepEn,
            sleepTipHi = sleepHi,
            exerciseTipEn = exEn,
            exerciseTipHi = exHi,
            genderTipEn = genderTipEn,
            genderTipHi = genderTipHi
        )
    }
}
