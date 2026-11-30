# =====================================================================================
# DermAI v2 export cells: MOLE CHECK model (EfficientNet-B4, training-successfull.ipynb)
#
# Paste these cells at the END of training-successfull.ipynb on Kaggle, after the best
# model is loaded (the cell that prints "Best model loaded from ..."). They use the
# notebook's own variables: model, val_df, val_transforms, class_names, IMAGE_SIZE, device.
#
# Output files (Kaggle Output panel -> download -> app/src/main/assets/):
#   model_mole_check.tflite              float16, two outputs: class scores + feature map
#   model_mole_check_head.json           classifier head weights, for the Grad-CAM heatmap
#   model_mole_check_calibration.json    softmax temperature, so percentages are honest
# =====================================================================================

# %% CELL 1: wrap the model so it returns (logits, last feature map)
import json, os, shutil
import numpy as np
import torch
import torch.nn as nn

model.eval().to("cpu")

class WithFeatures(nn.Module):
    """Same predictions as the trained model, plus the feature map before pooling."""
    def __init__(self, m):
        super().__init__()
        self.m = m
    def forward(self, x):
        feats = self.m.features(x)                       # [B, 1792, H, W]
        pooled = torch.flatten(self.m.avgpool(feats), 1)
        logits = self.m.classifier(pooled)               # BN1d -> Linear -> ReLU -> Dropout -> Linear
        return logits, feats

wrapped = WithFeatures(model).eval()
dummy = torch.randn(1, 3, IMAGE_SIZE[0], IMAGE_SIZE[1])
with torch.no_grad():
    a = model(dummy)
    b, f = wrapped(dummy)
print("same logits as the original model:", torch.allclose(a, b, atol=1e-5), "| feature map:", tuple(f.shape))

# %% CELL 2: export ONNX -> TFLite (float32 and float16) with onnx2tf
!pip install -q onnx onnx2tf onnxsim tensorflow

onnx_path = "/kaggle/working/mole_v2.onnx"
torch.onnx.export(
    wrapped, dummy, onnx_path, opset_version=17,
    input_names=["input"], output_names=["logits", "features"]
)
!onnx2tf -i /kaggle/working/mole_v2.onnx -o /kaggle/working/mole_v2_tf -osd

out_dir = "/kaggle/working/dermai_export"
os.makedirs(out_dir, exist_ok=True)
src16 = [p for p in os.listdir("/kaggle/working/mole_v2_tf") if p.endswith("float16.tflite")][0]
shutil.copy(f"/kaggle/working/mole_v2_tf/{src16}", f"{out_dir}/model_mole_check.tflite")
print("saved", f"{out_dir}/model_mole_check.tflite",
      round(os.path.getsize(f"{out_dir}/model_mole_check.tflite") / 1e6, 1), "MB")

# %% CELL 3: check the TFLite file: two outputs, NHWC feature map, same answers as PyTorch
import tensorflow as tf
interp = tf.lite.Interpreter(model_path=f"{out_dir}/model_mole_check.tflite")
interp.allocate_tensors()
for d in interp.get_output_details():
    print("output", d["name"], d["shape"])   # expect [1, 8] and [1, H, W, 1792]

mean = np.array([0.485, 0.456, 0.406], dtype=np.float32)
std = np.array([0.229, 0.224, 0.225], dtype=np.float32)
import cv2
agree = 0
for path in val_df["filepath"].iloc[:20]:
    img = cv2.cvtColor(cv2.imread(path), cv2.COLOR_BGR2RGB)
    img = cv2.resize(img, (IMAGE_SIZE[1], IMAGE_SIZE[0])).astype(np.float32) / 255.0
    x = (img - mean) / std
    interp.set_tensor(interp.get_input_details()[0]["index"], x[None])
    interp.invoke()
    scores = [interp.get_tensor(d["index"]) for d in interp.get_output_details() if len(d["shape"]) == 2][0]
    with torch.no_grad():
        torch_logits = model(torch.from_numpy(x.transpose(2, 0, 1))[None])
    agree += int(scores.argmax() == torch_logits.argmax().item())
print(f"TFLite and PyTorch agree on {agree}/20 validation images")  # expect 20/20 (or 19)

# %% CELL 4: the classifier head as JSON, for Grad-CAM in the app
head = model.classifier            # Sequential(BatchNorm1d, Linear, ReLU, Dropout, Linear)
bn, fc1, fc2 = head[0], head[1], head[4]
scale = (bn.weight / torch.sqrt(bn.running_var + bn.eps)).detach()
shift = (bn.bias - bn.running_mean * scale).detach()
head_json = {"layers": [
    {"type": "affine", "scale": scale.tolist(), "shift": shift.tolist()},
    {"type": "dense", "in": fc1.in_features, "out": fc1.out_features,
     "weight": fc1.weight.detach().flatten().tolist(), "bias": fc1.bias.detach().tolist(), "relu": True},
    {"type": "dense", "in": fc2.in_features, "out": fc2.out_features,
     "weight": fc2.weight.detach().flatten().tolist(), "bias": fc2.bias.detach().tolist(), "relu": False},
]}
with open(f"{out_dir}/model_mole_check_head.json", "w") as fh:
    json.dump(head_json, fh)
print("head saved:", [l["type"] for l in head_json["layers"]])

# %% CELL 5: temperature calibration on the validation set
from torch.utils.data import DataLoader
val_loader_cal = DataLoader(SkinLesionDataset(val_df, transform=val_transforms), batch_size=32, shuffle=False)
logits_all, labels_all = [], []
with torch.no_grad():
    for xb, yb in val_loader_cal:
        logits_all.append(model(xb))
        labels_all.append(yb)
logits_all = torch.cat(logits_all)
labels_all = torch.cat(labels_all)

log_t = torch.zeros(1, requires_grad=True)
opt = torch.optim.LBFGS([log_t], lr=0.1, max_iter=100)
nll = nn.CrossEntropyLoss()
def closure():
    opt.zero_grad()
    loss = nll(logits_all / log_t.exp(), labels_all)
    loss.backward()
    return loss
opt.step(closure)
T = float(log_t.exp())
print(f"temperature = {T:.3f}  (above 1 means the model was over-confident)")
with open(f"{out_dir}/model_mole_check_calibration.json", "w") as fh:
    json.dump({"temperature": T}, fh)

# %% CELL 6: label order check (must match ScanCategory.MOLE_CHECK.labels in the app)
print(class_names)
shutil.make_archive("/kaggle/working/dermai_mole_export", "zip", out_dir)
print("Download /kaggle/working/dermai_mole_export.zip from the Output panel")
