package com.example.data.model

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

enum class FoodVisualGroup(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    val emoji: String,
    val accentHex: Long
) {
    ROTI("ROTI", "Roti", "रोटी", "🫓", 0xFFD97706),
    SABJI("SABJI", "Sabji", "सब्ज़ी", "🍛", 0xFFEA580C),
    DAL("DAL", "Dal", "दाल", "🍲", 0xFFCA8A04),
    RICE("RICE", "Chawal", "चावल", "🍚", 0xFF059669),
    BREAD("BREAD", "Bread", "ब्रेड", "🍞", 0xFFB45309),
    SALAD("SALAD", "Salad", "सलाद", "🥗", 0xFF16A34A),
    MILK("MILK", "Milk", "दूध", "🥛", 0xFF0284C7),
    PROTEIN("PROTEIN", "Protein", "प्रोटीन", "💪", 0xFF0D9488),
    FRUIT("FRUIT", "Fruits", "फल", "🍎", 0xFFE11D48),
    SWEET("SWEET", "Sweet", "मिठाई", "🍬", 0xFF9333EA),
    BISCUIT("BISCUIT", "Biscuit", "बिस्किट", "🍪", 0xFFA16207),
    NAMKEEN("NAMKEEN", "Namkeen", "नमकीन", "🥨", 0xFFD97706),
    MOMO("MOMO", "Momos", "मोमोज़", "🥟", 0xFFDC2626),
    CHOWMEIN("CHOWMEIN", "Chowmein", "चाउमीन", "🍜", 0xFFEA580C),
    OTHER_SNACK("OTHER_SNACK", "More / Add", "अन्य जोड़ें", "🍽️", 0xFF6366F1);

    companion object {
        fun fromKey(raw: String?): FoodVisualGroup? =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) }

        /**
         * Returns the exact meal-tailored categories so each meal shows the most relevant options first:
         * - Breakfast: Roti, Sabji, Milk (Dudh), Bread (+ Fruits, Protein, Salad, Sweet)
         * - Lunch: Chawal (Rice), Roti, Dal, Salad, Fruits (+ Sabji, Milk, Protein, Sweet)
         * - Evening Snacks: Biscuit, Namkeen, Sweet, Momos, Chowmein (+ Milk/Chai, Fruits, More/Add)
         * - Dinner: Roti, Sabji, Dal, Milk (Dudh), Sweet (+ Chawal, Salad, Protein, Fruits)
         */
        fun groupsForMeal(meal: MealCategory): List<FoodVisualGroup> = when (meal) {
            MealCategory.BREAKFAST -> listOf(
                ROTI, SABJI, MILK, BREAD,
                FRUIT, PROTEIN, SALAD, SWEET
            )
            MealCategory.LUNCH -> listOf(
                RICE, ROTI, DAL, SALAD, FRUIT,
                SABJI, MILK, PROTEIN, SWEET
            )
            MealCategory.EVENING_SNACKS -> listOf(
                BISCUIT, NAMKEEN, SWEET, MOMO,
                CHOWMEIN, MILK, FRUIT, OTHER_SNACK
            )
            MealCategory.DINNER -> listOf(
                ROTI, SABJI, DAL, MILK, SWEET,
                RICE, SALAD, PROTEIN, FRUIT
            )
            MealCategory.OTHER -> listOf(
                ROTI, SABJI, DAL, RICE,
                BREAD, MILK, FRUIT, OTHER_SNACK
            )
        }
    }
}

data class FoodCatalogItem(
    val id: String,
    val group: FoodVisualGroup,
    val nameEn: String,
    val nameHi: String,
    val emoji: String,
    val kcalPerUnit: Double,
    val proteinPerUnit: Double,
    val sugarPerUnit: Double,
    val unit: FoodUnit,
    val unitLabelEn: String,
    val unitLabelHi: String,
    val isCustom: Boolean = false,
    val isWholeFruit: Boolean = true,
    val accentHex: Long = group.accentHex
)

data class EstimatedNutrition(
    val kcal: Double,
    val proteinG: Double,
    val sugarG: Double,
    val matchedLabel: String? = null
)

data class ParsedFoodNutrition(
    val calories: Int,
    val proteinG: Double,
    val sugarG: Double,
    val group: FoodVisualGroup?
)

data class DailyMealNutritionSummary(
    val breakfastKcal: Int,
    val lunchKcal: Int,
    val snacksKcal: Int,
    val dinnerKcal: Int,
    val otherKcal: Int,
    val fruitKcal: Int,
    val sweetKcal: Int,
    val sweetSugarG: Double,
    val milkGlasses: Double,
    val totalCalories: Int,
    val totalProteinG: Double,
    val totalSugarG: Double,
    val loggedMeals: Set<MealCategory>
)

object IndianFoodCatalog {

    val rotiItems = listOf(
        FoodCatalogItem("roti_plain", FoodVisualGroup.ROTI, "Tawa Roti / Chapati", "तवा रोटी", "🫓", 105.0, 3.2, 0.4, FoodUnit.PIECES, "Roti", "रोटी"),
        FoodCatalogItem("roti_ghee", FoodVisualGroup.ROTI, "Ghee Roti", "घी रोटी", "🫓", 140.0, 3.2, 0.4, FoodUnit.PIECES, "Roti", "रोटी"),
        FoodCatalogItem("roti_paratha", FoodVisualGroup.ROTI, "Plain Paratha", "पराठा", "🥞", 210.0, 4.5, 0.8, FoodUnit.PIECES, "Paratha", "पराठा"),
        FoodCatalogItem("roti_aloo_paratha", FoodVisualGroup.ROTI, "Aloo Paratha", "आलू पराठा", "🥟", 270.0, 5.5, 1.2, FoodUnit.PIECES, "Paratha", "पराठा"),
        FoodCatalogItem("roti_puri", FoodVisualGroup.ROTI, "Puri", "पूरी", "🫓", 125.0, 2.2, 0.4, FoodUnit.PIECES, "Puri", "पूरी"),
        FoodCatalogItem("roti_missi", FoodVisualGroup.ROTI, "Missi / Besan Roti", "मिस्सी रोटी", "🫓", 145.0, 5.4, 0.8, FoodUnit.PIECES, "Roti", "रोटी")
    )

    val defaultBreadItems = listOf(
        FoodCatalogItem("bread_white", FoodVisualGroup.BREAD, "White Bread Slice", "सफ़ेद ब्रेड", "🍞", 75.0, 2.3, 1.4, FoodUnit.PIECES, "Slice", "स्लाइस", accentHex = 0xFFB45309),
        FoodCatalogItem("bread_brown", FoodVisualGroup.BREAD, "Brown / Atta Bread", "ब्राउन ब्रेड", "🍞", 70.0, 3.2, 1.2, FoodUnit.PIECES, "Slice", "स्लाइस", accentHex = 0xFF92400E),
        FoodCatalogItem("bread_butter", FoodVisualGroup.BREAD, "Butter Toast", "बटर टोस्ट", "🧈", 145.0, 2.8, 1.5, FoodUnit.PIECES, "Slice", "स्लाइस", accentHex = 0xFFD97706),
        FoodCatalogItem("bread_jam", FoodVisualGroup.BREAD, "Bread Jam", "ब्रेड जैम", "🍓", 130.0, 2.3, 12.0, FoodUnit.PIECES, "Slice", "स्लाइस", accentHex = 0xFFE11D48),
        FoodCatalogItem("bread_peanut_butter", FoodVisualGroup.BREAD, "Peanut Butter Bread", "पीनट बटर ब्रेड", "🥜", 175.0, 6.5, 3.0, FoodUnit.PIECES, "Slice", "स्लाइस", accentHex = 0xFFA16207),
        FoodCatalogItem("bread_veg_sandwich", FoodVisualGroup.BREAD, "Veg Sandwich", "वेज सैंडविच", "🥪", 230.0, 6.5, 3.5, FoodUnit.PIECES, "Sandwich", "सैंडविच", accentHex = 0xFF16A34A),
        FoodCatalogItem("bread_paneer_sandwich", FoodVisualGroup.BREAD, "Paneer / Cheese Sandwich", "पनीर सैंडविच", "🧀", 310.0, 13.0, 3.5, FoodUnit.PIECES, "Sandwich", "सैंडविच", accentHex = 0xFFEA580C),
        FoodCatalogItem("bread_pakora", FoodVisualGroup.BREAD, "Bread Pakora", "ब्रेड पकौड़ा", "🍘", 265.0, 5.5, 2.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFC2410C)
    )

    val defaultRiceItems = listOf(
        FoodCatalogItem("rice_steamed", FoodVisualGroup.RICE, "Steamed White Rice", "सादा चावल", "🍚", 180.0, 3.5, 0.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF059669),
        FoodCatalogItem("rice_jeera", FoodVisualGroup.RICE, "Jeera Rice", "जीरा राइस", "🍚", 215.0, 3.8, 0.3, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF0D9488),
        FoodCatalogItem("rice_pulao", FoodVisualGroup.RICE, "Veg Pulao", "वेज पुलाव", "🍛", 240.0, 5.0, 1.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF16A34A),
        FoodCatalogItem("rice_khichdi", FoodVisualGroup.RICE, "Dal Khichdi", "दाल खिचड़ी", "🍲", 185.0, 6.5, 1.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFCA8A04),
        FoodCatalogItem("rice_biryani", FoodVisualGroup.RICE, "Veg Biryani", "वेज बिरयानी", "🍛", 290.0, 6.8, 2.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFEA580C),
        FoodCatalogItem("rice_curd", FoodVisualGroup.RICE, "Curd Rice (Dahi Chawal)", "दही चावल", "🥣", 210.0, 6.0, 3.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF0284C7),
        FoodCatalogItem("rice_fried", FoodVisualGroup.RICE, "Veg Fried Rice", "फ्राइड राइस", "🥘", 275.0, 5.5, 1.8, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFD97706),
        FoodCatalogItem("rice_brown", FoodVisualGroup.RICE, "Brown Rice", "ब्राउन राइस", "🍚", 165.0, 4.0, 0.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF78350F)
    )

    val defaultDalItems = listOf(
        FoodCatalogItem("dal_tadka", FoodVisualGroup.DAL, "Dal Tadka / Arhar", "अरहर / तड़का दाल", "🍲", 155.0, 8.5, 1.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFD97706),
        FoodCatalogItem("dal_moong", FoodVisualGroup.DAL, "Moong Dal", "मूंग दाल", "🥣", 130.0, 8.0, 1.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFCA8A04),
        FoodCatalogItem("dal_masoor", FoodVisualGroup.DAL, "Masoor Dal", "मसूर दाल", "🍲", 140.0, 8.8, 1.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFEA580C),
        FoodCatalogItem("dal_chana", FoodVisualGroup.DAL, "Chana Dal", "चना दाल", "🍲", 170.0, 9.2, 1.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFB45309),
        FoodCatalogItem("dal_makhani", FoodVisualGroup.DAL, "Dal Makhani", "दाल मखनी", "🍛", 245.0, 9.5, 2.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF9A3412),
        FoodCatalogItem("dal_rajma", FoodVisualGroup.DAL, "Rajma Masala", "राजमा", "🫘", 210.0, 9.5, 2.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFB91C1C),
        FoodCatalogItem("dal_chole", FoodVisualGroup.DAL, "Chole / Kabuli Chana", "छोले", "🍛", 225.0, 10.0, 3.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFC2410C),
        FoodCatalogItem("dal_kadhi", FoodVisualGroup.DAL, "Kadhi Pakora", "कढ़ी पकौड़ा", "🍛", 190.0, 5.5, 2.8, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFEAB308),
        FoodCatalogItem("dal_sambhar", FoodVisualGroup.DAL, "Sambhar", "सांभर", "🍲", 125.0, 5.8, 2.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFD97706),
        FoodCatalogItem("dal_urad", FoodVisualGroup.DAL, "Urad / Mix Dal", "उड़द / मिक्स दाल", "🥣", 160.0, 9.0, 1.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF78350F)
    )

    val defaultSabjis = listOf(
        FoodCatalogItem("sabji_paneer", FoodVisualGroup.SABJI, "Matar / Shahi Paneer", "पनीर सब्ज़ी", "🧀", 240.0, 11.5, 3.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFEA580C),
        FoodCatalogItem("sabji_palak_paneer", FoodVisualGroup.SABJI, "Palak Paneer", "पालक पनीर", "🥬", 210.0, 11.0, 2.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF15803D),
        FoodCatalogItem("sabji_aloo_gobi", FoodVisualGroup.SABJI, "Aloo Gobi", "आलू गोभी", "🥦", 145.0, 3.2, 2.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF65A30D),
        FoodCatalogItem("sabji_bhindi", FoodVisualGroup.SABJI, "Bhindi Masala", "भिंडी", "🫑", 125.0, 2.6, 2.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF16A34A),
        FoodCatalogItem("sabji_aloo_matar", FoodVisualGroup.SABJI, "Aloo Matar", "आलू मटर", "🫛", 160.0, 4.2, 3.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF059669),
        FoodCatalogItem("sabji_aloo_jeera", FoodVisualGroup.SABJI, "Jeera Aloo / Aloo Sabji", "आलू की सब्ज़ी", "🥔", 155.0, 2.8, 1.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFD97706),
        FoodCatalogItem("sabji_mix_veg", FoodVisualGroup.SABJI, "Mix Veg", "मिक्स वेज", "🥕", 150.0, 3.8, 3.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFEA580C),
        FoodCatalogItem("sabji_lauki", FoodVisualGroup.SABJI, "Lauki / Bottle Gourd", "लौकी की सब्ज़ी", "🥒", 95.0, 2.0, 2.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF22C55E),
        FoodCatalogItem("sabji_baingan", FoodVisualGroup.SABJI, "Baingan Bharta", "बैंगन भर्ता", "🍆", 135.0, 2.5, 3.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF7E22CE),
        FoodCatalogItem("sabji_curd", FoodVisualGroup.SABJI, "Curd / Dahi / Raita", "दही / रायता", "🥛", 98.0, 4.5, 4.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF0284C7),
        FoodCatalogItem("sabji_poha", FoodVisualGroup.SABJI, "Poha / Upma", "पोहा / उपमा", "🍲", 185.0, 4.0, 2.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFD97706),
        FoodCatalogItem("sabji_soyabean", FoodVisualGroup.SABJI, "Soya Aloo Sabji", "सोयाबीन सब्ज़ी", "🍛", 180.0, 12.0, 2.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFB45309)
    )

    val defaultSalads = listOf(
        FoodCatalogItem("salad_mix", FoodVisualGroup.SALAD, "Green Mix Salad", "हरा सलाद", "🥗", 45.0, 1.5, 3.0, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("salad_cucumber", FoodVisualGroup.SALAD, "Cucumber (Kheera)", "खीरा", "🥒", 25.0, 0.8, 2.0, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("salad_carrot", FoodVisualGroup.SALAD, "Carrot & Beetroot", "गाजर-चुकंदर", "🥕", 55.0, 1.4, 6.0, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("salad_tomato_onion", FoodVisualGroup.SALAD, "Tomato & Onion", "टमाटर-प्याज़", "🍅", 35.0, 1.0, 3.5, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("salad_sprouts", FoodVisualGroup.SALAD, "Sprouts Salad", "अंकुरित सलाद", "🌱", 110.0, 7.5, 2.5, FoodUnit.BOWLS, "Bowl", "कटोरी")
    )

    val defaultMilkItems = listOf(
        FoodCatalogItem("milk_plain", FoodVisualGroup.MILK, "Plain Milk (250 ml)", "सादा दूध (1 गिलास)", "🥛", 150.0, 8.2, 12.0, FoodUnit.CUPS, "Glass", "गिलास", accentHex = 0xFF0284C7),
        FoodCatalogItem("milk_haldi", FoodVisualGroup.MILK, "Turmeric Milk", "हल्दी दूध", "🥛", 165.0, 8.2, 12.5, FoodUnit.CUPS, "Glass", "गिलास", accentHex = 0xFFD97706),
        FoodCatalogItem("milk_badam", FoodVisualGroup.MILK, "Badam / Keshar Milk", "बादाम दूध", "🥛", 210.0, 9.5, 16.0, FoodUnit.CUPS, "Glass", "गिलास", accentHex = 0xFFB45309),
        FoodCatalogItem("milk_protein_shake", FoodVisualGroup.MILK, "Protein Milk Shake", "प्रोटीन मिल्क शेक", "🥤", 270.0, 28.0, 13.0, FoodUnit.CUPS, "Glass", "गिलास", accentHex = 0xFF0D9488),
        FoodCatalogItem("milk_chaas", FoodVisualGroup.MILK, "Buttermilk / Chaas", "छाछ / मट्ठा", "🥛", 65.0, 3.5, 4.5, FoodUnit.CUPS, "Glass", "गिलास", accentHex = 0xFF0EA5E9),
        FoodCatalogItem("milk_tea", FoodVisualGroup.MILK, "Milk Tea / Chai", "चाय", "☕", 90.0, 2.5, 9.0, FoodUnit.CUPS, "Cup", "कप", accentHex = 0xFF92400E),
        FoodCatalogItem("milk_coffee", FoodVisualGroup.MILK, "Milk Coffee", "कॉफ़ी", "☕", 115.0, 3.5, 10.0, FoodUnit.CUPS, "Cup", "कप", accentHex = 0xFF78350F)
    )

    val defaultProteinItems = listOf(
        FoodCatalogItem("prot_paneer", FoodVisualGroup.PROTEIN, "Fresh Paneer (100g)", "ताज़ा पनीर (100g)", "🧀", 265.0, 18.3, 2.0, FoodUnit.BOWLS, "Serving", "सर्विंग"),
        FoodCatalogItem("prot_soya", FoodVisualGroup.PROTEIN, "Soya Chunks (1 Bowl)", "सोया बड़ी (1 कटोरी)", "🥣", 170.0, 24.0, 1.5, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("prot_sprouts", FoodVisualGroup.PROTEIN, "Moong Sprouts (1 Bowl)", "अंकुरित मूंग (1 कटोरी)", "🌱", 115.0, 8.5, 2.0, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("prot_chana", FoodVisualGroup.PROTEIN, "Roasted / Boiled Chana", "भुना / उबला चना", "🫘", 160.0, 9.5, 2.0, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("prot_peanuts", FoodVisualGroup.PROTEIN, "Roasted Peanuts (30g)", "मूंगफली (30g)", "🥜", 175.0, 7.8, 1.4, FoodUnit.BOWLS, "Handful", "मुट्ठी"),
        FoodCatalogItem("prot_almonds", FoodVisualGroup.PROTEIN, "Soaked Almonds (10 pcs)", "भीगे बादाम (10 पीस)", "🌰", 70.0, 2.6, 0.5, FoodUnit.BOWLS, "Serving", "सर्विंग"),
        FoodCatalogItem("prot_egg", FoodVisualGroup.PROTEIN, "Boiled Egg", "उबला अंडा", "🥚", 78.0, 6.3, 0.5, FoodUnit.PIECES, "Egg", "अंडा"),
        FoodCatalogItem("prot_whey", FoodVisualGroup.PROTEIN, "Whey Protein Scoop", "व्हे प्रोटीन (1 स्कूप)", "💪", 120.0, 24.0, 1.5, FoodUnit.CUPS, "Scoop", "स्कूप"),
        FoodCatalogItem("prot_oats", FoodVisualGroup.PROTEIN, "Oats Bowl", "ओट्स (1 कटोरी)", "🥣", 190.0, 7.5, 2.0, FoodUnit.BOWLS, "Bowl", "कटोरी"),
        FoodCatalogItem("prot_tofu", FoodVisualGroup.PROTEIN, "Tofu (100g)", "टोफू (100g)", "🧈", 110.0, 10.0, 0.8, FoodUnit.BOWLS, "Serving", "सर्विंग")
    )

    val defaultFruits = listOf(
        FoodCatalogItem("fruit_apple", FoodVisualGroup.FRUIT, "Apple", "सेब", "🍎", 95.0, 0.5, 19.0, FoodUnit.PIECES, "Whole", "पूरा", isWholeFruit = true, accentHex = 0xFFDC2626),
        FoodCatalogItem("fruit_banana", FoodVisualGroup.FRUIT, "Banana", "केला", "🍌", 105.0, 1.3, 14.4, FoodUnit.PIECES, "Whole", "पूरा", isWholeFruit = true, accentHex = 0xFFEAB308),
        FoodCatalogItem("fruit_mango", FoodVisualGroup.FRUIT, "Mango", "आम", "🥭", 135.0, 1.4, 28.0, FoodUnit.PIECES, "Whole", "पूरा", isWholeFruit = true, accentHex = 0xFFF59E0B),
        FoodCatalogItem("fruit_orange", FoodVisualGroup.FRUIT, "Orange / Mosambi", "संतरा / मौसंबी", "🍊", 65.0, 1.2, 12.0, FoodUnit.PIECES, "Whole", "पूरा", isWholeFruit = true, accentHex = 0xFFEA580C),
        FoodCatalogItem("fruit_papaya", FoodVisualGroup.FRUIT, "Papaya", "पपीता", "🍈", 62.0, 0.7, 11.0, FoodUnit.BOWLS, "Bowl", "कटोरी", isWholeFruit = false, accentHex = 0xFFF97316),
        FoodCatalogItem("fruit_pomegranate", FoodVisualGroup.FRUIT, "Pomegranate (Anar)", "अनार", "🫐", 115.0, 2.2, 19.0, FoodUnit.BOWLS, "Bowl", "कटोरी", isWholeFruit = false, accentHex = 0xFFBE123C),
        FoodCatalogItem("fruit_grapes", FoodVisualGroup.FRUIT, "Grapes (Angoor)", "अंगूर", "🍇", 80.0, 0.8, 18.0, FoodUnit.BOWLS, "Bowl", "कटोरी", isWholeFruit = false, accentHex = 0xFF7C3AED),
        FoodCatalogItem("fruit_guava", FoodVisualGroup.FRUIT, "Guava (Amrood)", "अमरूद", "🍐", 68.0, 2.6, 8.9, FoodUnit.PIECES, "Whole", "पूरा", isWholeFruit = true, accentHex = 0xFF16A34A),
        FoodCatalogItem("fruit_watermelon", FoodVisualGroup.FRUIT, "Watermelon", "तरबूज़", "🍉", 48.0, 1.0, 9.5, FoodUnit.BOWLS, "Bowl", "कटोरी", isWholeFruit = false, accentHex = 0xFFE11D48),
        FoodCatalogItem("fruit_kiwi", FoodVisualGroup.FRUIT, "Kiwi", "कीवी", "🥝", 42.0, 0.8, 6.2, FoodUnit.PIECES, "Whole", "पूरा", isWholeFruit = true, accentHex = 0xFF65A30D),
        FoodCatalogItem("fruit_pineapple", FoodVisualGroup.FRUIT, "Pineapple", "अनानास", "🍍", 75.0, 0.8, 15.0, FoodUnit.BOWLS, "Bowl", "कटोरी", isWholeFruit = false, accentHex = 0xFFCA8A04),
        FoodCatalogItem("fruit_strawberry", FoodVisualGroup.FRUIT, "Strawberry / Berries", "स्ट्रॉबेरी", "🍓", 50.0, 1.0, 7.5, FoodUnit.BOWLS, "Bowl", "कटोरी", isWholeFruit = false, accentHex = 0xFFE11D48)
    )

    val defaultSweets = listOf(
        FoodCatalogItem("sweet_gulab_jamun", FoodVisualGroup.SWEET, "Gulab Jamun", "गुलाब जामुन", "🍡", 150.0, 2.0, 22.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFB45309),
        FoodCatalogItem("sweet_rasgulla", FoodVisualGroup.SWEET, "Rasgulla", "रसगुल्ला", "⚪", 125.0, 3.0, 21.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF0284C7),
        FoodCatalogItem("sweet_jalebi", FoodVisualGroup.SWEET, "Jalebi", "जलेबी", "🥨", 150.0, 1.2, 24.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFEA580C),
        FoodCatalogItem("sweet_kaju_katli", FoodVisualGroup.SWEET, "Kaju Katli", "काजू कतली", "💎", 115.0, 2.2, 11.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF64748B),
        FoodCatalogItem("sweet_laddu", FoodVisualGroup.SWEET, "Besan / Motichoor Laddu", "लड्डू", "🟡", 185.0, 3.5, 19.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFD97706),
        FoodCatalogItem("sweet_barfi", FoodVisualGroup.SWEET, "Milk / Mawa Barfi", "बर्फी", "🍮", 140.0, 3.2, 16.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF9333EA),
        FoodCatalogItem("sweet_kheer", FoodVisualGroup.SWEET, "Kheer / Payasam", "खीर", "🥣", 215.0, 5.2, 24.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF0EA5E9),
        FoodCatalogItem("sweet_halwa", FoodVisualGroup.SWEET, "Gajar / Suji Halwa", "हलवा", "🍯", 260.0, 3.8, 25.0, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFDC2626),
        FoodCatalogItem("sweet_rasmalai", FoodVisualGroup.SWEET, "Rasmalai", "रसमलाई", "🍰", 180.0, 5.0, 22.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFEAB308),
        FoodCatalogItem("sweet_chocolate", FoodVisualGroup.SWEET, "Chocolate", "चॉकलेट", "🍫", 135.0, 1.8, 14.0, FoodUnit.PIECES, "Bar/Pc", "पीस", accentHex = 0xFF78350F),
        FoodCatalogItem("sweet_icecream", FoodVisualGroup.SWEET, "Ice Cream (1 Scoop)", "आइसक्रीम", "🍨", 160.0, 2.8, 17.0, FoodUnit.BOWLS, "Scoop", "स्कूप", accentHex = 0xFFEC4899),
        FoodCatalogItem("sweet_cake", FoodVisualGroup.SWEET, "Cake / Pastry", "केक / पेस्ट्री", "🍰", 240.0, 3.2, 24.0, FoodUnit.PIECES, "Slice", "पीस", accentHex = 0xFFDB2777)
    )

    val defaultBiscuits = listOf(
        FoodCatalogItem("bisc_parleg", FoodVisualGroup.BISCUIT, "Parle-G / Glucose", "पार्ले-जी बिस्किट", "🍪", 24.0, 0.4, 2.2, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFB45309),
        FoodCatalogItem("bisc_marie", FoodVisualGroup.BISCUIT, "Marie Biscuit", "मैरी बिस्किट", "🍪", 28.0, 0.5, 1.6, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFD97706),
        FoodCatalogItem("bisc_digestive", FoodVisualGroup.BISCUIT, "Digestive / Atta", "आटा / डाइजेस्टिव", "🍪", 48.0, 1.0, 2.4, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF92400E),
        FoodCatalogItem("bisc_goodday", FoodVisualGroup.BISCUIT, "Butter / Cashew Cookie", "गुड डे / कुकी", "🍪", 55.0, 0.8, 4.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFCA8A04),
        FoodCatalogItem("bisc_cream", FoodVisualGroup.BISCUIT, "Cream / Oreo Biscuit", "क्रीम बिस्किट", "🍪", 62.0, 0.7, 5.5, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF7C3AED),
        FoodCatalogItem("bisc_rusk", FoodVisualGroup.BISCUIT, "Suji / Milk Rusk (Toast)", "रस्क / टोस्ट", "🥖", 65.0, 1.4, 3.2, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFA16207),
        FoodCatalogItem("bisc_jeera", FoodVisualGroup.BISCUIT, "Jeera / Salted Biscuit", "जीरा / नमकीन बिस्किट", "🍘", 38.0, 0.6, 1.0, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF059669),
        FoodCatalogItem("bisc_khari", FoodVisualGroup.BISCUIT, "Khari / Puff Biscuit", "खारी बिस्किट", "🥐", 75.0, 1.2, 0.6, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFEA580C)
    )

    val defaultNamkeen = listOf(
        FoodCatalogItem("namk_bhujia", FoodVisualGroup.NAMKEEN, "Aloo / Bikaneri Bhujia", "आलू भुजिया", "🥨", 170.0, 3.5, 1.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFD97706),
        FoodCatalogItem("namk_mixture", FoodVisualGroup.NAMKEEN, "Mix Namkeen / Khatta Meetha", "मिक्स नमकीन", "🥜", 165.0, 4.0, 2.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFEA580C),
        FoodCatalogItem("namk_makhana", FoodVisualGroup.NAMKEEN, "Roasted Makhana", "भुना मखाना", "🍿", 95.0, 3.0, 0.5, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF16A34A),
        FoodCatalogItem("namk_bhel", FoodVisualGroup.NAMKEEN, "Bhel Puri / Murmura", "भेल पूरी / मुरमुरा", "🥗", 145.0, 3.8, 2.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFF059669),
        FoodCatalogItem("namk_peanuts", FoodVisualGroup.NAMKEEN, "Masala Peanuts / Chana", "मूंगफली / भुना चना", "🫘", 160.0, 7.5, 1.2, FoodUnit.BOWLS, "Katori", "कटोरी", accentHex = 0xFFB45309),
        FoodCatalogItem("namk_samosa", FoodVisualGroup.NAMKEEN, "Samosa", "समोसा", "🥟", 260.0, 5.0, 1.8, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFC2410C),
        FoodCatalogItem("namk_kachori", FoodVisualGroup.NAMKEEN, "Kachori", "कचौड़ी", "🍘", 240.0, 4.5, 1.5, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFDC2626),
        FoodCatalogItem("namk_chips", FoodVisualGroup.NAMKEEN, "Potato Chips (1 Pack)", "चिप्स (1 पैकेट)", "🍟", 160.0, 2.0, 0.8, FoodUnit.BOWLS, "Pack", "पैकेट", accentHex = 0xFFEAB308),
        FoodCatalogItem("namk_mathri", FoodVisualGroup.NAMKEEN, "Mathri / Namak Para", "मठरी / नमकपारा", "🥨", 135.0, 2.4, 0.5, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFFA16207)
    )

    val defaultMomos = listOf(
        FoodCatalogItem("momo_veg_steam", FoodVisualGroup.MOMO, "Veg Steamed Momos (6 pcs)", "वेज स्टीम्ड मोमोज़", "🥟", 210.0, 7.5, 1.8, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFF16A34A),
        FoodCatalogItem("momo_veg_fried", FoodVisualGroup.MOMO, "Veg Fried Momos (6 pcs)", "फ्राइड मोमोज़", "🥟", 330.0, 7.5, 2.2, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFEA580C),
        FoodCatalogItem("momo_paneer_steam", FoodVisualGroup.MOMO, "Paneer Steamed Momos (6 pcs)", "पनीर मोमोज़", "🥟", 265.0, 12.0, 2.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFD97706),
        FoodCatalogItem("momo_tandoori", FoodVisualGroup.MOMO, "Tandoori Momos (6 pcs)", "तंदूरी मोमोज़", "🔥", 360.0, 11.5, 3.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFDC2626),
        FoodCatalogItem("momo_kurkure", FoodVisualGroup.MOMO, "Kurkure Momos (6 pcs)", "कुरकुरे मोमोज़", "🥟", 410.0, 10.0, 2.8, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFB91C1C),
        FoodCatalogItem("momo_single", FoodVisualGroup.MOMO, "Single Momo (1 pc)", "1 मोमो पीस", "🥟", 40.0, 1.4, 0.4, FoodUnit.PIECES, "Piece", "पीस", accentHex = 0xFF0D9488)
    )

    val defaultChowmein = listOf(
        FoodCatalogItem("chow_veg", FoodVisualGroup.CHOWMEIN, "Veg Chowmein", "वेज चाउमीन", "🍜", 340.0, 8.0, 3.2, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFEA580C),
        FoodCatalogItem("chow_hakka", FoodVisualGroup.CHOWMEIN, "Hakka Noodles", "हक्का नूडल्स", "🍜", 320.0, 7.5, 2.8, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFD97706),
        FoodCatalogItem("chow_paneer", FoodVisualGroup.CHOWMEIN, "Paneer / Schezwan Chowmein", "पनीर / शेज़वान चाउमीन", "🍜", 410.0, 13.5, 4.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFDC2626),
        FoodCatalogItem("chow_maggi", FoodVisualGroup.CHOWMEIN, "Maggi Noodles (1 Pack)", "मैगी (1 पैकेट)", "🍜", 310.0, 7.2, 2.0, FoodUnit.BOWLS, "Bowl", "कटोरी", accentHex = 0xFFEAB308),
        FoodCatalogItem("chow_pasta", FoodVisualGroup.CHOWMEIN, "Red / White Sauce Pasta", "पास्ता", "🍝", 350.0, 9.5, 4.5, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFB91C1C),
        FoodCatalogItem("chow_spring_roll", FoodVisualGroup.CHOWMEIN, "Veg Spring Roll", "स्प्रिंग रोल", "🌯", 220.0, 4.5, 2.2, FoodUnit.PIECES, "Roll", "रोल", accentHex = 0xFF92400E),
        FoodCatalogItem("chow_manchurian", FoodVisualGroup.CHOWMEIN, "Veg Manchurian", "मंचूरियन", "🧆", 295.0, 6.5, 4.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFF9A3412)
    )

    val defaultOtherSnacks = listOf(
        FoodCatalogItem("snack_burger", FoodVisualGroup.OTHER_SNACK, "Veg Burger", "वेज बर्गर", "🍔", 310.0, 9.0, 5.5, FoodUnit.PIECES, "Burger", "बर्गर", accentHex = 0xFFD97706),
        FoodCatalogItem("snack_pizza", FoodVisualGroup.OTHER_SNACK, "Pizza Slice", "पिज़्ज़ा स्लाइस", "🍕", 270.0, 10.5, 3.5, FoodUnit.PIECES, "Slice", "स्लाइस", accentHex = 0xFFDC2626),
        FoodCatalogItem("snack_panipuri", FoodVisualGroup.OTHER_SNACK, "Pani Puri / Golgappa (6 pcs)", "गोलगप्पा / पानी पूरी", "🥣", 180.0, 4.2, 4.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFF16A34A),
        FoodCatalogItem("snack_pakora", FoodVisualGroup.OTHER_SNACK, "Aloo / Pyaz Pakora (4 pcs)", "पकौड़े", "🍘", 215.0, 5.0, 1.5, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFEA580C),
        FoodCatalogItem("snack_dhokla", FoodVisualGroup.OTHER_SNACK, "Khaman Dhokla (2 pcs)", "ढोकला", "🟨", 150.0, 5.2, 4.5, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFEAB308),
        FoodCatalogItem("snack_pav_bhaji", FoodVisualGroup.OTHER_SNACK, "Pav Bhaji (2 Pav)", "पाव भाजी", "🍛", 400.0, 9.5, 5.0, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFFDC2626),
        FoodCatalogItem("snack_tikki", FoodVisualGroup.OTHER_SNACK, "Aloo Tikki Chaat", "आलू टिक्की चाट", "🧆", 280.0, 6.0, 6.5, FoodUnit.PLATES, "Plate", "प्लेट", accentHex = 0xFF9333EA),
        FoodCatalogItem("snack_fries", FoodVisualGroup.OTHER_SNACK, "French Fries", "फ्रेंच फ्राइज़", "🍟", 290.0, 3.5, 0.8, FoodUnit.PLATES, "Pack", "पैकेट", accentHex = 0xFFD97706)
    )

    fun defaultItemsForGroup(group: FoodVisualGroup): List<FoodCatalogItem> = when (group) {
        FoodVisualGroup.ROTI -> rotiItems
        FoodVisualGroup.SABJI -> defaultSabjis
        FoodVisualGroup.DAL -> defaultDalItems
        FoodVisualGroup.RICE -> defaultRiceItems
        FoodVisualGroup.BREAD -> defaultBreadItems
        FoodVisualGroup.SALAD -> defaultSalads
        FoodVisualGroup.MILK -> defaultMilkItems
        FoodVisualGroup.PROTEIN -> defaultProteinItems
        FoodVisualGroup.FRUIT -> defaultFruits
        FoodVisualGroup.SWEET -> defaultSweets
        FoodVisualGroup.BISCUIT -> defaultBiscuits
        FoodVisualGroup.NAMKEEN -> defaultNamkeen
        FoodVisualGroup.MOMO -> defaultMomos
        FoodVisualGroup.CHOWMEIN -> defaultChowmein
        FoodVisualGroup.OTHER_SNACK -> defaultOtherSnacks
    }

    fun allDefaultItems(): List<FoodCatalogItem> =
        rotiItems + defaultSabjis + defaultDalItems + defaultRiceItems + defaultBreadItems +
            defaultSalads + defaultMilkItems + defaultProteinItems + defaultFruits +
            defaultSweets + defaultBiscuits + defaultNamkeen + defaultMomos +
            defaultChowmein + defaultOtherSnacks

    private data class KeywordNutritionRule(
        val keywords: List<String>,
        val kcal: Double,
        val protein: Double,
        val sugar: Double,
        val label: String
    )

    private val autoEstimateRules = listOf(
        KeywordNutritionRule(listOf("momo", "मोमो"), 240.0, 8.0, 2.0, "Momos"),
        KeywordNutritionRule(listOf("chowmein", "chowmin", "चाउमीन", "noodle", "hakka"), 340.0, 8.0, 3.2, "Chowmein"),
        KeywordNutritionRule(listOf("maggi", "मैगी", "maggie"), 310.0, 7.2, 2.0, "Maggi"),
        KeywordNutritionRule(listOf("pasta", "पास्ता", "macaroni"), 340.0, 9.0, 4.0, "Pasta"),
        KeywordNutritionRule(listOf("burger", "बर्गर"), 310.0, 9.5, 5.5, "Burger"),
        KeywordNutritionRule(listOf("pizza", "पिज़्ज़ा", "पिज्जा"), 270.0, 10.5, 3.5, "Pizza"),
        KeywordNutritionRule(listOf("samosa", "समोसा"), 260.0, 5.0, 1.8, "Samosa"),
        KeywordNutritionRule(listOf("kachori", "कचौड़ी", "कचौरी"), 240.0, 4.5, 1.5, "Kachori"),
        KeywordNutritionRule(listOf("pakora", "pakoda", "पकौड़ा", "पकौड़े", "bhajiya"), 215.0, 5.0, 1.5, "Pakora"),
        KeywordNutritionRule(listOf("vada pav", "वड़ा पाव", "vadapav"), 290.0, 6.0, 3.0, "Vada Pav"),
        KeywordNutritionRule(listOf("pav bhaji", "पाव भाजी"), 400.0, 9.5, 5.0, "Pav Bhaji"),
        KeywordNutritionRule(listOf("golgappa", "pani puri", "गोलगप्पा", "पानी पूरी", "puchka"), 180.0, 4.2, 4.0, "Pani Puri"),
        KeywordNutritionRule(listOf("tikki", "chaat", "टिक्की", "चाट", "dahi bhalla"), 275.0, 6.2, 6.5, "Chaat"),
        KeywordNutritionRule(listOf("sandwich", "सैंडविच"), 245.0, 7.5, 3.5, "Sandwich"),
        KeywordNutritionRule(listOf("bread", "toast", "ब्रेड", "टोस्ट"), 95.0, 2.8, 2.0, "Bread"),
        KeywordNutritionRule(listOf("biscuit", "cookie", "बिस्किट", "कुकी", "oreo", "parle", "marie"), 45.0, 0.7, 3.2, "Biscuit"),
        KeywordNutritionRule(listOf("rusk", "रस्क"), 65.0, 1.4, 3.2, "Rusk"),
        KeywordNutritionRule(listOf("namkeen", "bhujia", "sev", "नमकीन", "भुजिया", "chivda", "mixture"), 165.0, 3.8, 1.8, "Namkeen"),
        KeywordNutritionRule(listOf("chips", "kurkure", "चिप्स", "कुरकुरे", "wafers"), 160.0, 2.0, 1.0, "Chips"),
        KeywordNutritionRule(listOf("fries", "फ्राइज़", "french"), 290.0, 3.5, 0.8, "French Fries"),
        KeywordNutritionRule(listOf("makhana", "मखाना", "popcorn", "पॉपकॉर्न"), 95.0, 3.0, 0.5, "Makhana / Popcorn"),
        KeywordNutritionRule(listOf("dhokla", "ढोकला", "idli", "इडली"), 145.0, 5.0, 3.5, "Dhokla / Idli"),
        KeywordNutritionRule(listOf("dosa", "डोसा", "uttapam"), 245.0, 6.0, 1.5, "Dosa"),
        KeywordNutritionRule(listOf("poha", "पोहा", "upma", "उपमा"), 185.0, 4.0, 2.0, "Poha / Upma"),
        KeywordNutritionRule(listOf("chilla", "चीला", "besan"), 175.0, 7.5, 1.5, "Besan Chilla"),
        KeywordNutritionRule(listOf("paratha", "पराठा"), 235.0, 5.0, 1.0, "Paratha"),
        KeywordNutritionRule(listOf("roti", "chapati", "रोटी", "phulka"), 105.0, 3.2, 0.4, "Roti"),
        KeywordNutritionRule(listOf("puri", "पूरी", "bhatura", "भटूरा", "naan", "नान", "kulcha"), 210.0, 5.0, 1.2, "Indian Bread"),
        KeywordNutritionRule(listOf("biryani", "बिरयानी"), 290.0, 6.8, 2.0, "Biryani"),
        KeywordNutritionRule(listOf("pulao", "पुलाव", "fried rice"), 245.0, 5.2, 1.5, "Pulao / Rice"),
        KeywordNutritionRule(listOf("rice", "chawal", "चावल", "khichdi", "खिचड़ी"), 180.0, 4.0, 0.5, "Rice"),
        KeywordNutritionRule(listOf("dal", "दाल", "rajma", "राजमा", "chole", "छोले", "sambhar", "kadhi"), 175.0, 8.8, 1.8, "Dal / Legume"),
        KeywordNutritionRule(listOf("paneer", "पनीर"), 245.0, 13.0, 2.8, "Paneer Dish"),
        KeywordNutritionRule(listOf("soya", "सोया", "tofu"), 165.0, 18.0, 1.5, "Soya / Tofu"),
        KeywordNutritionRule(listOf("egg", "omelette", "अंडा", "ऑमलेट", "bhurji"), 145.0, 10.5, 0.8, "Egg"),
        KeywordNutritionRule(listOf("milk", "दूध", "shake", "lassi", "लस्सी"), 175.0, 8.0, 14.0, "Milk / Lassi"),
        KeywordNutritionRule(listOf("chai", "tea", "चाय", "coffee", "कॉफ़ी"), 95.0, 2.5, 9.0, "Tea / Coffee"),
        KeywordNutritionRule(listOf("juice", "जूस", "cold drink", "cola", "soda"), 125.0, 0.5, 24.0, "Sweet Drink"),
        KeywordNutritionRule(listOf("cake", "pastry", "brownie", "donut", "केक", "पेस्ट्री"), 255.0, 3.2, 24.0, "Bakery Sweet"),
        KeywordNutritionRule(listOf("chocolate", "चॉकलेट"), 140.0, 1.8, 14.5, "Chocolate"),
        KeywordNutritionRule(listOf("ice cream", "icecream", "आइसक्रीम", "kulfi", "कुल्फी"), 175.0, 3.0, 18.0, "Ice Cream"),
        KeywordNutritionRule(listOf("gulab", "jalebi", "laddu", "barfi", "halwa", "kheer", "rasgulla", "rasmalai", "mithai", "मिठाई", "लड्डू", "जलेबी", "हलवा", "खीर"), 185.0, 3.2, 21.0, "Indian Sweet"),
        KeywordNutritionRule(listOf("mango", "आम", "banana", "केला", "chikoo", "चीकू", "grapes", "अंगूर"), 110.0, 1.2, 19.0, "Sweet Fruit"),
        KeywordNutritionRule(listOf("apple", "सेब", "orange", "संतरा", "papaya", "पपीता", "guava", "अमरूद", "melon", "तरबूज़", "pear", "नाशपाती", "peach", "plum", "fruit", "फल"), 75.0, 1.0, 13.0, "Fresh Fruit"),
        KeywordNutritionRule(listOf("spring roll", "roll", "रोल", "manchurian", "मंचूरियन", "chilli"), 255.0, 5.5, 3.2, "Indo-Chinese"),
        KeywordNutritionRule(listOf("corn", "bhutta", "भुट्टा", "peanut", "मूंगफली", "chana", "चना", "sprout"), 145.0, 6.2, 2.2, "Healthy Snack"),
        KeywordNutritionRule(listOf("sabji", "sabzi", "सब्ज़ी", "aloo", "आलू", "bhindi", "भिंडी", "gobi", "गोभी", "lauki", "लौकी", "palak", "पालक", "matar", "मटर"), 145.0, 3.4, 2.4, "Sabji")
    )

    /**
     * Automatically estimates Calories, Protein, and Sugar from any typed food/snack name + category.
     * Ensures newly added items automatically calculate and update daily calories cleanly!
     */
    fun estimateNutritionForName(name: String, group: FoodVisualGroup): EstimatedNutrition {
        val lower = name.trim().lowercase()
        if (lower.isNotEmpty()) {
            // 1. Exact/substring check against existing default catalog items first
            val exactCatalog = allDefaultItems().firstOrNull { item ->
                lower.contains(item.nameEn.lowercase().substringBefore(" (")) ||
                    item.nameEn.lowercase().contains(lower) ||
                    (item.nameHi.isNotBlank() && (lower.contains(item.nameHi.lowercase()) || item.nameHi.lowercase().contains(lower)))
            }
            if (exactCatalog != null) {
                return EstimatedNutrition(
                    kcal = exactCatalog.kcalPerUnit,
                    proteinG = exactCatalog.proteinPerUnit,
                    sugarG = exactCatalog.sugarPerUnit,
                    matchedLabel = exactCatalog.nameEn
                )
            }
            // 2. Smart Indian food/snack keyword dictionary match
            val rule = autoEstimateRules.firstOrNull { r ->
                r.keywords.any { kw -> lower.contains(kw) }
            }
            if (rule != null) {
                return EstimatedNutrition(
                    kcal = rule.kcal,
                    proteinG = rule.protein,
                    sugarG = rule.sugar,
                    matchedLabel = rule.label
                )
            }
        }
        // 3. Smart category-based default
        return when (group) {
            FoodVisualGroup.ROTI -> EstimatedNutrition(120.0, 3.5, 0.5)
            FoodVisualGroup.SABJI -> EstimatedNutrition(150.0, 3.5, 2.5)
            FoodVisualGroup.DAL -> EstimatedNutrition(165.0, 8.5, 1.5)
            FoodVisualGroup.RICE -> EstimatedNutrition(200.0, 4.0, 0.5)
            FoodVisualGroup.BREAD -> EstimatedNutrition(120.0, 3.5, 2.5)
            FoodVisualGroup.SALAD -> EstimatedNutrition(50.0, 1.5, 3.0)
            FoodVisualGroup.MILK -> EstimatedNutrition(150.0, 7.5, 11.0)
            FoodVisualGroup.PROTEIN -> EstimatedNutrition(160.0, 14.0, 1.5)
            FoodVisualGroup.FRUIT -> EstimatedNutrition(85.0, 1.0, 14.0)
            FoodVisualGroup.SWEET -> EstimatedNutrition(175.0, 2.8, 20.0)
            FoodVisualGroup.BISCUIT -> EstimatedNutrition(48.0, 0.8, 3.0)
            FoodVisualGroup.NAMKEEN -> EstimatedNutrition(165.0, 3.5, 1.5)
            FoodVisualGroup.MOMO -> EstimatedNutrition(260.0, 8.5, 2.2)
            FoodVisualGroup.CHOWMEIN -> EstimatedNutrition(330.0, 8.0, 3.2)
            FoodVisualGroup.OTHER_SNACK -> EstimatedNutrition(210.0, 5.0, 3.0)
        }
    }
}

/**
 * Persistent custom item store so users can add their own Sabjis, Dal, Rice, Bread,
 * Biscuits, Namkeen, Momos, Chowmein, Evening Snacks, Fruits, Sweets, or Protein items.
 */
object CustomFoodCatalogStore {
    private const val PREFS = "bhindla_custom_food_catalog"
    private const val KEY_ITEMS = "custom_food_items_json"

    private var flow: MutableStateFlow<List<FoodCatalogItem>>? = null

    fun observe(context: Context): StateFlow<List<FoodCatalogItem>> {
        synchronized(this) {
            val existing = flow
            if (existing != null) return existing.asStateFlow()
            val created = MutableStateFlow(loadInternal(context.applicationContext))
            flow = created
            return created.asStateFlow()
        }
    }

    fun addCustomItem(
        context: Context,
        group: FoodVisualGroup,
        name: String,
        emoji: String,
        kcalPerUnit: Double,
        proteinPerUnit: Double,
        sugarPerUnit: Double
    ): FoodCatalogItem {
        val cleanName = name.trim().take(48)
        val unit = when (group) {
            FoodVisualGroup.SABJI, FoodVisualGroup.DAL, FoodVisualGroup.RICE, FoodVisualGroup.SALAD, FoodVisualGroup.NAMKEEN -> FoodUnit.BOWLS
            FoodVisualGroup.MILK -> FoodUnit.CUPS
            FoodVisualGroup.MOMO, FoodVisualGroup.CHOWMEIN, FoodVisualGroup.OTHER_SNACK -> FoodUnit.PLATES
            FoodVisualGroup.FRUIT, FoodVisualGroup.SWEET, FoodVisualGroup.ROTI, FoodVisualGroup.BREAD, FoodVisualGroup.BISCUIT -> FoodUnit.PIECES
            FoodVisualGroup.PROTEIN -> FoodUnit.BOWLS
        }
        val (uEn, uHi) = when (group) {
            FoodVisualGroup.SABJI, FoodVisualGroup.DAL, FoodVisualGroup.RICE, FoodVisualGroup.NAMKEEN -> "Katori" to "कटोरी"
            FoodVisualGroup.SALAD -> "Bowl" to "कटोरी"
            FoodVisualGroup.MILK -> "Glass" to "गिलास"
            FoodVisualGroup.FRUIT -> "Whole" to "पूरा"
            FoodVisualGroup.SWEET, FoodVisualGroup.BISCUIT -> "Piece" to "पीस"
            FoodVisualGroup.BREAD -> "Slice" to "स्लाइस"
            FoodVisualGroup.ROTI -> "Roti" to "रोटी"
            FoodVisualGroup.MOMO, FoodVisualGroup.CHOWMEIN, FoodVisualGroup.OTHER_SNACK -> "Plate" to "प्लेट"
            FoodVisualGroup.PROTEIN -> "Serving" to "सर्विंग"
        }
        val item = FoodCatalogItem(
            id = "custom_${group.key.lowercase()}_${System.currentTimeMillis()}",
            group = group,
            nameEn = cleanName,
            nameHi = cleanName,
            emoji = emoji.ifBlank { group.emoji },
            kcalPerUnit = kcalPerUnit.coerceIn(1.0, 2500.0),
            proteinPerUnit = proteinPerUnit.coerceIn(0.0, 150.0),
            sugarPerUnit = sugarPerUnit.coerceIn(0.0, 150.0),
            unit = unit,
            unitLabelEn = uEn,
            unitLabelHi = uHi,
            isCustom = true,
            isWholeFruit = (group == FoodVisualGroup.FRUIT)
        )
        val current = observe(context).value + item
        saveInternal(context.applicationContext, current)
        return item
    }

    fun deleteCustomItem(context: Context, id: String) {
        val updated = observe(context).value.filterNot { it.id == id }
        saveInternal(context.applicationContext, updated)
    }

    private fun loadInternal(context: Context): List<FoodCatalogItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val group = FoodVisualGroup.fromKey(o.optString("group")) ?: continue
                    add(
                        FoodCatalogItem(
                            id = o.optString("id"),
                            group = group,
                            nameEn = o.optString("nameEn"),
                            nameHi = o.optString("nameHi").ifBlank { o.optString("nameEn") },
                            emoji = o.optString("emoji").ifBlank { group.emoji },
                            kcalPerUnit = o.optDouble("kcal", 100.0),
                            proteinPerUnit = o.optDouble("protein", 2.0),
                            sugarPerUnit = o.optDouble("sugar", 2.0),
                            unit = FoodUnit.fromRaw(o.optString("unit")),
                            unitLabelEn = o.optString("uEn").ifBlank { "Serving" },
                            unitLabelHi = o.optString("uHi").ifBlank { "सर्विंग" },
                            isCustom = true,
                            isWholeFruit = o.optBoolean("wholeFruit", group == FoodVisualGroup.FRUIT)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveInternal(context: Context, list: List<FoodCatalogItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("group", item.group.key)
                    put("nameEn", item.nameEn)
                    put("nameHi", item.nameHi)
                    put("emoji", item.emoji)
                    put("kcal", item.kcalPerUnit)
                    put("protein", item.proteinPerUnit)
                    put("sugar", item.sugarPerUnit)
                    put("unit", item.unit.name)
                    put("uEn", item.unitLabelEn)
                    put("uHi", item.unitLabelHi)
                    put("wholeFruit", item.isWholeFruit)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
        synchronized(this) {
            flow?.value = list
        }
    }
}

/**
 * Formats and parses clean nutrition tags inside FoodEntry.notes so existing Firestore rules remain 100% compatible.
 */
object FoodNutritionCodec {
    private val kcalRegex = Regex("""(\d+(?:\.\d+)?)\s*kcal""", RegexOption.IGNORE_CASE)
    private val proteinRegex = Regex("""(\d+(?:\.\d+)?)\s*g\s*protein""", RegexOption.IGNORE_CASE)
    private val sugarRegex = Regex("""(\d+(?:\.\d+)?)\s*g\s*sugar""", RegexOption.IGNORE_CASE)

    fun formatQuantityLabel(qty: Double): String {
        return when {
            qty == 0.25 -> "¼"
            qty == 0.5 -> "½"
            qty == 1.5 -> "1½"
            qty == 2.5 -> "2½"
            qty % 1.0 == 0.0 -> qty.toInt().toString()
            else -> String.format(java.util.Locale.US, "%.1f", qty)
        }
    }

    fun buildNotes(
        group: FoodVisualGroup,
        kcal: Int,
        proteinG: Double,
        sugarG: Double,
        portionDesc: String,
        extraNote: String = ""
    ): String {
        val parts = mutableListOf<String>()
        parts += "🔥 $kcal kcal"
        if (proteinG >= 0.5) parts += "💪 ${String.format(java.util.Locale.US, "%.1f", proteinG)}g protein"
        if (sugarG >= 0.5) parts += "🍬 ${String.format(java.util.Locale.US, "%.1f", sugarG)}g sugar"
        parts += "${group.emoji} ${group.labelEn}: $portionDesc"
        if (extraNote.isNotBlank()) parts += extraNote.trim()
        return parts.joinToString(" • ").take(480)
    }

    fun parse(entry: FoodEntry): ParsedFoodNutrition {
        val notes = entry.notes
        val nameLower = entry.foodName.lowercase()
        val notesLower = notes.lowercase()

        val detectedGroup = when {
            notesLower.contains("fruits:") || notesLower.contains("🍎") || IndianFoodCatalog.defaultFruits.any { nameLower.contains(it.nameEn.lowercase().substringBefore(" ")) } -> FoodVisualGroup.FRUIT
            notesLower.contains("sweet:") || notesLower.contains("sweets:") || notesLower.contains("🍬") || IndianFoodCatalog.defaultSweets.any { nameLower.contains(it.nameEn.lowercase().substringBefore(" ")) } -> FoodVisualGroup.SWEET
            notesLower.contains("milk:") || notesLower.contains("milk (glass):") || notesLower.contains("🥛") || nameLower.contains("milk") || nameLower.contains("दूध") || nameLower.contains("chaas") || nameLower.contains("chai") -> FoodVisualGroup.MILK
            notesLower.contains("bread:") || notesLower.contains("🍞") || nameLower.contains("bread") || nameLower.contains("toast") || nameLower.contains("sandwich") || nameLower.contains("ब्रेड") -> FoodVisualGroup.BREAD
            notesLower.contains("chawal:") || notesLower.contains("rice:") || notesLower.contains("🍚") || nameLower.contains("rice") || nameLower.contains("chawal") || nameLower.contains("pulao") || nameLower.contains("biryani") || nameLower.contains("चावल") -> FoodVisualGroup.RICE
            notesLower.contains("dal:") || notesLower.contains("🍲") || nameLower.contains("dal") || nameLower.contains("दाल") || nameLower.contains("rajma") || nameLower.contains("chole") || nameLower.contains("kadhi") -> FoodVisualGroup.DAL
            notesLower.contains("biscuit:") || notesLower.contains("🍪") || nameLower.contains("biscuit") || nameLower.contains("cookie") || nameLower.contains("rusk") || nameLower.contains("बिस्किट") -> FoodVisualGroup.BISCUIT
            notesLower.contains("namkeen:") || notesLower.contains("🥨") || nameLower.contains("namkeen") || nameLower.contains("bhujia") || nameLower.contains("samosa") || nameLower.contains("kachori") || nameLower.contains("नमकीन") -> FoodVisualGroup.NAMKEEN
            notesLower.contains("momos:") || notesLower.contains("🥟") || nameLower.contains("momo") || nameLower.contains("मोमो") -> FoodVisualGroup.MOMO
            notesLower.contains("chowmein:") || notesLower.contains("🍜") || nameLower.contains("chowmein") || nameLower.contains("chowmin") || nameLower.contains("noodle") || nameLower.contains("maggi") || nameLower.contains("pasta") || nameLower.contains("चाउमीन") -> FoodVisualGroup.CHOWMEIN
            notesLower.contains("protein:") || notesLower.contains("whey") || nameLower.contains("soya") || nameLower.contains("sprout") -> FoodVisualGroup.PROTEIN
            notesLower.contains("salad:") || notesLower.contains("🥗") || nameLower.contains("salad") || nameLower.contains("सलाद") -> FoodVisualGroup.SALAD
            notesLower.contains("roti:") || notesLower.contains("🫓") || nameLower.contains("roti") || nameLower.contains("chapati") || nameLower.contains("paratha") || nameLower.contains("रोटी") -> FoodVisualGroup.ROTI
            notesLower.contains("sabji") || notesLower.contains("🍛") || nameLower.contains("sabji") || nameLower.contains("paneer") -> FoodVisualGroup.SABJI
            notesLower.contains("more / add:") || notesLower.contains("🍽️") -> FoodVisualGroup.OTHER_SNACK
            else -> null
        }

        val parsedKcal = kcalRegex.find(notes)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.roundToInt()
        val parsedProtein = proteinRegex.find(notes)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val parsedSugar = sugarRegex.find(notes)?.groupValues?.getOrNull(1)?.toDoubleOrNull()

        if (parsedKcal != null) {
            return ParsedFoodNutrition(
                calories = parsedKcal,
                proteinG = parsedProtein ?: 0.0,
                sugarG = parsedSugar ?: 0.0,
                group = detectedGroup
            )
        }

        val matched = IndianFoodCatalog.allDefaultItems().firstOrNull { item ->
            nameLower.contains(item.nameEn.lowercase().substringBefore(" ")) ||
                nameLower.contains(item.nameHi.lowercase())
        }
        if (matched != null) {
            val q = entry.quantity.coerceAtLeast(0.25)
            return ParsedFoodNutrition(
                calories = (matched.kcalPerUnit * q).roundToInt(),
                proteinG = matched.proteinPerUnit * q,
                sugarG = matched.sugarPerUnit * q,
                group = matched.group
            )
        }

        val fallbackEst = IndianFoodCatalog.estimateNutritionForName(
            entry.foodName,
            detectedGroup ?: FoodVisualGroup.OTHER_SNACK
        )
        val q = entry.quantity.coerceIn(0.25, 12.0)
        return ParsedFoodNutrition(
            calories = (fallbackEst.kcal * q).roundToInt(),
            proteinG = fallbackEst.proteinG * q,
            sugarG = fallbackEst.sugarG * q,
            group = detectedGroup
        )
    }

    fun summarizeDay(entries: List<FoodEntry>, today: String): DailyMealNutritionSummary {
        val todays = entries.filter { it.recordDate == today }
        var breakfast = 0
        var lunch = 0
        var snacks = 0
        var dinner = 0
        var other = 0
        var fruitKcal = 0
        var sweetKcal = 0
        var sweetSugarG = 0.0
        var milkGlasses = 0.0
        var totalProtein = 0.0
        var totalSugar = 0.0
        val loggedMeals = mutableSetOf<MealCategory>()

        todays.forEach { e ->
            val p = parse(e)
            val cat = MealCategory.fromRaw(e.category)
            loggedMeals += cat
            when (cat) {
                MealCategory.BREAKFAST -> breakfast += p.calories
                MealCategory.LUNCH -> lunch += p.calories
                MealCategory.EVENING_SNACKS -> snacks += p.calories
                MealCategory.DINNER -> dinner += p.calories
                MealCategory.OTHER -> other += p.calories
            }
            if (p.group == FoodVisualGroup.FRUIT) fruitKcal += p.calories
            if (p.group == FoodVisualGroup.SWEET) {
                sweetKcal += p.calories
                sweetSugarG += p.sugarG
            }
            if (p.group == FoodVisualGroup.MILK) milkGlasses += e.quantity
            totalProtein += p.proteinG
            totalSugar += p.sugarG
        }

        val totalCal = breakfast + lunch + snacks + dinner + other
        return DailyMealNutritionSummary(
            breakfastKcal = breakfast,
            lunchKcal = lunch,
            snacksKcal = snacks,
            dinnerKcal = dinner,
            otherKcal = other,
            fruitKcal = fruitKcal,
            sweetKcal = sweetKcal,
            sweetSugarG = sweetSugarG,
            milkGlasses = milkGlasses,
            totalCalories = totalCal,
            totalProteinG = totalProtein,
            totalSugarG = totalSugar,
            loggedMeals = loggedMeals
        )
    }
}
