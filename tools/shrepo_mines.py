"""Builds mining_graphs.json.gz from the SkyHanni-REPO's island graphs (github.com/SkyHanniStudios/SkyHanni-REPO, MIT,
Copyright (c) 2022 hannibal2): the walkable graph of the Deep Caverns, the Dwarven Mines and the Crystal Hollows.

Usage (paths to the downloaded REPO files; nothing is fetched here):
    python -I tools/shrepo_mines.py <DEEP_CAVERNS.json> <DWARVEN_MINES.json> <CRYSTAL_HOLLOWS.json> <out dir>

Per island: "nodes" [[x, y, z], ...], "edges" [[neighbour index, ...], ...] and "named" [[index, name, tag], ...] for the nodes worth
going to (NPCs, places, areas, warps, emissaries). Copy the REPO's LICENSE next to it as mining_graphs.LICENSE.txt.
"""
import gzip
import json
import sys

KEEP = ("npc", "mines_emissary", "poi", "small_area", "area", "warp")


def graph(path):
    raw = json.load(open(path, encoding="utf-8"))
    ids = list(raw.keys())
    index = {k: i for i, k in enumerate(ids)}
    nodes, edges, named = [], [], []
    for k in ids:
        n = raw[k]
        x, y, z = (round(float(v)) for v in n["Position"].split(":"))
        nodes.append([x, y, z])
        edges.append(sorted(index[o] for o in n.get("Neighbours", {}) if o in index))
        tags = n.get("Tags", [])
        name = (n.get("Name") or "").strip()
        tag = next((t for t in KEEP if t in tags), None)
        if name and tag and name != "no_area" and not name.startswith("todo"):
            named.append([index[k], name, tag])
    return {"nodes": nodes, "edges": edges, "named": named}


def main():
    deep, dwarven, hollows, out = sys.argv[1:5]
    data = {"deep": graph(deep), "dwarven": graph(dwarven), "hollows": graph(hollows)}
    with gzip.open(out + "/mining_graphs.json.gz", "wt", encoding="utf-8") as f:
        json.dump(data, f, separators=(",", ":"))
    for k, v in data.items():
        print(k, len(v["nodes"]), "nodes,", sum(len(e) for e in v["edges"]), "edges,", len(v["named"]), "named")


if __name__ == "__main__":
    main()
