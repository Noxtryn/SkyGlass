package dev.skyglass.wheel;

import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Lux;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** How the wheel is drawn: a ring of eight glass pieces, the one you point at in its colour, and what it is in the middle. All shapes are one element. */
final class WheelArt {
	private WheelArt() {
	}

	static final float IN = 42, OUT = 98, STILL = 16;
	private static final float GAP = 2.2f, LIFT = 4;
	private static final int STEPS = 14;

	/** {@code light}: how much each place is lit, 0..1. {@code off}: the ones that do nothing here. */
	static void draw(GuiGraphicsExtractor g, Font font, float cx, float cy, List<Slot> slots, float[] light, boolean[] off, int chosen, String place, String foot) {
		boolean classic = Theme.classic();
		int tint = Theme.tint();
		int base = classic ? 0xF0000000 | Theme.F_GROUND & 0xFFFFFF : Ui.argb(Math.round(255 * Math.max(0.72f, Theme.opacity())), tint);
		Glass.begin();
		try {
			for (int i = 0; i < slots.size(); i++) {
				Slot s = slots.get(i);
				float l = light[i], out = OUT + LIFT * l;
				int inner = base, outer = classic ? base : Glass.lerp(base, base & 0xFF000000 | Glass.lighten(tint, 0.09f), 1f);
				if (l > 0.004f) {
					inner = Glass.lerp(inner, 0xF0000000 | Glass.lerp(0xFF000000 | tint, 0xFF000000 | s.rgb(), classic ? 0.30f : 0.16f) & 0xFFFFFF, l);
					outer = Glass.lerp(outer, 0xF0000000 | Glass.lerp(0xFF000000 | tint, 0xFF000000 | s.rgb(), classic ? 0.30f : 0.52f) & 0xFFFFFF, l);
				}
				piece(g, cx, cy, i, IN, out, inner, outer);
				int edge = classic ? Theme.F_LINE : 0x2EFFFFFF;
				piece(g, cx, cy, i, out - 0.8f, out, Glass.lerp(edge, 0xFF000000 | Lux.first(s.rgb()), l), Glass.lerp(edge, 0xFF000000 | Lux.first(s.rgb()), l));
			}
			Glass.ring(g, cx, cy, 0, IN - GAP, base);
			if (!classic) Glass.ring(g, cx, cy, IN - GAP - 0.8f, IN - GAP, chosen < 0 ? 0x2EFFFFFF : Ui.argb(0xA0, slots.get(chosen).rgb()));
		} finally {
			Glass.end(g);
		}
		Signs.begin();
		for (int i = 0; i < slots.size(); i++) {
			float[] m = middle(cx, cy, i, light[i]);
			int rgb = classic ? 0xE6E8EC : Glass.lerp(0xFF000000 | slots.get(i).rgb(), 0xFFFFFFFF, light[i] * 0.55f);
			Signs.draw(slots.get(i).sign(), m[0] - 8, m[1] - 12, 16, Ui.argb(off[i] ? 0x50 : 0xFF, rgb & 0xFFFFFF));
		}
		Signs.end(g);
		for (int i = 0; i < slots.size(); i++) {
			float[] m = middle(cx, cy, i, light[i]);
			words(g, font, shortName(slots.get(i).name()), m[0], m[1] + 6, 0.72f, 46, Ui.argb(off[i] ? 0x60 : 0xFF, light[i] > 0.5f ? 0xFFFFFF : 0xC9D0DC));
		}
		if (chosen < 0) {
			words(g, font, place, cx, cy - 8, 0.95f, 68, Ui.LABEL);
			words(g, font, foot, cx, cy + 4, 0.72f, 68, Ui.SECONDARY);
			return;
		}
		Slot s = slots.get(chosen);
		List<String> name = font.width(s.name()) * 0.95f <= 68 ? List.of(s.name()) : Texts.wrap(font, s.name(), Math.round(68 / 0.95f));
		float y = cy - (name.size() * 10 + 9) / 2f;
		for (int i = 0; i < Math.min(3, name.size()); i++, y += 10) words(g, font, name.get(i), cx, y, 0.95f, 70, Ui.LABEL);
		words(g, font, off[chosen] ? "Not in a run" : s.says(), cx, y + 1, 0.72f, 68, Ui.SECONDARY);
	}

	private static String shortName(String s) {
		return switch (s) {
			case "Heart of the Mountain" -> "HotM";
			case "Heart of the Forest" -> "HotF";
			case "Crystal Hollows" -> "Hollows";
			case "Mushroom Desert" -> "Desert";
			case "Smoldering Tomb" -> "Tomb";
			case "Backwater Bayou" -> "Bayou";
			case "Torrhus Canyon" -> "Torrhus";
			case "Void Sepulture" -> "Sepulture";
			case "Dwarven Mines" -> "Mines";
			case "SkyBlock Menu" -> "Menu";
			case "Dungeon Hub" -> "Dungeons";
			default -> s;
		};
	}

	private static float[] middle(float cx, float cy, int i, float l) {
		double a = Math.PI * 2 * i / WheelBook.PLACES - Math.PI / 2;
		float r = (IN + OUT) / 2 + 2 + LIFT * l;
		return new float[] {cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r};
	}

	private static void words(GuiGraphicsExtractor g, Font font, String s, float cx, float y, float size, int max, int argb) {
		size = Math.max(size * 0.72f, Math.min(size, max / (float) Math.max(1, font.width(s)))); // smaller before it is cut
		s = Texts.fit(font, s, (int) Math.ceil(max / size));
		Glass.textScaled(g, font, s, cx - font.width(s) * size / 2, y, size, argb);
	}

	/** One of the eight pieces of a ring, soft at all its edges over one screen pixel; the slit to its neighbour is as wide inside as outside. */
	private static void piece(GuiGraphicsExtractor g, float cx, float cy, int i, float r0, float r1, int c0, int c1) {
		float e = Glass.hp(), half = GAP / 2;
		double mid = Math.PI * 2 * i / WheelBook.PLACES - Math.PI / 2, wide = Math.PI / WheelBook.PLACES;
		float[] a = arc(cx, cy, r0, mid, wide, half), b = arc(cx, cy, r1, mid, wide, half);
		float[] a2 = arc(cx, cy, r0 - e, mid, wide, half), b2 = arc(cx, cy, r1 + e, mid, wide, half);
		int n0 = c0 & 0xFFFFFF, n1 = c1 & 0xFFFFFF;
		for (int k = 0; k < STEPS; k++) {
			int p = 2 * k, q = p + 2;
			Glass.quad(g, a[p], a[p + 1], c0, a[q], a[q + 1], c0, b[q], b[q + 1], c1, b[p], b[p + 1], c1);
			Glass.quad(g, b[p], b[p + 1], c1, b[q], b[q + 1], c1, b2[q], b2[q + 1], n1, b2[p], b2[p + 1], n1);
			Glass.quad(g, a2[p], a2[p + 1], n0, a2[q], a2[q + 1], n0, a[q], a[q + 1], c0, a[p], a[p + 1], c0);
		}
		float[] ao = arc(cx, cy, r0, mid, wide, half - e), bo = arc(cx, cy, r1, mid, wide, half - e);
		int z = 2 * STEPS;
		Glass.quad(g, ao[0], ao[1], n0, a[0], a[1], c0, b[0], b[1], c1, bo[0], bo[1], n1);
		Glass.quad(g, a[z], a[z + 1], c0, ao[z], ao[z + 1], n0, bo[z], bo[z + 1], n1, b[z], b[z + 1], c1);
	}

	private static float[] arc(float cx, float cy, float r, double mid, double wide, float half) {
		double w = wide - Math.asin(Math.min(1, half / r));
		float[] out = new float[2 * (STEPS + 1)];
		for (int k = 0; k <= STEPS; k++) {
			double t = mid - w + 2 * w * k / STEPS;
			out[2 * k] = cx + (float) Math.cos(t) * r;
			out[2 * k + 1] = cy + (float) Math.sin(t) * r;
		}
		return out;
	}
}
