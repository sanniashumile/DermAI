# =====================================================================================
# DermAI v2 export cells: GENERAL CHECK model (EfficientNet-B0, training22.ipynb)
#
# Paste at the END of training22.ipynb on Kaggle, after training (best weights loaded).
# Uses the notebook's variables: model, val_loader, class_names, IMAGE_SIZE.
#
# Output files -> app/src/main/assets/:
#   model_general_check.tflite, model_general_check_head.json, model_general_check_calibration.json
# =====================================================================================

# %% CELL 1: wrap the model so it returns (logits, last feature map)
import json, os, shutil
import numpy as np
import torch
import torch.nn as nn

model.eval().to("cpu")

class WithFeatures(nn.Module):
    def __init__(self, m):
        super().__init__()
        self.m = m
    def forward(self, x):
        feats = self.m.extract_features(x)                  # [B, 1280, 7, 7]
        pooled = torch.flatten(self.m._avg_pooling(feats), 1)
        logits = self.m._fc(self.m._dropout(pooled))         # dropout does nothing in eval mode
        return logits, feats

wrapped = WithFeatures(model).eval()
dummy = torch.randn(1, 3, IMAGE_SIZE, IMAGE_SIZE)
with torch.no_grad():
    a = model(dummy)
    b, f = wrapped(dummy)
print("same logits:", torch.allclose(a, b, atol=1e-5), "| feature map:", tuple(f.shape))

# %% CELL 2: export ONNX -> TFLite float16
!pip install -q onnx onnx2tf onnxsim tensorflow

# efficientnet_pytorch uses a memory-efficient Swish that ONNX can't trace; switch it off
model.set_swish(memory_efficient=False)
torch.onnx.export(wrapped, dummy, "/kaggle/working/general_v2.onnx", opset_version=17,
                  input_names=["input"], output_names=["logits", "features"])
!onnx2tf -i /kaggle/working/general_v2.onnx -o /kaggle/working/general_v2_tf -osd

out_dir = "/kaggle/working/dermai_export"
os.makedirs(out_dir, exist_ok=True)
src16 = [p for p in os.listdir("/kaggle/working/general_v2_tf") if p.endswith("float16.tflite")][0]
shutil.copy(f"/kaggle/working/general_v2_tf/{src16}", f"{out_dir}/model_general_check.tflite")
print("saved, MB:", round(os.path.getsize(f"{out_dir}/model_general_check.tflite") / 1e6, 1))

# %% CELL 3: check outputs and agreement with PyTorch
import tensorflow as tf
interp = tf.lite.Interpreter(model_path=f"{out_dir}/model_general_check.tflite")
interp.allocate_tensors()
for d in interp.get_output_details():
    print("output", d["name"], d["shape"])   # expect [1, 22] and [1, 7, 7, 1280]

agree, n = 0, 0
for xb, yb in val_loader:
    for x in xb[:20]:
        nhwc = x.numpy().transpose(1, 2, 0)[None].astype(np.float32)   # already ImageNet-normalised
        interp.set_tensor(interp.get_input_details()[0]["index"], nhwc)
        interp.invoke()
        scores = [interp.get_tensor(d["index"]) for d in interp.get_output_details() if len(d["shape"]) == 2][0]
        with torch.no_grad():
            agree += int(scores.argmax() == model(x[None]).argmax().item())
        n += 1
    break
print(f"TFLite and PyTorch agree on {agree}/{n}")

# %% CELL 4: head JSON for Grad-CAM (a single linear layer)
fc = model._fc
head_json = {"layers": [
    {"type": "dense", "in": fc.in_features, "out": fc.out_features,
     "weight": fc.weight.detach().flatten().tolist(), "bias": fc.bias.detach().tolist(), "relu": False}
]}
with open(f"{out_dir}/model_general_check_head.json", "w") as fh:
    json.dump(head_json, fh)

# %% CELL 5: temperature calibration on the validation set
logits_all, labels_all = [], []
with torch.no_grad():
    for xb, yb in val_loader:
        logits_all.append(model(xb))
        labels_all.append(yb)
logits_all, labels_all = torch.cat(logits_all), torch.cat(labels_all)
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
print(f"temperature = {T:.3f}")
with open(f"{out_dir}/model_general_check_calibration.json", "w") as fh:
    json.dump({"temperature": T}, fh)

# %% CELL 6: label order check (must match ScanCategory.GENERAL_CHECK.labels) and zip
print(class_names)
shutil.make_archive("/kaggle/working/dermai_general_export", "zip", out_dir)
print("Download /kaggle/working/dermai_general_export.zip")
