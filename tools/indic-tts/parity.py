"""Writes a parity case: chunk text, the N(0,1) noise used, and the reference waveform (raw little-endian float32)."""
import json
import sys
from pathlib import Path

import numpy as np

repo, out = Path(sys.argv[1]), Path(sys.argv[2])
sys.path.insert(0, str(repo))
from indic_tiny_tts.export.onnx_infer import TinyTTSOnnx  # noqa: E402

tts = TinyTTSOnnx.from_pretrained(str(repo), threads=1)
out.mkdir(parents=True, exist_ok=True)
cases = {"short": "வணக்கம், இது ஒரு சோதனை.",
         "long": tts.normalize("தமிழ் மொழி என்பது உலகின் தொன்மையும் செம்மையும் கொண்ட பண்பாட்டு செல்வமாகும். 1956 ஆம் ஆண்டு")}
manifest = {}
for name, text in cases.items():
    chunk = tts._chunks(tts.normalize(text))[0]
    rng = np.random.default_rng(1)
    captured = {}

    def noise(shape):
        z = rng.standard_normal(shape, dtype=np.float32)
        captured["z"] = z
        return z

    res = tts.acoustic(tts._ids(chunk), "ta_F", tts.length_scale["ta_F"], noise)
    wav = np.clip(tts.vocode(res["mel"]), -1, 1).astype("<f4")
    captured["z"].astype("<f4").tofile(out / f"{name}.noise.f32")
    wav.tofile(out / f"{name}.wav.f32")
    manifest[name] = {"chunk": chunk, "ids": [int(i) for i in tts._ids(chunk)], "samples": int(wav.size)}
(out / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")
print(json.dumps(manifest, ensure_ascii=False)[:400])
