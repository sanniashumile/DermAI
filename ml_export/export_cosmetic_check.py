# =====================================================================================
# DermAI v2 export cells: COSMETIC CHECK model (MobileNetV2, skin_classifier_kaggle.ipynb)
#
# Paste at the END of skin_classifier_kaggle.ipynb on Kaggle, after training.
# Uses the notebook's variables: model, base_model, val_ds, class_names, IMAGE_SIZE.
#
# Output files -> app/src/main/assets/:
#   model_cosmetic_check.tflite, model_cosmetic_check_head.json, model_cosmetic_check_calibration.json
# =====================================================================================

# %% CELL 1: a second model with the same weights that also outputs the feature map
import json, os, shutil
import numpy as np
import tensorflow as tf
from tensorflow import keras
from tensorflow.keras.applications.mobilenet_v2 import preprocess_input

inp = keras.Input(shape=IMAGE_SIZE + (3,))
x = preprocess_input(inp)                 # the app sends raw 0-255 pixels, as in training
feat = base_model(x, training=False)      # [1, 7, 7, 1280]
h = feat
start = model.layers.index(base_model) + 1
for layer in model.layers[start:]:        # GlobalAveragePooling2D, Dropout, Dense, Dropout, Dense
    h = layer(h)
export_model = keras.Model(inp, [h, feat])

sample = next(iter(val_ds))[0][:4]
print("same predictions:", np.allclose(model.predict(sample, verbose=0), export_model.predict(sample, verbose=0)[0], atol=1e-5))

# %% CELL 2: TFLite with dynamic-range quantisation (small, like the current file)
out_dir = "/kaggle/working/dermai_export"
os.makedirs(out_dir, exist_ok=True)
converter = tf.lite.TFLiteConverter.from_keras_model(export_model)
converter.optimizations = [tf.lite.Optimize.DEFAULT]
with open(f"{out_dir}/model_cosmetic_check.tflite", "wb") as fh:
    fh.write(converter.convert())

interp = tf.lite.Interpreter(model_path=f"{out_dir}/model_cosmetic_check.tflite")
interp.allocate_tensors()
for d in interp.get_output_details():
    print("output", d["name"], d["shape"])   # expect [1, 5] and [1, 7, 7, 1280]

# %% CELL 3: head JSON for Grad-CAM. Keras kernels are (in, out); the app wants (out, in).
dense_layers = [l for l in model.layers[start:] if isinstance(l, keras.layers.Dense)]
layers_json = []
for i, d in enumerate(dense_layers):
    kernel, bias = d.get_weights()
    layers_json.append({
        "type": "dense", "in": int(kernel.shape[0]), "out": int(kernel.shape[1]),
        "weight": kernel.T.flatten().tolist(), "bias": bias.tolist(),
        "relu": i < len(dense_layers) - 1      # the last Dense's softmax is left out on purpose
    })
with open(f"{out_dir}/model_cosmetic_check_head.json", "w") as fh:
    json.dump({"layers": layers_json}, fh)
print("dense layers:", [(l["in"], l["out"], l["relu"]) for l in layers_json])

# %% CELL 4: temperature calibration (the model outputs probabilities, so use log-probabilities)
probs, labels = [], []
for xb, yb in val_ds:
    probs.append(model.predict(xb, verbose=0))
    labels.append(yb.numpy())
logp = np.log(np.clip(np.concatenate(probs), 1e-7, 1.0))
labels = np.concatenate(labels)
best_t, best_nll = 1.0, 1e9
for t in np.linspace(0.5, 4.0, 141):
    z = logp / t
    z = z - z.max(axis=1, keepdims=True)
    nll = -np.mean(z[np.arange(len(labels)), labels] - np.log(np.exp(z).sum(axis=1)))
    if nll < best_nll:
        best_t, best_nll = float(t), nll
print(f"temperature = {best_t:.3f}")
with open(f"{out_dir}/model_cosmetic_check_calibration.json", "w") as fh:
    json.dump({"temperature": best_t}, fh)

# %% CELL 5: label order check (must match ScanCategory.COSMETIC_CHECK.labels) and zip
print(class_names)
shutil.make_archive("/kaggle/working/dermai_cosmetic_export", "zip", out_dir)
print("Download /kaggle/working/dermai_cosmetic_export.zip")
