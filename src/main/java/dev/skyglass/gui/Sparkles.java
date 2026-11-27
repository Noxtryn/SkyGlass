package dev.skyglass.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Little bursts of sparkles in the menus (a set equipped, a favourite marked, a page opened): drawn over the overlay that spawned them,
 * a soft ring and a handful of stars that fly out and fade.
 */
public final class Sparkles {
	private Sparkles() {
	}

	private static final Random RND = new Random();

	private static final class Bit {
		float x, y, vx, vy, size;
		int color;
		long born, life;
		boolean ring;
	}

	private static final List<Bit> BITS = new ArrayList<>();

	/** A burst of {@code n} sparkles of one colour (and some white) at a point of the screen, with a ring that widens. */
	public static void burst(float x, float y, int rgb, int n) {
		if (!Fx.full()) return;
		long now = System.currentTimeMillis();
		Bit r = new Bit();
		r.x = x;
		r.y = y;
		r.color = rgb & 0xFFFFFF;
		r.born = now;
		r.life = 520;
		r.ring = true;
		BITS.add(r);
		for (int i = 0; i < n; i++) {
			Bit b = new Bit();
			double a = RND.nextDouble() * Math.PI * 2;
			float sp = 0.8f + RND.nextFloat() * 1.8f;
			b.x = x;
			b.y = y;
			b.vx = (float) Math.cos(a) * sp;
			b.vy = (float) Math.sin(a) * sp - 0.4f;
			b.size = 4 + RND.nextFloat() * 5;
			b.color = RND.nextInt(4) == 0 ? 0xFFFFFF : rgb & 0xFFFFFF;
			b.born = now;
			b.life = 420 + RND.nextInt(380);
			BITS.add(b);
		}
		if (BITS.size() > 400) BITS.subList(0, BITS.size() - 400).clear();
	}

	public static void render(GuiGraphicsExtractor g) {
		if (BITS.isEmpty()) return;
		long now = System.currentTimeMillis();
		for (int i = BITS.size() - 1; i >= 0; i--) {
			Bit b = BITS.get(i);
			float age = (now - b.born) / (float) b.life;
			if (age >= 1f) {
				BITS.remove(i);
				continue;
			}
			if (b.ring) {
				Fx.sprite(g, Fx.RING, b.x, b.y, 10 + age * 60, b.color, 0.8f * (1 - age));
				continue;
			}
			float steps = (now - b.born) / 16f;
			float a = (float) Math.sin(age * Math.PI);
			Fx.sprite(g, Fx.STAR, b.x + b.vx * steps, b.y + b.vy * steps + 0.03f * steps * steps, b.size * (0.6f + 0.4f * a), b.color, a);
		}
	}
}
