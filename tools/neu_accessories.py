"""Builds SkyGlass's accessory and pet-level tables from the NotEnoughUpdates-REPO (MIT).
Downloaded files are untrusted data: they are only read as JSON, never executed.

usage: python3 -I neu_accessories.py <NotEnoughUpdates-REPO master.zip> <constants/parents.json> <constants/pets.json> <out dir>

Writes into <out dir>:
  accessories.tsv  - one accessory per line: ID, base rarity, family (the id of its lowest tier), tier in the family (0 = lowest),
                     "x" when it is never suggested as missing (NEU's ignored list: unobtainable, Rift, Bingo, ...)
  pet_levels.json  - the XP each pet level needs, the start offset per rarity and the pets with their own levelling (max level 200)
The accessories are the items whose last lore line says ACCESSORY; the families come from misc.json's talisman_upgrades and parents.json.
"""
import json
import re
import sys
import zipfile

CODES = re.compile("§.")
LAST = re.compile(r"^(?:a )?(COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|VERY SPECIAL|ULTIMATE|ADMIN)(?: DUNGEON)? (?:ACCESSORY|HATCESSORY)(?: a)?$")
ORDER = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY SPECIAL", "ULTIMATE", "ADMIN"]
# never suggested as missing, beside NEU's list: the Rift Prism is imbued at Erihann (+11), not kept in the bag
EXTRA_IGNORED = {"RIFT_PRISM"}


def main():
    z = zipfile.ZipFile(sys.argv[1])
    parents = json.load(open(sys.argv[2], encoding="utf-8"))
    pets = json.load(open(sys.argv[3], encoding="utf-8"))
    out = sys.argv[4].rstrip("/\\")

    rarity = {}
    misc = None
    for n in z.namelist():
        if n.endswith("/constants/misc.json"):
            misc = json.loads(z.read(n).decode("utf-8"))
            continue
        if "/items/" not in n or not n.endswith(".json"):
            continue
        try:
            d = json.loads(z.read(n).decode("utf-8"))
        except Exception:
            continue
        if not isinstance(d, dict) or not isinstance(d.get("internalname"), str):
            continue
        lore = [CODES.sub("", l).strip() for l in d.get("lore") or [] if isinstance(l, str)]
        lore = [l for l in lore if l]
        if not lore:
            continue
        m = LAST.match(lore[-1])
        if m:
            rarity[d["internalname"]] = m.group(1)

    upgrades = (misc or {}).get("talisman_upgrades") or {}
    ignored = set((misc or {}).get("ignored_talisman") or []) | EXTRA_IGNORED

    # families: everything joined by an upgrade or a parent link (only links between two accessories)
    root = {i: i for i in rarity}

    def find(i):
        while root[i] != i:
            root[i] = root[root[i]]
            i = root[i]
        return i

    def join(a, b):
        if a in rarity and b in rarity:
            root[find(a)] = find(b)

    for low, ups in upgrades.items():
        for u in ups if isinstance(ups, list) else []:
            join(low, u)
    for p, kids in parents.items():
        for k in kids if isinstance(kids, list) else []:
            join(p, k)

    # how many tiers sit below each accessory (talisman_upgrades lists every higher tier for each lower one)
    below = {i: 0 for i in rarity}
    for low, ups in upgrades.items():
        if low not in rarity:
            continue
        for u in ups if isinstance(ups, list) else []:
            if u in below:
                below[u] += 1

    fams = {}
    for i in rarity:
        fams.setdefault(find(i), []).append(i)
    rows = []
    for members in fams.values():
        members.sort(key=lambda i: (below[i], ORDER.index(rarity[i]), i))
        first = members[0]
        for t, i in enumerate(members):
            rows.append((i, rarity[i], first, t, "x" if i in ignored else ""))
    rows.sort()
    with open(out + "/accessories.tsv", "w", encoding="utf-8", newline="\n") as f:
        for r in rows:
            f.write("\t".join(str(c) for c in r) + "\n")

    levels = {
        "levels": [int(x) for x in pets["pet_levels"]],
        "offset": {k: int(v) for k, v in pets["pet_rarity_offset"].items()},
        "custom": {},
    }
    for pet, c in (pets.get("custom_pet_leveling") or {}).items():
        e = {}
        if "max_level" in c:
            e["max"] = int(c["max_level"])
        if isinstance(c.get("pet_levels"), list):
            e["levels"] = [int(x) for x in c["pet_levels"]]
            e["append"] = int(c.get("type", 0)) == 1  # type 1: these levels come after the normal ones
        if isinstance(c.get("rarity_offset"), dict):
            e["offset"] = {k: int(v) for k, v in c["rarity_offset"].items()}
        if e:
            levels["custom"][pet] = e
    with open(out + "/pet_levels.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump(levels, f, separators=(",", ":"))

    multi = sum(1 for m in fams.values() if len(m) > 1)
    print(f"accessories: {len(rows)} in {len(fams)} families ({multi} with upgrades), ignored: {sum(1 for r in rows if r[4])}")
    print(f"pet levels: {len(levels['levels'])}, custom: {sorted(levels['custom'])}")


if __name__ == "__main__":
    main()
