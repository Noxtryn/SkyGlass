// Renders every app icon of tools/icons/apps.html as a 1024 x 1024 master into docs/brand/app-icons/<name>.png (2.4).
//   node tools/icons/render-apps.mjs
import { execFileSync } from 'node:child_process';
import { mkdirSync } from 'node:fs';

const NAMES = ['general', 'look', 'screen', 'chat', 'items', 'travel', 'money', 'profiles', 'mining', 'combat', 'fishing', 'farming', 'foraging',
	'desert', 'end', 'dungeons', 'events', 'aetherion', 'about', 'extra', 'ai', 'skyattribute', 'skyforge', 'roles', 'chroma', 'notifications'];
mkdirSync('docs/brand/app-icons', { recursive: true });
NAMES.forEach((name, i) => {
	execFileSync(process.execPath, ['tools/site/render.mjs', `tools/icons/apps.html?only=${i}&size=512`, `docs/brand/app-icons/${name}.png`, '512', '512', '--scale', '2', '--clear', '--wait', '300'], { stdio: 'inherit' });
});
