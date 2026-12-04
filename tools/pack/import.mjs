// Brings menu icons made with ChatGPT into SkyGlass (4.20, docs/brand/PACK-PROMPTS.md).
//
//   node tools/pack/import.mjs                       every sheet of brand-incoming/pack that is there
//   node tools/pack/import.mjs skyblock-menu         only that one
//
// A sheet is brand-incoming/pack/<sheet>.png with its icons in a grid, in the order below; a single icon may also lie there under its own
// name (brand-incoming/pack/pets.png). What was imported is noted in tools/pack/imported.txt, so tools/pack/build.mjs keeps it.
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';

const SHEETS = {
	'skyblock-menu': [4, 4, ['profile', 'skills', 'collections', 'recipes', 'trades', 'quests', 'calendar', 'storage', 'bags', 'pets', 'crafting', 'wardrobe', 'bank', 'travel', 'cookie', 'profiles']],
	'bags': [3, 3, ['potions', 'quiver', 'fishing_bag', 'accessory_bag', 'sacks', 'museum', 'bestiary', 'leveling', 'effects']],
	'market': [3, 3, ['orders', 'auctions', 'bids', 'create_auction', 'browse', 'sell_now', 'buy_now', 'buy_order', 'sell_offer']],
};
const out = 'src/main/resources/resourcepacks/skyglass_icons/assets/skyglass/textures/item/gui';
const known = readFileSync('src/main/resources/assets/skyglass/data/menu_skins.tsv', 'utf8').split(/\r?\n/).filter(l => l.trim() && !l.startsWith('#')).map(l => l.split('\t')[0].trim());
const imported = new Set(existsSync('tools/pack/imported.txt') ? readFileSync('tools/pack/imported.txt', 'utf8').split(/\r?\n/).filter(Boolean) : []);
const wanted = process.argv.slice(2);
let count = 0;
function take(name, file, cols, rows, index) {
	const src = encodeURIComponent(pathToFileURL(resolve(file)).href);
	execFileSync(process.execPath, ['tools/site/render.mjs', `tools/pack/import.html?src=${src}&cols=${cols}&rows=${rows}&index=${index}`, `${out}/${name}.png`, '128', '128', '--clear', '--wait', '500'], { stdio: 'inherit' });
	imported.add(name);
	count++;
}
for (const [sheet, [cols, rows, names]] of Object.entries(SHEETS)) {
	const file = `brand-incoming/pack/${sheet}.png`;
	if ((wanted.length && !wanted.includes(sheet)) || !existsSync(file)) continue;
	names.forEach((name, i) => take(name, file, cols, rows, i));
}
for (const name of known) {
	const file = `brand-incoming/pack/${name}.png`;
	if ((wanted.length && !wanted.includes(name)) || !existsSync(file)) continue;
	take(name, file, 1, 1, 0);
}
if (!count) {
	console.log('Nothing to import: put the pictures into brand-incoming/pack (see docs/brand/PACK-PROMPTS.md).');
} else {
	writeFileSync('tools/pack/imported.txt', [...imported].sort().join('\n') + '\n');
	console.log(`${count} icons imported - look at them, then build the mod`);
}
