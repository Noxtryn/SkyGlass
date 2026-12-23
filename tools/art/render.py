#!/usr/bin/env python3
"""Pictures and film frames from a page of this folder, with the Firefox that is installed (no package to install).

  python3 tools/art/render.py <page.html[?query]> <output folder>

Opens the page in a Firefox of its own (headless, empty profile). The page paints each picture itself and sends it: POST /save/<name>; POST /done ends."""
import http.server, os, pathlib, shutil, subprocess, sys, tempfile, threading, time
page, out = sys.argv[1], pathlib.Path(sys.argv[2]); out.mkdir(parents=True, exist_ok=True)
root = pathlib.Path(__file__).resolve().parents[2]; extra = pathlib.Path(os.environ.get('ART_FILES', root)); done = threading.Event(); n = [0, time.time()]
class H(http.server.SimpleHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def translate_path(self, p):
        p = p.split('?')[0]
        return str(extra / p[7:]) if p.startswith('/files/') else str(root / p.lstrip('/'))
    def log_message(self, *a): pass
    def do_POST(self):
        b = self.rfile.read(int(self.headers['Content-Length'])); name = os.path.basename(self.path)
        if self.path.startswith('/save/'): (out / name).write_bytes(b); n[0] += 1; n[1] = time.time()
        elif self.path == '/log': print(b.decode()[:1500], flush=True); n[1] = time.time()
        else: done.set()
        self.send_response(200); self.send_header('Content-Length', '0'); self.end_headers()
s = http.server.ThreadingHTTPServer(('127.0.0.1', 0), H); threading.Thread(target=s.serve_forever, daemon=True).start()
prof = tempfile.mkdtemp(prefix='art-'); pathlib.Path(prof, 'user.js').write_text('\n'.join(f'user_pref("{k}", {v});' for k, v in {'webgl.force-enabled': 'true', 'webgl.disable-fail-if-major-performance-caveat': 'true', 'layers.acceleration.force-enabled': 'true', 'privacy.reduceTimerPrecision': 'false', 'browser.shell.checkDefaultBrowser': 'false', 'datareporting.policy.dataSubmissionEnabled': 'false', 'toolkit.telemetry.reportingpolicy.firstRun': 'false', 'app.update.enabled': 'false', 'network.captive-portal-service.enabled': 'false', 'dom.min_background_timeout_value': '4'}.items()))
f = subprocess.Popen(['firefox', '--headless', '--no-remote', '--profile', prof, f'http://127.0.0.1:{s.server_port}/tools/art/{page}'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, env={**os.environ, 'MOZ_WEBRENDER': '1'})
while not done.wait(1) and f.poll() is None and time.time() - n[1] < 60: pass
f.terminate(); f.wait(); shutil.rmtree(prof, ignore_errors=True); print(n[0], 'pictures', 'finished' if done.is_set() else 'NOT finished'); sys.exit(not done.is_set())
