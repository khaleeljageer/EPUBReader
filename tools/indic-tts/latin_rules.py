"""Dumps the reference Latin rule fallback and letter names (translit-1.2, Tamil) for the Kotlin port's tests.

latin_rules.tsv: word \t rule_translit(word) \t spell_letters(word)
Usage: python latin_rules.py <model repo> <out.tsv> [/usr/share/dict/words]
"""
import random, re, sys
from pathlib import Path
repo, out = Path(sys.argv[1]), Path(sys.argv[2])
sys.path.insert(0, str(repo))
from indic_tiny_tts.textnorm._translit import rules, core
words_file = sys.argv[3] if len(sys.argv) > 3 else None
rng = random.Random(11)
if words_file:
    words = sorted({w.strip().lower() for w in open(words_file) if re.fullmatch(r"[a-z]{2,14}", w.strip().lower())})
    words = rng.sample(words, 3000)
else:
    words = ["".join(rng.choice("abcdefghijklmnopqrstuvwxyz") for _ in range(rng.randint(2, 10))) for _ in range(3000)]
extra = ["nation", "chhota", "exam", "quick", "cycle", "happy", "yes", "bank", "ink", "lamp", "nanda", "coffee",
         "ayurveda", "photo", "zoo", "thanks", "hdfc", "x", "street", "data"]
with open(out, "w", encoding="utf-8") as f:
    for w in extra + words:
        f.write(f"{w}\t{rules.rule_translit(w, 'ta')}\t{core.spell_letters(w, 'ta')}\n")
