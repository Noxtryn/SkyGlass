// Renders SkyGlass's menu icons (4.20, new look 4.29) and writes their model files.
//
//   node tools/pack/build.mjs              every icon of src/main/resources/assets/skyglass/data/menu_skins.tsv, the diamond and "filler"
//   node tools/pack/build.mjs close back   only these
//   node tools/pack/build.mjs --masters    also 1024 x 1024 pictures of the market icons and the diamond into art/pack-1024
//
// In the game an icon is 128 x 128, the market's and the diamond 256 x 256: a slot is at most a few dozen screen pixels wide, so more
// would only cost graphics memory. An icon that was imported from brand-incoming (tools/pack/import.mjs, listed in
// tools/pack/imported.txt) keeps its picture.
import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';

const data = 'src/main/resources/assets/skyglass/data';
// 4.35: the pictures and their model files are the resource pack "SkyGlass Icons"
const assets = 'src/main/resources/resourcepacks/skyglass_icons/assets/skyglass';
const rows = readFileSync(`${data}/menu_skins.tsv`, 'utf8').split(/\r?\n/).filter(l => l.trim() && !l.startsWith('#')).map(l => l.split('\t'));
const names = [...rows.map(r => r[0].trim()), 'skyblock_menu', 'filler'];
const large = new Set([...rows.filter(r => r[2]?.trim() === 'market').map(r => r[0].trim()), 'skyblock_menu']);
const masters = process.argv.includes('--masters');
const wanted = process.argv.slice(2).filter(a => !a.startsWith('--'));
const imported = existsSync('tools/pack/imported.txt') ? readFileSync('tools/pack/imported.txt', 'utf8').split(/\r?\n/).filter(Boolean) : [];
for (const dir of ['items/gui', 'models/item/gui', 'textures/item/gui']) mkdirSync(`${assets}/${dir}`, { recursive: true });
if (masters) mkdirSync('art/pack-1024', { recursive: true });
const html = readFileSync('tools/pack/icons.html', 'utf8');
const render = (name, out, css) => execFileSync(process.execPath, ['tools/site/render.mjs', `tools/pack/icons.html?only=${name}`, out, `${css}`, `${css}`, '--scale', '2', '--clear', '--wait', '60'], { stdio: 'inherit' });
let rendered = 0;
for (const name of names) {
	if (name !== 'filler' && name !== 'skyblock_menu' && !new RegExp(`^(\\s${name}: \\[|ICONS\\.${name} = )`, 'm').test(html)) throw new Error(`tools/pack/icons.html draws no "${name}"`);
	writeFileSync(`${assets}/items/gui/${name}.json`, JSON.stringify({ model: { type: 'minecraft:model', model: `skyglass:item/gui/${name}` } }) + '\n');
	writeFileSync(`${assets}/models/item/gui/${name}.json`, JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: `skyglass:item/gui/${name}` } }) + '\n');
	if (wanted.length && !wanted.includes(name)) continue;
	if (masters && large.has(name)) render(name, `art/pack-1024/${name}.png`, 512);
	if (imported.includes(name) && !wanted.includes(name)) continue;
	render(name, `${assets}/textures/item/gui/${name}.png`, large.has(name) ? 128 : 64);
	rendered++;
}
console.log(`${names.length} icons, ${rendered} rendered`);
