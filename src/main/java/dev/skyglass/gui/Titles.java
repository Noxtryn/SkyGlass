package dev.skyglass.gui;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.MiningFx;
import dev.skyglass.util.Rx;
import java.util.ArrayDeque;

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
		float height = 0.3f; // where it sits when it is not in the middle, of the screen's height
		int[] palette; // 6.2: a rare mob's colours to flow through (null: a plain colour)
		boolean animated;
		float blur; // 6.2: an extra soft spread (Sphinx) - full effects only

		void set(String t, String s, int rgb, boolean mid, boolean inst, long lifeMs) {
			title = t;
			sub = s == null ? "" : s;
			color = rgb;
			scale = 4f;
			subScale = 1f;
			subColor = 0xE4EAF4;
			boldSub = false;
			palette = null;
			animated = false;
			blur = 0f;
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
		long now = System.currentTimeMillis();
		return WORM.visible(now) || SHOWN.visible(now);
	}

	public static void show(String t, String s, int rgb) {
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.show("Titles.show", t, s, false);
		SHOWN.set(t, s, rgb, false, false, LIFE);
	}

	/**
	 * 6.2 (asked for): the title for a rare or chosen Diana mob - its name in a colour that flows (Sphinx pink to purple with a soft
	 * blur, the Inquisitor blues, King Minos orange to gold, the Manticore grey to white to black). With Effects off it stands still.
	 */
	public static void rareMob(String mob, String sub) {
		int[] pal = palette(mob);
		SHOWN.set(mob == null ? "" : mob.toUpperCase(java.util.Locale.ROOT), sub, pal[0], false, false, LIFE);
		SHOWN.palette = pal;
		SHOWN.animated = pal.length > 1;
		SHOWN.blur = mob != null && mob.toLowerCase(java.util.Locale.ROOT).contains("sphinx") ? 1f : 0f;
	}

	private static int[] palette(String mob) {
		String m = mob == null ? "" : mob.toLowerCase(java.util.Locale.ROOT);
		if (m.contains("sphinx")) return new int[] {0xFF7AD9, 0xC77DFF, 0xFF9CE6};
		if (m.contains("inquis") || m.contains("inq")) return new int[] {0x4C86FF, 0x8FD6FF, 0x6AA8FF};
		if (m.contains("king")) return new int[] {0xFFA02A, 0xFFD84A, 0xFFBE3A};
		if (m.contains("manti")) return new int[] {0xC4CBD6, 0xFFFFFF, 0x7A8492, 0x3A4350};
		return new int[] {0xFFAA00}; // any other shared mob: SkyGlass gold, steady
	}

	/** The colour at this age, gliding from one palette colour to the next (a cheap flow - allowed with Minimal). */
	private static int cycle(int[] pal, long age) {
		if (pal == null || pal.length == 0) return 0xFFAA00;
		if (pal.length == 1) return pal[0];
		float seg = 1400f;
		float t = (age % (long) (seg * pal.length)) / seg;
		int i = (int) t;
		return Glass.lerp(pal[i % pal.length], pal[(i + 1) % pal.length], t - i);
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
		boolean held = HELD.visible(now);
		boolean shown = SHOWN.visible(now);
		if (COOP.visible(now)) draw(g, Minecraft.getInstance().font, COOP, now);
		if (WORM.visible(now)) {
			Font font = Minecraft.getInstance().font;
			if (held && HELD.middle) {
				draw(g, font, HELD, now);
			}

			draw(g, font, WORM, now);
		} else if (held || shown || !BESTIARY.title.isEmpty() || !BESTIARY_QUEUE.isEmpty()) {
			if (DebugLog.on) {
				DebugLog.hit("hud.Titles.render");
			}

			Font font = Minecraft.getInstance().font;
			if (shown && (!held || HELD.middle != SHOWN.middle)) {
				draw(g, font, SHOWN, now);
			}

			if (held) {
				draw(g, font, HELD, now);
			}

			drawBestiary(g, font, now, held && !HELD.middle || shown && !SHOWN.middle);
		}
	}

	private static final int[][] HALO = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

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
			Component bold = Component.literal(s.title).withStyle(Style.EMPTY.withBold(true));
			int w = font.width(bold);
			if ((s == BESTIARY || s == WORM) && w > 0) {
				scale = Math.min(scale, Math.max(1.0F, (g.guiWidth() - 16.0F) / w));
			}

			g.pose().pushMatrix();
			g.pose().translate(g.guiWidth() / 2.0F - w % 2 * scale / 2.0F, cy);
			g.pose().scale(scale, scale);
			int color = s.animated && s.palette != null ? (Fx.none() ? s.palette[0] : cycle(s.palette, age)) : s.color;
			if (Theme.classic()) {
				g.text(font, bold, -w / 2, -4, Glass.mulAlpha(0xFF000000 | color, a), true);
			} else {
				int halo = Glass.mulAlpha(939524096 | color, a);

				for (int[] o : HALO) {
					g.text(font, bold, -w / 2 + o[0], -4 + o[1], halo, false);
				}

				if (s.blur > 0 && Fx.full()) {
					int soft = Glass.mulAlpha(0x33000000 | color, a);
					for (int[] o : HALO) g.text(font, bold, -w / 2 + o[0] * 2, -4 + o[1] * 2, soft, false);
				}

				g.text(font, bold, -w / 2 + 1, -3, Glass.mulAlpha(0xFF000000 | Glass.lerp(color, 0, 0.55F), a), false);
				g.text(font, bold, -w / 2, -4, Glass.mulAlpha(0xFF000000 | color, a), false);
			}

			g.pose().popMatrix();
			if (!s.sub.isEmpty()) {
				if (!s.boldSub) {
					g.text(font, s.sub, cx - font.width(s.sub) / 2, cy + 22, Glass.mulAlpha(0xFF000000 | s.subColor, a), true);
				} else {
					Component sub = Component.literal(s.sub).withStyle(Style.EMPTY.withBold(true));
					int sw = font.width(sub);
					float subScale = Math.min(s.subScale, (g.guiWidth() - 16.0F) / Math.max(1, sw));
					g.pose().pushMatrix();
					g.pose().translate(g.guiWidth() / 2.0F - sw * subScale / 2.0F, cy + 22);
					g.pose().scale(subScale, subScale);
					g.text(font, sub, 0, 0, Glass.mulAlpha(0xFF000000 | s.subColor, a), true);
					g.pose().popMatrix();
				}
			}
		} finally {
			if (s.middle) {
				HudLayout.end(g);
			}
		}
	}

	private static final Titles.Slot WORM = new Titles.Slot();

	public static void worm(String title, String subtitle, int color) {
		if (DebugLog.on) {
			DebugLog.show("Titles.worm", title, subtitle, false);
		}

		WORM.set(title, subtitle, color, false, true, 3000L);
	}

	/** 5.8.2: a small title above the others' place, so both can stand at once. */
	private static final Titles.Slot COOP = new Titles.Slot();

	public static void coop(String title, int color) {
		if (DebugLog.on) DebugLog.show("Titles.coop", title, "", false);
		COOP.set(title, "", color, false, false, 2800L);
		COOP.scale = 2f;
		COOP.height = 0.16f;
	}

	public static void clearWorm() {
		WORM.title = "";
	}
}
