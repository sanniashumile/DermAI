package com.skinai.app.data.model

/**
 * How pixels must be prepared before they go into a model. This MUST match the
 * transform used at training time, otherwise predictions are silently wrong.
 */
enum class Preprocessing {
    /** PyTorch-style: x/255, then (x - mean) / std with ImageNet mean/std. */
    IMAGENET,
    /** Raw 0..255 floats; the model rescales internally (Keras preprocess_input baked in). */
    RAW_0_255
}

/** A strictLabels value that no probability can reach: the class name is never shown. */
private const val NEVER = 1.01f

/**
 * The 3 scan categories, each backed by its own on-device TFLite model.
 */
enum class ScanCategory(
    val displayName: String,
    val subtitle: String,
    val modelAsset: String,
    val inputSize: Int,
    val outputIsSoftmax: Boolean, // true if model already applies softmax internally
    val preprocessing: Preprocessing,
    /** Below this top-class probability the result is shown as inconclusive. Tune on a validation set. */
    val minConfidence: Float,
    val labels: List<String>,
    /**
     * Classes the model often gets wrong. Their name is only shown when the model is at least this
     * sure; otherwise the result is "unclear". Values above 1 mean the name is never shown.
     * Chosen from the test results (DermAI v2 models): how often each class is right when predicted.
     */
    val strictLabels: Map<String, Float> = emptyMap()
) {
    MOLE_CHECK(
        displayName = "Check a Spot / Mole",
        subtitle = "Focused screening for moles and lesions",
        modelAsset = "model_mole_check.tflite",
        inputSize = 380,
        outputIsSoftmax = false,
        // training-successfull.ipynb: EfficientNet-B4, A.Normalize(ImageNet mean/std)
        preprocessing = Preprocessing.IMAGENET,
        minConfidence = 0.50f,
        labels = listOf(
            "Actinic keratosis",
            "Basal cell carcinoma",
            "Benign keratosis",
            "Dermatofibroma",
            "Melanocytic nevus",
            "Melanoma",
            "Squamous cell carcinoma",
            "Vascular lesion"
        ),
        strictLabels = mapOf(
            "Squamous cell carcinoma" to NEVER, // right 34% of the time, 56% even when 80%+ sure
            "Dermatofibroma" to NEVER,          // right 42%, 63% even when 80%+ sure
            "Actinic keratosis" to 0.80f        // right 47%, 71% when 80%+ sure
        )
    ),
    GENERAL_CHECK(
        displayName = "General Skin Check",
        subtitle = "Broad screening for common skin conditions",
        modelAsset = "model_general_check.tflite",
        inputSize = 260,
        outputIsSoftmax = false,
        // dermai_general_v4_b2.ipynb: EfficientNet-B2 at 260 px, ImageNet mean/std, same data as v3.
        // "See a doctor" limit 0.07 chosen on validation in dermai_general_v4_doctor_rule.ipynb.
        preprocessing = Preprocessing.IMAGENET,
        minConfidence = 0.50f,
        labels = listOf(
            "Acne",
            "Actinic_Keratosis",
            "Benign_tumors",
            "Bullous",
            "Candidiasis",
            "DrugEruption",
            "Eczema",
            "Infestations_Bites",
            "Lichen",
            "Lupus",
            "Moles",
            "Psoriasis",
            "Rosacea",
            "Seborrh_Keratoses",
            "SkinCancer",
            "Sun_Sunlight_Damage",
            "Tinea",
            "Unknown_Normal",
            "Vascular_Tumors",
            "Vasculitis",
            "Vitiligo",
            "Warts"
        ),
        // General v3 (22-class dataset + Fitzpatrick17k). Validation: how often the named class is right
        // when the model is 50% / 70% / 80%+ sure. A class needs about 75% to be named.
        strictLabels = mapOf(
            "Lupus" to 0.80f,                   // 54% at 50%+, 73% at 70%+, 100% at 80%+ (5 photos)
            "Infestations_Bites" to 0.70f,      // 68% at 50%+, 85% at 70%+
            "Moles" to 0.70f,                   // 67% at 50%+, 80% at 70%+
            "Tinea" to 0.70f,                   // 69% at 50%+, 83% at 70%+
            "Vasculitis" to 0.70f,              // 68% at 50%+, 83% at 70%+
            "Rosacea" to 0.70f,                 // 65% at 50%+, 77% at 70%+
            "Eczema" to 0.70f                   // 74% at 50%+, 75% at 70%+
            // Sun_Sunlight_Damage is no longer blocked: 89% right at 50%+ (it was 58% with v2)
        )
    ),
    COSMETIC_CHECK(
        displayName = "Cosmetic Checkup",
        subtitle = "Skin texture & appearance analysis",
        modelAsset = "model_cosmetic_check.tflite",
        inputSize = 224,
        outputIsSoftmax = true,
        // skin_classifier_kaggle.ipynb: MobileNetV2 with preprocess_input baked into the graph
        preprocessing = Preprocessing.RAW_0_255,
        minConfidence = 0.50f,
        labels = listOf(
            "acne",
            "blackheades",
            "dark spots",
            "pores",
            "wrinkles"
        )
    )
}
