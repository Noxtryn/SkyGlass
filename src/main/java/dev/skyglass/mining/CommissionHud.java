package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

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

	private static final int ROW_H = 24;
	private static final int ICON = 18;
	private static final int PAD = 7;
	private static final int MARGIN = 6;
	private static final Map<String, Float> SHOWN = new HashMap<>();
	private static long seenSince;
	private static long last = System.nanoTime();

	/**
	 * The menu {@link #doneInMenu} was last asked for and whether it is the Commissions menu (a screen's title does not change), and the
	 * answer per item with the lore it was read from: it is asked for every slot in every frame (1.56.29: the title and every lore line were
	 * read again each time).
	 */
	private static java.lang.ref.WeakReference<Object> menuOf = new java.lang.ref.WeakReference<>(null);
	private static boolean commissionMenu;
	private static final Map<ItemStack, Object[]> DONE = new java.util.WeakHashMap<>();

	/** In the Commissions menu (Royal Pigeon, King, Emissary): the item of a commission that is complete ("COMPLETED" in its lore). */
	public static boolean doneInMenu(ItemStack s) {
		if (s == null || s.isEmpty()) return false;
		var screen = Minecraft.getInstance().gui.screen();
		if (screen == null) return false;
		if (menuOf.get() != screen) {
			menuOf = new java.lang.ref.WeakReference<>(screen);
			commissionMenu = screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("commission");
		}
		if (!commissionMenu) return false;
		Object lore = s.get(DataComponents.LORE);
		Object[] c = DONE.get(s);
		if (c != null && c[0] == lore) return (Boolean) c[1];
		boolean done = false;
		for (String l : dev.skyglass.data.ItemUtil.lore(s)) {
			if (l.toUpperCase(Locale.ROOT).contains("COMPLETED")) {
				done = true;
				break;
			}
		}
		DONE.put(s, new Object[] {lore, done});
		return done;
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

	/**
	 * The commissions of the current tab list, read again only when the tab list is a new one (four times a second at most) - for the HUD
	 * in every frame and for the commission guide (1.56.29: the guide read the tab list again every few ticks).
	 */
	static List<Entry> current() {
		TabInfo tab = BoardReader.tab();
		if (tab != readTab) {
			readTab = tab;
			readList = read(tab);
			CommissionPace.tabRead(readList);
		}
		return readList;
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
			List<Entry> list = current(); // a new tab list four times a second at most: read it then, not every frame
			if (list.isEmpty()) {
				seenSince = 0;
				SHOWN.clear();
				return;
			}
			draw(g, mc.font, cfg, CommissionPace.shown(list)); // 2.6: moved on by what was mined / killed since the tab list
		} catch (Throwable dbgEx) {
			dev.skyglass.debug.DebugLog.error("mining.CommissionHud:131", dbgEx);
			// a strange tab list must never break the HUD
		}
	}

	private static final int GREY = 0xA2A8B3;

	/*
	 * 2.1 (asked for: "modern, like MiningQOL"): a calm glass card - the title with the count as a small pill, then per commission its
	 * own icon (sharp drawings, see CommissionIcons), the name, the percentage in the colour of its progress and a bar that runs from red
	 * over yellow to green. A done one turns green with a tick.
	 */
	static void draw(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<Entry> list) { // also for look/LookTest
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		if (seenSince == 0) seenSince = now;
		float open = Anim.easeOut((now - seenSince) / 280_000_000f);

		boolean plain = dev.skyglass.gui.Theme.classic(), icons = cfg.mineCommIcons && !plain; // Classic: the names alone
		int textX = PAD + (icons ? ICON + 6 : 0);
		int nameW = 0, valW = 0, done = 0;
		for (Entry e : list) {
			nameW = Math.max(nameW, font.width(e.name()));
			valW = Math.max(valW, font.width(shortValue(e)));
			if (e.done()) done++;
		}
		String title = "Commissions";
		String count = done + "/" + list.size();
		int pillW = font.width(count) + 10;
		nameW = Math.min(nameW, 124);
		int w = Math.max(textX + nameW + 10 + valW + PAD, PAD * 2 + 13 + font.width(title) + 12 + pillW);
		int head = plain ? 18 : 23;
		int h = head + list.size() * ROW_H + PAD - 2;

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
			int headC = Glass.mulAlpha(0xFF000000 | dev.skyglass.gui.Theme.titleColor(dev.skyglass.ui.Ui.MINT), open);
			boolean all = done == list.size();
			int pillC = all ? 0x5BE07A : 0xC9D3E3;
			// every shape of the card in one element; then the icons, then the words
			Glass.begin();
			try {
				card(g, w, h, GREY, open);
				if (!plain) dev.skyglass.ui.Symbols.draw(g, dev.skyglass.ui.Symbols.PICKAXE, PAD, PAD - 1, headC);
				Glass.scale(g, PAD, head - 6, w - 2 * PAD, dev.skyglass.ui.Ui.MINT, open); // the title's line, as on every card
				int ry = head;
				for (Entry e : list) {
					rowShapes(g, e, ry, w, textX, icons, dt, open);
					ry += ROW_H;
				}
			} finally {
				Glass.end(g);
			}
			if (icons) {
				int ry = head;
				int white = Glass.mulAlpha(0xFFFFFFFF, open);
				for (Entry e : list) {
					CommissionIcons.draw(g, e.name(), PAD, ry + (ROW_H - 4 - ICON) / 2, ICON, white);
					ry += ROW_H;
				}
			}
			if (plain) {
				var bold = net.minecraft.network.chat.Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD);
				Glass.text(g, font, bold, PAD, PAD - 2, headC);
				Glass.text(g, font, count, PAD + font.width(bold) + 4, PAD - 2, all ? dev.skyglass.gui.Theme.C_GREEN : dev.skyglass.gui.Theme.C_LABEL);
			} else {
				Glass.text(g, font, title, PAD + 13, PAD, Glass.mulAlpha(0xFFFFFFFF, open));
				Glass.text(g, font, count, w - PAD - font.width(count), PAD, Glass.mulAlpha(Glass.argb(0xFF, Glass.lighten(pillC, 0.2f)), open));
			}
			int ry = head;
			for (Entry e : list) {
				rowContent(g, font, e, ry, w, textX, nameW, open);
				ry += ROW_H;
			}
		} finally {
			g.pose().popMatrix();
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static String shortValue(Entry e) {
		return e.done() ? "✔ DONE" : e.value();
	}

	private static void card(GuiGraphicsExtractor g, int w, int h, int rgb, float open) {
		GlassConfig cfg = GlassConfig.get();
		int r = cfg.cornerRadius <= 0 ? 0 : Math.min(14, cfg.cornerRadius + 2);
		float a = dev.skyglass.gui.Theme.dense(Math.min(0.85f, 0.18f + dev.skyglass.gui.Theme.opacity() * 0.7f)) * open;
		dev.skyglass.gui.Theme.colorCard(g, 0, 0, w, h, r, rgb, open, Math.round(255 * a));
	}

	/** The shapes of a row, into the open batch: the guide's accent, and the bar in red, yellow and green. */
	private static void rowShapes(GuiGraphicsExtractor g, Entry e, int y, int w, int textX, boolean icons, float dt, float open) {
		float shown = SHOWN.merge(e.name(), e.frac(), (old, target) -> old + (target - old) * Math.min(1f, dt * 8f));
		int accent = GlassConfig.get().accent;
		if (e.name().equals(CommissionGuide.following())) { // the commission the guide follows: a soft accent behind the row
			Glass.round(g, PAD - 3, y - 1, w - PAD * 2 + 6, ROW_H - 2, 6, Glass.argb(Math.round(0x2C * open), accent));
			Glass.round(g, PAD - 3, y + 3, 2, ROW_H - 10, 1, Glass.argb(Math.round(0xF0 * open), accent));
		}
		// 2.6: no tile behind the icon any more - the icons stand on their own (asked for)
		Glass.progressBar(g, textX, y + 13, w - PAD - textX, 3, e.done() ? 1f : shown, open);
	}

	/** The texts of a row, over its shapes: the name, the value in the colour of the progress. */
	private static void rowContent(GuiGraphicsExtractor g, Font font, Entry e, int y, int w, int textX, int nameW, float open) {
		String name = Glass.ellipsize(font, e.name(), nameW);
		Glass.text(g, font, name, textX, y + 2, Glass.mulAlpha(e.done() ? Glass.argb(0xFF, 0xC9F5D6) : 0xFFEEF2F8, open));
		String val = shortValue(e);
		int vc = e.done() ? 0x5BE07A : Glass.lighten(Glass.progress(e.frac()), 0.25f);
		Glass.text(g, font, val, w - PAD - font.width(val), y + 2, Glass.mulAlpha(Glass.argb(0xFF, vc), open));
	}
}
