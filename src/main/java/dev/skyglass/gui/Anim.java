package dev.skyglass.gui;

import java.util.HashMap;
import java.util.Map;

/** Tiny time based easing helper for hover / selection animations. */
public final class Anim {
	// one small holder per key, changed in place: no boxed Float per call (it runs per cell per frame, 1.56.29)
	private final Map<Object, float[]> values = new HashMap<>();
	private long last = System.nanoTime();
	private float dt = 0.016f;

	/** Call once per frame. */
	public void frame() {
		long now = System.nanoTime();
		dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
	}

	public float dt() {
		return dt;
	}

	/** Moves the value for {@code key} towards 0 or 1 and returns it. */
	public float toward(Object key, boolean on) {
		float[] v = values.get(key);
		if (v == null) {
			v = new float[1];
			values.put(key, v);
		}
		float step = dt * 9f;
		v[0] = on ? Math.min(1f, v[0] + step) : Math.max(0f, v[0] - step);
		return v[0];
	}

	public static float easeOut(float t) {
		t = Math.max(0, Math.min(1, t));
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	/** Shoots a little past 1 and settles back (0 at 0, 1 at 1): for things that pop in. */
	public static float backOut(float t) {
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	public void clear() {
		values.clear();
	}

	public int size() {
		return values.size();
	}

	/** Forgets all but these: keys that carry changing words would pile up. */
	public void keep(java.util.Set<?> keys) {
		values.keySet().retainAll(keys);
	}
}
