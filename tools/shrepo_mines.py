"""Builds mining_graphs.json.gz from the SkyHanni-REPO's island graphs (github.com/SkyHanniStudios/SkyHanni-REPO, MIT,
Copyright (c) 2022 hannibal2): the walkable graph of the Deep Caverns, the Dwarven Mines and the Crystal Hollows.

Usage (paths to the downloaded REPO files; nothing is fetched here):
    python -I tools/shrepo_mines.py <DEEP_CAVERNS.json> <DWARVEN_MINES.json> <CRYSTAL_HOLLOWS.json> <out dir>

Per island: "nodes" [[x, y, z], ...], "edges" [[neighbour index, ...], ...] and "named" [[index, name, tag], ...] for the nodes worth
going to (NPCs, places, areas, warps, emissaries). Copy the REPO's LICENSE next to it as mining_graphs.LICENSE.txt.

The Farming Islands (1.59.39, Trevor's animals in the Mushroom Desert) are a file of their own, in the same form:
    python -I tools/shrepo_mines.py --farming <THE_FARMING_ISLANDS.json> <out dir>
writes farming_graph.json.gz (key "farming"); the LICENSE goes next to it as farming_graph.LICENSE.txt.

The Spider's Den (6.12.2026, its relics and the way through the Den) the same way, plus "points": {"relic": [[x, y, z], ...]} - the 28
nodes the REPO tags SPIDER_RELIC:
    python -I tools/shrepo_mines.py --spider <SPIDER_DEN.json> <out dir>
writes spider_graph.json.gz (key "spider"); the LICENSE goes next to it as spider_graph.LICENSE.txt.

The Glacite Tunnels with the Dwarven Base Camp (7.12.2026, /sg goto jade) have a graph of their own in the REPO. "points" are the places of
its ores and gemstones (tag grind_ores), by their names in small letters without "Gemstone": {"jade": [[x, y, z], ...], "umber": ...}:
    python -I tools/shrepo_mines.py --tunnels <GLACITE_TUNNELS.json> <out dir>
writes tunnels_graph.json.gz (key "tunnels"); the LICENSE goes next to it as tunnels_graph.LICENSE.txt.
"""
import gzip
import json
import re
import sys

KEEP = ("npc", "mines_emissary", "poi", "small_area", "area", "warp")


def graph(path, points=None, ores=None):
    """points: {REPO tag: our name} - nodes with that tag are listed under "points" as well (the Den's relics).
    ores: the REPO tag whose nodes are listed there by their own names (the tunnels' ores and gemstones)."""
    raw = json.load(open(path, encoding="utf-8"))
    ids = list(raw.keys())
    index = {k: i for i, k in enumerate(ids)}
    nodes, edges, named = [], [], []
    found = {}
    for k in ids:
        n = raw[k]
        x, y, z = (round(float(v)) for v in n["Position"].split(":"))
        nodes.append([x, y, z])
        edges.append(sorted(index[o] for o in n.get("Neighbours", {}) if o in index))
        tags = n.get("Tags", [])
        name = re.sub("§.", "", n.get("Name") or "").strip()
        tag = next((t for t in KEEP if t in tags), None)
        if name and tag and name != "no_area" and not name.startswith("todo"):
            named.append([index[k], name, tag])
        for t, ours in (points or {}).items():
            if t in tags:
                found.setdefault(ours, []).append([x, y, z])
        if ores and ores in tags and name:
            found.setdefault(name.removesuffix(" Gemstone").lower(), []).append([x, y, z])
    out = {"nodes": nodes, "edges": edges, "named": named}
    if points:
        out["points"] = {ours: sorted(found.get(ours, [])) for ours in points.values()}
    if ores:
        out["points"] = {k: sorted(v) for k, v in sorted(found.items())}
    return out


def main():
    if sys.argv[1] == "--tunnels":
        tunnels, out = sys.argv[2:4]
        data = {"tunnels": graph(tunnels, ores="grind_ores")}
        with gzip.open(out + "/tunnels_graph.json.gz", "wt", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        v = data["tunnels"]
        print("tunnels", len(v["nodes"]), "nodes,", sum(len(e) for e in v["edges"]), "edges,", len(v["named"]), "named,",
              ", ".join(k + " " + str(len(p)) for k, p in v["points"].items()))
        return
    if sys.argv[1] == "--spider":
        den, out = sys.argv[2:4]
        data = {"spider": graph(den, {"SPIDER_RELIC": "relic"})}
        with gzip.open(out + "/spider_graph.json.gz", "wt", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        v = data["spider"]
        print("spider", len(v["nodes"]), "nodes,", sum(len(e) for e in v["edges"]), "edges,", len(v["named"]), "named,",
              len(v["points"]["relic"]), "relics")
        return
    if sys.argv[1] == "--farming":
        farming, out = sys.argv[2:4]
        data = {"farming": graph(farming)}
        with gzip.open(out + "/farming_graph.json.gz", "wt", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        v = data["farming"]
        print("farming", len(v["nodes"]), "nodes,", sum(len(e) for e in v["edges"]), "edges,", len(v["named"]), "named")
        return
    deep, dwarven, hollows, out = sys.argv[1:5]
    data = {"deep": graph(deep), "dwarven": graph(dwarven), "hollows": graph(hollows)}
    with gzip.open(out + "/mining_graphs.json.gz", "wt", encoding="utf-8") as f:
        json.dump(data, f, separators=(",", ":"))
    for k, v in data.items():
        print(k, len(v["nodes"]), "nodes,", sum(len(e) for e in v["edges"]), "edges,", len(v["named"]), "named")


if __name__ == "__main__":
    main()
