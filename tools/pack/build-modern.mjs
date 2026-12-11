// Renders the second icon theme, "Modern" (11.12.2026): tools/pack/icons-modern.html into the pack "SkyGlass Icons Modern".
//
//   node tools/pack/build-modern.mjs            every icon: 512 x 512 into the pack, 2048 x 2048 masters into art/pack-2048
//   node tools/pack/build-modern.mjs close back only these
//
// Why 512 in the pack and not 2048: Minecraft puts every item picture into one atlas texture, at most 16384 x 16384 on most graphics
// cards - 64 pictures of 2048 fill it, and 122 would not fit (the game's resources would fail to load). A slot is at most a few dozen
// screen pixels wide, so 512 is still sharp; the 2048 masters stay in art/pack-2048 for anything else.
import { execFileSync } from 'node:child_process';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';

const assets = 'src/main/resources/resourcepacks/skyglass_icons_modern/assets/skyglass';
const rows = readFileSync('src/main/resources/assets/skyglass/data/menu_skins.tsv', 'utf8').split(/\r?\n/).filter(l => l.trim() && !l.startsWith('#')).map(l => l.split('\t'));
const names = [...rows.map(r => r[0].trim()), 'skyblock_menu', 'filler'];
const wanted = process.argv.slice(2).filter(a => !a.startsWith('--'));
for (const dir of ['items/gui', 'models/item/gui', 'textures/item/gui']) mkdirSync(`${assets}/${dir}`, { recursive: true });
mkdirSync('art/pack-2048', { recursive: true });
const html = readFileSync('tools/pack/icons-modern.html', 'utf8');
const render = (name, out, css) => execFileSync(process.execPath, ['tools/site/render.mjs', `tools/pack/icons-modern.html?only=${name}`, out, `${css}`, `${css}`, '--scale', '2', '--clear', '--wait', '60'], { stdio: 'inherit' });
let n = 0;
for (const name of names) {
	if (name !== 'filler' && !new RegExp(`^(\\s${name}: \\[|ICONS\\.${name} = )`, 'm').test(html)) throw new Error(`tools/pack/icons-modern.html draws no "${name}"`);
	writeFileSync(`${assets}/items/gui/${name}.json`, JSON.stringify({ model: { type: 'minecraft:model', model: `skyglass:item/gui/${name}` } }) + '\n');
	writeFileSync(`${assets}/models/item/gui/${name}.json`, JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: `skyglass:item/gui/${name}` } }) + '\n');
	if (wanted.length && !wanted.includes(name)) continue;
	render(name, `${assets}/textures/item/gui/${name}.png`, 256);
	render(name, `art/pack-2048/${name}.png`, 1024);
	n++;
}
console.log(`${names.length} icons, ${n} rendered`);
