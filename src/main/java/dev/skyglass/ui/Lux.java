package dev.skyglass.ui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.QuadBatch;
import dev.skyglass.gui.Theme;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * Light (25.12.2026, asked for: tooltips and overlays that are a joy to look at, but glassy and simple; rules in docs/REDESIGN.md). On a nearly
 * black ground everything that counts shines in its colour: an item in its rarity's, the chosen card, the number one came for. Every colour runs
 * into its neighbour on the colour wheel ({@link #second}): that is what makes it look like light instead of paint.
 * <p>
 * All of it is geometry in the open batch - no pictures, nothing blended twice -, so it is there with every setting of "Effects" and costs next to
 * nothing. It stands still, unless "Flowing light" is on: then the glow behind a card, a window and a tooltip wanders slowly through the glass
 * ({@link #flow}). Glassy only: Classic has its flat pieces, whoever draws asks {@link Theme#classic()} first.
 */
public final class Lux {
	private Lux() {
	}

	// ------------------------------------------------------------------------------------------------ colours

	/** A colour as light. The game's sixteen are chosen by hand (an epic's dark purple would only be a stain on black), others are made bright and full. */
	public static int first(int rgb) {
		return switch (rgb & 0xFFFFFF) {
			case 0xFFFFFF, 0xF4F6FA, 0xAAAAAA -> 0xC3CEE4;
			case 0x55FF55, 0x00AA00 -> 0x3DF28B;
			case 0x5555FF, 0x0000AA -> 0x4D7DFF;
			case 0xAA00AA -> 0xB14DFF;
			case 0xFFAA00 -> 0xFFB629;
			case 0xFFFF55 -> 0xFFD93D;
			case 0xFF55FF -> 0xFF5CD6;
			case 0x55FFFF, 0x00AAAA -> 0x4FF0FF;
			case 0xFF5555 -> 0xFF5468;
			case 0xAA0000 -> 0xFF3B47;
			default -> {
				float[] c = hsb(rgb);
				yield c[1] < 0.12f ? 0xC3CEE4 : java.awt.Color.HSBtoRGB(c[0], Math.max(0.52f, c[1]), 1f) & 0xFFFFFF;
			}
		};
	}

	/** The colour it runs into. */
	public static int second(int rgb) {
		return switch (rgb & 0xFFFFFF) {
			case 0xFFFFFF, 0xF4F6FA, 0xAAAAAA -> 0x7C8DB5;
			case 0x55FF55, 0x00AA00 -> 0x17C3B2;
			case 0x5555FF, 0x0000AA -> 0x21D4FD;
			case 0xAA00AA -> 0x5D5CFF;
			case 0xFFAA00, 0xFFFF55 -> 0xFF6A2B;
			case 0xFF55FF -> 0x9A5CFF;
			case 0x55FFFF, 0x00AAAA -> 0x4F8BFF;
			case 0xFF5555 -> 0xFF9A3D;
			case 0xAA0000 -> 0xC2185B;
			default -> {
				float[] c = hsb(rgb);
				if (c[1] < 0.12f) yield 0x7C8DB5;
				float h = c[0] * 360;
				h += h < 20 || h >= 345 ? 22 : h < 75 ? -24 : h < 215 ? 32 : h < 262 ? -36 : -38;
				yield java.awt.Color.HSBtoRGB(h / 360, Math.max(0.6f, c[1]), 1f) & 0xFFFFFF;
			}
		};
	}

	private static float[] hsb(int rgb) {
		return java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
	}

	// ------------------------------------------------------------------------------------------------ light

	/** How bright a spot is at this distance from its middle (0: there, 1: where it ends). */
	private static float fall(float dx, float dy) {
		float d = dx * dx + dy * dy;
		return d >= 1 ? 0 : (1 - d) * (1 - d);
	}

	/** A spot of light on a rounded surface, brightest at (cx, cy) and gone {@code rx} to the sides and {@code ry} up and down from there. */
	public static void spot(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float cx, float cy, float rx, float ry, int rgb, float alpha) {
		if (alpha <= 0.004f || rx <= 0 || ry <= 0 || w <= 0 || h <= 0) return;
		int a = Math.round(255 * Math.min(1, alpha));
		float low = Math.min(h, Math.max(2 * r, cy + ry - y)); // nothing of it further down
		int cols = Math.max(3, Math.min(24, (int) Math.ceil(w * 5 / rx))), rows = Math.max(2, Math.min(16, (int) Math.ceil(low * 5 / ry)));
		Glass.field(g, x, y, w, low, r, cols, rows, (px, py) -> Glass.argb(Math.round(a * fall((px - cx) / rx, (py - cy) / ry)), rgb));
	}

	/** The light around something chosen: its colours, the first at the top left. */
	public static void halo(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float spread, int rgb, float alpha) {
		int a = Math.round(255 * alpha), one = first(rgb), two = second(rgb);
		if (a > 0) Glass.halo(g, x, y, w, h, r, spread, (px, py) -> Glass.argb(a, mix(one, two, along(px, py, x, y, w, h))));
	}

	/** An edge in both colours, bright at the top left and fading towards the bottom right. */
	public static void rim(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float px, int rgb, float from, float to) {
		int one = Glass.lighten(first(rgb), 0.14f), two = second(rgb);
		Glass.stroke(g, x, y, w, h, r, px, (qx, qy) -> {
			float t = along(qx, qy, x, y, w, h);
			return Glass.argb(Math.round(255 * (from + (to - from) * t)), mix(one, two, t));
		});
	}

	/** A colour as light that falls on glass: fuller than in a line or a letter, and gold a little warmer - pale, it would look like dust on the blue ground. */
	private static int glow(int light) {
		float[] c = hsb(light);
		if (c[1] < 0.2f) return light;
		float h = c[0] * 360;
		if (h > 28 && h < 72) h = 28 + (h - 28) * 0.5f;
		return java.awt.Color.HSBtoRGB(h / 360, Math.min(1, c[1] * 1.3f), 1f) & 0xFFFFFF;
	}

	/** Yellow, green and cyan are far brighter to the eye than red or blue: as light behind words they get less, so all look alike and all words stay readable. */
	private static float even(int rgb) {
		int c = glow(first(rgb));
		float bright = (0.2126f * part(c >> 16 & 255) + 0.7152f * part(c >> 8 & 255) + 0.0722f * part(c & 255));
		return Math.min(1, 1.28f - 0.75f * bright);
	}

	private static float part(int v) {
		return (float) Math.pow(v / 255d, 2.2);
	}

	private static float along(float px, float py, float x, float y, float w, float h) {
		return Math.max(0, Math.min(1, 0.45f * (px - x) / w + 0.55f * (py - y) / h));
	}

	private static int mix(int one, int two, float t) {
		return Glass.lerp(0xFF000000 | one, 0xFF000000 | two, t) & 0xFFFFFF;
	}

	// ------------------------------------------------------------------------------------------------ the air in a card

	private record Air(float w, float h, float r, int rgb, float strength, boolean flows, float pixel) {
	}

	/** {@link #air(GuiGraphicsExtractor, float, float, float, float, float, int, float, float)} as every card has it. */
	public static void air(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float fade) {
		air(g, x, y, w, h, r, rgb, 1, fade);
	}

	/**
	 * The light in every card (25.12.2026, asked for: on all of the HUD, too, but calm): one glow in the corner its title stands in and a breath of the same
	 * colour on its edge. With "Flowing light" most of that glow wanders through the card instead. {@code fade}: how far the card has opened.
	 */
	public static void air(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float strength, float fade) {
		if (fade <= 0.01f || strength <= 0.01f || w < 16 || h < 9 || Theme.classic()) return;
		boolean flows = flows(), whole = fade >= 0.995f;
		float a = whole ? strength : strength * fade;
		int c = rgb & 0xFFFFFF;
		Glass.kept(g, whole ? new Air(w, h, r, c, strength, flows, Glass.hp()) : null, x, y, () -> {
			spot(g, 0, 0, w, h, r, Math.min(22, w * 0.22f), 0, Math.max(36, Math.min(w * 0.72f, 150)), Math.max(12, Math.min(h * 0.95f, 50)), glow(first(c)), (flows ? 0.12f : 0.24f) * a * even(c));
			rim(g, 0, 0, w, h, r, 1f, c, 0.62f * a, 0.10f * a);
		});
		if (flows) flow(g, x, y, w, h, r, c, 0.26f * a);
	}

	/** Only the wandering part, for glass that is calm otherwise (menus, overlays, chests): nothing at all unless "Flowing light" is on. */
	public static void drift(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float alpha) {
		if (alpha > 0.01f && !Theme.classic() && flows()) flow(g, x, y, w, h, r, rgb & 0xFFFFFF, alpha);
	}

	/** Whether the light behind things flows: only when asked for, and never with "Effects: Off" or in Classic. */
	public static boolean flows() {
		return GlassConfig.get().flowingLight && dev.skyglass.pace.Brake.step() == 0 && Fx.light();
	}

	/** Milliseconds that only run forward; the pictures of the tests set their own. */
	public static LongSupplier clock = () -> System.nanoTime() / 1_000_000L;
	/** The light is worked out anew this often: it is so soft that no colour changes by more than a few of 255 steps in between (LuxTest). */
	private static final int STEP = 33;

	private record Drift(float w, float h, float r, int rgb, float pixel) {
	}

	private static final class Stream {
		QuadBatch.Mesh mesh;
		long step = Long.MIN_VALUE;
		float alpha;
	}

	private static final Map<Drift, Stream> STREAMS = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Drift, Stream> eldest) {
			return size() > 64;
		}
	};

	/**
	 * Light that flows: three soft spots, in the first colour, in the second and between them, that wander through the glass and into each other, each on
	 * two slow waves that never meet the same way again; the edge lights up where one comes close. A card that grows by a line keeps its light:
	 * the way depends on nothing but the time and the colour.
	 */
	public static void flow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float alpha) {
		if (alpha <= 0.004f || w <= 0 || h <= 0) return;
		Drift k = new Drift(w, h, r, rgb & 0xFFFFFF, Glass.hp());
		Stream s = STREAMS.computeIfAbsent(k, q -> new Stream());
		long now = clock.getAsLong() + (k.rgb >> 3) % STEP; // not all cards in the same frame
		if (s.step != now / STEP || s.alpha != alpha) {
			s.step = now / STEP;
			s.alpha = alpha;
			s.mesh = Glass.mesh(() -> paint(g, k, now / 1000d, alpha));
		}
		Glass.stamp(g, s.mesh, x, y);
	}

	/** One of the three: where it is, how far it reaches (one through it), its colour. */
	private record Blob(float x, float y, float wide, float high, float red, float green, float blue) {
		static Blob of(float x, float y, float rx, float ry, int rgb) {
			return new Blob(x, y, 1 / rx, 1 / ry, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255);
		}

		float at(float px, float py) {
			return fall((px - x) * wide, (py - y) * high);
		}
	}

	private static void paint(GuiGraphicsExtractor g, Drift k, double t, float alpha) {
		float w = k.w, h = k.h;
		double p = (k.rgb * 0x9E3779B9L >>> 7 & 1023) / 163d; // where on its way each colour is
		int one = glow(first(k.rgb)), two = glow(second(k.rgb));
		float rx = Math.max(34, Math.min(w * 0.60f, 230)), ry = Math.max(17, Math.min(h * 0.70f, 170)), rx3 = rx * 0.8f, ry3 = ry * 0.8f;
		Blob a = Blob.of(wave(w, 0.46f, t * 0.41 + p), wave(h, 0.48f, t * 0.33 + p * 1.7 + 1.2), rx, ry, one);
		Blob b = Blob.of(wave(w, 0.48f, t * 0.35 + p + 2.6), wave(h, 0.48f, t * 0.47 + p * 0.6 + 3.9), rx, ry, two);
		Blob c = Blob.of(wave(w, 0.42f, t * 0.26 + p * 1.3 + 4.6), wave(h, 0.44f, t * 0.38 + p + 5.4), rx3, ry3, Glass.lighten(mix(one, two, 0.5f), 0.12f));
		float full = 255 * alpha * even(k.rgb), edge = 255 * Math.min(1, 2.2f * alpha);
		int cols = Math.max(3, Math.min(20, (int) Math.ceil(w * 4.2f / rx3))), rows = Math.max(2, Math.min(16, (int) Math.ceil(h * 4.2f / ry3)));
		Glass.small(g, 0, 0, w, h, k.r, cols, rows, (px, py) -> light(a, b, c, px, py, full));
		Glass.gleam(g, 0, 0, w, h, k.r, (px, py) -> light(a, b, c, px, py, edge));
	}

	/** The three of them at one point, as strong as {@code full}. */
	private static int light(Blob a, Blob b, Blob c, float x, float y, float full) {
		float u = a.at(x, y), v = b.at(x, y), w = c.at(x, y), all = u + v + w;
		if (all < 0.004f) return 0;
		float part = 1 / all;
		return (int) (full * (1 - (1 - u) * (1 - v) * (1 - w)) + 0.5f) << 24 | (int) ((a.red * u + b.red * v + c.red * w) * part + 0.5f) << 16
				| (int) ((a.green * u + b.green * v + c.green * w) * part + 0.5f) << 8 | (int) ((a.blue * u + b.blue * v + c.blue * w) * part + 0.5f);
	}

	private static float wave(float size, float reach, double at) {
		return size * (0.5f + reach * (float) Math.sin(at));
	}

	// ------------------------------------------------------------------------------------------------ pieces

	/** A glossy field in a colour - the button one came for, a label, the highest level: light at the top, its second colour at the foot, a shine on it. */
	public static void gloss(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float alpha) {
		int top = Glass.lighten(first(rgb), 0.14f), low = mix(first(rgb), second(rgb), 0.30f), a = Math.round(255 * alpha);
		Glass.shape(g, x, y, w, h, r, (px, py) -> Glass.argb(a, mix(top, low, (py - y) / h)));
		float hp = Glass.hp(), in = Math.max(hp, 0.5f);
		Glass.shape(g, x + in, y + in, w - 2 * in, h * 0.46f, Math.max(0.5f, r - in), (px, py) -> Glass.argb(Math.round(a * (0.15f - 0.12f * (py - y) / (h * 0.46f))), 0xFFFFFF));
	}

	/** Where an item lies in a grid: a dark hollow without an edge. */
	public static void well(GuiGraphicsExtractor g, float x, float y, float w, float h, float r) {
		Glass.small(g, x, y, w, h, r, 1, 1, (px, py) -> Glass.lerp(0x55000000, 0x38000000, (py - y) / h));
	}

	/** The light that falls into it under the mouse. */
	public static void lit(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float hover) {
		if (hover <= 0.01f) return;
		int top = Glass.argb(Math.round(0x4C * hover), first(rgb)), foot = Glass.argb(Math.round(0x26 * hover), second(rgb));
		Glass.shape(g, x, y, w, h, r, (px, py) -> Glass.lerp(top, foot, (py - y) / h));
		rim(g, x, y, w, h, r, 2f, rgb, 0.95f * hover, 0.55f * hover);
	}

	/** An item's rarity in its well: light rising from below, and a bright line it comes from. */
	public static void prize(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float strength) {
		if (strength <= 0.01f) return;
		int one = first(rgb), two = second(rgb), a = Math.round(255 * Math.min(1, 0.55f * strength));
		float cx = x + w / 2, foot = y + h, rx = w * 0.8f, ry = h * 1.04f, t = Math.max(1, 2 * Glass.hp());
		Glass.small(g, x, y, w, h, r, 3, 4, (px, py) -> {
			float f = fall((px - cx) / rx, (foot - py) / ry);
			return Glass.argb(Math.round(a * f), mix(two, one, f));
		});
		line(g, x + r * 0.7f, foot - t, w - 1.4f * r, t, Glass.lighten(one, 0.18f), Math.min(1, 0.3f + 0.65f * strength));
	}

	/** A line of light, brightest in its middle. */
	public static void line(GuiGraphicsExtractor g, float x, float y, float w, float h, int rgb, float alpha) {
		int full = Glass.argb(Math.round(255 * alpha), rgb), dim = Glass.argb(Math.round(70 * alpha), rgb);
		float mid = x + w / 2;
		Glass.quad(g, x, y, dim, x, y + h, dim, mid, y + h, full, mid, y, full);
		Glass.quad(g, mid, y, full, mid, y + h, full, x + w, y + h, dim, x + w, y, dim);
	}

	/** A fine rule that starts in the colour and runs out. */
	public static void rule(GuiGraphicsExtractor g, float x, float y, float w, int rgb, float alpha) {
		int a = Glass.argb(Math.round(255 * alpha), first(rgb)), b = Glass.argb(Math.round(110 * alpha), second(rgb)), end = Glass.argb(Math.round(18 * alpha), 0xFFFFFF);
		float h = Glass.hp(), mid = x + w * 0.5f;
		Glass.quad(g, x, y, a, x, y + h, a, mid, y + h, b, mid, y, b);
		Glass.quad(g, mid, y, b, mid, y + h, b, x + w, y + h, end, x + w, y, end);
	}

	/** The same rule from something in the middle out to one side: it starts beside it, at {@code from}, and has run out at {@code to}. */
	public static void wing(GuiGraphicsExtractor g, float from, float to, float y, int rgb, float alpha) {
		int a = Glass.argb(Math.round(255 * alpha), first(rgb)), b = Glass.argb(Math.round(110 * alpha), second(rgb)), end = Glass.argb(0, 0xFFFFFF);
		float h = Glass.hp(), mid = (from + to) / 2;
		boolean left = to < from;
		Glass.quad(g, left ? mid : from, y, left ? b : a, left ? mid : from, y + h, left ? b : a, left ? from : mid, y + h, left ? a : b, left ? from : mid, y, left ? a : b);
		Glass.quad(g, left ? to : mid, y, left ? end : b, left ? to : mid, y + h, left ? end : b, left ? mid : to, y + h, left ? b : end, left ? mid : to, y, left ? b : end);
	}

	/** How far something is: a round bar that runs from the first to the second colour, with a shine on it and light at its head. */
	public static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, float share, int rgb, float alpha) {
		share = Math.max(0, Math.min(1, share));
		int one = first(rgb), two = second(rgb);
		int track = Glass.argb(Math.round(30 * alpha), 0xFFFFFF);
		Glass.shape(g, x, y, w, h, h / 2, (px, py) -> track);
		if (share <= 0) return;
		float fw = Math.max(h, w * share), head = x + fw - h / 2, cy = y + h / 2;
		Glass.shape(g, x, y, fw, h, h / 2, (px, py) -> Glass.argb(Math.round(255 * alpha), mix(two, one, (px - x) / fw)), x + fw * 0.33f, x + fw * 0.66f);
		int shine = Glass.argb(Math.round(90 * alpha), 0xFFFFFF);
		if (h >= 2.5f) Glass.shape(g, x + h * 0.4f, y + h * 0.16f, Math.max(0.1f, fw - h * 0.8f), h * 0.3f, h * 0.15f, (px, py) -> shine);
		float s = h * 2.6f;
		spot(g, head - s, cy - s, 2 * s, 2 * s, s, head, cy, s, s, one, 0.28f * alpha);
		int tip = Glass.argb(Math.round(255 * alpha), Glass.lighten(one, 0.7f));
		Glass.shape(g, head - h * 0.42f, cy - h * 0.42f, h * 0.84f, h * 0.84f, h * 0.42f, (px, py) -> tip);
	}

	// ------------------------------------------------------------------------------------------------ letters

	private record Word(String text, int from, int to) {
	}

	private static final Map<Word, FormattedCharSequence> WORDS = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Word, FormattedCharSequence> eldest) {
			return size() > 64;
		}
	};

	/** Words whose letters run from one colour to the other. */
	public static FormattedCharSequence words(String text, int from, int to) {
		return WORDS.computeIfAbsent(new Word(text, from, to), k -> {
			MutableComponent c = Component.empty();
			int n = Math.max(1, text.codePointCount(0, text.length()) - 1), i = 0;
			for (int cp : text.codePoints().toArray()) {
				int rgb = mix(from, to, i++ / (float) n);
				c.append(Component.literal(Character.toString(cp)).withStyle(s -> s.withColor(rgb)));
			}
			return c.getVisualOrderText();
		});
	}

	/** The two colours a title of {@code rgb} runs between, light enough to be read. */
	public static int titleFrom(int rgb) {
		return Glass.lighten(Bands.readable(first(rgb)), 0.45f);
	}

	public static int titleTo(int rgb) {
		return Bands.readable(mix(first(rgb), second(rgb), 0.3f));
	}

	/** A title in the colours of {@code rgb}. */
	public static FormattedCharSequence title(String text, int rgb) {
		return words(text, titleFrom(rgb), titleTo(rgb));
	}

	/** The same with a light running over it: {@code t} from 0, before its first letter, to 1, behind its last one. */
	public static FormattedCharSequence glint(String text, int rgb, float t) {
		int from = titleFrom(rgb), to = titleTo(rgb), i = 0;
		int[] letters = text.codePoints().toArray();
		float at = t * (letters.length + 6) - 3;
		MutableComponent c = Component.empty();
		for (int cp : letters) {
			float near = Math.max(0, 1 - Math.abs(i - at) / 3f);
			int one = Glass.lerp(0xFF000000 | mix(from, to, i++ / (float) Math.max(1, letters.length - 1)), 0xFFFFFFFF, near) & 0xFFFFFF;
			c.append(Component.literal(Character.toString(cp)).withStyle(s -> s.withColor(one)));
		}
		return c.getVisualOrderText();
	}
}
