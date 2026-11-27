package dev.skyglass.gui;

import java.util.HashMap;
import java.util.Map;

/** Tiny time based easing helper for hover / selection animations. */
public final class Anim {
	private final Map<Object, Float> values = new HashMap<>();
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
		float v = values.getOrDefault(key, 0f);
		float step = dt * 9f;
		v = on ? Math.min(1f, v + step) : Math.max(0f, v - step);
		values.put(key, v);
		return v;
	}

	public static float easeOut(float t) {
		t = Math.max(0, Math.min(1, t));
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	public void clear() {
		values.clear();
	}
}
