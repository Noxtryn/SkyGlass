package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.BoardTheme;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The commission HUD: one rounded glass card (teal, like the commissions colour of the scoreboard) with a line per commission - an icon,
 * the name, the percentage and a slim progress bar that glides to every new value. Wherever the tab list has a "Commissions" widget.
 */
public final class CommissionHud {
	private CommissionHud() {
	}

	public record Entry(String name, String value, float frac, boolean done) {
	}

	private static final int ROW_H = 19;
	private static final int ICON = 16;
	private static final int PAD = 6;
	private static final int MARGIN = 6;
	private static final Map<String, Float> SHOWN = new HashMap<>();
	private static long seenSince;
	private static long last = System.nanoTime();

	/** In the Commissions menu (Royal Pigeon, King, Emissary): the item of a commission that is complete ("COMPLETED" in its lore). */
	public static boolean doneInMenu(net.minecraft.world.item.ItemStack s) {
		if (s == null || s.isEmpty()) return false;
		var screen = net.minecraft.client.Minecraft.getInstance().gui.screen();
		if (screen == null || !screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("commission")) return false;
		for (String l : dev.skyglass.data.ItemUtil.lore(s)) if (l.toUpperCase(Locale.ROOT).contains("COMPLETED")) return true;
		return false;
	}

	/** The green tile behind a completed commission. */
	public static void paintDone(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int green = 0x55FF55;
		Glass.round(g, x, y, w, h, 2, Glass.argb(0xD0, green), Glass.argb(0x70, green));
		Glass.outline(g, x, y, w, h, 2, Glass.argb(0xFF, green));
	}

	/** The commissions the tab list shows right now (empty when there are none). */
	private static TabInfo readTab;
	private static List<Entry> readList = List.of();

	public static List<Entry> read(TabInfo tab) {
		List<Entry> out = new ArrayList<>();
		if (tab == null) return out;
		for (Map.Entry<String, String> e : tab.pairs("commissions").entrySet()) {
			String v = e.getValue();
			String up = v.toUpperCase(Locale.ROOT);
			double p = dev.skyglass.board.BoardParser.number(v);
			boolean done = up.contains("DONE") || up.contains("COMPLETE") || up.contains("CLAIM") || (v.contains("%") && p >= 100);
			float frac = done ? 1f : v.contains("%") && !Double.isNaN(p) ? (float) Math.max(0, Math.min(1, p / 100)) : 0f;
			out.add(new Entry(e.getKey(), v, frac, done));
		}
		return out;
	}

	/** Draws the HUD; nothing happens when it is off, not on SkyBlock or the tab list has no commissions. */
	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.mineCommHud) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		try {
			BoardState st = BoardReader.state();
			if (st == null || (!st.skyblock && !BoardReader.isDemo())) {
				seenSince = 0;
				return;
			}
			TabInfo tab = BoardReader.tab();
			if (tab != readTab) { // a new tab list four times a second at most: read it then, not every frame
				readTab = tab;
				readList = read(tab);
			}
			List<Entry> list = readList;
			if (list.isEmpty()) {
				seenSince = 0;
				SHOWN.clear();
				return;
			}
			draw(g, mc.font, cfg, list);
		} catch (Throwable ignored) {
			// a strange tab list must never break the HUD
		}
	}

	private static final int GREY = 0xA2A8B3;

	private static void draw(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<Entry> list) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		if (seenSince == 0) seenSince = now;
		float open = Anim.easeOut((now - seenSince) / 280_000_000f);

		int rgb = GREY; // neutral grey glass: the card does not take a colour of its own
		boolean icons = cfg.mineCommIcons;
		int textX = PAD + (icons ? ICON + 5 : 0);
		int nameW = 0;
		int valW = 0;
		int done = 0;
		for (Entry e : list) {
			nameW = Math.max(nameW, font.width(e.name()));
			valW = Math.max(valW, font.width(shortValue(e)));
			if (e.done()) done++;
		}
		String title = "Commissions";
		String count = done + "/" + list.size();
		nameW = Math.min(nameW, 118);
		int w = Math.max(textX + nameW + 8 + valW + PAD, PAD * 2 + font.width(title) + 12 + font.width(count) + 14);
		int h = PAD + 13 + 3 + list.size() * ROW_H + PAD - 2;

		float s = cfg.mineCommScale;
		int gw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int gh = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		int sw = Math.round(w * s);
		int sh = Math.round(h * s);
		boolean right = cfg.mineCommAnchor <= 1;
		boolean middle = cfg.mineCommAnchor == 0 || cfg.mineCommAnchor == 2;
		int x = right ? gw - MARGIN - sw : MARGIN;
		int y = middle ? Math.max(MARGIN, (gh - sh) / 2) : MARGIN + 4;
		float slide = (1f - open) * (right ? 10f : -10f);

		dev.skyglass.hud.HudLayout.begin(g, "commissions", x, y, sw, sh);
		g.pose().pushMatrix();
		g.pose().translate(x + slide, y);
		g.pose().scale(s, s);
		try {
			card(g, w, h, rgb, open);
			// title: a small pill in the colour, the count flush right
			int pw = font.width(title) + 12;
			Glass.round(g, PAD - 1, PAD - 2, pw, 12, 6, Glass.argb(Math.round(0x60 * open), rgb), Glass.argb(Math.round(0x38 * open), rgb));
			Glass.outline(g, PAD - 1, PAD - 2, pw, 12, 6, Glass.argb(Math.round(0xC8 * open), Glass.lerp(0xFFFFFF, rgb, 0.45f)));
			Glass.text(g, font, title, PAD + 5, PAD, Glass.mulAlpha(0xFFFFFFFF, open));
			Glass.text(g, font, count, w - PAD - font.width(count), PAD, Glass.mulAlpha(Glass.argb(0xFF, done == list.size() ? 0x6BE68A : 0xE4EAF4), open));
			int ry = PAD + 13 + 3;
			for (Entry e : list) {
				row(g, font, e, ry, w, textX, nameW, icons, rgb, dt, open);
				ry += ROW_H;
			}
		} finally {
			g.pose().popMatrix();
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static String shortValue(Entry e) {
		return e.done() ? "DONE" : e.value();
	}

	private static void card(GuiGraphicsExtractor g, int w, int h, int rgb, float open) {
		GlassConfig cfg = GlassConfig.get();
		int r = Math.max(4, cfg.cornerRadius);
		float a = Math.min(0.85f, 0.16f + dev.skyglass.gui.Theme.opacity() * 0.7f) * open;
		dev.skyglass.gui.Theme.colorCard(g, 0, 0, w, h, r, rgb, open, Math.round(255 * a)); // as the theme draws a coloured card
	}

	private static void row(GuiGraphicsExtractor g, Font font, Entry e, int y, int w, int textX, int nameW, boolean icons, int rgb, float dt, float open) {
		float shown = SHOWN.merge(e.name(), e.frac(), (old, target) -> old + (target - old) * Math.min(1f, dt * 8f));
		int accent = e.done() ? 0x6BE68A : rgb;
		if (e.name().equals(CommissionGuide.following())) { // the commission the guide follows: a soft accent behind the row and a marker
			Glass.round(g, PAD - 3, y - 1, w - PAD * 2 + 6, ROW_H - 1, 4, Glass.argb(Math.round(0x30 * open), dev.skyglass.config.GlassConfig.get().accent));
			Glass.round(g, PAD - 3, y + 2, 2, ROW_H - 7, 1, Glass.argb(Math.round(0xF0 * open), dev.skyglass.config.GlassConfig.get().accent));
		}
		if (icons) {
			GlassKit.tile(g, PAD - 1, y, ICON + 2, ICON + 2, 4);
			if (e.done()) Glass.outline(g, PAD - 1, y, ICON + 2, ICON + 2, 4, Glass.argb(Math.round(0xB0 * open), accent));
			g.pose().pushMatrix();
			g.pose().translate(PAD, y + 1);
			g.pose().scale(ICON / 16f, ICON / 16f);
			g.item(CommissionIcons.of(e.name()), 0, 0);
			g.pose().popMatrix();
		}
		String name = Glass.ellipsize(font, e.name(), nameW);
		Glass.text(g, font, name, textX, y + 1, Glass.mulAlpha(e.done() ? Glass.argb(0xFF, 0xC9F5D6) : 0xFFE4EAF4, open));
		String val = shortValue(e);
		int vc = e.done() ? 0x6BE68A : 0xE4EAF4;
		Glass.text(g, font, val, w - PAD - font.width(val), y + 1, Glass.mulAlpha(Glass.argb(0xFF, vc), open));
		// the slim bar under the name
		int bx = textX;
		int bw = w - PAD - textX;
		int by = y + 12;
		Glass.round(g, bx, by, bw, 3, 1, Glass.mulAlpha(0x2EFFFFFF, open));
		int fw = Math.round(bw * Math.max(0f, Math.min(1f, shown)));
		if (fw > 0) Glass.round(g, bx, by, Math.max(2, fw), 3, 1, Glass.argb(Math.round(0xF0 * open), Glass.lighten(accent, 0.2f)), Glass.argb(Math.round(0xF0 * open), accent));
	}
}
