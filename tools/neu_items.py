"""Builds SkyGlass's item table from the NotEnoughUpdates-REPO (MIT): every item's name, and the one recipe the planner works with -
the forge if it has one, else the crafting table, else an NPC shop (for what can only be bought; Ironman cannot use the Bazaar).
Downloaded files are untrusted data: they are only read as JSON, never executed.

usage: python3 -I neu_items.py <NotEnoughUpdates-REPO master.zip> <out.json.gz>
       (the zip: https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/archive/refs/heads/master.zip)

Output: {"ID": {"n": "Name", "r": [seconds, count, [[id, qty], ...]]}} - seconds: forge time, -1 crafting table, -2 NPC shop.
"""
import gzip
import json
import re
import sys
import zipfile

SLOTS = ("A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3")
# raw materials that only come from mining, farming or mobs - or have an "uncraft" recipe back from their block (a cycle): never expanded
BASE = set("""DIAMOND IRON_INGOT GOLD_INGOT COAL REDSTONE INK_SACK-4 INK_SACK:4 EMERALD SLIME_BALL QUARTZ WHEAT CARROT_ITEM POTATO_ITEM MELON
PUMPKIN SUGAR_CANE CACTUS NETHER_STALK COCOA INK_SACK-3 INK_SACK:3 STRING ENDER_PEARL BONE ROTTEN_FLESH SPIDER_EYE SULPHUR GUNPOWDER BLAZE_ROD
MAGMA_CREAM GHAST_TEAR GLOWSTONE_DUST PRISMARINE_SHARD PRISMARINE_CRYSTALS CLAY_BALL RAW_FISH RAW_FISH-1 RAW_FISH-2 RAW_FISH-3 SNOW_BALL
ICE OBSIDIAN COBBLESTONE STONE SAND GRAVEL ENDER_STONE NETHERRACK LOG LOG_2 LOG-1 LOG-2 LOG-3 LOG_2-1 SEEDS FEATHER LEATHER RABBIT_HIDE
RAW_CHICKEN PORK MUTTON RABBIT RABBIT_FOOT MUSHROOM_COLLECTION RED_MUSHROOM BROWN_MUSHROOM FLINT HARD_STONE MITHRIL_ORE TITANIUM_ORE
GLACITE UMBER TUNGSTEN SKYBLOCK_COIN""".split())
ID_QTY = re.compile(r"^([A-Za-z0-9_:\-;]+):(\d+(?:\.\d+)?)$")
CODES = re.compile("§.")
PUA = re.compile("[-]")


RARITIES = ["Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic"]


def clean(s):
    return PUA.sub("", CODES.sub("", s or "")).strip()


def pet_name(iid, name):
    """'[Lvl {LVL}] Ammonite' (id AMMONITE;4) -> 'Ammonite Pet (Legendary)'; other names as they are."""
    if "{LVL}" not in name:
        return name
    base = re.sub(r"^\[Lvl \{LVL}]\s*", "", name).strip()
    tier = iid.rsplit(";", 1)[-1] if ";" in iid else ""
    rarity = RARITIES[int(tier)] if tier.isdigit() and int(tier) < len(RARITIES) else ""
    return base + " Pet" + (" (" + rarity + ")" if rarity else "")


def parse(entries):
    out = {}
    for e in entries:
        if not isinstance(e, str) or not e.strip():
            continue
        m = ID_QTY.match(e.strip())
        if not m:
            continue
        iid, q = m.group(1), float(m.group(2))
        out[iid] = out.get(iid, 0) + q
    return out


def main():
    z = zipfile.ZipFile(sys.argv[1])
    names = {}
    cands = {}  # id -> [(rank, seconds, count, {id: qty})]; rank 0 forge, 1 crafting, 2 NPC shop

    def add(out, rank, secs, count, ins):
        if ins and out not in ins:
            cands.setdefault(out, []).append((rank, secs, max(1, count), ins))

    for n in z.namelist():
        if "/items/" not in n or not n.endswith(".json"):
            continue
        try:
            d = json.loads(z.read(n).decode("utf-8"))
        except Exception:
            continue
        if not isinstance(d, dict) or not isinstance(d.get("internalname"), str):
            continue
        iid = d["internalname"]
        names[iid] = pet_name(iid, clean(d.get("displayname")))
        grid = d.get("recipe")
        if isinstance(grid, dict):
            add(iid, 1, -1, int(float(grid.get("count") or 1)), parse(grid.get(k) for k in SLOTS))
        for r in d.get("recipes") or []:
            if not isinstance(r, dict):
                continue
            t = r.get("type")
            out = r.get("overrideOutputId") or iid
            if t == "forge":
                add(out, 0, int(float(r.get("duration") or 0)), int(float(r.get("count") or 1)), parse(r.get("inputs") or []))
            elif t in (None, "crafting") and any(k in r for k in SLOTS):
                add(out, 1, -1, int(float(r.get("count") or 1)), parse(r.get(k) for k in SLOTS))
            elif t == "npc_shop":
                m = ID_QTY.match((r.get("result") or "").strip())
                if m:
                    add(m.group(1), 2, -2, int(float(m.group(2))), parse(r.get("cost") or []))

    def uses(a, b):  # does some recipe of a need b?
        return any(b in c[3] for c in cands.get(a, []))

    table = {}
    for iid, name in names.items():
        row = {"n": name}
        if iid not in BASE:
            ok = []
            for c in cands.get(iid, []):
                # an "uncraft" back from a compacted form (9 ingots from a block, 160 from an enchanted one) would be a cycle: left out
                if c[2] > 1 and any(uses(i, iid) for i in c[3]):
                    continue
                ok.append(c)
            ok.sort(key=lambda c: c[0])
            if ok:
                rank, secs, count, ins = ok[0]
                row["r"] = [secs, count, [[k, int(v) if float(v).is_integer() else v] for k, v in ins.items()]]
        table[iid] = row
    # ingredients that only exist in recipes (no file of their own) still get a row, so they have a name
    for row in list(table.values()):
        for k, _ in row.get("r", [0, 0, []])[2]:
            table.setdefault(k, {"n": ""})
    with gzip.open(sys.argv[2], "wt", encoding="utf-8") as f:
        json.dump(table, f, ensure_ascii=False, separators=(",", ":"))
    with_r = sum(1 for r in table.values() if "r" in r)
    kinds = {}
    for r in table.values():
        if "r" in r:
            k = "forge" if r["r"][0] >= 0 else "craft" if r["r"][0] == -1 else "npc"
            kinds[k] = kinds.get(k, 0) + 1
    print(f"items: {len(table)}, with a recipe: {with_r} {kinds}")


if __name__ == "__main__":
    main()
