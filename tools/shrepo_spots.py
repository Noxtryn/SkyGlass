"""Builds three small data files from the SkyHanni-REPO (github.com/SkyHanniStudios/SkyHanni-REPO, MIT, Copyright (c) 2022 hannibal2).

Usage (paths to the downloaded REPO files; nothing is fetched here):
    python -I tools/shrepo_spots.py <GALATEA.json> <TORRHUS_CANYON.json> <FameRank.json> <Garden.json> <out dir>

Writes into <out dir> (normally src/main/resources/assets/skyglass/data):
    foraging_spots.json  - per island the spots SkyGlass shows: protected trees ("Tree Protection Order"), Hideonleaf (Galatea) and
                           Hideonsun (Torrhus) spots, the Honeyhives - each [x, y, z] of the REPO's island graph node
    fame_ranks.json      - Fame Rank name -> bits multiplier (a Booster Cookie gives 4,800 bits times it)
    composter.json       - organic matter and fuel one item gives in the Garden's Composter (base items; SkyGlass works out the
                           enchanted ones from their recipes)
The REPO's LICENSE goes next to each file as <name>.LICENSE.txt (copy it by hand when the REPO's licence changes).
"""
import json
import sys


def spots(path, tags):
    graph = json.load(open(path, encoding="utf-8"))
    out = {t: [] for t in tags.values()}
    for node in graph.values():
        for tag in node.get("Tags", []):
            if tag in tags:
                x, y, z = (round(float(v)) for v in node["Position"].split(":"))
                out[tags[tag]].append([x, y, z])
    for t in out:
        out[t].sort()
    return out


def main():
    galatea, torrhus, fame, garden, out = sys.argv[1:6]
    data = {
        "galatea": spots(galatea, {"tree_protection_order": "protected", "hideonleaf": "hideonleaf"}),
        "torrhus": spots(torrhus, {"tree_protection_order": "protected", "hideonsun": "hideonsun", "honeyhive": "honeyhive"}),
    }
    with open(out + "/foraging_spots.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, separators=(",", ":"))
        f.write("\n")

    ranks = json.load(open(fame, encoding="utf-8"))["fame_rank"]
    with open(out + "/fame_ranks.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump({r["name"]: r["bits_multiplier"] for r in ranks.values()}, f, ensure_ascii=False, indent=1)
        f.write("\n")

    g = json.load(open(garden, encoding="utf-8"))
    with open(out + "/composter.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump({"organic": g["organic_matter"], "fuel": g["fuel"]}, f, indent=1)
        f.write("\n")

    for k, v in data.items():
        print(k, {t: len(l) for t, l in v.items()})
    print("fame ranks", len(ranks), "- organic", len(g["organic_matter"]), "- fuel", len(g["fuel"]))


if __name__ == "__main__":
    main()
