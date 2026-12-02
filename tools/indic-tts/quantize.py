"""Int8 dynamic quantisation of the three graphs; compares size, speed and output (SNR vs fp32, same noise)."""
import shutil
import sys
import time
from pathlib import Path

import numpy as np
from onnxruntime.quantization import QuantType, quantize_dynamic

repo, out = Path(sys.argv[1]), Path(sys.argv[2])
sys.path.insert(0, str(repo))
from indic_tiny_tts.export.onnx_infer import TinyTTSOnnx  # noqa: E402

q = out / "q8"
(q / "onnx").mkdir(parents=True, exist_ok=True)
shutil.copy(repo / "config.json", q / "config.json")
shutil.copy(repo / "onnx" / "onnx_manifest.json", q / "onnx" / "onnx_manifest.json")
variants = {"fp32": repo}
for g in ("text_encoder", "flow_decoder", "vocoder"):
    quantize_dynamic(str(repo / "onnx" / f"{g}.onnx"), str(q / "onnx" / f"{g}.onnx"), weight_type=QuantType.QInt8)
    print(g, (repo / "onnx" / f"{g}.onnx").stat().st_size // 1024, "KB ->", (q / "onnx" / f"{g}.onnx").stat().st_size // 1024, "KB")

# Mixed: int8 vocoder only / acoustic only
for name, graphs in {"q8-vocoder": ["vocoder"], "q8-acoustic": ["text_encoder", "flow_decoder"]}.items():
    d = out / name
    (d / "onnx").mkdir(parents=True, exist_ok=True)
    shutil.copy(repo / "config.json", d / "config.json")
    shutil.copy(repo / "onnx" / "onnx_manifest.json", d / "onnx" / "onnx_manifest.json")
    for g in ("text_encoder", "flow_decoder", "vocoder"):
        shutil.copy((q if g in graphs else repo) / "onnx" / f"{g}.onnx", d / "onnx" / f"{g}.onnx")
    variants[name] = d
variants["q8"] = q

text = ("இந்நூலில் இடம் பெற்றுள்ள கட்டுரைகள் வெறும் இலக்கிய வெளிப்பாடுகள் அல்ல; அவை சமூக உணர்வு, சமத்துவ நோக்கு, "
        "மனிதநேயம், மற்றும் அரசியல் விழிப்புணர்வு ஆகியவற்றை ஒருங்கிணைக்கும் ஆழமான சிந்தனை களஞ்சியமாக அமைந்துள்ளன.")
ref = None
for name, folder in variants.items():
    tts = TinyTTSOnnx.from_pretrained(str(folder), threads=1)
    tts.synthesize(text, seed=0)
    t0 = time.perf_counter()
    for _ in range(3):
        wav = tts.synthesize(text, seed=0)
    dt = (time.perf_counter() - t0) / 3
    tts.save_wav(wav, out / f"quant_{name}.wav")
    if ref is None:
        ref = wav
    n = min(len(ref), len(wav))
    err = np.sum((ref[:n] - wav[:n]) ** 2)
    snr = 10 * np.log10(np.sum(ref[:n] ** 2) / max(err, 1e-20))
    print(f"{name:12s} RTF {dt / (len(wav) / tts.sample_rate):.4f}  samples {len(wav)} vs {len(ref)}  SNR vs fp32 {snr:.1f} dB")
