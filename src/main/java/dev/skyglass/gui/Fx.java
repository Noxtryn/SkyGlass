package dev.skyglass.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Small drawing effects for animated overlays: soft glows, stars, rings, arcs and numbers that count up instead of jumping. */
public final class Fx {
	private Fx() {
	}

	public static final Identifier GLOW = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_glow.png");
	public static final Identifier STAR = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_star.png");
	public static final Identifier DROP = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_drop.png");
	public static final Identifier RING = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/fx_ring.png");

	/** How much show to put on: 0 none, 1 minimal (default), 2 full. */
	public static int level() {
		return dev.skyglass.config.GlassConfig.get().effects;
	}

	/** Particles, glows, rings, cards that pop and fly: only with "Effects: Full". */
	public static boolean full() {
		return level() >= 2;
	}

	/** Light motion - a short pop-in, a slide, a flowing colour, a card that lifts - costs next to nothing: with Minimal and Full. */
	public static boolean light() {
		return level() >= 1;
	}

	public static boolean none() {
		return level() <= 0;
	}

	private static int size(Identifier tex) {
		return tex == GLOW || tex == RING ? 128 : tex == STAR ? 32 : 16;
	}

	/** A tinted effect picture centred on (x, y). */
	public static void sprite(GuiGraphicsExtractor g, Identifier tex, float x, float y, float size, int rgb, float alpha) {
		if (alpha <= 0.01f || size < 1) return;
		if ((tex == GLOW || tex == RING) && !full()) return; // glows and widening rings are full-effects decoration
		int t = size(tex);
		int s = Math.round(size);
		int argb = ((int) (Math.min(1f, alpha) * 255) << 24) | (rgb & 0xFFFFFF);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, Math.round(x - s / 2f), Math.round(y - s / 2f), 0f, 0f, s, s, t, t, t, t, argb);
	}

	/** A ring arc of {@code thick} pixels, clockwise from {@code startDeg} (0 = up) over {@code sweepDeg}, in small rotated pieces. */
	public static void arc(GuiGraphicsExtractor g, float cx, float cy, float radius, float thick, float startDeg, float sweepDeg, int argb) {
		if (sweepDeg <= 0.5f || (argb >>> 24) == 0) return;
		int pieces = Math.max(3, Math.round(sweepDeg / 4f));
		float step = sweepDeg / pieces;
		float len = (float) (2 * Math.PI * radius * step / 360f) + 0.6f;
		for (int i = 0; i < pieces; i++) {
			float a = (float) Math.toRadians(startDeg + step * (i + 0.5f) - 90);
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate(a);
			g.fill(Math.round(radius - thick / 2f), Math.round(-len / 2f), Math.round(radius + thick / 2f), Math.round(len / 2f), argb);
			g.pose().popMatrix();
		}
	}

	/** A value that eases towards its target, for numbers and bars that move instead of jumping. */
	public static final class Smooth {
		private float shown = Float.NaN;
		private long at;

		public float to(float target, float speed) {
			long now = System.nanoTime();
			if (Float.isNaN(shown)) shown = target;
			else {
				float dt = Math.min(0.1f, (now - at) / 1e9f);
				shown += (target - shown) * Math.min(1f, dt * speed);
				if (Math.abs(target - shown) < 0.002f) shown = target;
			}
			at = now;
			return shown;
		}

		/** Starts over: the next {@link #to} jumps straight to its target. */
		public void reset() {
			shown = Float.NaN;
		}
	}

	/** Text drawn scaled about its own centre. */
	public static void textCentered(GuiGraphicsExtractor g, Font font, String s, float cx, float cy, float scale, int argb) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		g.text(font, s, -font.width(s) / 2, -4, argb, true);
		g.pose().popMatrix();
	}
}
