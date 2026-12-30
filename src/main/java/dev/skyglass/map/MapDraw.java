package dev.skyglass.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Pictures;
import dev.skyglass.gui.SheetBatch;
import dev.skyglass.gui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** What is drawn alike on the small and on the big map (24.12.2026): the signs, you, and the names. */
final class MapDraw {
	private MapDraw() {
	}

	static final Identifier SIGNS = Identifier.fromNamespaceAndPath("skyglass", "minimap/signs");
	/** The signs of a frame: one element, however many they are. */
	static final SheetBatch.Builder MARKS = new SheetBatch.Builder(SIGNS);
	static boolean ready;

	/** Before signs are drawn: the first time their sheet goes to the graphics card. */
	static void ready() {
		if (ready) return;
		ready = true;
		int[] px = MapSigns.paint();
		NativeImage sheet = new NativeImage(MapSigns.COUNT * MapSigns.CELL, MapSigns.CELL, false);
		for (int i = 0; i < px.length; i++) sheet.setPixel(i % sheet.getWidth(), i / sheet.getWidth(), px[i]);
		Pictures.smooth(SIGNS, "SkyGlass map signs", sheet);
	}

	/** The sign of a mark at (x, y), {@code size} GUI pixels large, into {@link #MARKS}; a pin has its tip there. */
	static void sign(int kind, float x, float y, float size, int argb) {
		int i = MapSigns.of(kind);
		float s = size * (i == MapSigns.DISC ? 1 : i == MapSigns.SQUARE ? 0.9f : i == MapSigns.DIAMOND ? 1.25f : 1.5f), up = i == MapSigns.PIN ? (MapSigns.TIP - 0.5f) * s : 0;
		MARKS.add(x - s / 2, y - s / 2 - up, s, s, i / (float) MapSigns.COUNT, 0, (i + 1f) / MapSigns.COUNT, 1, argb);
	}

	/** You: an arrow around (x, y) that points where you look - {@code turn} clockwise from up -, white with a dark rim. */
	static void you(GuiGraphicsExtractor g, float x, float y, double turn, float size, float fade) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().rotate((float) turn);
		Glass.begin();
		try {
			Theme.arrow(g, 1.35f * size, Glass.argb(Math.round(230 * fade), 0x0A0D13));
			Theme.arrow(g, 0.92f * size, Glass.argb(Math.round(255 * fade), 0xFFFFFF));
		} finally {
			Glass.end(g);
			g.pose().popMatrix();
		}
	}

	/** What you see: a light in front of the arrow that fades out ({@code turn} as there, {@code r}: how far it reaches). Into the open batch. */
	static void cone(GuiGraphicsExtractor g, float x, float y, double turn, float r, float fade) {
		int n = 10, near = Glass.argb(Math.round(112 * fade), 0xBFD8FF), far = 0x00BFD8FF;
		double open = Math.toRadians(35), from = turn - Math.PI / 2 - open;
		for (int i = 0; i < n; i++) {
			double a = from + 2 * open * i / n, b = from + 2 * open * (i + 1) / n;
			float ax = x + (float) Math.cos(a) * r, ay = y + (float) Math.sin(a) * r, bx = x + (float) Math.cos(b) * r, by = y + (float) Math.sin(b) * r;
			Glass.quad(g, x, y, near, ax, ay, far, bx, by, far, bx, by, far);
		}
	}

	/** Where you look, as a turn clockwise from north (the game's degrees begin in the south). */
	static double turn(float yaw) {
		return Math.toRadians(yaw + 180);
	}

	/** So large are letters of about this size: the game's own only in sizes in which they are clean. */
	static float letters(float size) {
		float hp = Glass.hp();
		return Letters.on() ? size : Math.max(hp, (float) Math.ceil((size - 0.08f) / hp - 0.01f) * hp);
	}

	/** A word around (cx, cy). */
	static void word(GuiGraphicsExtractor g, Font font, String s, float cx, float cy, float scale, int argb) {
		float x = cx - font.width(s) * scale / 2, y = cy - 4 * scale, hp = Glass.hp();
		if (!Letters.on()) {
			x = Math.round(x / hp) * hp;
			y = Math.round(y / hp) * hp;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, s, 0, 0, argb, true);
		g.pose().popMatrix();
	}
}
