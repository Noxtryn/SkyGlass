// Renders every commission icon of tools/icons/commissions.html as a 1024 x 1024 master without background into
// docs/brand/commission-icons/<name>.png (2.6).
//   node tools/icons/render-commissions.mjs
import { execFileSync } from 'node:child_process';
import { mkdirSync } from 'node:fs';

const NAMES = ['mithril', 'titanium', 'golden-goblin', 'goblin', 'glacite-walker', 'star-sentry', 'treasure-hoarder', 'powder-ghast', 'raffle', 'raid',
	'powder', 'hard-stone', 'ruby', 'amber', 'sapphire', 'jade', 'amethyst', 'topaz', 'onyx', 'aquamarine', 'citrine', 'peridot', 'glacite', 'umber',
	'tungsten', 'chest', 'automaton', 'treasurite', 'yog', 'thyst', 'sludge', 'corleone', 'crystal-hunter', 'mineshaft', 'corpse', 'scrap', 'slayer',
	'worm', 'pickaxe'];
mkdirSync('docs/brand/commission-icons', { recursive: true });
NAMES.forEach((name, i) => {
	execFileSync(process.execPath, ['tools/site/render.mjs', `tools/icons/commissions.html?only=${i}&size=512`, `docs/brand/commission-icons/${name}.png`, '512', '512', '--scale', '2', '--clear', '--wait', '300'], { stdio: 'inherit' });
});
