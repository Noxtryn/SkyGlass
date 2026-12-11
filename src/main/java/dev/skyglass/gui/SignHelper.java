package dev.skyglass.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Icons;
import dev.skyglass.overlay.MarketOverlay;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * SkyBlock's sign inputs, replaced. The search signs of the Auction House, the Bazaar and the Museum ("Enter query") become a glass search
 * overlay: a search field, the number of hits and the matching items, found by their core letters ("aote" = Aspect of the End, see
 * {@link Fuzzy}) with the matched letters lit up, each with its price. Clicking a suggestion submits that item; Enter submits the text.
 * Market amount and price prompts use a glass calculator with the original sign submission.
 */
public final class SignHelper {
	private SignHelper() {
	}

	/** What the vanilla sign screen offers (its members are private); implemented by the mixin. */
	public interface Access {
		String skyglass$first();

		int skyglass$line();

		void skyglass$setFirst(String s);

		String skyglass$lines();

		void skyglass$done();
	}

	private enum Mode {
		AH("Auction House"), BZ("Bazaar"), MUSEUM("Museum"), NUMBER("");

		final String title;

		Mode(String title) {
			this.title = title;
		}
	}

	private record Hit(String name, String id, Fuzzy.Result match, double price) {
	}

	private static String lastMenu = "";
	private static Mode mode;
	private static Screen activeSearch;
	private static String numberTitle;
	private static String returnMarket;
	private static boolean accessoriesOnly;
	private static String query = "";
	private static int selected;
	private static int scroll;
	private static List<Hit> hits = List.of();
	/** The field holds the search of last time ("Keep the previous search"): the first letter typed starts a new one. */
	private static boolean kept;
	private static String hitsFor;
	/** Five rows keep the search card readable and avoid doing more than five item renders per frame. */
	private static final int VISIBLE = 5;
	private static final int ROW = 26;

	public static void init() {
		dev.skyglass.util.Typing.field(SignHelper::replacesSign); // the sign's own lines are hidden then: a click beside them must not end the typing
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof AbstractContainerScreen<?>) {
				lastMenu = screen.getTitle().getString().toLowerCase(Locale.ROOT);
				return;
			}
			if (!(screen instanceof AbstractSignEditScreen)) return;
			Access access = (Access) screen;
			String lines = access.skyglass$lines().toLowerCase(Locale.ROOT);
			String market = MarketOverlay.pendingMarket();
			boolean marketEnabled = GlassConfig.get().marketOverlay && dev.skyglass.board.BoardReader.onHypixel();
			Mode m = detect(lines, market);
			boolean marketSearch = (m == Mode.AH || m == Mode.BZ)
					&& marketEnabled && (market != null || lines.contains("enter query")
					|| lastMenu.contains("auction") || lastMenu.contains("bazaar"));
			boolean marketNumber = m == Mode.NUMBER && marketEnabled && market != null;
			if (m == null || (!marketSearch && !marketNumber && !GlassConfig.get().signHelper)) return;
			// 4.11: a resize sets the same screen up again and drops its handlers - they go back on, what was typed stays
			if (activeSearch != screen) {
				mode = m;
				accessoriesOnly = m == Mode.AH && (MarketOverlay.pendingAccessorySearch()
						|| lastMenu.contains("auction") && lastMenu.contains("accessories"));
				returnMarket = marketSearch ? m.title : marketNumber ? market : null;
				activeSearch = m != Mode.NUMBER || marketNumber ? screen : null;
				numberTitle = numberTitle(lines);
				query = marketNumber ? access.skyglass$first() : "";
				kept = false;
				if (m != Mode.NUMBER && GlassConfig.get().searchKeep && !history(m).isEmpty()) {
					query = history(m).get(0);
					kept = true;
				}
				selected = 0;
				scroll = 0;
			}
			hitsFor = null;
			// only the handlers of the latest set-up act: if a resize kept the old ones too, a key would otherwise count twice
			int mine = ++setUp;
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> mine != setUp || !key(s, e));
			ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> mine != setUp || !chr(e));
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> mine != setUp || !click(s, e.x(), e.y(), dev.skyglass.util.Mc.button(e)));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> mine != setUp || !scrolled(sy));
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (mine != setUp) return;
				int was = Letters.begin();
				try {
					render(s, g, mx, my);
				} finally {
					Letters.end(was);
				}
			});
			ScreenEvents.remove(screen).register(s -> {
				if (mine != setUp) return;
				if (activeSearch == s) activeSearch = null;
				mode = null;
			});
		});
	}

	private static int setUp;

	private static Mode detect(String lines, String market) {
		boolean marker = lines.contains("^^^");
		boolean numeric = lines.contains("amount") || lines.contains("price") || lines.contains("bid")
				|| lines.contains("coins") || lines.contains("quantity") || lines.contains("how many")
				|| lines.contains("duration") || lines.contains("hours");
		if ((marker && numeric) || ("Bazaar".equals(market) && (lines.contains("to order") || lines.contains("^^flipping^^")))) return Mode.NUMBER;
		if (lines.contains("enter query") || lines.contains("search") || (marker && !numeric && (market != null || lastMenu.contains("auction") || lastMenu.contains("bazaar") || lastMenu.contains("museum")))) {
			if (market == null && lastMenu.contains("museum")) return Mode.MUSEUM;
			return ("Bazaar".equals(market) || market == null && lastMenu.contains("bazaar")) ? Mode.BZ : Mode.AH;
		}
		return null;
	}

	private static String numberTitle(String lines) {
		if (lines.contains("duration") || lines.contains("hours")) return "Auction duration";
		if (lines.contains("bid")) return "Bid amount";
		if (lines.contains("price") || lines.contains("coins")) return "Price";
		return "Quantity";
	}

	private static boolean searching() {
		return mode != null && mode != Mode.NUMBER;
	}

	public static boolean replacesSign(Screen screen) {
		return activeSearch == screen;
	}

	// ----------------------------------------------------------------------------------------------- hits ---

	private static double price(String id) {
		if (id == null) return 0;
		double[] b = mode == Mode.AH ? null : Prices.bazaar(id);
		if (b != null) return b[0];
		Double v = Prices.bin(id);
		return v == null ? 0 : v;
	}

	private static boolean inMarket(String id) {
		return switch (mode) {
			case BZ -> Prices.bazaar(id) != null;
			case AH -> {
				Double lowestBin = Prices.bin(id);
				yield lowestBin != null && lowestBin > 0 && Prices.bazaar(id) == null
						&& (!accessoriesOnly || dev.skyglass.inventory.Accessories.isAccessoryId(id));
			}
			case MUSEUM -> Prices.museum().containsKey(id);
			case NUMBER -> false;
		};
	}

	private static List<Hit> hits() {
		if (query.equals(hitsFor)) return hits;
		hitsFor = query;
		List<Hit> out = new ArrayList<>();
		if (query.isBlank()) {
			// the last searches of this market, exactly as they were sent - also a word that is no item's whole name ("divan")
			for (String recent : history(mode)) {
				String id = null;
				for (var entry : Prices.names().entrySet()) {
					if (recent.equalsIgnoreCase(entry.getValue()) && inMarket(entry.getKey())) {
						id = entry.getKey();
						break;
					}
				}
				out.add(new Hit(recent, id, new Fuzzy.Result(0, new boolean[recent.length()]), price(id)));
			}
		} else {
			Set<String> seen = new HashSet<>();
			for (Map.Entry<String, String> e : Prices.names().entrySet()) {
				String id = e.getKey();
				if (!inMarket(id)) continue;
				String name = e.getValue();
				if (!seen.add(name.toLowerCase(Locale.ROOT))) continue;
				Fuzzy.Result r = Fuzzy.match(name, query);
				if (r != null) out.add(new Hit(name, id, r, price(id)));
			}
			out.sort(Comparator.comparingInt((Hit h) -> -h.match().score()).thenComparingInt(h -> h.name().length()).thenComparing(Hit::name));
			if (out.size() > 200) out = new ArrayList<>(out.subList(0, 200));
		}
		hits = out;
		selected = Math.min(selected, Math.max(0, out.size() - 1));
		return out;
	}

	static final int HISTORY = 8;

	/** The last searches of a market, the newest first: each market has its own (4.39). */
	private static List<String> history(Mode m) {
		GlassConfig c = GlassConfig.get();
		return m == Mode.AH ? c.searchHistoryAh : m == Mode.BZ ? c.searchHistoryBz : c.searchHistory;
	}

	/** Only what was really sent is kept: the newest first, each once, at most {@link #HISTORY}. Pure (tests). */
	static void remember(List<String> h, String q) {
		h.removeIf(x -> x.equalsIgnoreCase(q));
		h.add(0, q);
		while (h.size() > HISTORY) h.remove(h.size() - 1);
	}

	private static void remember(String q) {
		remember(history(mode), q);
		GlassConfig.save();
	}

	/** Takes one of the last searches out of the list (a right click on it). */
	private static void forget(String q) {
		if (history(mode).removeIf(x -> x.equalsIgnoreCase(q))) GlassConfig.save();
		hitsFor = null;
	}

	private static void submit(Screen s, String q) {
		Access a = (Access) s;
		if (!q.isBlank()) remember(q.strip());
		a.skyglass$setFirst(q);
		MarketOverlay.expectFollowUp(returnMarket);
		mode = null;
		a.skyglass$done();
	}

	// ----------------------------------------------------------------------------------------------- input ---

	private static boolean key(Screen s, net.minecraft.client.input.KeyEvent e) {
		Access a = (Access) s;
		if (mode == Mode.NUMBER) {
			if (replacesSign(s)) {
				if (e.isEscape()) return false;
				if (e.isConfirmation()) confirmNumber(a);
				else if (e.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
					query = e.hasControlDown() ? "" : query.substring(0, query.length() - 1);
				} else if (e.isPaste()) {
					String paste = Minecraft.getInstance().keyboardHandler.getClipboard();
					if (paste != null) query = boundedNumberInput(query + paste);
				}
				return true;
			}
			if (e.isConfirmation() && a.skyglass$line() == 0) {
				Double v = Calc.eval(a.skyglass$first());
				if (v != null && Calc.hasMaths(a.skyglass$first())) {
					a.skyglass$setFirst(Calc.plain(v));
					a.skyglass$done();
					return true;
				}
			}
			return false;
		}
		if (!searching()) return false;
		List<Hit> l = hits();
		int n = l.size();
		int k = e.key();
		if (k == InputConstants.KEY_DOWN && n > 0) select((selected + 1) % n);
		else if (k == InputConstants.KEY_UP && n > 0) select(selected <= 0 ? n - 1 : selected - 1);
		else if (k == InputConstants.KEY_PAGEDOWN && n > 0) select(Math.min(n - 1, selected + VISIBLE));
		else if (k == InputConstants.KEY_PAGEUP && n > 0) select(Math.max(0, selected - VISIBLE));
		else if (k == InputConstants.KEY_DELETE && query.isBlank() && selected < n) forget(l.get(selected).name());
		else if (k == InputConstants.KEY_BACKSPACE) {
			if (e.hasControlDown() || kept) query = "";
			kept = false;
			if (query.isEmpty()) return true;
			if (e.hasControlDown()) query = "";
			else if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
		} else if (e.isPaste()) {
			String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
			if (clip != null) query += clip.replace('\n', ' ').replace('\r', ' ');
		} else if (e.isEscape()) submit(s, "");
		else if (e.isConfirmation()) submit(s, query);
		return true; // the sign itself gets no keys while the overlay is open
	}

	private static void select(int i) {
		selected = i;
		if (selected < scroll) scroll = selected;
		if (selected >= scroll + VISIBLE) scroll = selected - VISIBLE + 1;
	}

	private static boolean chr(net.minecraft.client.input.CharacterEvent e) {
		if (mode == Mode.NUMBER && activeSearch != null) {
			query = boundedNumberInput(query + e.codepointAsString());
			return true;
		}
		if (!searching()) return false;
		if (e.isAllowedChatCharacter() && query.length() < 40) {
			if (kept) query = ""; // typing over the search of last time
			kept = false;
			query += e.codepointAsString();
			selected = 0;
			scroll = 0;
		}
		return true;
	}

	private static boolean scrolled(double dy) {
		if (!searching()) return false;
		int n = hits().size();
		scroll = Math.max(0, Math.min(Math.max(0, n - VISIBLE), scroll - (int) Math.signum(dy)));
		return true;
	}

	private static int rowHeight(Screen s) {
		return Math.clamp((s.height - 84) / VISIBLE, 18, ROW);
	}

	private static int[] panel(Screen s) {
		int w = Math.min(386, s.width - 20);
		int h = 58 + VISIBLE * rowHeight(s) + 14;
		return new int[] {(s.width - w) / 2, Math.max(6, (s.height - h) / 2), w, h};
	}

	private static ItemStack icon(Hit hit) {
		if (hit != null && hit.id() != null) {
			ItemStack stack = Icons.of(hit.id());
			if (stack != null && !stack.isEmpty()) return stack;
		}
		return mode == Mode.BZ ? new ItemStack(Items.EMERALD) : new ItemStack(Items.GOLD_INGOT);
	}

	private static String priceLabel(Hit hit) {
		if (hit == null || hit.id() == null) return "";
		if (mode == Mode.BZ) {
			double[] b = Prices.bazaar(hit.id());
			if (b != null && b.length >= 2 && b[0] > 0 && b[1] > 0) return Prices.fmt(b[0]) + " buy  ·  " + Prices.fmt(b[1]) + " sell";
		}
		return hit.price() > 0 ? Prices.fmt(hit.price()) : "";
	}

	private static boolean click(Screen s, double mx, double my, int button) {
		if (mode == Mode.NUMBER && replacesSign(s)) {
			int[] box = numberPanel(s);
			if (Glass.inside((int) mx, (int) my, box[0] + box[2] - 78, box[1] + 74, 66, 20)) {
				confirmNumber((Access) s);
			}
			return true;
		}
		if (!searching()) return false;
		int[] p = panel(s);
		List<Hit> l = hits();
		int top = p[1] + 54;
		int row = rowHeight(s);
		for (int i = 0; i < VISIBLE && scroll + i < l.size(); i++) {
			int ry = top + i * row;
			if (mx >= p[0] + 8 && mx < p[0] + p[2] - 8 && my >= ry && my < ry + row - 2) {
				if (button == 1 && query.isBlank()) forget(l.get(scroll + i).name()); // a recent search: gone with a right click
				else if (button == 0) submit(s, l.get(scroll + i).name());
				return true;
			}
		}
		return true;
	}

	// ----------------------------------------------------------------------------------------------- draw ---

	private static void render(Screen s, GuiGraphicsExtractor g, int mx, int my) {
		if (mode == null) return;
		Access a = (Access) s;
		Font font = Minecraft.getInstance().font;
		GlassConfig cfg = GlassConfig.get();
		if (mode == Mode.NUMBER) {
			if (replacesSign(s)) {
				renderNumber(s, g, font, mx, my);
				return;
			}
			String q = a.skyglass$first();
			Double v = Calc.eval(q);
			if (v == null || !Calc.hasMaths(q)) return;
			String t = "= " + Calc.pretty(v) + "   (Enter sends it)";
			int w = font.width(t) + 16;
			int x = (s.width - w) / 2;
			int y = s.height / 2 + 34;
			GlassKit.pane(g, x, y, w, 16, 7);
			Glass.text(g, font, t, x + 8, y + 4, 0xFFFFD76B);
			return;
		}
		// the sign is covered: a dark backdrop and the search panel
		g.fillGradient(0, 0, s.width, s.height, 0xF0050810, 0xF4030508);
		int[] p = panel(s);
		GlassKit.pane(g, p[0], p[1], p[2], p[3], Math.max(5, cfg.cornerRadius + 2));
		ItemStack selectedIcon = lForIcon();
		g.item(selectedIcon, p[0] + 8, p[1] + 5);
		Glass.text(g, font, (accessoriesOnly ? "Accessories" : mode.title) + " search", p[0] + 31, p[1] + 8, 0xFFFFFFFF);
		List<Hit> l = hits();
		String count = query.isBlank() ? (l.isEmpty() ? "" : "recent") : l.size() + (l.size() == 1 ? " hit" : " hits") + (l.size() >= 200 ? "+" : "");
		Glass.text(g, font, count, p[0] + p[2] - 10 - font.width(count), p[1] + 8, l.isEmpty() && !query.isBlank() ? 0xFFFF9A9A : 0xFFB8F5C8);

		// the field
		int fx = p[0] + 8;
		int fy = p[1] + 22;
		int fw = p[2] - 16;
		Glass.pill(g, fx, fy, fw, 18, true, 0f);
		g.item(selectedIcon, fx + 2, fy + 1);
		if (query.isEmpty()) Glass.text(g, font, "Type letters of the item: aote, hype, shortbow...", fx + 22, fy + 5, 0xFF7D889A);
		else {
			String fit = font.plainSubstrByWidth(query, fw - 34, true);
			if (kept) Glass.round(g, fx + 20, fy + 3, font.width(fit) + 4, 12, 2, Glass.argb(0x60, cfg.accent)); // marked: typing replaces it
			Glass.text(g, font, fit, fx + 22, fy + 5, 0xFFFFFFFF);
			if ((System.currentTimeMillis() / 500) % 2 == 0) g.fill(fx + 22 + font.width(fit), fy + 4, fx + 23 + font.width(fit), fy + 14, Glass.argb(0xFF, cfg.accent));
		}
		g.fill(p[0] + 10, p[1] + 47, p[0] + p[2] - 10, p[1] + 48, Glass.argb(0x55, cfg.accent));

		int top = p[1] + 54;
		int row = rowHeight(s);
		if (l.isEmpty()) {
			String msg = query.isBlank() ? "No recent searches - type to find items" : Prices.names().isEmpty() ? "The item list loads on Hypixel (Enter searches for what you typed)" : "No item matches (Enter searches for what you typed)";
			Glass.text(g, font, Glass.ellipsize(font, msg, p[2] - 20), p[0] + 10, top + 2, 0xFF8A94A6);
		}
		for (int i = 0; i < VISIBLE && scroll + i < l.size(); i++) {
			Hit h = l.get(scroll + i);
			int ry = top + i * row;
			boolean hover = Glass.inside(mx, my, fx, ry, fw, row - 2);
			int color = scroll + i == selected ? Glass.argb(0x50, cfg.accent) : hover ? 0x28FFFFFF : 0x10FFFFFF;
			Glass.round(g, fx, ry, fw, row - 2, 5, color);
			ItemStack item = icon(h);
			g.item(item, fx + 4, ry + (row - 18) / 2);
			int priceWidth = Math.min(112, fw / 3);
			String right = Glass.ellipsize(font, priceLabel(h), priceWidth);
			int textY = ry + (row - 10) / 2;
			drawHighlighted(g, font, h.name(), h.match().hits(), fx + 25, textY, Math.max(10, fw - 37 - priceWidth), cfg.accent);
			if (!right.isEmpty()) Glass.text(g, font, right, fx + fw - 6 - font.width(right), textY, mode == Mode.BZ ? 0xFF9FE8C2 : 0xFFFFD76B);
		}
		if (l.size() > VISIBLE) {
			int trackH = VISIBLE * row - 4;
			int th = Math.max(8, trackH * VISIBLE / l.size());
			int ty = top - 2 + (trackH - th) * scroll / Math.max(1, l.size() - VISIBLE);
			g.fill(p[0] + p[2] - 4, ty, p[0] + p[2] - 2, ty + th, Glass.argb(0xA0, cfg.accent));
		}
		String hint = query.isBlank() && !l.isEmpty() ? "Click: search again   Right click or Del: remove   Esc: close" : "Enter: search text   Click: search item   Esc: close";
		Glass.text(g, font, Glass.ellipsize(font, hint, p[2] - 20), p[0] + 10, p[1] + p[3] - 12, 0xFF6F7A8C);
	}

	private static String boundedNumberInput(String input) {
		String cleaned = input.replaceAll("[^0-9., +*/xX()kKmMbB-]", "");
		return cleaned.substring(0, Math.min(40, cleaned.length()));
	}

	private static void confirmNumber(Access sign) {
		Double value = Calc.eval(query);
		if (value == null || value <= 0 || value >= Long.MAX_VALUE) return;
		sign.skyglass$setFirst(Calc.hasMaths(query) || query.contains(",") ? Calc.plain(value) : query.strip());
		MarketOverlay.expectFollowUp(returnMarket);
		sign.skyglass$done();
	}

	private static int[] numberPanel(Screen screen) {
		int width = Math.min(320, screen.width - 20);
		return new int[] {(screen.width - width) / 2, (screen.height - 106) / 2, width};
	}

	private static void renderNumber(Screen screen, GuiGraphicsExtractor g, Font font, int mx, int my) {
		int[] box = numberPanel(screen);
		int x = box[0], y = box[1], w = box[2];
		GlassKit.pane(g, x, y, w, 106, GlassConfig.get().cornerRadius);
		Glass.text(g, font, numberTitle, x + 12, y + 11, 0xFFFFFFFF);
		Glass.pill(g, x + 12, y + 28, w - 24, 22, true, 0);
		String input = query.isEmpty() ? "Enter a value" : font.plainSubstrByWidth(query, w - 40, true);
		Glass.text(g, font, input, x + 20, y + 35, query.isEmpty() ? 0xFF9AA5B7 : 0xFFFFFFFF);
		Double result = Calc.eval(query);
		String hint = query.isEmpty() ? "Examples  64  ·  1.5m  ·  64*32"
				: result == null || result <= 0 || result >= Long.MAX_VALUE ? "Enter a positive number" : "= " + Calc.pretty(result);
		Glass.text(g, font, Glass.ellipsize(font, hint, w - 24), x + 12, y + 57, 0xFFB7C7DA);
		Glass.button(g, font, x + w - 78, y + 74, 66, 20, "Continue", true,
				Glass.inside(mx, my, x + w - 78, y + 74, 66, 20) ? 1f : 0f);
	}

	private static ItemStack lForIcon() {
		List<Hit> list = hits();
		return list.isEmpty() ? icon(null) : icon(list.get(Math.min(selected, list.size() - 1)));
	}

	/** The name with its matched letters in the accent colour (and the rest a soft white). */
	private static void drawHighlighted(GuiGraphicsExtractor g, Font font, String name, boolean[] hit, int x, int y, int max, int accent) {
		String shown = Glass.ellipsize(font, name, max);
		int cx = x;
		int lit = Glass.argb(0xFF, Glass.lighten(accent, 0.35f));
		for (int i = 0; i < shown.length(); i++) {
			String ch = String.valueOf(shown.charAt(i));
			boolean on = i < hit.length && hit[i] && i < name.length() && shown.charAt(i) == name.charAt(i);
			g.text(font, ch, cx, y, on ? lit : 0xFFE4EAF4, true);
			if (on) g.fill(cx, y + 9, cx + font.width(ch), y + 10, Glass.argb(0xC0, accent));
			cx += font.width(ch);
		}
	}

	/** 5.2: /sg calc - "1.2m*3" gives "3,600,000"; null when it is no sum. */
	public static String calc(String sum) {
		Double v = Calc.eval(sum);
		return v == null ? null : Calc.pretty(v);
	}

	/** A tiny calculator for amounts: + - * x /, brackets, decimals, k / m / b suffixes, commas ignored. */
	static final class Calc {
		private final String s;
		private int i;

		private Calc(String s) {
			this.s = s;
		}

		static boolean hasMaths(String q) {
			return q.matches(".*[0-9].*") && q.matches(".*([+*/x()-]|[0-9.]\\s*[kmbKMB]).*");
		}

		static Double eval(String q) {
			if (q == null || q.isBlank()) return null;
			try {
				Calc c = new Calc(q.replace(",", "").replace(" ", "").toLowerCase(Locale.ROOT));
				double v = c.sum();
				return c.i == c.s.length() && Double.isFinite(v) ? v : null;
			} catch (RuntimeException e) {
				return null;
			}
		}

		private double sum() {
			double v = product();
			while (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
				char op = s.charAt(i++);
				double r = product();
				v = op == '+' ? v + r : v - r;
			}
			return v;
		}

		private double product() {
			double v = unit();
			while (i < s.length() && (s.charAt(i) == '*' || s.charAt(i) == 'x' || s.charAt(i) == '/')) {
				char op = s.charAt(i++);
				double r = unit();
				v = op == '/' ? v / r : v * r;
			}
			return v;
		}

		private double unit() {
			if (i < s.length() && s.charAt(i) == '-') {
				i++;
				return -unit();
			}
			double v;
			if (i < s.length() && s.charAt(i) == '(') {
				i++;
				v = sum();
				if (i >= s.length() || s.charAt(i) != ')') throw new IllegalArgumentException();
				i++;
			} else {
				int start = i;
				while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
				if (start == i) throw new IllegalArgumentException();
				v = Double.parseDouble(s.substring(start, i));
			}
			if (i < s.length()) {
				switch (s.charAt(i)) {
					case 'k' -> { v *= 1e3; i++; }
					case 'm' -> { v *= 1e6; i++; }
					case 'b' -> { v *= 1e9; i++; }
					default -> { }
				}
			}
			return v;
		}

		static String plain(double v) {
			if (Math.abs(v - Math.rint(v)) < 1e-6) return String.valueOf((long) Math.rint(v));
			return String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
		}

		static String pretty(double v) {
			if (Math.abs(v - Math.rint(v)) < 1e-6) return String.format(Locale.ROOT, "%,d", (long) Math.rint(v));
			return String.format(Locale.ROOT, "%,.2f", v);
		}
	}
}
