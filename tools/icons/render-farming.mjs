// Renders every farming icon of tools/icons/farming.html as a 1024 x 1024 master without background into
// docs/brand/farming-icons/<name>.png (6.12.2026).
//   node tools/icons/render-farming.mjs
import { execFileSync } from 'node:child_process';
import { mkdirSync } from 'node:fs';

const NAMES = ['wheat', 'carrot', 'potato', 'melon', 'pumpkin', 'sugar-cane', 'cocoa-beans', 'cactus', 'mushroom', 'nether-wart', 'moonflower', 'sunflower',
	'wild-rose', 'pest', 'vacuum', 'visitor', 'composter', 'contest', 'milestone', 'loadout', 'cooldown', 'spray', 'copper', 'garden', 'fortune', 'coins', 'hoe',
	'lane', 'key', 'trap', 'vinyl', 'tool-level', 'weight', 'ranks'];
mkdirSync('docs/brand/farming-icons', { recursive: true });
NAMES.forEach((name, i) => {
	execFileSync(process.execPath, ['tools/site/render.mjs', `tools/icons/farming.html?only=${i}&size=512`, `docs/brand/farming-icons/${name}.png`, '512', '512', '--scale', '2', '--clear', '--wait', '300'], { stdio: 'inherit' });
});
