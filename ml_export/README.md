# Model export for DermAI v2

These cells re-export the three models so the app can show the Grad-CAM heatmap, use
smaller files, and show calibrated percentages. The trained weights stay the same; nothing
is retrained.

| Notebook | Cells to paste at the end | Produces |
| --- | --- | --- |
| `training-successfull.ipynb` (moles, EfficientNet-B4) | `export_mole_check.py` | `model_mole_check.tflite`, `_head.json`, `_calibration.json` |
| `training22.ipynb` (general, EfficientNet-B0) | `export_general_check.py` | `model_general_check.tflite`, `_head.json`, `_calibration.json` |
| `skin_classifier_kaggle.ipynb` (cosmetic, MobileNetV2) | `export_cosmetic_check.py` | `model_cosmetic_check.tflite`, `_head.json`, `_calibration.json` |

## Steps

1. Open the notebook on Kaggle and run it as before, so the trained model is in memory
   (or load the saved best weights).
2. Paste the cells from the matching `.py` file (each `# %% CELL` block is one cell) and run them.
3. Check the printed results:
   - "same logits / same predictions: True"
   - two outputs: class scores `[1, N]` and a feature map `[1, H, W, C]`
   - TFLite and the original model agree on (nearly) every validation image
   - the printed `class_names` are in the same order as `ScanCategory` in the app
4. Download the zip from the Output panel and copy its three files into
   `app/src/main/assets/`, replacing the old `.tflite`.

The app works without these files too: with the old models it simply hides the heatmap
button and uses uncalibrated scores.
