package com.skinai.app.data.offline

/**
 * Common Urdu names for conditions, so Learn can be searched in Urdu.
 * Only well-known everyday names are listed; please have these checked before release.
 */
object UrduNames {
    private val byLabel = mapOf(
        // Mole check
        "Melanocytic nevus" to "تل",
        "Melanoma" to "میلانوما",
        "Basal cell carcinoma" to "جلد کا کینسر (بی سی سی)",
        "Squamous cell carcinoma" to "جلد کا کینسر (ایس سی سی)",
        // General check
        "Acne" to "مہاسے",
        "Eczema" to "ایگزیما",
        "Psoriasis" to "چنبل",
        "Tinea" to "داد",
        "Vitiligo" to "پھلبہری",
        "Warts" to "مسّے",
        "Moles" to "تل",
        "Candidiasis" to "فنگل انفیکشن",
        "Infestations_Bites" to "کیڑوں کا کاٹنا",
        "Sun_Sunlight_Damage" to "دھوپ سے نقصان",
        "SkinCancer" to "جلد کا کینسر",
        "Unknown_Normal" to "عام صحت مند جلد",
        // Skin care
        "acne" to "مہاسے",
        "blackheades" to "بلیک ہیڈز",
        "dark spots" to "سیاہ دھبے",
        "pores" to "مسام",
        "wrinkles" to "جھریاں"
    )

    fun of(label: String): String? = byLabel[label]
}
