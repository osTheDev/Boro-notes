"""Fetches the public-domain 1909 Rider-Waite-Smith scans from Wikimedia Commons.

Runs in CI (.github/workflows/tarot-art.yml), never in the app build, and only uploads its output
as a workflow artifact: the shrunk images are reviewed and committed by hand to
app/src/main/assets/tarot. Without cards.txt it only lists candidate files with their licences
(out/commons-list.txt); with cards.txt ("<card id> <Commons file name>" per line) it also writes
out/tarot/NN.jpg and out/tarot/CREDITS.txt.
"""
import io, json, os, time, urllib.parse, urllib.request

API = "https://commons.wikimedia.org/w/api.php"
UA = {"User-Agent": "tarot-art-fetch/1.0 (one-off asset fetch)"}
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.getcwd(), "out")


def get(url):
    for attempt in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except Exception as e:  # noqa
            print("retry", url, e)
            time.sleep(3 * (attempt + 1))
    raise SystemExit("failed: " + url)


def api(**params):
    params.update(format="json")
    return json.loads(get(API + "?" + urllib.parse.urlencode(params)))


def info(titles):
    out = {}
    for i in range(0, len(titles), 40):
        d = api(action="query", prop="imageinfo", iiprop="url|size|extmetadata", titles="|".join(titles[i:i + 40]))
        for p in d["query"]["pages"].values():
            ii = (p.get("imageinfo") or [{}])[0]
            md = ii.get("extmetadata", {})
            out[p["title"]] = dict(
                url=ii.get("url"), w=ii.get("width"), h=ii.get("height"),
                licence=md.get("LicenseShortName", {}).get("value"),
                date=md.get("DateTimeOriginal", {}).get("value"),
            )
    return out


def listing():
    lines = []
    for cat in ["Category:Rider-Waite tarot deck (Roses & Lilies)", "Category:Rider-Waite tarot deck", "Category:Rider–Waite tarot deck"]:
        titles, cont = [], {}
        while True:
            d = api(action="query", list="categorymembers", cmtitle=cat, cmtype="file", cmlimit=500, **cont)
            titles += [m["title"] for m in d.get("query", {}).get("categorymembers", [])]
            if "continue" not in d:
                break
            cont = {"cmcontinue": d["continue"]["cmcontinue"]}
        lines.append(f"## {cat}: {len(titles)} files")
        meta = info(titles) if titles else {}
        for t in titles:
            m = meta.get(t, {})
            lines.append(f"{t}\t{m.get('w')}x{m.get('h')}\t{m.get('licence')}\t{m.get('date')}")
    with open(os.path.join(OUT, "commons-list.txt"), "w") as f:
        f.write("\n".join(lines) + "\n")


def download():
    from PIL import Image
    rows = [l.split(" ", 1) for l in open(os.path.join(HERE, "cards.txt")).read().splitlines() if l.strip() and not l.startswith("#")]
    meta = info(["File:" + name for _, name in rows])
    dest = os.path.join(OUT, "tarot")
    os.makedirs(dest, exist_ok=True)
    credits = ["Rider-Waite-Smith tarot, art by Pamela Colman Smith, first published 1909 by William Rider & Son.",
               "Public domain in the US (published before 1930). Scans from Wikimedia Commons:", ""]
    for cid, name in rows:
        m = meta["File:" + name]
        img = Image.open(io.BytesIO(get(m["url"]))).convert("RGB")
        img.thumbnail((440, 760), Image.LANCZOS)
        img.save(os.path.join(dest, f"{int(cid):02d}.jpg"), "JPEG", quality=84, optimize=True)
        credits.append(f"{int(cid):02d}.jpg  File:{name}  ({m.get('licence')})")
        time.sleep(0.3)
    with open(os.path.join(dest, "CREDITS.txt"), "w") as f:
        f.write("\n".join(credits) + "\n")


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    listing()
    if os.path.exists(os.path.join(HERE, "cards.txt")):
        download()
