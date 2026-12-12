#!/usr/bin/env python3
"""Builds the bundled offline city and country data for Mawaqit Salah 2.0.

Input  : GeoNames cities5000 dump, GeoNames alternateNamesV2 dump, CLDR territory names.
Output : app/src/main/assets/cities.tsv.gz and app/src/main/assets/countries.tsv.gz

City row: en, ar, fa, ur, tr, fr, de, es, it, local, blob, lat, lon, tz, cc, pop
Country row: cc, en, ar, fa, ur, tr, fr, de, es, it
"""
import gzip, json, os, sys, unicodedata

DATA = "/downloads/data"
OUT = "app/src/main/assets"
LANGS = ["ar", "fa", "ur", "tr", "fr", "de", "es", "it"]

ARABIC_DIACRITICS = dict.fromkeys(range(0x0610, 0x061B))
ARABIC_DIACRITICS.update(dict.fromkeys(range(0x064B, 0x0660)))
ARABIC_DIACRITICS.update({0x0670: None, 0x0640: None})


def norm_arabic(s):
    s = s.translate(ARABIC_DIACRITICS)
    s = (s.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
          .replace("ى", "ي").replace("ة", "ه").replace("ؤ", "و").replace("ئ", "ي"))
    return s


def norm(s):
    s = unicodedata.normalize("NFKD", s)
    s = "".join(c for c in s if not unicodedata.combining(c))
    s = s.lower()
    s = norm_arabic(s)
    out = []
    for ch in s:
        if ch.isalnum() or ch.isspace() or "\u0600" <= ch <= "\u06ff":
            out.append(ch)
        else:
            out.append(" ")
    return " ".join("".join(out).split())


def main():
    # 1. names by language for the cities we keep
    cities = {}
    with open(os.path.join(DATA, "cities5000.txt"), encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if len(p) < 18:
                continue
            gid, name, ascii_name, alt, lat, lon, fclass, fcode, cc = p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8]
            pop = p[14]
            tz = p[17]
            if not tz:
                continue
            cities[gid] = {
                "name": name, "ascii": ascii_name, "alt": alt, "lat": float(lat), "lon": float(lon),
                "cc": cc, "pop": int(pop or 0), "tz": tz, "names": {}, "extra": [],
            }
    print("cities", len(cities), file=sys.stderr)

    # 2. localised names
    with open(os.path.join(DATA, "alternateNamesV2.txt"), encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if len(p) < 5:
                continue
            c = cities.get(p[1])
            if c is None:
                continue
            lang, alt_name = p[2], p[3]
            preferred = p[4] == "1"
            if lang in LANGS:
                cur = c["names"].get(lang)
                if cur is None or (preferred and not cur[1]):
                    c["names"][lang] = (alt_name, preferred)
            elif lang in ("", "link", "post", "abbr", "iata", "icao"):
                if alt_name and len(c["extra"]) < 8 and len(alt_name) <= 32:
                    low = alt_name.lower()
                    if not any(k in low for k in ("http", "www", "wiki", "loc.gov", ".org", ".com")):
                        c["extra"].append(alt_name)

    # 3. countries from CLDR
    countries = {}
    for lang in ["en"] + LANGS:
        path = os.path.join(DATA, "cldr", "%s.json" % lang)
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        ter = data["main"][lang]["localeDisplayNames"]["territories"]
        for code, label in ter.items():
            if len(code) != 2 or not code.isalpha() or not code.isupper():
                continue
            countries.setdefault(code, {})[lang] = label
    # keep only real ISO codes present in the city dump
    used = sorted({c["cc"] for c in cities.values()})
    os.makedirs(OUT, exist_ok=True)
    with gzip.open(os.path.join(OUT, "countries.tsv.gz"), "wt", encoding="utf-8", compresslevel=9) as f:
        for code in used:
            row = countries.get(code, {})
            f.write("\t".join([code] + [row.get(l, row.get("en", code)) for l in ["en"] + LANGS]) + "\n")
    print("countries", len(used), file=sys.stderr)

    # 4. cities asset
    rows = []
    for gid, c in cities.items():
        n = {k: v[0] for k, v in c["names"].items()}
        en = c["name"] if c["name"].isascii() else c["ascii"]
        local = c["name"]
        blob_src = [en, local, n.get("ar", ""), n.get("fa", ""), n.get("ur", ""), n.get("tr", ""),
                    n.get("fr", ""), n.get("de", ""), n.get("es", ""), n.get("it", "")]
        blob_src += c["extra"]
        blob = norm(" ".join([b for b in blob_src if b]))
        seen, parts = set(), []
        for word in blob.split():
            if word not in seen:
                seen.add(word)
                parts.append(word)
        blob = " ".join(parts)[:160]
        rows.append((c["pop"], [en, n.get("ar", ""), n.get("fa", ""), n.get("ur", ""), n.get("tr", ""),
                                n.get("fr", ""), n.get("de", ""), n.get("es", ""), n.get("it", ""),
                                local, blob, "%.5f" % c["lat"], "%.5f" % c["lon"], c["tz"],
                                c["cc"], str(c["pop"])]))
    rows.sort(key=lambda r: (-r[0], r[1][0]))
    with gzip.open(os.path.join(OUT, "cities.tsv.gz"), "wt", encoding="utf-8", compresslevel=9) as f:
        for _, r in rows:
            f.write("\t".join(r) + "\n")
    print("written", len(rows), file=sys.stderr)


if __name__ == "__main__":
    main()
