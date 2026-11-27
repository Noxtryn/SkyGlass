package dev.skyglass.ui;

/**
 * A critically damped spring: a value that moves to its target quickly and settles without bouncing (about 0.3 s). Time based, so it
 * moves the same at 30 and at 240 frames a second. With Effects off it jumps at once.
 */
public final class Spring {
	private float value, velocity, target;
	private final float stiffness, damping;

	public Spring(float start) {
		this(start, 170f, 26f); // damping = 2 * sqrt(stiffness): no overshoot
	}

	public Spring(float start, float stiffness, float damping) {
		this.value = this.target = start;
		this.stiffness = stiffness;
		this.damping = damping;
	}

	public void target(float t) {
		target = t;
	}

	public void snap(float v) {
		value = target = v;
		velocity = 0;
	}

	public float value() {
		return value;
	}

	public float target() {
		return target;
	}

	public boolean settled() {
		return value == target && velocity == 0;
	}

	/** Moves the spring on by {@code dt} seconds and returns the new value. */
	public float update(float dt) {
		if (dev.skyglass.gui.Fx.none()) {
			snap(target);
			return value;
		}
		if (settled()) return value;
		float left = Math.min(dt, 0.1f);
		while (left > 0) { // small steps keep it stable on slow frames
			float h = Math.min(left, 1 / 120f);
			velocity += (stiffness * (target - value) - damping * velocity) * h;
			value += velocity * h;
			left -= h;
		}
		if (Math.abs(target - value) < 0.0005f && Math.abs(velocity) < 0.005f) snap(target);
		return value;
	}
}
