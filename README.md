# DermAI

An Android app for skin screening, built with Kotlin and Jetpack Compose. DermAI checks moles, common skin conditions and skin care concerns with three deep learning models that run **on the phone**. Scans need no internet, and photos never leave the device.

> DermAI is for education and early screening. It does not replace a dermatologist.

<p align="center">
<img src="images/home.jpg" width="190" alt="Home screen">&nbsp;
<img src="images/mole_result.jpg" width="190" alt="Mole check result">&nbsp;
<img src="images/heatmap.jpg" width="190" alt="Grad-CAM heatmap">
</p>

## How well it works

All numbers come from test photos the models never saw during training (duplicates removed between training and test sets).

### 1. Safety: does it send skin cancer to a doctor?

DermAI checks the chance of skin cancer separately from its top answer. If that chance passes a safety limit, it advises seeing a doctor, even when a harmless condition looks more likely.

| Mole check | Result |
|---|---|
| Skin cancers sent to a doctor (sensitivity), ISIC test | **90.0%** |
| Melanomas caught, ISIC test | **84.0%** |
| Harmless spots correctly *not* sent to a doctor (specificity), ISIC test | **73.6%** |
| Skin cancers sent to a doctor, PAD-UFES-20 smartphone photos | **98.0%** |

The Skin condition check uses the same kind of rule and sends **88.9%** of skin cancer and pre-cancer photos in its test set to a doctor, while sending **89.1%** of the other photos home correctly.

### 2. When it names a condition, how often is it right?

DermAI only names a condition when the model is confident enough. Otherwise it says "No clear answer" instead of guessing.

| Model | Names a condition on | Named answers that are right |
|---|---|---|
| Skin condition check | 73% of test photos | **84.5%** |
| Mole check (ISIC test) | not measured | **81.9%** |

### 3. Does it work across skin tones?

Both models were tested on Fitzpatrick17k photos of all skin types (I to VI), none seen in training.

- **Mole check:** the safety rule sends skin cancers to a doctor at a similar rate on every skin type (I-II **82.4%**, III-IV **87.2%**, V-VI **88.3%**). On darker skin it names a condition less often and refers more photos, which is the safer direction.
- **Skin condition check:** the first version did much worse on the darkest skin types. Adding Fitzpatrick17k to training closed that gap. Accuracy on unseen Fitzpatrick17k photos: I-II **61.6%**, III-IV **76.3%**, V-VI **76.8%**.

### 4. Overall accuracy

| Model | Data | Classes | Accuracy |
|---|---|---|---|
| Mole check (EfficientNet-B4, 380 px) | ISIC 2019, fine-tuned on PAD-UFES-20 | 8 | 70.5% |
| Skin condition check v4 (EfficientNet-B2, 260 px) | 22-class skin disease set + Fitzpatrick17k | 22 | 70.7% |
| Skin care check (EfficientNet-B0) | Skin care set | 5 | 95.8% |

## Features

**Scanning**
- Three scans, each with its own model: **Check a spot or mole**, **Skin condition**, **Skin care check**
- Guided camera with live checks for light, glare, focus and (for moles) distance; torch, tap to focus, front camera
- A photo that is too dark, too bright, shiny or blurry is rejected with a specific fix
- Short follow-up questions; age and body location adjust how soon to act
- Confidence calibrated with temperature scaling; low-confidence results say "No clear answer"

**The three scans**

<table>
<tr><td align="center"><img src="images/skincare_result.jpg" width="200" alt="Skin care check: acne 99%"></td><td align="center"><img src="images/condition_result.jpg" width="200" alt="Skin condition: psoriasis 80%"></td><td align="center"><img src="images/mole_result.jpg" width="200" alt="Mole check: result with confidence"></td></tr>
<tr><td align="center"><sub>Skin care check: acne 99%</sub></td><td align="center"><sub>Skin condition: psoriasis 80%</sub></td><td align="center"><sub>Mole check: result with confidence</sub></td></tr>
</table>

**Results**
- What it may be, how soon to act (green, yellow, orange, red), care tips and when to see a doctor
- **Grad-CAM heatmap** showing which parts of the photo the model relied on
- Read aloud, and a link to find a dermatologist nearby
- **PDF report** for a doctor with the photo, result, answers and spot history

<table>
<tr><td align="center"><img src="images/heatmap.jpg" width="260" alt="Grad-CAM: where the model looked"></td><td align="center"><img src="images/report.jpg" width="260" alt="PDF report (personal details hidden)"></td></tr>
<tr><td align="center"><sub>Grad-CAM: where the model looked</sub></td><td align="center"><sub>PDF report (personal details hidden)</sub></td></tr>
</table>

**Follow-up**
- **Spot tracking**: body map, re-check reminders, first and latest photo side by side with size, shape and colour change; the last photo shows faintly on the camera so a new one is taken from the same distance
- Low-concern mole results offer a reminder to check again in 4 weeks
- **Daily skin care routine** built from a skin care result (general steps only, no brands or medicines)
- **Sun card** with today's UV index and sunscreen advice

<table>
<tr><td align="center"><img src="images/tracking.jpg" width="200" alt="First and latest photo side by side"></td><td align="center"><img src="images/spots.jpg" width="200" alt="Body map of tracked spots"></td></tr>
<tr><td align="center"><sub>First and latest photo side by side</sub></td><td align="center"><sub>Body map of tracked spots</sub></td></tr>
</table>

**Help and settings**
- App guide on first launches, intro pages, and **Questions and answers** (fixed, checked answers instead of an AI chatbot)
- **Learn**: every condition the app knows, in English and Urdu, with search
- English and Urdu throughout; light, dark or system mode; five colour themes

<table>
<tr><td align="center"><img src="images/settings.jpg" width="200" alt="English / Urdu, modes and colour themes"></td></tr>
<tr><td align="center"><sub>English / Urdu, modes and colour themes</sub></td></tr>
</table>

**Privacy**
- All analysis on the device with LiteRT; the internet is used only for the UV index and for opening a map
- Saved photos, name and CNIC encrypted with an Android Keystore key (AES-GCM); excluded from backups
- App lock (fingerprint, face or PIN) and delete all data

## Tech stack

- **Kotlin**, **Jetpack Compose**, Material 3
- **LiteRT** (TensorFlow Lite) for on-device inference
- **PyTorch** for training; models exported to TFLite (see `ml_export/`)
- **CameraX**, **Room**, **DataStore**, **WorkManager**, **BiometricPrompt**
- **Android Keystore** (AES-GCM) for encrypted photos and settings

## Getting started

1. Clone this repository
2. Open the project in Android Studio (JDK 17, Kotlin 2.2+, AGP 8.13+)
3. Let Gradle sync finish
4. Run on a device or emulator (minimum SDK 26)

## Disclaimer

DermAI is for education and early screening. It is not a medical diagnosis and does not replace a dermatologist. See a qualified dermatologist for any spot or skin condition that worries you, whatever the app says.

## License

All rights reserved. This code is shared to show the work; please ask before reusing it.
