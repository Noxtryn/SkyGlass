package dev.skyglass.gui;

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
	private static final long LIFE = 2200, HOLD_LIFE = 130;

	/** One title: its text, colour, where it sits, when it came and how long it stays. */
	private static final class Slot {
		String title = "", sub = "";
		int color = BLUE;
		float scale = 4f, subScale = 1f;
		int subColor = 0xE4EAF4;
		boolean boldSub;
		long shownAt, life;
		boolean middle, instant;

		void set(String t, String s, int rgb, boolean mid, boolean inst, long lifeMs) {
			title = t;
			sub = s == null ? "" : s;
			color = rgb;
			scale = 4f;
			subScale = 1f;
			subColor = 0xE4EAF4;
			boldSub = false;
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
	private static final Slot BESTIARY = new Slot();
	private record BestiaryNotice(String mob, int level) { }
	private static final java.util.ArrayDeque<BestiaryNotice> BESTIARY_QUEUE = new java.util.ArrayDeque<>();
	private static long bestiaryElapsed, bestiaryFrame;
	private static boolean bestiaryWasDrawn;

	/** A smaller title using the same halo, bold face and entrance animation as the other titles. */
	public static void showBestiary(String mob, int level) {
		BESTIARY_QUEUE.addLast(new BestiaryNotice(mob, level));
	}

	public static void clearBestiary() {
		BESTIARY_QUEUE.clear();
		BESTIARY.title = "";
		bestiaryElapsed = bestiaryFrame = 0;
		bestiaryWasDrawn = false;
	}

	/** Wait behind another top title instead of losing simultaneous Bestiary level-ups. */
	private static void drawBestiary(GuiGraphicsExtractor g, Font font, long now, boolean busy) {
		if (bestiaryWasDrawn) bestiaryElapsed += Math.max(0, now - bestiaryFrame);
		bestiaryFrame = now;
		bestiaryWasDrawn = false;
		if (bestiaryElapsed >= LIFE) BESTIARY.title = "";
		if (busy) return;
		if (BESTIARY.title.isEmpty()) {
			BestiaryNotice next = BESTIARY_QUEUE.pollFirst();
			if (next == null) return;
			BESTIARY.set("BESTIARY LEVEL UP", next.mob() + " · Lv. " + next.level(), 0xE4EAF4, false, false, LIFE);
			BESTIARY.scale = 3.2f;
			BESTIARY.subScale = 1.45f;
			BESTIARY.subColor = 0xFFD36B;
			BESTIARY.boldSub = true;
			bestiaryElapsed = 0;
		}
		BESTIARY.shownAt = now - bestiaryElapsed;
		draw(g, font, BESTIARY, now);
		bestiaryWasDrawn = true;
	}

	/** A title that is simply there and simply gone: no pop when it comes, no fading when it goes. */
	public static void showInstant(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.showInstant", t, s, false);
		SHOWN.set(t, s, rgb, false, true, LIFE);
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
		SHOWN.set(t, s, rgb, true, false, LIFE);
	}

	/**
	 * Whether the title of an event stands right now. All of them share one place and the next one takes it, so a title that can wait a
	 * moment asks first (6.12.2026: the one for your loadout wiped out where the pests had come).
	 */
	public static boolean busy() {
		return SHOWN.visible(System.currentTimeMillis());
	}

	public static void show(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.show", t, s, false);
		SHOWN.set(t, s, rgb, false, false, LIFE);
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
			if (r.matches()) show("READY", r.group(1), BLUE); // same size and time as DONE; Hypixel's line stays as it is
			return null;
		}
		if (!cfg.miningTitles) return null;
		Matcher d = DONE.matcher(p);
		if (d.matches()) {
			show("DONE", d.group(1), PINK);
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
		boolean held = HELD.visible(now), shown = SHOWN.visible(now);
		if (!held && !shown && BESTIARY.title.isEmpty() && BESTIARY_QUEUE.isEmpty()) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.Titles.render");
		Font font = Minecraft.getInstance().font;
		// both at once: they sit apart (the held one in the middle, the event title in the upper third); where they would share a place
		// the held one wins - a warning or a countdown is what you have to act on now - and the event title waits behind it
		if (shown && !(held && HELD.middle == SHOWN.middle)) draw(g, font, SHOWN, now);
		if (held) draw(g, font, HELD, now);
		drawBestiary(g, font, now, (held && !HELD.middle) || (shown && !SHOWN.middle));
	}

	private static final int[][] HALO = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

	private static void draw(GuiGraphicsExtractor g, Font font, Slot s, long now) {
		long age = now - s.shownAt;
		float in = s.instant ? 1f : Math.min(1f, age / 120f);
		float out = s.instant ? 1f : Math.min(1f, (s.life - age) / 400f);
		float a = Math.min(in, out);
		float scale = s.scale + (1f - in) * s.scale * 0.3f; // a small pop when it appears
		int cx = g.guiWidth() / 2, cy = s.middle ? g.guiHeight() / 2 : Math.round(g.guiHeight() * 0.3f);
		// the fishing countdown and bite can be moved in the HUD editor (their own spot is the exact middle)
		if (s.middle) dev.skyglass.hud.HudLayout.begin(g, "bite", g.guiWidth() / 2f - 55, g.guiHeight() / 2f - 20, 110, 40);
		try {
			Component bold = Component.literal(s.title).withStyle(Style.EMPTY.withBold(true));
			int w = font.width(bold);
			if (s == BESTIARY && w > 0) scale = Math.min(scale, Math.max(1f, (g.guiWidth() - 16f) / w));
			g.pose().pushMatrix();
			g.pose().translate(g.guiWidth() / 2f - (w % 2) * scale / 2f, cy); // odd widths: half a text pixel, so it is centred exactly
			g.pose().scale(scale, scale);
			if (Theme.classic()) g.text(font, bold, -w / 2, -4, Glass.mulAlpha(0xFF000000 | s.color, a), true); // as Minecraft writes its titles
			else {
				// a shadow in the title's own colour: a soft halo around it and a darker copy below right
				int halo = Glass.mulAlpha(0x38000000 | s.color, a);
				for (int[] o : HALO) g.text(font, bold, -w / 2 + o[0], -4 + o[1], halo, false);
				g.text(font, bold, -w / 2 + 1, -3, Glass.mulAlpha(0xFF000000 | Glass.lerp(s.color, 0x000000, 0.55f), a), false);
				g.text(font, bold, -w / 2, -4, Glass.mulAlpha(0xFF000000 | s.color, a), false);
			}
			g.pose().popMatrix();
			if (!s.sub.isEmpty()) {
				if (!s.boldSub) g.text(font, s.sub, cx - font.width(s.sub) / 2, cy + 22, Glass.mulAlpha(0xFF000000 | s.subColor, a), true);
				else {
					Component sub = Component.literal(s.sub).withStyle(Style.EMPTY.withBold(true));
					int sw = font.width(sub);
					float subScale = Math.min(s.subScale, (g.guiWidth() - 16f) / Math.max(1, sw));
					g.pose().pushMatrix();
					g.pose().translate(g.guiWidth() / 2f - sw * subScale / 2f, cy + 22);
					g.pose().scale(subScale, subScale);
					g.text(font, sub, 0, 0, Glass.mulAlpha(0xFF000000 | s.subColor, a), true);
					g.pose().popMatrix();
				}
			}
		} finally {
			if (s.middle) dev.skyglass.hud.HudLayout.end(g);
		}
	}
}
