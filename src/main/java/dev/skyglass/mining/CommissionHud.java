package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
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
 * The commission HUD: one rounded glass card (green, like the commissions of the scoreboard) with a line per commission - an icon,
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
		long now = System.currentTimeMillis();
		if (tab != readTab) {
			if (tab == goneTab && now - goneAt < 2000) return shownList;
			List<Entry> list = read(tab);
			// 15.12.2026: while Hypixel rebuilds the tab list the widget is gone for a moment - the card and the path stay two seconds
			if (list.isEmpty() && !readList.isEmpty()) {
				if (goneAt == 0) goneAt = now;
				goneTab = tab; // read once, not in every frame
				if (now - goneAt < 2000) return shownList;
			}
			goneAt = 0;
			goneTab = null;
			readTab = tab;
			readList = list;
			CommissionPace.tabRead(readList);
			shownList = withChat(readList, CHAT_DONE, now);
			chatAt = now + 1000;
		} else if (!CHAT_DONE.isEmpty() && now >= chatAt) {
			shownList = withChat(readList, CHAT_DONE, now);
			chatAt = now + 1000;
		}
		return shownList;
	}

	private static long goneAt, chatAt;
	private static TabInfo goneTab;
	/** {@link #readList} with what the chat already said is done. */
	private static List<Entry> shownList = List.of();

	/** A commission the chat said is done: the progress the tab list showed then, and when that was. */
	record Said(float frac, long at) {
	}

	private static final Map<String, Said> CHAT_DONE = new HashMap<>();
	private static final java.util.regex.Pattern COMPLETE = java.util.regex.Pattern.compile("^([A-Za-z0-9' ]+?) Commission Complete!", java.util.regex.Pattern.CASE_INSENSITIVE);

	/** A chat line (15.12.2026): "ONYX GEMSTONE COLLECTOR Commission Complete!" - done at once, on the card and for the guide, not with the next tab list. */
	public static void onChat(String line) {
		if (!line.contains("Complete!")) return;
		java.util.regex.Matcher m = COMPLETE.matcher(line.strip());
		if (!m.find()) return;
		String done = m.group(1).strip();
		for (Entry e : readList) if (e.name().equalsIgnoreCase(done)) {
			CHAT_DONE.put(e.name(), new Said(e.frac(), System.currentTimeMillis()));
			chatAt = 0;
		}
	}

	/** The list with the ones the chat said are done - ten seconds at most, and not one that began anew (its progress is lower than it was). */
	static List<Entry> withChat(List<Entry> list, Map<String, Said> said, long now) {
		if (said.isEmpty()) return list;
		said.values().removeIf(s -> now - s.at() > 10_000);
		List<Entry> out = new ArrayList<>(list.size());
		for (Entry e : list) {
			Said s = said.get(e.name());
			if (s != null && (e.done() || e.frac() < s.frac())) { // the tab list knows by now
				said.remove(e.name());
				s = null;
			}
			out.add(s == null ? e : new Entry(e.name(), "DONE", 1f, true));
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

	/*
	 * 2.1 (asked for: "modern, like MiningQOL"): per commission its own icon (sharp drawings, see CommissionIcons), the name, the percentage in
	 * the colour of its progress and a bar that runs from red over yellow to green. A done one turns green with a tick. 7.12.2026 (asked for: as
	 * the scoreboard): the head in the commissions' colour, and each one is a band in the colour of what it asks for.
	 */
	static void draw(GuiGraphicsExtractor g, Font font, GlassConfig cfg, List<Entry> list) { // also for look/LookTest
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
		last = now;
		if (seenSince == 0) seenSince = now;
		float open = Anim.easeOut((now - seenSince) / 280_000_000f);

		boolean plain = Theme.classic(), icons = cfg.mineCommIcons && !plain; // Classic: the names alone
		String followed = CommissionGuide.following();
		int textX = PAD + (icons ? ICON + 6 : 0);
		int nameW = 0, valW = 0, done = 0;
		for (Entry e : list) {
			nameW = Math.max(nameW, Math.min(124, font.width(shown(e))) + (!plain && e.name().equals(followed) ? 11 : 0));
			valW = Math.max(valW, font.width(shortValue(e)));
			if (e.done()) done++;
		}
		String title = "Commissions";
		String count = done + "/" + list.size();
		int w = Math.max(textX + nameW + 10 + valW + PAD, PAD * 2 + 13 + font.width(title) + 22 + font.width(count));
		int head = plain ? 18 : Bands.HEAD + 4;
		int h = head + list.size() * ROW_H + (plain ? PAD - 2 : 2);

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
			boolean all = done == list.size();
			int r = cfg.cornerRadius <= 0 ? 0 : Math.min(14, cfg.cornerRadius + 2);
			// every shape of the card in one element; then the icons, then the words
			Glass.begin();
			try {
				Glass.surface(g, 0, 0, w, h, r, open, 0);
				if (!plain) Bands.head(g, 0, 0, w, r, Hues.COMMISSIONS, open);
				int ry = head;
				for (Entry e : list) {
					rowShapes(g, e, ry, w, textX, followed, dt, open);
					ry += ROW_H;
				}
			} finally {
				Glass.end(g);
			}
			if (icons) {
				int ry = head;
				int white = Glass.mulAlpha(0xFFFFFFFF, open);
				for (Entry e : list) {
					CommissionIcons.draw(g, e.name(), PAD, ry + (ROW_H - 1 - ICON) / 2, ICON, white);
					ry += ROW_H;
				}
			}
			if (plain) {
				var bold = net.minecraft.network.chat.Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD);
				Glass.text(g, font, bold, PAD, PAD - 2, Bands.col(Theme.titleColor(Hues.COMMISSIONS), open));
				Glass.text(g, font, count, PAD + font.width(bold) + 4, PAD - 2, all ? Theme.C_GREEN : Theme.C_LABEL);
			} else {
				Signs.begin();
				Signs.draw(Signs.CHECK, PAD - 0.5f, 5.5f, 9, Bands.col(0xFFFFFF, open));
				for (int i = 0; i < list.size(); i++) if (list.get(i).name().equals(followed)) // the one the guide leads to
					Signs.draw(Signs.TARGET, textX + Math.min(124, font.width(shown(list.get(i)))) + 3, head + i * ROW_H + 4, 8, Bands.col(cfg.accent, open));
				Signs.end(g);
				Glass.text(g, font, title, PAD + 12, 6, Bands.col(0xFFFFFF, open));
				Glass.text(g, font, count, w - PAD - font.width(count), 6, Bands.col(all ? Hues.GOOD : Bands.NOTE, open));
			}
			int ry = head;
			for (Entry e : list) {
				rowContent(g, font, e, plain ? ry + 2 : ry + 4, w, textX, open);
				ry += ROW_H;
			}
		} finally {
			g.pose().popMatrix();
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	/** Its name as it fits the card: which gemstone is enough ("Aquamarine Gemstone Collector"), its picture says the rest. */
	private static String shown(Entry e) {
		return e.name().replace(" Gemstone Collector", " Collector");
	}

	private static String shortValue(Entry e) {
		return e.done() ? "✔ DONE" : e.value();
	}

	/** The shapes of a row, into the open batch: its band - green once it is done, in the accent while the guide leads there -, and the bar in red, yellow and green. */
	private static void rowShapes(GuiGraphicsExtractor g, Entry e, int y, int w, int textX, String followed, float dt, float open) {
		float shown = SHOWN.merge(e.name(), e.frac(), (old, target) -> old + (target - old) * Math.min(1f, dt * 14f));
		if (Theme.classic()) {
			Glass.progressBar(g, textX, y + 13, w - PAD - textX, 3, e.done() ? 1f : shown, open);
			return;
		}
		boolean follows = e.name().equals(followed);
		int c = e.done() ? Hues.GOOD : follows ? GlassConfig.get().accent & 0xFFFFFF : CommissionIcons.color(e.name());
		Bands.box(g, 1, y, w - 2, ROW_H - 1, Glass.mulAlpha(Glass.argb(e.done() || follows ? 0x5C : 0x40, c), open), Glass.mulAlpha(Glass.argb(0x08, c), open));
		Bands.box(g, 1, y, 2, ROW_H - 1, Bands.col(c, open), Bands.col(c, open));
		Glass.progressBar(g, textX, y + 15, w - PAD - textX, 3, e.done() ? 1f : shown, open);
	}

	/** The texts of a row, over its shapes: the name, the value in the colour of the progress. */
	private static void rowContent(GuiGraphicsExtractor g, Font font, Entry e, int y, int w, int textX, float open) {
		String name = Glass.ellipsize(font, shown(e), 124);
		Glass.text(g, font, name, textX, y, Glass.mulAlpha(e.done() ? Glass.argb(0xFF, 0xC9F5D6) : 0xFFEEF2F8, open));
		String val = shortValue(e);
		int vc = e.done() ? 0x5BE07A : Glass.lighten(Glass.progress(e.frac()), 0.25f);
		Glass.text(g, font, val, w - PAD - font.width(val), y, Glass.mulAlpha(Glass.argb(0xFF, vc), open));
	}
}
