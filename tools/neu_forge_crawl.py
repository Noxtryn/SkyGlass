"""Fetches the NotEnoughUpdates-REPO (MIT) item files of the forge items and everything their recipes need, and writes a compact
recipe table for SkyGlass's forge planner. Downloaded files are untrusted data: only parsed as JSON, never executed.

usage: python3 -I neu_forge_crawl.py <download-dir> <out.json>
"""
import json
import os
import re
import sys
import time
import urllib.request

SEEDS = """REFINED_DIAMOND REFINED_MITHRIL REFINED_TITANIUM REFINED_UMBER REFINED_TUNGSTEN REFINED_MINERAL FUEL_TANK BEJEWELED_HANDLE DRILL_ENGINE
GOLDEN_PLATE MITHRIL_PLATE TUNGSTEN_PLATE UMBER_PLATE PERFECT_PLATE GEMSTONE_MIXTURE GLACITE_AMALGAMATION
MITHRIL_DRILL_1 MITHRIL_DRILL_2 TITANIUM_DRILL_1 TITANIUM_DRILL_2 TITANIUM_DRILL_3 TITANIUM_DRILL_4 GEMSTONE_DRILL_1 GEMSTONE_DRILL_2
GEMSTONE_DRILL_3 GEMSTONE_DRILL_4 DIVAN_DRILL GEMSTONE_GAUNTLET DIVAN_HELMET DIVAN_CHESTPLATE DIVAN_LEGGINGS DIVAN_BOOTS DIVAN_PENDANT
DIVAN_POWDER_COATING MITHRIL_FUEL_TANK MITHRIL_DRILL_ENGINE TITANIUM_FUEL_TANK TITANIUM_DRILL_ENGINE GEMSTONE_FUEL_TANK
RUBY_POLISHED_DRILL_ENGINE SAPPHIRE_POLISHED_DRILL_ENGINE AMBER_POLISHED_DRILL_ENGINE PERFECTLY_CUT_FUEL_TANK GOBLIN_OMELETTE
GOBLIN_OMELETTE_BLUE_CHEESE GOBLIN_OMELETTE_PESTO GOBLIN_OMELETTE_SPICY GOBLIN_OMELETTE_SUNNY_SIDE BEACON_1 BEACON_2 BEACON_3 BEACON_4
BEACON_5 PICKONIMBUS POWER_CRYSTAL SCORCHED_POWER_CRYSTAL TITANIUM_TALISMAN TITANIUM_RING TITANIUM_ARTIFACT TITANIUM_RELIC
PETRIFIED_STARFALL PURE_MITHRIL PET_ITEM_PURE_MITHRIL_GEM SKELETON_KEY TUNGSTEN_KEY UMBER_KEY PORTABLE_CAMPFIRE FORGE_TRAVEL_SCROLL
MITHRIL_INFUSION FRIGID_HUSK FROZEN_SCYTHE GLACITE_HELMET GLACITE_CHESTPLATE GLACITE_LEGGINGS GLACITE_BOOTS MINERAL_HELMET
MINERAL_CHESTPLATE MINERAL_LEGGINGS MINERAL_BOOTS GLOSSY_MINERAL_HELMET GLOSSY_MINERAL_CHESTPLATE GLOSSY_MINERAL_LEGGINGS
GLOSSY_MINERAL_BOOTS BEJEWELED_COLLAR REFINED_MITHRIL_PICKAXE REFINED_TITANIUM_PICKAXE MITHRIL_GAUNTLET TITANIUM_GAUNTLET
GOBLIN_HELMET GOBLIN_CHESTPLATE GOBLIN_LEGGINGS GOBLIN_BOOTS STARFALL_SEASONING""".split()

# base materials that only come from mining / mobs or have an "uncraft" recipe back from their block (a cycle): never expanded
BASE = set("""DIAMOND IRON_INGOT GOLD_INGOT COAL REDSTONE INK_SACK-4 EMERALD SLIME_BALL QUARTZ WHEAT CARROT_ITEM POTATO_ITEM MELON
PUMPKIN SUGAR_CANE CACTUS NETHER_STALK COCOA INK_SACK-3 STRING ENDER_PEARL BONE ROTTEN_FLESH SPIDER_EYE GUNPOWDER BLAZE_ROD
MAGMA_CREAM GHAST_TEAR GLOWSTONE_DUST PRISMARINE_SHARD PRISMARINE_CRYSTALS CLAY_BALL RAW_FISH SNOW_BALL ICE OBSIDIAN COBBLESTONE
STONE SAND GRAVEL ENDER_STONE NETHERRACK LOG LOG_2 SEEDS FEATHER LEATHER RABBIT_HIDE RAW_CHICKEN PORK MUTTON RABBIT""".split())

ID_QTY = re.compile(r"^([A-Za-z0-9_:\-;]+):(\d+(?:\.\d+)?)$")
URL = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/{}.json"


def fetch(dirpath, iid):
    fn = os.path.join(dirpath, iid.replace(":", "-").replace(";", "-") + ".json")
    if os.path.exists(fn):
        with open(fn, encoding="utf-8") as f:
            txt = f.read()
        return None if txt == "404" else json.loads(txt)
    try:
        with urllib.request.urlopen(URL.format(iid.replace(":", "-")), timeout=30) as r:
            txt = r.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        txt = "404" if e.code == 404 else None
    except Exception:
        txt = None
    if txt is None:
        return None
    with open(fn, "w", encoding="utf-8") as f:
        f.write(txt)
    time.sleep(0.05)
    return None if txt == "404" else json.loads(txt)


def parse_inputs(entries):
    out = {}
    for e in entries:
        if not isinstance(e, str) or not e:
            continue
        m = ID_QTY.match(e.strip())
        if not m:
            continue
        iid, q = m.group(1), float(m.group(2))
        out[iid] = out.get(iid, 0) + q
    return out


def clean_name(s):
    return re.sub(r"§.", "", s or "").strip()


def main():
    dl, out_path = sys.argv[1], sys.argv[2]
    os.makedirs(dl, exist_ok=True)
    items, queue, seen = {}, list(SEEDS), set()
    while queue and len(seen) < 900:
        iid = queue.pop(0)
        if iid in seen:
            continue
        seen.add(iid)
        d = fetch(dl, iid)
        if not isinstance(d, dict):
            continue
        entry = {"name": clean_name(d.get("displayname"))}
        if iid not in BASE:
            recipe = None
            for r in d.get("recipes") or []:
                if isinstance(r, dict) and r.get("type") == "forge":
                    ins = parse_inputs(r.get("inputs") or [])
                    if ins:
                        recipe = {"forge": int(r.get("duration") or 0), "n": int(r.get("count") or 1), "in": ins}
                        break
            if recipe is None:
                grid = d.get("recipe")
                if not isinstance(grid, dict):
                    for r in d.get("recipes") or []:
                        if isinstance(r, dict) and r.get("type") in (None, "crafting") and any(k in r for k in ("A1", "B2", "C3")):
                            grid = r
                            break
                if isinstance(grid, dict):
                    ins = parse_inputs([grid.get(k) for k in ("A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3")])
                    if ins:
                        recipe = {"forge": -1, "n": int(grid.get("count") or 1), "in": ins}
            if recipe is not None and iid not in recipe["in"]:
                entry["r"] = recipe
                for k in recipe["in"]:
                    if k not in seen:
                        queue.append(k)
        items[iid] = entry
    # keep it small: names, and recipes as [duration seconds (-1 = crafting), count, [[id, qty], ...]]
    table = {}
    for iid, e in sorted(items.items()):
        row = {"n": e["name"]}
        if "r" in e:
            r = e["r"]
            row["r"] = [r["forge"], r["n"], [[k, (int(v) if float(v).is_integer() else v)] for k, v in r["in"].items()]]
        table[iid] = row
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(table, f, ensure_ascii=False, separators=(",", ":"))
    forge = sum(1 for e in items.values() if "r" in e and e["r"]["forge"] >= 0)
    craft = sum(1 for e in items.values() if "r" in e and e["r"]["forge"] < 0)
    print("items", len(items), "forge", forge, "crafting", craft, "fetched", len(seen))


if __name__ == "__main__":
    main()
