"""Dumps reference normaliser output (Python indic-tiny-tts) for the Kotlin port's tests.

numbers.tsv: n \t words           (cardinals)
corpus.tsv:  raw sentence \t normalised text, from every Tamil EPUB given
"""
import html
import random
import re
import sys
import zipfile
from pathlib import Path

repo, out = Path(sys.argv[1]), Path(sys.argv[2])
epubs = [Path(p) for p in sys.argv[3:]]
sys.path.insert(0, str(repo))
from indic_tiny_tts.export.onnx_infer import TinyTTSOnnx  # noqa: E402
from indic_tiny_tts.textnorm import numbers  # noqa: E402
import warnings  # noqa: E402

warnings.simplefilter("ignore")
tts = TinyTTSOnnx.__new__(TinyTTSOnnx)  # frontend only, no ONNX sessions
import json  # noqa: E402

cfg = json.loads((repo / "config.json").read_text(encoding="utf-8"))
from indic_tiny_tts.frontend.tokenizer import Tokenizer  # noqa: E402

tts.config, tts.lang, tts.tokenizer = cfg, "ta", Tokenizer.from_dict(cfg["vocab"])

out.mkdir(parents=True, exist_ok=True)
rng = random.Random(7)
ns = list(range(0, 2101)) + [rng.randrange(10**k, 10**(k + 1)) for k in range(3, 9) for _ in range(60)]
with open(out / "numbers.tsv", "w", encoding="utf-8") as f:
    for n in ns:
        f.write(f"{n}\t{tts.normalize(str(n))}\n")

sent_end = re.compile(r"(?<=[.?!])\s+")
rows = []
for epub in epubs:
    with zipfile.ZipFile(epub) as z:
        for name in sorted(n for n in z.namelist() if n.endswith((".xhtml", ".html", ".htm"))):
            doc = z.read(name).decode("utf-8", "ignore")
            for p in re.findall(r"<p[^>]*>(.*?)</p>", doc, re.S):
                text = re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", "", p))).strip()
                for s in sent_end.split(text):
                    if len(s) > 3 and re.search("[஀-௿]", s):
                        rows.append(s)
rng.shuffle(rows)
rows = rows[:4000]
with open(out / "corpus.tsv", "w", encoding="utf-8") as f:
    for s in rows:
        f.write(f"{s.replace(chr(9), ' ')}\t{tts.normalize(s)}\n")
print(len(ns), "numbers,", len(rows), "sentences")
