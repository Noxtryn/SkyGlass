"""Builds the island paths and the fairy souls that go with them (23.12.2026: one tool instead of shrepo_mines.py and shrepo_islands.mjs).

    python -I tools/shrepo_graphs.py <folder with the REPO's constants/island_graphs/*.json> <NEU-REPO's constants/fairy_souls.json> <out dir>

Sources, nothing is fetched here: the SkyHanni-REPO (github.com/SkyHanniStudios/SkyHanni-REPO, MIT, Copyright (c) 2022 hannibal2) and the
NotEnoughUpdates-REPO (github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT, Copyright (c) 2020 Moulberry). Their LICENSE files lie next to
the data as <name>.LICENSE.txt.

Per island: "nodes" [[x, y, z], ...], "edges" [[neighbour index, ...], ...] (a way down can be one-way), "named" [[index, name, tag], ...] for the
nodes worth going to (NPCs, places, areas, warps, emissaries) and "points" {kind: [[x, y, z], ...]}: "soul" - where a fairy soul is reached -,
"relic" in the Spider's Den and the ores and gemstones of the Glacite Tunnels by their names.

fairy_souls.json: {island: [[x, y, z], ...]}, the souls' own blocks. The tool stops when a soul has no node that leads to it: then one of the two
sources is older than the other, and the guide would show souls that are not there.
"""
import gzip
import json
import math
import os
import re
import sys

KEEP = ("npc", "mines_emissary", "poi", "small_area", "area", "warp")
FILES = {
    "mining_graphs": {"deep": "DEEP_CAVERNS", "dwarven": "DWARVEN_MINES", "hollows": "CRYSTAL_HOLLOWS"},
    "farming_graph": {"farming": "THE_FARMING_ISLANDS"},
    "spider_graph": {"spider": "SPIDER_DEN"},
    "tunnels_graph": {"tunnels": "GLACITE_TUNNELS"},
    "island_graphs": {"hub": "HUB", "park": "THE_PARK", "galatea": "GALATEA", "torrhus": "TORRHUS_CANYON", "winter": "WINTER", "rift": "THE_RIFT", "safari": "SAFARI", "end": "THE_END",
                      "crimson": "CRIMSON_ISLE", "gold": "GOLD_MINES", "dungeon_hub": "DUNGEON_HUB", "bayou": "BACKWATER_BAYOU", "lotus": "LOTUS_ATOLL"},
}
# our island name, the NEU-REPO's key, the graphs its souls are reached on
SOULS = [("Hub", "hub", ["hub"]), ("Spider's Den", "combat_1", ["spider"]), ("Crimson Isle", "crimson_isle", ["crimson"]), ("The End", "combat_3", ["end"]), ("The Park", "foraging_1", ["park"]),
         ("Galatea", "foraging_2", ["galatea"]), ("Farming Islands", "farming_1", ["farming"]), ("Gold Mine", "mining_1", ["gold"]), ("Deep Caverns", "mining_2", ["deep"]),
         ("Dwarven Mines", "mining_3", ["dwarven", "tunnels"]), ("Jerry's Workshop", "winter", ["winter"]), ("Dungeon Hub", "dungeon_hub", ["dungeon_hub"]), ("Backwater Bayou", "fishing_1", ["bayou"]),
         ("Lotus Atoll", "lotus_atoll", ["lotus"]), ("Torrhus Canyon", "foraging_3", ["torrhus"]), ("Critter Safari", "safari", ["safari"])]


def graph(path, ores):
    raw = json.load(open(path, encoding="utf-8"))
    index = {k: i for i, k in enumerate(raw)}
    nodes, edges, named, points = [], [], [], {}
    for k, n in raw.items():
        at = [round(float(v)) for v in n["Position"].split(":")]
        nodes.append(at)
        edges.append(sorted(index[o] for o in n.get("Neighbours", {}) if o in index))
        tags = n.get("Tags") or []
        name = re.sub("§.", "", n.get("Name") or "").strip()
        tag = next((t for t in KEEP if t in tags), None)
        if name and tag and name != "no_area" and not name.startswith("todo"):
            named.append([index[k], name, tag])
        if "fairy_soul" in tags:
            points.setdefault("soul", []).append(at)
        if "SPIDER_RELIC" in tags:
            points.setdefault("relic", []).append(at)
        if ores and "grind_ores" in tags and name:
            points.setdefault(name.removesuffix(" Gemstone").lower(), []).append(at)
    out = {"nodes": nodes, "edges": edges, "named": named}
    if points:
        out["points"] = {k: sorted(v) for k, v in sorted(points.items())}
    return out


def main():
    folder, neu, out = sys.argv[1:4]
    graphs = {}
    for name, islands in FILES.items():
        data = {ours: graph(os.path.join(folder, theirs + ".json"), ours == "tunnels") for ours, theirs in islands.items()}
        graphs.update(data)
        with open(os.path.join(out, name + ".json.gz"), "wb") as raw, gzip.GzipFile("", "wb", 9, raw, 0) as f:  # no name, no time in it: the same data, the same file
            f.write(json.dumps(data, ensure_ascii=False, separators=(",", ":")).encode("utf-8"))
        for k, v in data.items():
            print(k, len(v["nodes"]), "nodes,", len(v["named"]), "named,", ", ".join(f"{a} {len(b)}" for a, b in v.get("points", {}).items()))
    theirs = json.load(open(neu, encoding="utf-8"))
    souls, lost = {}, []
    for name, key, on in SOULS:
        souls[name] = [[int(v) for v in s.split(",")] for s in theirs[key]]
        ways = [p for g in on for p in graphs[g].get("points", {}).get("soul", [])]
        lost += [(name, s) for s in souls[name] if min((math.dist(s, p) for p in ways), default=99) > 12]
    print("souls", {k: len(v) for k, v in souls.items()})
    if lost:
        sys.exit(f"no way leads to {lost}: nothing written for the souls")
    with open(os.path.join(out, "fairy_souls.json"), "w", encoding="utf-8") as f:
        json.dump(souls, f, ensure_ascii=False, separators=(",", ":"))


if __name__ == "__main__":
    main()
