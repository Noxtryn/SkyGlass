// The Chrome that is installed, driven over its DevTools socket: one tab of a fixed size. Shared by tools/media's steps.
// No package to install - Node 22 or newer and Chrome are enough (the same way tools/site/render.mjs works).
import { spawn } from 'node:child_process';
import { mkdtempSync, rmSync, existsSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const sleep = ms => new Promise(r => setTimeout(r, ms));

/** Starts Chrome without a window and opens one tab of width x height. Returns { tab(method, params), eval(js), go(url), close() }. */
export async function open(width, height, { clear = false } = {}) {
	const chrome = process.env.CHROME || ['C:/Program Files/Google/Chrome/Application/chrome.exe', '/usr/bin/google-chrome', '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'].find(existsSync);
	if (!chrome) throw new Error('Chrome not found - set CHROME to its path');
	const profile = mkdtempSync(join(tmpdir(), 'media-'));
	const browser = spawn(chrome, ['--headless=new', '--disable-gpu', '--hide-scrollbars', '--no-first-run', '--allow-file-access-from-files', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'], { stdio: ['ignore', 'ignore', 'pipe'] });
	const endpoint = await new Promise((ok, fail) => {
		let text = '';
		browser.stderr.on('data', d => { text += d; const m = /DevTools listening on (ws:\S+)/.exec(text); if (m) ok(m[1]); });
		browser.on('exit', () => fail(new Error('Chrome closed before it was ready')));
		setTimeout(() => fail(new Error('Chrome did not start in 20 s')), 20000);
	});
	const ws = new WebSocket(endpoint);
	await new Promise((ok, fail) => { ws.onopen = ok; ws.onerror = () => fail(new Error('no connection to Chrome')); });
	let id = 0;
	const waiting = new Map(), events = [];
	ws.onmessage = e => {
		const m = JSON.parse(e.data);
		if (m.id && waiting.has(m.id)) { const [ok, fail] = waiting.get(m.id); waiting.delete(m.id); m.error ? fail(new Error(m.error.message)) : ok(m.result); } else if (m.method) events.push(m.method);
	};
	const send = (method, params = {}, sessionId) => new Promise((ok, fail) => { waiting.set(++id, [ok, fail]); ws.send(JSON.stringify({ id, method, params, sessionId })); });
	const { targetId } = await send('Target.createTarget', { url: 'about:blank' });
	const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
	const tab = (method, params) => send(method, params, sessionId);
	await tab('Page.enable');
	await tab('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
	if (clear) await tab('Emulation.setDefaultBackgroundColorOverride', { color: { r: 0, g: 0, b: 0, a: 0 } });
	return {
		tab,
		/** Runs an expression in the page and gives back its (awaited) value. */
		async eval(js) {
			const r = await tab('Runtime.evaluate', { expression: js, awaitPromise: true, returnByValue: true });
			if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text);
			return r.result.value;
		},
		async go(url) {
			events.length = 0;
			await tab('Page.navigate', { url });
			for (let n = 0; n < 300 && !events.includes('Page.loadEventFired'); n++) await sleep(100);
		},
		close() {
			try { ws.close(); browser.kill(); } catch { /* gone already */ }
			return sleep(300).then(() => { try { rmSync(profile, { recursive: true, force: true }); } catch { /* still held */ } });
		},
	};
}
