"""Prototyp des Abgleichs Text -> Blöcke (wird in Java nachgebaut). Aufruf: abgleich.py BLOECKE.json SPRACHE TEXT...
Regeln: ganzer Blockname als Wortfolge; deutsche/englische Endungen (Plural, Fälle) zählen mit; ab 6 Buchstaben
1 Fehler, ab 12 Buchstaben 2 Fehler erlaubt (Damerau-Levenshtein, Leerzeichen zählen nicht); kürzere nur exakt.
Anders getrennte Wörter („deep slate“, „tief in schiefer“) zählen, aber nicht mit einem Füllwort am Rand („und steine“)."""
import json, re, sys

FUELL = {"de": {"und", "oder", "der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "in", "im", "ist", "zu", "mit", "auf", "an", "am", "so", "da", "ja", "nein", "nicht", "noch", "mal", "ich", "du", "er", "es", "wir", "ihr", "sie"},
        "en": {"and", "or", "the", "a", "an", "of", "in", "is", "to", "on", "at", "it", "so", "i", "you", "we", "he", "she", "they", "some", "my", "your", "this", "that"}}

def norm(t):
    t = t.lower().replace("’", "'").replace("'", "")
    return re.sub(r"\s+", " ", re.sub(r"[^\w ]+", " ", t)).strip()

def dist(a, b, maxd):
    if abs(len(a) - len(b)) > maxd: return maxd + 1
    prev2, prev = None, list(range(len(b) + 1))
    for i in range(1, len(a) + 1):
        cur = [i] + [0] * len(b)
        for j in range(1, len(b) + 1):
            c = 0 if a[i-1] == b[j-1] else 1
            cur[j] = min(prev[j] + 1, cur[j-1] + 1, prev[j-1] + c)
            if prev2 and i > 1 and j > 1 and a[i-1] == b[j-2] and a[i-2] == b[j-1]:
                cur[j] = min(cur[j], prev2[j-2] + 1)
        if min(cur) > maxd: return maxd + 1
        prev2, prev = prev, cur
    return prev[-1]

ENDUNGEN = {"de": ["", "e", "en", "n", "s", "es", "er", "em"], "en": ["", "s", "es"]}

def treffer(names, lang, text):
    words = norm(text).split()
    hits = {}
    for bid, name in names:
        nw = norm(name).split()
        key = "".join(nw); k = len(nw)
        maxd = 2 if len(key) >= 12 else 1 if len(key) >= 6 else 0
        # Wortfolgen gleicher Länge sowie eins kürzer/länger (Whisper trennt oder verbindet Wörter: „deep slate“)
        for n in {k - 1, k, k + 1, k + 2}:
            if n < 1: continue
            for i in range(len(words) - n + 1):
                ws = words[i:i+n]
                if n != k and (ws[0] in FUELL[lang] or ws[-1] in FUELL[lang]) and not set(ws) <= set(nw): continue
                cand = "".join(ws)
                for e in ENDUNGEN[lang]:
                    if e and not cand.endswith(e): continue
                    stem = cand[:len(cand)-len(e)] if e else cand
                    d = 0 if stem == key else dist(stem, key, maxd)
                    if d <= maxd:
                        if bid not in hits or d < hits[bid][1]: hits[bid] = (" ".join(words[i:i+n]), d)
    return hits

if __name__ == "__main__":
    rows = json.load(open(sys.argv[1])); lang = sys.argv[2]
    names = [(r[0], r[1] if lang == "en" else r[2]) for r in rows]
    for t in sys.argv[3:]:
        h = treffer(names, lang, t)
        print(f"{t!r:55} -> " + (", ".join(f"{b} ({w!r}, {d})" for b, (w, d) in sorted(h.items())) or "-"))
