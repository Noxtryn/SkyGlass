// The SkyGlass gem, traced in a shader: a cut stone with real refraction, inner reflections and dispersion, golden wings beside it. No library.
// Used by icon.html (pack icon), and by the film and the pictures of the README. draw(gl state, options) paints one frame for a given time.
export const GEM = `#version 300 es
precision highp float;
out vec4 o; uniform vec2 R; uniform float T, turn, tilt, zoom, wings, back, glow, calm, pane; uniform vec2 at; uniform vec3 ca, cb, cc; uniform int AA;
const float PI = 3.14159265;
mat2 r2(float a){ float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }
float hash(vec2 p){ return fract(sin(dot(p, vec2(41.3, 289.1))) * 43758.5453); }
float noise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f); return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p){ float a = .5, s = 0.; for (int i = 0; i < 5; i++) { s += a * noise(p); p = p * 2.03 + 7.1; a *= .5; } return s; }
// the light around the stone: soft boxes and a coloured sky
vec3 env(vec3 d){
  float y = d.y * .5 + .5;
  vec3 c = mix(cb * .10, ca * .55, smoothstep(.1, .95, y));
  c += cc * .75 * pow(max(0., dot(d, normalize(vec3(.8, -.15, .35)))), 5.);
  c += ca * .9 * pow(max(0., dot(d, normalize(vec3(-.9, .25, .2)))), 6.);
  float a = atan(d.x, d.z);
  c += vec3(1.7) * smoothstep(.055, .0, abs(d.y - .55 - .12 * sin(a * 2.))) * smoothstep(-.2, .5, sin(a * 3. + .6));
  c += vec3(3.2) * smoothstep(.975, .995, dot(d, normalize(vec3(-.45, .75, .5))));
  c += vec3(2.4) * smoothstep(.985, .998, dot(d, normalize(vec3(.6, .6, .55))));
  c += mix(ca, vec3(1), .5) * 1.3 * smoothstep(.10, .0, abs(d.y + .35)) * smoothstep(.3, .9, sin(a * 2. + 1.4));
  return c;
}
// planes of the cut: normal and distance. 8 girdle, 8 crown + 8 star, table, 8 + 8 pavilion
const int N = 41; vec4 P[N];
void cut(){
  int k = 0; P[k++] = vec4(0, 1, 0, .36);
  for (int i = 0; i < 8; i++) { float a = float(i) * PI / 4., b = a + PI / 8.;
    vec3 n = normalize(vec3(cos(a), .92, sin(a))); P[k++] = vec4(n, dot(n, vec3(cos(a) * .98, .045, sin(a) * .98)));
    n = normalize(vec3(cos(b), .62, sin(b))); P[k++] = vec4(n, dot(n, vec3(cos(b) * 1.005, .045, sin(b) * 1.005)));
    n = normalize(vec3(cos(b), 1.75, sin(b))); P[k++] = vec4(n, dot(n, vec3(cos(b) * .66, .325, sin(b) * .66)));
    n = normalize(vec3(cos(a), -1.02, sin(a))); P[k++] = vec4(n, dot(n, vec3(cos(a) * .985, -.03, sin(a) * .985)));
    n = normalize(vec3(cos(b), -.86, sin(b))); P[k++] = vec4(n, dot(n, vec3(cos(b) * 1.0, -.03, sin(b) * 1.0))); }
}
// from outside: distance and plane; -1 when missed
float enter(vec3 p, vec3 d, out int f, out float edge){
  float a = -1e9, b = 1e9; float a2 = -1e9; f = -1;
  for (int i = 0; i < N; i++) { float v = dot(P[i].xyz, d), h = P[i].w - dot(P[i].xyz, p), t = h / v;
    if (v < 0.) { if (t > a) { a2 = a; a = t; f = i; } else a2 = max(a2, t); } else b = min(b, t); }
  edge = a - a2; return a < b ? a : -1.;
}
float leave(vec3 p, vec3 d, out int f, out float edge){
  float b = 1e9, b2 = 1e9; f = 0;
  for (int i = 0; i < N; i++) { float v = dot(P[i].xyz, d); if (v <= 1e-5) continue; float t = (P[i].w - dot(P[i].xyz, p)) / v; if (t < b) { b2 = b; b = t; f = i; } else b2 = min(b2, t); }
  edge = b2 - b; return b;
}
vec3 stone(vec3 p, vec3 d, int f, float edge, mat3 back3){
  vec3 n = P[f].xyz; float c = max(0., dot(-d, n)), F = .06 + .94 * pow(1. - c, 5.);
  vec3 refl = env(back3 * reflect(d, n)), sum = vec3(0);
  for (int ch = 0; ch < 3; ch++) {
    float ior = 1.62 + float(ch) * .055; vec3 q = p - n * 1e-4, e = refract(d, n, 1. / ior); float w = 1.; vec3 got = vec3(0); float way = 0.;
    for (int b = 0; b < 6; b++) { int g; float ed; float t = leave(q, e, g, ed); q += e * t; way += t; vec3 m = P[g].xyz; vec3 u = refract(e, -m, ior);
      got += w * .20 * mix(ca, vec3(1), .6) * smoothstep(.011, .0, ed);
      if (dot(u, u) > 0.) { float k = .06 + .94 * pow(1. - abs(dot(e, m)), 5.); got += w * (1. - k) * env(back3 * u); w *= k; if (w < .03) break; }
      e = reflect(e, m); q -= m * 1e-4; }
    got += w * .35 * env(back3 * e);
    sum[ch] = got[ch];
    vec3 body = mix(ca, mix(cb, cc, smoothstep(-.35, .75, (back3 * p).x)), smoothstep(-.75, .15, (back3 * p).x + .35 * (back3 * p).y));
    sum[ch] *= mix(1., body[ch], .72) * 1.55; sum[ch] += body[ch] * (.16 + .20 * smoothstep(-.9, .4, p.y));
  }
  vec3 col = mix(sum, refl, F * .85) + refl * .10;
  col += mix(ca, vec3(1), .75) * .85 * smoothstep(.017, .002, edge);
  return col;
}
// golden wings, three feathers a side, as bevelled plates
float seg(vec2 p, vec2 a, vec2 b, float w0, float w1){ vec2 q = p - a, l = b - a; float h = clamp(dot(q, l) / dot(l, l), 0., 1.); return length(q - l * h) - mix(w0, w1, h) * (1. - .35 * h * h); }
float feather(vec2 p, int i){
  if (i == 0) return max(seg(p, vec2(.50, -.60), vec2(1.52, .50), .20, .012), -(seg(p, vec2(.26, -.40), vec2(1.30, .66), .20, .17)));
  if (i == 1) return max(seg(p, vec2(.42, -.80), vec2(1.42, .02), .17, .01), -(seg(p, vec2(.24, -.58), vec2(1.24, .22), .165, .14)));
  return max(seg(p, vec2(.30, -.98), vec2(1.18, -.42), .14, .01), -(seg(p, vec2(.18, -.78), vec2(1.02, -.24), .13, .11)));
}
vec4 wing(vec2 p){
  p.x = abs(p.x); vec4 c = vec4(0);
  for (int i = 2; i >= 0; i--) { float d = feather(p, i); vec2 e = vec2(.004, 0); vec2 g = vec2(feather(p + e.xy, i) - d, feather(p + e.yx, i) - d) / e.x;
    float in_ = smoothstep(.004, -.004, d), h = clamp(-d / .11, 0., 1.); vec3 n = normalize(vec3(g * (1.25 - h * 1.1), .50 + h * .7));
    float l = max(0., dot(n, normalize(vec3(-.4, .75, .6)))); vec3 gold = mix(vec3(.26, .08, .02), vec3(1.05, .68, .20), l * l * 1.15); gold += vec3(1., .86, .55) * pow(l, 14.) * 1.1; gold += vec3(.25, .3, .6) * pow(1. - n.z, 3.) * .5;
    gold *= .72 + .4 * smoothstep(-.9, .3, p.y);
    c = mix(c, vec4(gold, 1), in_); }
  return c;
}
float star(vec2 p, float s){ p = abs(p) / s; float a = max(0., 1. - pow(pow(p.x, .5) + pow(p.y, .5), 2.)); return a * a * 3. + .05 / (dot(p, p) * 40. + .05) * smoothstep(1., 0., length(p)); }
vec4 shade(vec2 fc){
  vec2 uv = (fc - .5 * R) / min(R.x, R.y) * 2.; vec2 sc = uv; uv = (uv - at) / zoom; vec4 c = vec4(0);
  if (calm > 0.) { // SkyGlass's own ground: dark smoked glass, a soft light from above, nothing else
    vec3 b = mix(vec3(.022, .026, .040), vec3(.062, .072, .105), smoothstep(-1., 1., sc.y)); b += ca * .10 * exp(-dot(sc - vec2(-.5, 1.1), sc - vec2(-.5, 1.1)) * .9) + cb * .10 * exp(-dot(sc - vec2(.7, -1.), sc - vec2(.7, -1.)) * 1.1);
    c = vec4(b * back, back);
    if (pane > 0.) { vec2 q = abs(sc) - vec2(pane - .30); float d = length(max(q, 0.)) + min(max(q.x, q.y), 0.) - .30; float in_ = smoothstep(.004, -.004, d);
      vec3 gl = mix(vec3(.050, .058, .085), vec3(.105, .122, .172), smoothstep(-.9, .9, sc.y)); gl += vec3(.10, .12, .16) * smoothstep(.02, -.02, sc.y + sc.x * .42 - .52) * 0. + vec3(.05, .06, .085) * smoothstep(-.02, .02, sc.y - sc.x * .55 - .62);
      c.rgb = mix(c.rgb * (1. - .55 * exp(-max(d, 0.) * 9.)), gl, in_);
      float rim = smoothstep(.016, .004, abs(d + .010)); c.rgb += mix(vec3(.16, .20, .30), mix(ca, vec3(1), .45), smoothstep(-.3, 1., sc.y)) * rim * .85; if (pane < 1.) c *= smoothstep(.006, -.006, d); }
  } else if (back > 0.) {
    float n = fbm(sc * 1.3 + vec2(T * .02, 0.)), m = fbm(sc * 2.1 - vec2(0., T * .03) + n);
    vec3 b = mix(vec3(.012, .016, .045), vec3(.03, .035, .10), smoothstep(-1., 1., sc.y));
    b += cb * .30 * smoothstep(.35, .95, m) * n + cc * .16 * smoothstep(.45, 1., n) + ca * .10 * smoothstep(.5, 1., 1. - m);
    for (int i = 0; i < 3; i++) { vec2 q = sc * (9. + float(i) * 8.) + float(i) * 13.; vec2 id = floor(q); float h = hash(id); vec2 f = fract(q) - .5 - .6 * (vec2(hash(id + 3.), hash(id + 9.)) - .5); if (h > .91) b += mix(vec3(1), ca, h) * smoothstep(.09, .0, length(f)) * (.35 + .65 * sin(T * (1. + h * 2.) + h * 90.) * .5 + .3); }
    b *= 1. - .30 * dot(sc, sc) * .35; c = vec4(b * back, back);
  }
  float halo = exp(-dot(uv - vec2(0, -.12), uv - vec2(0, -.12)) * 1.5) * glow; c.rgb += mix(ca, cb, .5 + .5 * uv.x) * halo * .42 * (calm > 0. ? c.a : 1.); if (calm == 0.) c.a = max(c.a, halo * .3);
  if (wings > 0.) { vec4 w = wing(vec2(uv.x / mix(.7, 1., wings), uv.y - .02)); c = mix(c, vec4(w.rgb, 1), w.a * wings); }
  vec3 ro = vec3(0, 0, 6.2), rd = normalize(vec3(uv, -6.2)); ro.y += .10; rd = normalize(rd);
  mat3 A = mat3(1.); mat2 a = r2(tilt), b = r2(turn);
  mat3 X = mat3(1, 0, 0, 0, a[0][0], a[0][1], 0, a[1][0], a[1][1]), Y = mat3(b[0][0], 0, b[0][1], 0, 1, 0, b[1][0], 0, b[1][1]);
  mat3 M = X * Y, I = transpose(M); ro = vec3(uv.x * 0., .22, 6.2); vec3 p = I * ro, d = I * normalize(vec3(uv.x, uv.y, 0.) - vec3(0., 0., 6.2));
  int f; float ed; float t = enter(p, d, f, ed);
  if (t > 0.) { vec3 g = stone(p + d * t, d, f, ed, M); g = g / (1. + g * .22); c = vec4(g, 1); }
  float tw = .75 + .25 * sin(T * 2.3);
  c.rgb += vec3(1) * (star(uv - vec2(.60, .47), .46 * tw * zoom) * (1. - .35 * calm) + (1. - calm) * star(uv - vec2(-.86, -.62), .22) * wings + (1. - calm) * star(uv - vec2(.90, -.70), .18) * wings) * step(.001, glow);
  return c;
}
void main(){ cut(); vec4 s = vec4(0); for (int y = 0; y < AA; y++) for (int x = 0; x < AA; x++) s += shade(gl_FragCoord.xy - .5 + (vec2(x, y) + .5) / float(AA)); s /= float(AA * AA); s.rgb = pow(clamp(s.rgb, 0., 1.), vec3(.86)); o = s; }`;

export function gem(canvas) {
	const gl = canvas.getContext('webgl2', { alpha: true, premultipliedAlpha: true, preserveDrawingBuffer: true, antialias: false });
	const sh = (t, s) => { const x = gl.createShader(t); gl.shaderSource(x, s); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(x)); return x; };
	const p = gl.createProgram();
	gl.attachShader(p, sh(gl.VERTEX_SHADER, '#version 300 es\nvoid main(){ vec2 v = vec2(gl_VertexID % 2, gl_VertexID / 2) * 4. - 1.; gl_Position = vec4(v, 0, 1); }'));
	gl.attachShader(p, sh(gl.FRAGMENT_SHADER, GEM)); gl.linkProgram(p); if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p)); gl.useProgram(p);
	const u = n => gl.getUniformLocation(p, n);
	const D = { T: 0, turn: .2, tilt: .28, zoom: .8, wings: 0, back: 1, glow: 1, calm: 0, pane: 0, at: [0, 0], ca: [.35, .85, 1], cb: [.42, .38, 1], cc: [1, .42, .85], AA: 3 };
	return o => {
		o = { ...D, ...o }; gl.viewport(0, 0, canvas.width, canvas.height); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT); gl.uniform2f(u('R'), canvas.width, canvas.height);
		for (const k of ['T', 'turn', 'tilt', 'zoom', 'wings', 'back', 'glow', 'calm', 'pane']) gl.uniform1f(u(k), o[k]);
		gl.uniform2f(u('at'), ...o.at); for (const k of ['ca', 'cb', 'cc']) gl.uniform3f(u(k), ...o[k]); gl.uniform1i(u('AA'), o.AA); gl.drawArrays(gl.TRIANGLES, 0, 3); gl.finish();
	};
}
