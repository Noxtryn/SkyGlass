package dev.skyglass.gui;
import dev.skyglass.board.BoardReader;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.overlay.BazaarOrders;
import dev.skyglass.overlay.MarketHelpers;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Typing;
import java.util.Map.Entry;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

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
		Typing.field(SignHelper::replacesSign);
		ScreenEvents.AFTER_INIT
			.register(
				(mc, screen, w, h) -> {
					if (screen instanceof AbstractContainerScreen) {
						lastMenu = screen.getTitle().getString().toLowerCase(Locale.ROOT);
					} else if (screen instanceof AbstractSignEditScreen) {
						SignHelper.Access access = (SignHelper.Access)screen;
						String lines = access.skyglass$lines().toLowerCase(Locale.ROOT);
						String market = MarketOverlay.pendingMarket();
						boolean marketEnabled = GlassConfig.get().marketOverlay && BoardReader.onHypixel();
						SignHelper.Mode m = detect(lines, market);
						boolean marketSearch = (m == SignHelper.Mode.AH || m == SignHelper.Mode.BZ)
							&& marketEnabled
							&& (market != null || lines.contains("enter query") || lastMenu.contains("auction") || lastMenu.contains("bazaar"));
						boolean buyQuantity = m == SignHelper.Mode.NUMBER
							&& numberTitle(lines).equals("Quantity")
							&& lastMenu.equals("how many do you want?")
							&& MarketHelpers.on()
							&& BoardReader.onHypixel();
						boolean marketNumber = m == SignHelper.Mode.NUMBER && (marketEnabled && market != null || buyQuantity);
						if (m != null && (marketSearch || marketNumber || GlassConfig.get().signHelper)) {
							if (activeSearch != screen) {
								mode = m;
								accessoriesOnly = m == SignHelper.Mode.AH
									&& (MarketOverlay.pendingAccessorySearch() || lastMenu.contains("auction") && lastMenu.contains("accessories"));
								returnMarket = marketSearch ? m.title : (marketNumber ? market : null);
								activeSearch = m == SignHelper.Mode.NUMBER && !marketNumber ? null : screen;
								numberTitle = numberTitle(lines);
								bazaarQuantity = buyQuantity;
								quantityLimit = buyQuantity ? BazaarOrders.consumeMaximum() : 0L;
								query = marketNumber ? access.skyglass$first() : "";
								kept = false;
								if (m != SignHelper.Mode.NUMBER && GlassConfig.get().searchKeep && !history(m).isEmpty()) {
									query = history(m).get(0);
									kept = true;
								}

								selected = 0;
								scroll = 0;
							}

							hitsFor = null;
							int mine = ++setUp;
							ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> mine != setUp || !key(s, e));
							ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> mine != setUp || !chr(e));
							ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> mine != setUp || !click(s, e.x(), e.y(), Mc.button(e)));
							ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> mine != setUp || !scrolled(sy));
							ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
								if (mine == setUp) {
									int was = Letters.begin();

									try {
										render(s, g, mx, my);
									} finally {
										Letters.end(was);
									}
								}
							});
							ScreenEvents.remove(screen).register(s -> {
								if (mine == setUp) {
									if (activeSearch == s) {
										activeSearch = null;
									}

									mode = null;
								}
							});
						}
					}
				}
			);
	}

	private static int setUp;

	private static SignHelper.Mode detect(String lines, String market) {
		boolean marker = lines.contains("^^^");
		boolean numeric = lines.contains("amount")
			|| lines.contains("price")
			|| lines.contains("bid")
			|| lines.contains("coins")
			|| lines.contains("quantity")
			|| lines.contains("how many")
			|| lines.contains("duration")
			|| lines.contains("hours");
		if ((!marker || !numeric)
			&& (!"Bazaar".equals(market) && !lastMenu.equals("how many do you want?") || !lines.contains("to order") && !lines.contains("^^flipping^^"))) {
			if (lines.contains("enter query")
				|| lines.contains("search")
				|| marker && !numeric && (market != null || lastMenu.contains("auction") || lastMenu.contains("bazaar") || lastMenu.contains("museum"))) {
				if (market == null && lastMenu.contains("museum")) {
					return SignHelper.Mode.MUSEUM;
				} else {
					return !"Bazaar".equals(market) && (market != null || !lastMenu.contains("bazaar")) ? SignHelper.Mode.AH : SignHelper.Mode.BZ;
				}
			} else {
				return null;
			}
		} else {
			return SignHelper.Mode.NUMBER;
		}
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

	private static boolean key(Screen s, KeyEvent e) {
		SignHelper.Access a = (SignHelper.Access)s;
		if (mode == SignHelper.Mode.NUMBER) {
			if (replacesSign(s)) {
				if (e.isEscape()) {
					return false;
				} else {
					if (e.isConfirmation()) {
						confirmNumber(a);
					} else if (e.key() == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
						query = e.hasControlDown() ? "" : query.substring(0, query.length() - 1);
					} else if (e.isPaste()) {
						String paste = Minecraft.getInstance().keyboardHandler.getClipboard();
						if (paste != null) {
							query = numberInput(query + paste);
						}
					}

					return true;
				}
			} else {
				if (e.isConfirmation() && a.skyglass$line() == 0) {
					Double v = SignHelper.Calc.eval(a.skyglass$first());
					if (v != null && SignHelper.Calc.hasMaths(a.skyglass$first())) {
						a.skyglass$setFirst(SignHelper.Calc.plain(v));
						a.skyglass$done();
						return true;
					}
				}

				return false;
			}
		} else if (!searching()) {
			return false;
		} else {
			List<SignHelper.Hit> l = hits();
			int n = l.size();
			int k = e.key();
			if (k == InputConstants.KEY_DOWN && n > 0) {
				select((selected + 1) % n);
			} else if (k == InputConstants.KEY_UP && n > 0) {
				select(selected <= 0 ? n - 1 : selected - 1);
			} else if (k == InputConstants.KEY_PAGEDOWN && n > 0) {
				select(Math.min(n - 1, selected + 5));
			} else if (k == InputConstants.KEY_PAGEUP && n > 0) {
				select(Math.max(0, selected - 5));
			} else if (k == InputConstants.KEY_DELETE && query.isBlank() && selected < n) {
				forget(l.get(selected).name());
			} else if (k == InputConstants.KEY_BACKSPACE) {
				if (e.hasControlDown() || kept) {
					query = "";
				}

				kept = false;
				if (query.isEmpty()) {
					return true;
				}

				if (e.hasControlDown()) {
					query = "";
				} else if (!query.isEmpty()) {
					query = query.substring(0, query.length() - 1);
				}
			} else if (e.isPaste()) {
				String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
				if (clip != null) {
					query = query + clip.replace('\n', ' ').replace('\r', ' ');
				}
			} else if (e.isEscape()) {
				submit(s, "");
			} else if (e.isConfirmation()) {
				submit(s, query);
			}

			return true;
		}
	}

	private static void select(int i) {
		selected = i;
		if (selected < scroll) scroll = selected;
		if (selected >= scroll + VISIBLE) scroll = selected - VISIBLE + 1;
	}

	private static boolean chr(CharacterEvent e) {
		if (mode == SignHelper.Mode.NUMBER && activeSearch != null) {
			query = numberInput(query + e.codepointAsString());
			return true;
		} else if (!searching()) {
			return false;
		} else {
			if (e.isAllowedChatCharacter() && query.length() < 40) {
				if (kept) {
					query = "";
				}

				kept = false;
				query = query + e.codepointAsString();
				selected = 0;
				scroll = 0;
			}

			return true;
		}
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
		if (mode == SignHelper.Mode.NUMBER && replacesSign(s)) {
			int[] box = numberPanel(s);
			if (bazaarQuantity && Glass.inside((int)mx, (int)my, box[0] + 12, box[1] + 74, box[2] - 24, 20)) {
				long[] options = quantityOptions();
				int index = ((int)mx - box[0] - 12) / Math.max(1, (box[2] - 24) / options.length);
				if (button == 0 && index < options.length) {
					query = Long.toString(options[index]);
				}

				if (button == 1 && index < 3) {
					saveQuantity(index);
				}

				return true;
			} else if (button != 0) {
				return true;
			} else {
				if (Glass.inside((int)mx, (int)my, box[0] + box[2] - 78, box[1] + numberButtonY(), 66, 20)) {
					confirmNumber((SignHelper.Access)s);
				}

				return true;
			}
		} else if (!searching()) {
			return false;
		} else {
			int[] p = panel(s);
			List<SignHelper.Hit> l = hits();
			int top = p[1] + 54;
			int row = rowHeight(s);

			for (int i = 0; i < 5 && scroll + i < l.size(); i++) {
				int ry = top + i * row;
				if (mx >= p[0] + 8 && mx < p[0] + p[2] - 8 && my >= ry && my < ry + row - 2) {
					if (button == 1 && query.isBlank()) {
						forget(l.get(scroll + i).name());
					} else if (button == 0) {
						submit(s, l.get(scroll + i).name());
					}

					return true;
				}
			}

			return true;
		}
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
			GlassKit.sheet(g, x, y, w, 16, 7);
			Glass.text(g, font, t, x + 8, y + 4, 0xFFFFD76B);
			return;
		}
		// the sign is covered: a dark backdrop and the search panel
		g.fillGradient(0, 0, s.width, s.height, 0xF0050810, 0xF4030508);
		int[] p = panel(s);
		GlassKit.sheet(g, p[0], p[1], p[2], p[3], Math.max(5, cfg.cornerRadius + 2));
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
		String cleaned = input.replaceAll("[^0-9., +*/a-zA-Z()×÷%^_-]", "");
		return cleaned.substring(0, Math.min(40, cleaned.length()));
	}

	private static void confirmNumber(SignHelper.Access sign) {
		Double value = bazaarQuantity ? quantity(query, quantityLimit) : SignHelper.Calc.eval(query);
		if (value != null && !(value <= 0.0) && !(value >= 9.223372E18F)) {
			sign.skyglass$setFirst(!bazaarQuantity && !SignHelper.Calc.hasMaths(query) && !query.contains(",") ? query.strip() : SignHelper.Calc.plain(value));
			MarketOverlay.expectFollowUp(returnMarket);
			sign.skyglass$done();
		}
	}

	private static int[] numberPanel(Screen screen) {
		int width = Math.min(320, screen.width - 20);
		return new int[]{(screen.width - width) / 2, (screen.height - numberButtonY() - 32) / 2, width};
	}

	private static void renderNumber(Screen screen, GuiGraphicsExtractor g, Font font, int mx, int my) {
		int[] box = numberPanel(screen);
		int x = box[0];
		int y = box[1];
		int w = box[2];
		GlassKit.sheet(g, x, y, w, numberButtonY() + 32, GlassConfig.get().cornerRadius);
		Glass.text(g, font, numberTitle, x + 12, y + 11, -1);
		Glass.pill(g, x + 12, y + 28, w - 24, 22, true, 0.0F);
		String input = query.isEmpty() ? "Enter a value" : font.plainSubstrByWidth(query, w - 40, true);
		Glass.text(g, font, input, x + 20, y + 35, query.isEmpty() ? -6642249 : -1);
		Double result = bazaarQuantity ? quantity(query, quantityLimit) : SignHelper.Calc.eval(query);
		String hint = query.isEmpty()
			? (bazaarQuantity && quantityLimit > 0L ? "Maximum " + SignHelper.Calc.pretty(quantityLimit) : "Examples  3st  ·  2inv  ·  1.5m*5%")
			: (result != null && !(result <= 0.0) && !(result >= 9.223372E18F) ? "= " + SignHelper.Calc.pretty(result) : "Enter a positive number");
		if (bazaarQuantity && !query.isEmpty() && result == null) {
			hint = quantityLimit > 0L ? "Whole number up to " + SignHelper.Calc.pretty(quantityLimit) : "Enter a positive whole number";
		}

		Glass.text(g, font, Glass.ellipsize(font, hint, w - 24), x + 12, y + 57, -4732966);
		if (bazaarQuantity) {
			long[] values = quantityOptions();
			int cell = (w - 24) / values.length;

			for (int i = 0; i < values.length; i++) {
				int px = x + 12 + cell * i;
				String label = i == 3 ? "Max" : SignHelper.Calc.pretty(values[i]);
				Glass.button(g, font, px, y + 74, cell - 3, 20, label, false, Glass.inside(mx, my, px, y + 74, cell - 3, 20) ? 1.0F : 0.0F);
			}
		}

		int btn = y + numberButtonY();
		if (bazaarQuantity) {
			Glass.text(g, font, Glass.ellipsize(font, "Right-click a preset to save", w - 91), x + 12, btn + 6, -4732966);
		}

		Glass.button(g, font, x + w - 78, btn, 66, 20, "Continue", true, Glass.inside(mx, my, x + w - 78, btn, 66, 20) ? 1.0F : 0.0F);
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
			return q.matches(".*[0-9].*") && q.matches(".*([+*/x()×÷%^a-zA-Z-]|[0-9.]\\s*[kmbKMB]).*");
		}

		static Double eval(String q) {
			if (q != null && !q.isBlank() && q.length() <= 256) {
				try {
					SignHelper.Calc c = new SignHelper.Calc(q.replace('×', '*').replace('÷', '/').replace(",", "").replace(" ", "").toLowerCase(Locale.ROOT));
					double v = c.sum();
					return c.i == c.s.length() && Math.abs(v) < 9.223372E18F ? v : null;
				} catch (RuntimeException var4) {
					return null;
				}
			} else {
				return null;
			}
		}

		private double sum() {
			double v = this.product();

			while (this.i < this.s.length() && (this.s.charAt(this.i) == '+' || this.s.charAt(this.i) == '-')) {
				char op = this.s.charAt(this.i++);
				double r = this.product();
				v = op == '+' ? v + r : v - r;
			}

			return v;
		}

		private double product() {
			double v = this.unit();

			while (this.i < this.s.length() && (this.s.charAt(this.i) == '*' || this.s.charAt(this.i) == 'x' || this.s.charAt(this.i) == '/')) {
				char op = this.s.charAt(this.i++);
				double r = this.unit();
				v = op == '/' ? v / r : v * r;
			}

			return v;
		}

		private double unit() {
			if (this.i < this.s.length() && this.s.charAt(this.i) == '-') {
				this.i++;
				return -this.unit();
			} else {
				int functionStart = this.i;

				while (this.i < this.s.length() && Character.isLetter(this.s.charAt(this.i))) {
					this.i++;
				}

				String function = this.s.substring(functionStart, this.i);
				double v;
				if (this.i < this.s.length() && this.s.charAt(this.i) == '(') {
					this.i++;
					double argument = this.sum();
					if (!Double.isFinite(argument)) {
						throw new IllegalArgumentException();
					}
					v = switch (function) {
						case "" -> argument;
						case "ceil" -> Math.ceil(argument);
						case "floor" -> Math.floor(argument);
						case "round" -> Math.copySign(Math.floor(Math.abs(argument) + 0.5), argument);
						case "abs" -> Math.abs(argument);
						default -> throw new IllegalArgumentException();
					};
					if (this.i >= this.s.length() || this.s.charAt(this.i) != ')') {
						throw new IllegalArgumentException();
					}

					this.i++;
				} else {
					if (!function.isEmpty()) {
						throw new IllegalArgumentException();
					}

					int start = this.i;

					while (this.i < this.s.length() && (Character.isDigit(this.s.charAt(this.i)) || this.s.charAt(this.i) == '.')) {
						this.i++;
					}

					if (start == this.i) {
						throw new IllegalArgumentException();
					}

					v = Double.parseDouble(this.s.substring(start, this.i));
				}

				if (this.i < this.s.length()) {
					switch (this.s.charAt(this.i)) {
						case '%':
							v /= 100.0;
							this.i++;
							break;
						case 'b':
							v *= 1.0E9;
							this.i++;
							break;
						case 'i':
							if (!this.s.startsWith("inv", this.i)) {
								throw new IllegalArgumentException();
							}

							v *= 2304.0;
							this.i += 3;
							break;
						case 'k':
							v *= 1000.0;
							this.i++;
							break;
						case 'm':
							v *= 1000000.0;
							this.i++;
							break;
						case 's':
							if (!this.s.startsWith("st", this.i)) {
								throw new IllegalArgumentException();
							}

							v *= 64.0;
							this.i += 2;
							break;
						case 't':
							v *= 1.0E12;
							this.i++;
					}
				}

				if (this.i < this.s.length() && this.s.charAt(this.i) == '^') {
					this.i++;
					v = Math.pow(v, this.unit());
				}

				if (!Double.isFinite(v)) {
					throw new IllegalArgumentException();
				} else {
					return v;
				}
			}
		}

		static String plain(double v) {
			return Math.abs(v - Math.rint(v)) < 1.0E-6
				? String.valueOf((long)Math.rint(v))
				: String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
		}

		static String pretty(double v) {
			return Math.abs(v - Math.rint(v)) < 1.0E-6 ? String.format(Locale.ROOT, "%,d", (long)Math.rint(v)) : String.format(Locale.ROOT, "%,.2f", v);
		}
	}

	private static boolean bazaarQuantity;

	private static long quantityLimit;

	private static String numberInput(String input) {
		String word = input.strip().toLowerCase(Locale.ROOT);
		return bazaarQuantity && quantityLimit > 0L && !word.isEmpty() && "max".startsWith(word) ? word : boundedNumberInput(input);
	}

	public static Double quantity(String input, long limit) {
		Double value = input.strip().equalsIgnoreCase("max") && limit > 0L ? (double)limit : SignHelper.Calc.eval(input);
		return value == null || !(value > 0.0) || !(value <= 2.147483647E9) || value != Math.rint(value) || limit > 0L && !(value <= limit) ? null : value;
	}

	private static long[] quantityOptions() {
		GlassConfig c = GlassConfig.get();
		long bound = quantityLimit > 0L ? quantityLimit : 2147483647L;
		long first = Math.clamp((long)c.bazaarQuantity1, 1L, bound);
		long second = Math.clamp((long)c.bazaarQuantity2, 1L, bound);
		long third = Math.clamp((long)c.bazaarQuantity3, 1L, bound);
		return quantityLimit > 0L ? new long[]{first, second, third, quantityLimit} : new long[]{first, second, third};
	}

	private static void saveQuantity(int index) {
		Double amount = quantity(query, quantityLimit);
		if (amount != null && !(amount > 100000.0)) {
			GlassConfig cfg = GlassConfig.get();
			switch (index) {
				case 0:
					cfg.bazaarQuantity1 = amount.intValue();
					break;
				case 1:
					cfg.bazaarQuantity2 = amount.intValue();
					break;
				case 2:
					cfg.bazaarQuantity3 = amount.intValue();
			}

			GlassConfig.save();
		}
	}

	private static int numberButtonY() {
		return bazaarQuantity ? 102 : 74;
	}
}
