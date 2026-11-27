package dev.skyglass.ui;

import java.util.HashMap;
import java.util.Map;

/**
 * The moving values of one screen: springs (switch knobs, the chosen segment, page changes) and soft fades (hover), keyed by any
 * object - best the thing itself (an option, a page), so nothing is allocated per frame. Call {@link #frame} once per frame.
 */
public final class Motion {
	private final Map<Object, Spring> springs = new HashMap<>();
	private final Map<Object, float[]> fades = new HashMap<>();
	private long last = System.nanoTime();
	private float dt = 1 / 60f;

	public void frame() {
		long now = System.nanoTime();
		dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
	}

	public float dt() {
		return dt;
	}

	/** The spring of {@code key} moving to {@code target} (it starts there the first time). */
	public float spring(Object key, float target) {
		Spring s = springs.get(key);
		if (s == null) {
			s = new Spring(target);
			springs.put(key, s);
		}
		s.target(target);
		return s.update(dt);
	}

	/** Puts the spring of {@code key} at {@code value} at once. */
	public void snap(Object key, float value) {
		Spring s = springs.get(key);
		if (s == null) springs.put(key, new Spring(value));
		else s.snap(value);
	}

	/** A soft 0..1 fade towards on / off ({@code speed} per second; hover: about 10). */
	public float fade(Object key, boolean on, float speed) {
		float[] v = fades.get(key);
		if (v == null) {
			v = new float[] {on ? 1f : 0f};
			fades.put(key, v);
			return v[0];
		}
		if (dev.skyglass.gui.Fx.none()) v[0] = on ? 1f : 0f;
		else v[0] = on ? Math.min(1f, v[0] + dt * speed) : Math.max(0f, v[0] - dt * speed);
		return v[0];
	}
}
