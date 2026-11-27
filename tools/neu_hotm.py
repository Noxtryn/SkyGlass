"""Builds hotm_costs.json from the NotEnoughUpdates-REPO's constants/hotmlayout.json and hotflayout.json (MIT): for every perk with
more than one level, the powder each next level costs (rounded down, as the game shows it) and which powder.

Usage:  python -I tools/neu_hotm.py <NEU master.zip> <out dir>

The REPO writes each cost as a small Lisp expression of the perk's current level ("(pow (+ level 2) 3)"): cost of going from level L to
L + 1 with level = L. Perks whose expression is empty (most of the Heart of the Forest) are left out. Copy the REPO's LICENSE next to it
as hotm_costs.LICENSE.txt.
"""
import json
import math
import re
import sys
import zipfile


def parse(src):
    tokens = re.findall(r"\(|\)|[^\s()]+", src)
    pos = 0

    def read():
        nonlocal pos
        t = tokens[pos]
        pos += 1
        if t == "(":
            out = []
            while tokens[pos] != ")":
                out.append(read())
            pos += 1
            return out
        return t

    return read()


def ev(x, level):
    if isinstance(x, str):
        if x == "level":
            return level
        try:
            return float(x)
        except ValueError:
            return x  # a symbol: MITHRIL, GEMSTONE ...
    op, args = x[0], x[1:]
    if op == "if":
        return ev(args[1], level) if ev(args[0], level) else (ev(args[2], level) if len(args) > 2 else None)
    v = [ev(a, level) for a in args]
    if op == "pow":
        return v[0] ** v[1]
    if op == "+":
        return sum(v)
    if op == "-":
        return v[0] - sum(v[1:])
    if op == "*":
        return math.prod(v)
    if op == "/":
        return v[0] / v[1]
    if op == "lt":
        return v[0] < v[1]
    if op == "list.new":
        return v
    if op == "list.at":
        return v[0][int(v[1])]
    raise ValueError("unknown " + op)


CODE = {"MITHRIL": "M", "GEMSTONE": "G", "GLACITE": "C", "FOREST_WHISPERS": "F", "DESERT_WHISPERS": "D"}


def perks(z, name, key):
    d = json.loads(z.read("NotEnoughUpdates-REPO-master/constants/%s.json" % name))[key]["perks"]
    out = {}
    for p in d.values():
        mx, cost, powder = p.get("maxLevel", 1), p.get("cost", ""), p.get("powder", "")
        if mx <= 1 or not cost:
            continue
        ce, pe = parse(cost), parse(powder) if powder.startswith("(") else powder
        steps = []
        for level in range(1, mx):
            c = math.floor(ev(ce, level) + 1e-9)
            pw = ev(pe, level) if isinstance(pe, list) else pe
            steps.append([c, CODE.get(pw, "?")])
        out[p["name"]] = {"max": mx, "steps": steps}
    return out


def main():
    z = zipfile.ZipFile(sys.argv[1])
    data = {"hotm": perks(z, "hotmlayout", "hotm"), "hotf": perks(z, "hotflayout", "hotf")}
    with open(sys.argv[2] + "/hotm_costs.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, separators=(",", ":"))
        f.write("\n")
    ms = data["hotm"]["Mining Speed"]["steps"]
    print("hotm", len(data["hotm"]), "perks, hotf", len(data["hotf"]), "- Mining Speed 1->2:", ms[0], "49->50:", ms[-1],
          "to max:", sum(s[0] for s in ms))


if __name__ == "__main__":
    main()
