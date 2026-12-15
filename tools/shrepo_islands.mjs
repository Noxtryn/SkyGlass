// Builds island_graphs.json.gz from the SkyHanni-REPO's island graphs (github.com/SkyHanniStudios/SkyHanni-REPO, MIT,
// Copyright (c) 2022 hannibal2): the walkable graphs of the islands that tools/shrepo_mines.py does not cover - the Hub, The Park, Galatea,
// Torrhus Canyon, Jerry's Workshop, The Rift, the Critter Safari, The End, the Crimson Isle, the Gold Mine, the Dungeon Hub, the Bayou and
// the Lotus Atoll - with their named places (NPCs, areas, warps).
//
//   node tools/shrepo_islands.mjs <folder with island_graphs_<NAME>.json> <out dir>
//
// The same form as mining_graphs.json.gz: per island "nodes" [[x, y, z], ...], "edges" [[neighbour index, ...], ...], "named"
// [[index, name, tag], ...]. An island whose file is not in the folder is left out (the NPC list then has no NPCs there). Copy the REPO's
// LICENSE next to it as island_graphs.LICENSE.txt. Nothing is fetched here.
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
import { join } from 'node:path';

const [from, out] = process.argv.slice(2);
if (!from || !out) {
	console.error('node tools/shrepo_islands.mjs <folder with island_graphs_<NAME>.json> <out dir>');
	process.exit(1);
}

const KEEP = ['npc', 'mines_emissary', 'poi', 'small_area', 'area', 'warp'];
/** The REPO's file name -> our key (nav/IslandGraph.key). */
const ISLANDS = {
	HUB: 'hub', THE_PARK: 'park', GALATEA: 'galatea', TORRHUS_CANYON: 'torrhus', WINTER: 'winter', THE_RIFT: 'rift', SAFARI: 'safari',
	THE_END: 'end', CRIMSON_ISLE: 'crimson', GOLD_MINES: 'gold', DUNGEON_HUB: 'dungeon_hub', BACKWATER_BAYOU: 'bayou', LOTUS_ATOLL: 'lotus',
};

function graph(raw) {
	const ids = Object.keys(raw);
	const index = new Map(ids.map((id, i) => [id, i]));
	const nodes = [], edges = [], named = [];
	for (const id of ids) {
		const n = raw[id];
		nodes.push(n.Position.split(':').map((v) => Math.round(Number(v))));
		edges.push(Object.keys(n.Neighbours ?? {}).filter((o) => index.has(o)).map((o) => index.get(o)).sort((a, b) => a - b));
		const name = (n.Name ?? '').replace(/§./g, '').trim();
		const tag = KEEP.find((t) => (n.Tags ?? []).includes(t));
		if (name && tag && name !== 'no_area' && !name.startsWith('todo')) named.push([index.get(id), name, tag]);
	}
	return { nodes, edges, named };
}

const all = {};
for (const [file, key] of Object.entries(ISLANDS)) {
	const path = join(from, `island_graphs_${file}.json`);
	if (!existsSync(path)) {
		console.log(key, '- no file, left out');
		continue;
	}
	all[key] = graph(JSON.parse(readFileSync(path, 'utf8')));
	const g = all[key];
	console.log(key, g.nodes.length, 'nodes,', g.named.filter((n) => n[2] === 'npc').length, 'NPCs,', g.named.length, 'named');
}
writeFileSync(join(out, 'island_graphs.json.gz'), gzipSync(JSON.stringify(all), { level: 9 }));
