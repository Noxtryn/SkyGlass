package dev.skyglass.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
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

/**
 * SkyBlock's sign inputs, replaced. The search signs of the Auction House, the Bazaar and the Museum ("Enter query") become a glass search
 * overlay: a search field, the number of hits and the matching items, found by their core letters ("aote" = Aspect of the End, see
 * {@link Fuzzy}) with the matched letters lit up, each with its price; arrow keys or the mouse pick one, Enter searches for it (or for what
 * you typed), Tab completes, Escape cancels. With nothing typed it shows your last searches. Amount, price and bid signs keep the sign and get a
 * calculator: "1.5m", "64*32+12", "2.5k/4" shows the result, Enter sends the result.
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
	private static String query = "";
	private static int selected;
	private static int scroll;
	private static List<Hit> hits = List.of();
	private static String hitsFor;
	private static final int VISIBLE = 10;
	private static final int ROW = 13;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof AbstractContainerScreen<?>) {
				lastMenu = screen.getTitle().getString().toLowerCase(Locale.ROOT);
				return;
			}
			if (!(screen instanceof AbstractSignEditScreen) || !GlassConfig.get().signHelper) return;
			Mode m = detect(((Access) screen).skyglass$lines().toLowerCase(Locale.ROOT));
			if (m == null) return;
			mode = m;
			query = "";
			selected = 0;
			scroll = 0;
			hitsFor = null;
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !key(s, e));
			ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> !chr(e));
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !click(s, e.x(), e.y()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !scrolled(sy));
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> render(s, g, mx, my));
			ScreenEvents.remove(screen).register(s -> mode = null);
		});
	}

	private static Mode detect(String lines) {
		boolean marker = lines.contains("^^^");
		boolean numeric = lines.contains("amount") || lines.contains("price") || lines.contains("bid") || lines.contains("coins");
		if (lines.contains("enter query") || lines.contains("search") || (marker && !numeric && (lastMenu.contains("auction") || lastMenu.contains("bazaar") || lastMenu.contains("museum")))) {
			if (lastMenu.contains("museum")) return Mode.MUSEUM;
			return lastMenu.contains("bazaar") ? Mode.BZ : Mode.AH;
		}
		if (marker && numeric) return Mode.NUMBER;
		return null;
	}

	private static boolean searching() {
		return mode != null && mode != Mode.NUMBER;
	}

	// ----------------------------------------------------------------------------------------------- hits ---

	private static double price(String id) {
		if (id == null) return 0;
		double[] b = Prices.bazaar(id);
		if (b != null) return b[0];
		Double v = Prices.bin(id);
		return v == null ? 0 : v;
	}

	private static List<Hit> hits() {
		if (query.equals(hitsFor)) return hits;
		hitsFor = query;
		List<Hit> out = new ArrayList<>();
		if (query.isBlank()) {
			for (String h : GlassConfig.get().searchHistory) out.add(new Hit(h, null, new Fuzzy.Result(0, new boolean[h.length()]), 0));
		} else {
			Set<String> seen = new HashSet<>();
			for (Map.Entry<String, String> e : Prices.names().entrySet()) {
				String id = e.getKey();
				if (mode == Mode.BZ && Prices.bazaar(id) == null) continue;
				if (mode == Mode.MUSEUM && !Prices.museum().containsKey(id)) continue;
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

	private static void remember(String q) {
		List<String> h = GlassConfig.get().searchHistory;
		h.removeIf(x -> x.equalsIgnoreCase(q));
		h.add(0, q);
		while (h.size() > 8) h.remove(h.size() - 1);
		GlassConfig.save();
	}

	private static void submit(Screen s, String q) {
		Access a = (Access) s;
		if (!q.isBlank()) remember(q.strip());
		a.skyglass$setFirst(q.strip());
		mode = null;
		a.skyglass$done();
	}

	// ----------------------------------------------------------------------------------------------- input ---

	private static boolean key(Screen s, net.minecraft.client.input.KeyEvent e) {
		Access a = (Access) s;
		if (mode == Mode.NUMBER) {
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
		else if (k == InputConstants.KEY_TAB && n > 0) query = l.get(selected).name();
		else if (k == InputConstants.KEY_BACKSPACE) {
			if (e.hasControlDown()) query = "";
			else if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
		} else if (e.isPaste()) {
			String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
			if (clip != null) query = (query + clip.replace('\n', ' ')).strip();
		} else if (e.isEscape()) submit(s, "");
		else if (e.isConfirmation()) {
			if (n > 0 && (selected > 0 || !query.isBlank())) submit(s, l.get(selected).name());
			else submit(s, query);
		}
		return true; // the sign itself gets no keys while the overlay is open
	}

	private static void select(int i) {
		selected = i;
		if (selected < scroll) scroll = selected;
		if (selected >= scroll + VISIBLE) scroll = selected - VISIBLE + 1;
	}

	private static boolean chr(net.minecraft.client.input.CharacterEvent e) {
		if (!searching()) return false;
		if (e.isAllowedChatCharacter() && query.length() < 40) {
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

	private static int[] panel(Screen s) {
		int w = Math.min(320, s.width - 20);
		int h = 58 + VISIBLE * ROW + 14;
		return new int[] {(s.width - w) / 2, Math.max(6, (s.height - h) / 2), w, h};
	}

	private static boolean click(Screen s, double mx, double my) {
		if (!searching()) return false;
		int[] p = panel(s);
		List<Hit> l = hits();
		int top = p[1] + 54;
		for (int i = 0; i < VISIBLE && scroll + i < l.size(); i++) {
			int ry = top + i * ROW;
			if (mx >= p[0] + 4 && mx < p[0] + p[2] - 4 && my >= ry - 2 && my < ry + ROW - 2) {
				submit(s, l.get(scroll + i).name());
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
		Glass.text(g, font, mode.title + " search", p[0] + 10, p[1] + 8, 0xFFFFFFFF);
		List<Hit> l = hits();
		String count = query.isBlank() ? (l.isEmpty() ? "" : "recent") : l.size() + (l.size() == 1 ? " hit" : " hits") + (l.size() >= 200 ? "+" : "");
		Glass.text(g, font, count, p[0] + p[2] - 10 - font.width(count), p[1] + 8, l.isEmpty() && !query.isBlank() ? 0xFFFF9A9A : 0xFFB8F5C8);

		// the field
		int fx = p[0] + 8;
		int fy = p[1] + 22;
		int fw = p[2] - 16;
		Glass.pill(g, fx, fy, fw, 18, true, 0f);
		if (query.isEmpty()) Glass.text(g, font, "Type letters of the item: aote, hype, shortbow...", fx + 8, fy + 5, 0xFF7D889A);
		else {
			String fit = font.plainSubstrByWidth(query, fw - 20, true);
			Glass.text(g, font, fit, fx + 8, fy + 5, 0xFFFFFFFF);
			if ((System.currentTimeMillis() / 500) % 2 == 0) g.fill(fx + 9 + font.width(fit), fy + 4, fx + 10 + font.width(fit), fy + 14, Glass.argb(0xFF, cfg.accent));
		}
		g.fill(p[0] + 10, p[1] + 47, p[0] + p[2] - 10, p[1] + 48, Glass.argb(0x55, cfg.accent));

		int top = p[1] + 54;
		if (l.isEmpty()) {
			String msg = query.isBlank() ? "No recent searches - type to find items" : Prices.names().isEmpty() ? "The item list loads on Hypixel (Enter searches for what you typed)" : "No item matches (Enter searches for what you typed)";
			Glass.text(g, font, Glass.ellipsize(font, msg, p[2] - 20), p[0] + 10, top + 2, 0xFF8A94A6);
		}
		for (int i = 0; i < VISIBLE && scroll + i < l.size(); i++) {
			Hit h = l.get(scroll + i);
			int ry = top + i * ROW;
			boolean hover = mx >= p[0] + 4 && mx < p[0] + p[2] - 4 && my >= ry - 2 && my < ry + ROW - 2;
			if (scroll + i == selected) Glass.round(g, p[0] + 5, ry - 2, p[2] - 10, ROW - 1, 3, Glass.argb(0x50, cfg.accent));
			else if (hover) Glass.round(g, p[0] + 5, ry - 2, p[2] - 10, ROW - 1, 3, 0x22FFFFFF);
			String right = h.price() > 0 ? Prices.fmt(h.price()) : "";
			int nameMax = p[2] - 26 - font.width(right);
			drawHighlighted(g, font, h.name(), h.match().hits(), p[0] + 11, ry + 1, nameMax, cfg.accent);
			if (!right.isEmpty()) Glass.text(g, font, right, p[0] + p[2] - 11 - font.width(right), ry + 1, 0xFFFFD76B);
		}
		if (l.size() > VISIBLE) {
			int trackH = VISIBLE * ROW - 4;
			int th = Math.max(8, trackH * VISIBLE / l.size());
			int ty = top - 2 + (trackH - th) * scroll / Math.max(1, l.size() - VISIBLE);
			g.fill(p[0] + p[2] - 4, ty, p[0] + p[2] - 2, ty + th, Glass.argb(0xA0, cfg.accent));
		}
		String hint = "Enter: search   Tab: complete   Esc: cancel";
		Glass.text(g, font, Glass.ellipsize(font, hint, p[2] - 20), p[0] + 10, p[1] + p[3] - 12, 0xFF6F7A8C);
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
