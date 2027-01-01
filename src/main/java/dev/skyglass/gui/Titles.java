package dev.skyglass.gui;
import dev.skyglass.core.Turn;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.MiningFx;
import dev.skyglass.util.Rx;

import dev.skyglass.config.GlassConfig;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Short big bold titles in the middle of the screen, each with a shadow in its own colour: a pink <b>DONE</b> when a commission is
 * complete; its chat message is replaced by one short line ("◆ Mithril Miner DONE"). A blue <b>READY</b> when the pickaxe ability is back
 * ("Mining Speed Boost is now available!" - Hypixel's own line stays, SkyGlass adds no line); after 3.0 back in place of the general
 * "ready" pop for every ability (asked for).
 */
public final class Titles {
	private Titles() {
	}

	private static final Pattern DONE = dev.skyglass.util.Rx.p("^(.{3,60}?) Commission Complete!.*$");
	private static final Pattern READY = dev.skyglass.util.Rx.p("^(.{3,40}?) is now available!$");
	public static final int BLUE = 0x6CB8FF, PINK = 0xFF7AD9;
	private static final long LIFE = 2200, HOLD_LIFE = 130, FLOW_LIFE = 2600, ALARM_LIFE = 3200, SHEEN_MS = 620;

	/** One title: its text, colour, where it sits, when it came and how long it stays. */
	private static final class Slot {
		String title = "", sub = "";
		int color = BLUE;
		float scale = 4f, subScale = 1f;
		int subColor = 0xE4EAF4;
		boolean boldSub;
		long shownAt, life;
		boolean middle, instant;
		float height = 0.3f; // where it sits when it is not in the middle, of the screen's height
		/** 6.4: the colours that run through its letters (null: one colour), and the soft light behind them. */
		int[] flow;
		int glow;
		/** A third line, as large as the second one or larger ("MONEY"), "" for none. */
		String third = "";
		int thirdColor;
		/** The title in bold: all in one colour (its shadow and light), and with a colour for each letter - made again as the colours move on. */
		Component plain, letters;
		long lettersAt;

		void set(String t, String s, int rgb, boolean mid, boolean inst, long lifeMs) {
			boolean same = t.equals(title); // a title that is renewed every tick keeps its letters
			title = t;
			sub = s == null ? "" : s;
			color = rgb;
			scale = 4f;
			subScale = 1f;
			height = 0.3f;
			subColor = 0xE4EAF4;
			boldSub = false;
			flow = null;
			third = "";
			if (!same) plain = null;
			letters = null;
			middle = mid;
			instant = inst;
			life = lifeMs;
			shownAt = System.currentTimeMillis();
		}

		boolean visible(long now) {
			return !title.isEmpty() && now - shownAt <= life;
		}
	}

	/**
	 * Two places (1.56.28): what is renewed every tick while its cause lasts (the fishing countdown, the bite, a boss warning) and the
	 * titles of single events (a rare catch, a dragon, READY). Before, both shared one place and a countdown renewed in the next tick
	 * wiped out a title that had just come - a rare sea creature's title never stayed when it came during the bite.
	 */
	private static final Slot HELD = new Slot(), SHOWN = new Slot();
	/**
	 * SkyGlass 7: whoever wants to say something asks here - one title at a time, the most important one first (core/Turn).
	 */
	public static final Turn TURN = new Turn();
	private static final String LEVEL_UP = "BESTIARY LEVEL UP";

	private static void ask(Turn.Rank rank, String t, String s, int rgb, long life, boolean now, Runnable look) {
		Turn.Call c = new Turn.Call(t, s, rgb, rank, life, look, () -> SHOWN.title = "");
		c.now = now;
		TURN.ask(c, System.currentTimeMillis());
	}

	/** A smaller title using the same halo, bold face and entrance animation as the other titles. */
	public static void showBestiary(String mob, int level) {
		String sub = mob + " · Lv. " + level;
		Turn.Call c = new Turn.Call(LEVEL_UP + " " + mob, sub, 0xFFD36B, Turn.Rank.NEWS, LIFE, () -> {
			SHOWN.set(LEVEL_UP, sub, 0xE4EAF4, false, false, LIFE);
			SHOWN.scale = 3.2f;
			SHOWN.subScale = 1.45f;
			SHOWN.subColor = 0xFFD36B;
			SHOWN.boldSub = true;
		}, () -> SHOWN.title = "");
		c.patient = true; // several come together: each has its turn
		TURN.ask(c, System.currentTimeMillis());
	}

	public static void clearBestiary() {
		TURN.drop(c -> c.title.startsWith(LEVEL_UP));
	}

	/** A title that is simply there and simply gone: no pop when it comes, no fading when it goes. */
	public static void showInstant(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.showInstant", t, s, false);
		ask(Turn.Rank.EVENT, t, s, rgb, LIFE, true, () -> SHOWN.set(t, s, rgb, false, true, LIFE));
	}

	/**
	 * A title that is updated while it stands (a countdown): the text changes in place, without the pop of a new title, exactly in the
	 * middle of the screen. It is gone the moment it is not renewed any more.
	 */
	public static void hold(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.hold", t, s, false);
		HELD.set(t, s, rgb, true, true, HOLD_LIFE);
	}

	/** Like {@link #hold}, in the upper third: a warning that stands while its cause lasts and does not cover the crosshair. */
	public static void holdTop(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.holdTop", t, s, false);
		HELD.set(t, s, rgb, false, true, HOLD_LIFE);
	}

	/** Like {@link #show}, in the exact middle of the screen. */
	public static void showMiddle(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.showMiddle", t, s, false);
		ask(Turn.Rank.EVENT, t, s, rgb, LIFE, false, () -> SHOWN.set(t, s, rgb, true, false, LIFE));
	}

	/**
	 * Whether the title of an event stands right now. All of them share one place and the next one takes it, so a title that can wait a
	 * moment asks first (6.12.2026: the one for your loadout wiped out where the pests had come).
	 */
	public static boolean busy() {
		return TURN.current(System.currentTimeMillis()) != null;
	}

	public static void show(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.show", t, s, false);
		ask(Turn.Rank.EVENT, t, s, rgb, LIFE, false, () -> SHOWN.set(t, s, rgb, false, false, LIFE));
	}

	/**
	 * Something you have to do something about right now (27.12.2026, asked for: that belongs in the middle, not at the top): large, above the
	 * crosshair, and nothing holds it up.
	 */
	public static void act(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.act", t, s, false);
		ask(Turn.Rank.ACT, t, s, rgb, LIFE, true, () -> {
			SHOWN.set(t, s, rgb, false, Fx.none(), LIFE);
			SHOWN.height = MIDDLE;
		});
	}

	private static final String USE = "USE ABILITY NOW", BACK = "READY";
	static long useAt;

	/** At the first vein of a mineshaft. It says that the ability is ready as well: READY goes, and for a while none follows it (1.1.2027). */
	public static void useAbility(String ability) {
		useAt = System.currentTimeMillis();
		TURN.drop(c -> c.title.equals(BACK));
		act(USE, ability, BLUE);
	}

	/** Whether USE ABILITY NOW has just said it. */
	static boolean saidUse(long now) {
		return now - useAt < 6000;
	}

	/** Above the crosshair, of the screen's height: under what stands at the top, and the mob you look at stays free. */
	private static final float MIDDLE = 0.36f;

	/** Your own work is done or ready again (28.12.2026, asked for again): at once and for its whole time - no show of luck cuts it off, and it is never dropped. */
	private static void mine(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.mine", t, s, false);
		Turn.Call c = new Turn.Call(t, s, rgb, Turn.Rank.EVENT, LIFE, () -> SHOWN.set(t, s, rgb, false, false, LIFE), () -> SHOWN.title = "");
		c.now = true;
		c.patient = true;
		TURN.ask(c, System.currentTimeMillis());
	}

	/** Good to know, and nothing to do about it: it lets everything else go first. */
	public static void news(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.news", t, s, false);
		ask(Turn.Rank.NEWS, t, s, rgb, LIFE, false, () -> SHOWN.set(t, s, rgb, false, false, LIFE));
	}

	/**
	 * A title you must not miss (24.12.2026: your slayer boss is there): it stands a second longer than the others, and the line under it is
	 * larger and can be kept up to date with {@link #sub}.
	 */
	public static void alarm(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.alarm", t, s, false);
		ask(Turn.Rank.ACT, t, s, rgb, ALARM_LIFE, false, () -> {
			SHOWN.set(t, s, rgb, false, false, ALARM_LIFE);
			SHOWN.height = MIDDLE;
			SHOWN.boldSub = true; // what is in it - where to go - has to be read at a glance
			SHOWN.subScale = 1.6f;
			SHOWN.subColor = 0xFFFFFF;
		});
	}

	private static final long ARRIVAL_LIFE = 4200;

	/** You are on your way into a mineshaft: from now on no title but the one of {@link #arrival} (at most twelve seconds). */
	public static void arriving() {
		long now = System.currentTimeMillis();
		TURN.only(c -> c.rank == Turn.Rank.ACT && c.patient, now + 12_000, now);
	}

	/** The three lines as you come into a mineshaft, all at once and alone: which one it is, its corpses, and whether it is worth it. */
	public static void arrival(String t, int rgb, String s, String verdict, int verdictRgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.arrival", t, s + " / " + verdict, false);
		long now = System.currentTimeMillis();
		TURN.only(c -> c.rank == Turn.Rank.ACT && c.patient, now + ARRIVAL_LIFE, now);
		Turn.Call c = new Turn.Call(t, s, rgb, Turn.Rank.ACT, ARRIVAL_LIFE, () -> {
			SHOWN.set(t, s, rgb, false, false, ARRIVAL_LIFE);
			SHOWN.boldSub = true;
			SHOWN.subScale = 1.8f;
			SHOWN.subColor = 0xFFFFFF;
			SHOWN.third = verdict;
			SHOWN.thirdColor = verdictRgb;
		}, () -> SHOWN.title = "");
		c.now = true;
		c.patient = true;
		TURN.ask(c, now);
	}

	/** The small line of a title that still stands or waits for its turn (a distance that counts down); {@code false} once it is gone. */
	public static boolean sub(String t, String s) {
		if (!TURN.sub(t, s, System.currentTimeMillis())) return false;
		if (SHOWN.title.equals(t)) SHOWN.sub = s;
		return true;
	}

	/**
	 * A title of its own look (6.4, asked for: one for each of Diana's four rare mobs): the letters carry all of {@code flow}'s colours at
	 * once, which run slowly through them, in front of a soft light in {@code glow}. With Effects off and in Classic it stands still.
	 */
	public static void flow(String t, String s, int[] flow, int glow) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.flow", t, s, false);
		ask(Turn.Rank.ACT, t, s, flow[0], FLOW_LIFE, false, () -> {
			SHOWN.set(t, s, flow[0], false, false, FLOW_LIFE);
			SHOWN.flow = flow;
			SHOWN.glow = glow;
		});
	}

	/** The colour at a place of the endless band the palette makes (1: once around). */
	static int along(int[] flow, float at) {
		float t = (at - (float) Math.floor(at)) * flow.length;
		int i = Math.min(flow.length - 1, (int) t);
		return Glass.lerp(flow[i], flow[(i + 1) % flow.length], t - i);
	}

	/** Each letter in its own colour: the band stands across the title and moves on with {@code turn}. */
	private static Component coloured(String title, java.util.function.IntUnaryOperator colour) {
		MutableComponent out = Component.empty();
		for (int i = 0; i < title.length(); ) {
			int cp = title.codePointAt(i), n = Character.charCount(cp);
			out.append(Component.literal(title.substring(i, i + n)).withStyle(Style.EMPTY.withBold(true).withColor(colour.applyAsInt(i) & 0xFFFFFF)));
			i += n;
		}
		return out;
	}

	/** The title's letters now. A flowing one is made again 25 times a second at most, a plain one only while the light runs over it once. */
	private static Component letters(Slot s, long age) {
		int n = Math.max(1, s.title.length());
		if (s.flow != null) {
			boolean still = Fx.none();
			if (s.letters == null || !still && age - s.lettersAt >= 40) {
				s.lettersAt = age;
				float turn = still ? 0 : age / 2600f;
				s.letters = coloured(s.title, i -> along(s.flow, i * 0.9f / n - turn));
			}
			return s.letters;
		}
		if (s.instant || Fx.none() || age > SHEEN_MS) return s.plain;
		if (s.letters == null || age - s.lettersAt >= 30) {
			s.lettersAt = age;
			float at = (age - 60) / (float) (SHEEN_MS - 120) * (n + 4) - 2; // from before the first letter to behind the last
			s.letters = coloured(s.title, i -> Glass.lighten(s.color, Math.max(0, 1 - Math.abs(i - at) / 2.2f) * 0.75f));
		}
		return s.letters;
	}

	/**
	 * A chat line as it is about to be added: shows the title for the two messages above and returns the short line that replaces it, or
	 * null for every other line.
	 */
	public static Component onChat(String plain) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.miningTitles && !cfg.pickaxeReadyTitle) return null;
		String p = plain.strip();
		if (cfg.pickaxeReadyTitle && p.endsWith(" is now available!")) {
			Matcher r = READY.matcher(p);
			if (r.matches() && !saidUse(System.currentTimeMillis())) mine(BACK, r.group(1), BLUE); // same size and time as DONE; Hypixel's line stays as it is
			return null;
		}
		if (!cfg.miningTitles) return null;
		Matcher d = DONE.matcher(p);
		if (d.matches()) {
			mine("DONE", d.group(1), PINK);
			dev.skyglass.mining.MiningFx.commissionDone();
			return shortLine(d.group(1), "DONE", PINK);
		}
		return null;
	}

	private static Component shortLine(String what, String word, int accent) {
		MutableComponent c = Component.literal("◆ ").withStyle(Style.EMPTY.withColor(accent));
		c.append(Component.literal(what + " ").withStyle(ChatFormatting.WHITE));
		c.append(Component.literal(word).withStyle(Style.EMPTY.withColor(accent).withBold(true)));
		return c;
	}

	public static void render(GuiGraphicsExtractor g) {
		long now = System.currentTimeMillis();
		boolean held = HELD.visible(now);
		TURN.pause(held && !HELD.middle, now); // a warning that stands as long as its cause has the place alone; the others come after it
		Turn.Call cur = TURN.current(now);
		boolean shown = !(held && !HELD.middle) && cur != null && SHOWN.visible(now);
		if (!held && !shown) return;
		if (DebugLog.on) DebugLog.hit("hud.Titles.render");
		Font font = Minecraft.getInstance().font;
		if (shown) draw(g, font, SHOWN, now);
		if (held) draw(g, font, HELD, now); // the countdown at the crosshair is no title: it stays readable beside one
	}

	private static final int[][] HALO = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
	/** The soft light behind a flowing title: rings of copies, each fainter - how far out (in the title's own pixels) and how strong. */
	private static final float[][] LIGHT = {{0.7f, 0x34}, {1.5f, 0x20}}, LIGHT_FULL = {{0.7f, 0x34}, {1.5f, 0x22}, {2.5f, 0x12}};
	private static final float[][] AROUND = new float[8][2];

	static {
		for (int i = 0; i < AROUND.length; i++) AROUND[i] = new float[] {(float) Math.cos(Math.PI * i / 4), (float) Math.sin(Math.PI * i / 4)};
	}

	/** One line of text at a place between two pixels. */
	private static void at(GuiGraphicsExtractor g, Font font, Component c, float x, float y, int argb) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.text(font, c, 0, 0, argb, false);
		g.pose().popMatrix();
	}

	/** The fine line under a flowing title: it grows from the middle, fades out at both ends and carries the same colours. */
	private static void line(GuiGraphicsExtractor g, Slot s, float cx, float y, float width, long age, float a) {
		float open = Fx.none() ? 1f : Math.min(1f, age / 320f);
		open = 1 - (1 - open) * (1 - open) * (1 - open);
		float half = Math.min(width * 0.42f, 130) * open, turn = Fx.none() ? 0 : age / 2600f;
		if (half < 1) return;
		Glass.begin();
		try {
			int pieces = 16;
			for (int i = 0; i < pieces; i++) {
				float t0 = i / (float) pieces, t1 = (i + 1f) / pieces;
				int c0 = Glass.mulAlpha(0xE0000000 | along(s.flow, t0 * 0.9f - turn), a * fade(t0)), c1 = Glass.mulAlpha(0xE0000000 | along(s.flow, t1 * 0.9f - turn), a * fade(t1));
				float x0 = cx - half + 2 * half * t0, x1 = cx - half + 2 * half * t1;
				Glass.quad(g, x0, y, c0, x0, y + 1, c0, x1, y + 1, c1, x1, y, c1);
			}
		} finally {
			Glass.end(g);
		}
	}

	private static float fade(float t) {
		return Math.min(1f, Math.min(t, 1 - t) * 3.2f);
	}

	private static void draw(GuiGraphicsExtractor g, Font font, Titles.Slot s, long now) {
		long age = now - s.shownAt;
		float in = s.instant ? 1.0F : Math.min(1.0F, (float)age / 120.0F);
		float out = s.instant ? 1.0F : Math.min(1.0F, (float)(s.life - age) / 400.0F);
		float a = Math.min(in, out);
		float scale = s.scale + (1.0F - in) * s.scale * 0.3F;
		int cx = g.guiWidth() / 2;
		int cy = s.middle ? g.guiHeight() / 2 : Math.round(g.guiHeight() * s.height);
		if (s.middle) {
			HudLayout.begin(g, "bite", g.guiWidth() / 2.0F - 55.0F, g.guiHeight() / 2.0F - 20.0F, 110.0F, 40.0F);
		}

		try {
			if (s.plain == null) s.plain = Component.literal(s.title).withStyle(Style.EMPTY.withBold(true));
			Component bold = s.plain, letters = letters(s, age);
			int w = font.width(bold);
			if (w > 0) scale = Math.min(scale, Math.max(1.0F, (g.guiWidth() - 16.0F) / w)); // never wider than the screen

			g.pose().pushMatrix();
			g.pose().translate(g.guiWidth() / 2.0F - w % 2 * scale / 2.0F, cy);
			g.pose().scale(scale, scale);
			int color = s.color;
			if (Theme.classic()) {
				g.text(font, letters, -w / 2, -4, Glass.mulAlpha(0xFF000000 | color, a), true);
			} else if (s.flow != null) {
				// the light comes together as the title comes, and drifts apart as it goes
				float spread = Fx.none() ? 1f : 1f + (1 - in) * 1.6f + (1 - out) * 0.7f;
				for (float[] ring : Fx.full() ? LIGHT_FULL : LIGHT) {
					int light = Glass.mulAlpha((int) ring[1] << 24 | s.glow, a);
					for (float[] d : AROUND) at(g, font, bold, -w / 2 + d[0] * ring[0] * spread, -4 + d[1] * ring[0] * spread, light);
				}
				at(g, font, bold, -w / 2 + 0.7f, -3.3f, Glass.mulAlpha(0xE6000000 | Glass.lerp(s.glow, 0, 0.62f), a));
				g.text(font, letters, -w / 2, -4, Glass.mulAlpha(0xFF000000 | color, a), false);
			} else {
				int halo = Glass.mulAlpha(939524096 | color, a);

				for (int[] o : HALO) {
					g.text(font, bold, -w / 2 + o[0], -4 + o[1], halo, false);
				}

				g.text(font, bold, -w / 2 + 1, -3, Glass.mulAlpha(0xFF000000 | Glass.lerp(color, 0, 0.55F), a), false);
				g.text(font, letters, -w / 2, -4, Glass.mulAlpha(0xFF000000 | color, a), false);
			}

			g.pose().popMatrix();
			int below = cy + 22;
			if (s.flow != null && !Theme.classic()) {
				float y = cy + 4.6f * Math.min(scale, s.scale); // it does not take part in the title's pop
				line(g, s, cx, y, w * scale, age, a);
				below = Math.round(y) + 7;
			}
			if (!s.sub.isEmpty()) {
				if (!s.boldSub) {
					g.text(font, s.sub, cx - font.width(s.sub) / 2, below, Glass.mulAlpha(0xFF000000 | s.subColor, a), true);
				} else {
					Component sub = Component.literal(s.sub).withStyle(Style.EMPTY.withBold(true));
					int sw = font.width(sub);
					float subScale = Math.min(s.subScale, (g.guiWidth() - 16.0F) / Math.max(1, sw));
					g.pose().pushMatrix();
					g.pose().translate(g.guiWidth() / 2.0F - sw * subScale / 2.0F, below);
					g.pose().scale(subScale, subScale);
					g.text(font, sub, 0, 0, Glass.mulAlpha(0xFF000000 | s.subColor, a), true);
					g.pose().popMatrix();
				}
			}
			if (!s.third.isEmpty()) {
				Component word = Component.literal(s.third).withStyle(Style.EMPTY.withBold(true));
				int tw = font.width(word);
				float big = Math.min(2.8f, (g.guiWidth() - 16f) / Math.max(1, tw));
				g.pose().pushMatrix();
				g.pose().translate(cx - tw * big / 2f, below + 9 * s.subScale + 7);
				g.pose().scale(big, big);
				g.text(font, word, 0, 0, Glass.mulAlpha(0xFF000000 | s.thirdColor, a), true);
				g.pose().popMatrix();
			}
		} finally {
			if (s.middle) {
				HudLayout.end(g);
			}
		}
	}

	/** The Crystal Hollows' worm: it is gone in seconds. */
	public static void worm(String title, String subtitle, int color) {
		if (DebugLog.on) DebugLog.show("Titles.worm", title, subtitle, false);
		worm = title;
		ask(Turn.Rank.ACT, title, subtitle, color, 3000, true, () -> SHOWN.set(title, subtitle, color, false, true, 3000));
	}

	private static String worm = "";

	public static void clearWorm() {
		if (!worm.isEmpty()) TURN.drop(c -> c.title.equals(worm));
		worm = "";
	}

	/** 5.8.2: a small title, higher than the others. SkyGlass 7: it waits for its turn like the rest. */
	public static void coop(String title, int color) {
		if (DebugLog.on) DebugLog.show("Titles.coop", title, "", false);
		ask(Turn.Rank.NEWS, title, "", color, 2800, false, () -> {
			SHOWN.set(title, "", color, false, false, 2800);
			SHOWN.scale = 2f;
			SHOWN.height = 0.16f;
		});
	}
}
