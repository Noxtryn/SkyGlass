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
 * Short big bold titles in the middle of the screen, each with a shadow in its own colour: a blue <b>READY</b> when your pickaxe ability is available again
 * ("Mining Speed Boost is now available!"), a pink <b>DONE</b> when a commission is complete. The same two chat messages are replaced by one short
 * line each ("◆ Mining Speed Boost READY", "◆ Mithril Miner DONE").
 */
public final class Titles {
	private Titles() {
	}

	private static final Pattern READY = Pattern.compile("^(.{3,40}?) is now available!$");
	private static final Pattern DONE = Pattern.compile("^(.{3,60}?) Commission Complete!.*$");
	private static String title = "";
	private static String sub = "";
	private static long shownAt;
	private static int color = 0x6CB8FF;
	public static final int BLUE = 0x6CB8FF, PINK = 0xFF7AD9;
	private static final long LIFE = 2200;
	private static long life = LIFE;
	private static boolean instant;

	/** A title that is simply there and simply gone: no pop when it comes, no fading when it goes. */
	public static void showInstant(String t, String s, int rgb) {
		show(t, s, rgb);
		instant = true;
	}

	/** Whether the title sits in the exact middle of the screen (the fishing countdown) instead of the upper third. */
	private static boolean middle;

	/**
	 * A title that is updated while it stands (a countdown): the text changes in place, without the pop of a new title, exactly in the
	 * middle of the screen.
	 */
	public static void hold(String t, String s, int rgb) {
		color = rgb;
		title = t;
		sub = s == null ? "" : s;
		shownAt = System.currentTimeMillis();
		middle = true;
		life = 130; // it is renewed while its cause lasts and is gone the moment that ends
		instant = true;
	}

	/** Like {@link #show}, in the exact middle of the screen. */
	public static void showMiddle(String t, String s, int rgb) {
		show(t, s, rgb);
		middle = true;
	}

	public static void show(String t, String s, int rgb) {
		middle = false;
		instant = false;
		life = LIFE;
		color = rgb;
		title = t;
		sub = s == null ? "" : s;
		shownAt = System.currentTimeMillis();
	}

	/**
	 * A chat line as it is about to be added: shows the title for the two messages above and returns the short line that replaces it, or
	 * null for every other line.
	 */
	public static Component onChat(String plain) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.miningTitles) return null;
		String p = plain.strip();
		Matcher r = READY.matcher(p);
		if (r.matches()) {
			show("READY", r.group(1), BLUE);
			dev.skyglass.mining.MiningFx.abilityReady();
			return shortLine(r.group(1), "READY", BLUE);
		}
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
		long age = System.currentTimeMillis() - shownAt;
		if (title.isEmpty() || age > life) return;
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		float in = instant ? 1f : Math.min(1f, age / 120f);
		float out = instant ? 1f : Math.min(1f, (life - age) / 400f);
		float a = Math.min(in, out);
		float scale = 4f + (1f - in) * 1.2f; // a small pop when it appears
		int cx = g.guiWidth() / 2, cy = middle ? g.guiHeight() / 2 : Math.round(g.guiHeight() * 0.3f);
		// the fishing countdown and bite can be moved in the HUD editor (their own spot is the exact middle)
		if (middle) dev.skyglass.hud.HudLayout.begin(g, "bite", g.guiWidth() / 2f - 55, g.guiHeight() / 2f - 20, 110, 40);
		Component bold = Component.literal(title).withStyle(Style.EMPTY.withBold(true));
		int w = font.width(bold);
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() / 2f - (w % 2) * scale / 2f, middle ? g.guiHeight() / 2f : cy); // odd widths: half a text pixel, so it is centred exactly
		g.pose().scale(scale, scale);
		// a shadow in the title's own colour: a soft halo around it and a darker copy below right
		int halo = Glass.mulAlpha(0x38000000 | color, a);
		for (int[] o : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) g.text(font, bold, -w / 2 + o[0], -4 + o[1], halo, false);
		g.text(font, bold, -w / 2 + 1, -3, Glass.mulAlpha(0xFF000000 | Glass.lerp(color, 0x000000, 0.55f), a), false);
		g.text(font, bold, -w / 2, -4, Glass.mulAlpha(0xFF000000 | color, a), false);
		g.pose().popMatrix();
		if (!sub.isEmpty()) g.text(font, sub, cx - font.width(sub) / 2, cy + 22, Glass.mulAlpha(0xFFE4EAF4, a), true);
		if (middle) dev.skyglass.hud.HudLayout.end(g);
	}
}
