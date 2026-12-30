package dev.skyglass.overlay;
import dev.skyglass.data.ItemValue;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.ItemStack;

/**
 * The Auction House and the Bazaar as glass (4.8, reworked 4.11). The server's slots stay where they are and every click is the real
 * slot's click - nothing is clicked by itself. What 4.11 adds:
 * <ul>
 * <li>under every offer the price it is listed at, green when it lies clearly under the lowest BIN SkyGlass knows, red when clearly over;</li>
 * <li>beside the market a card for the offer under the mouse: its price against lowest BIN, the Bazaar and the NPC (on Ironman only
 * what your price settings allow);</li>
 * <li>your inventory below the market in every market menu (its switch in the head is remembered);</li>
 * <li>all cells go to the game as one element, and what a slot shows is worked out once per stack, not per frame.</li>
 * </ul>
 */
public final class MarketOverlay extends Overlay {
	private static final Pattern AH = Pattern.compile(
			"(?:co-op )?auction house|auctions? browser(?: .*)?|auctions?: .+|(?:manage|your|co-op) auctions|your bids"
			+ "|(?:bin )?auction view|view auction|(?:create|confirm|cancel) (?:bin )?auction"
			+ "|auction (?:creation|settings|duration|stats)|bid history|confirm bid|confirm bin purchase");
	private static final Pattern BAZAAR = Pattern.compile(
			"bazaar(?:\\s*[➜→»➔>]\\s*.+|: .+)?|bazaar search(?: .*)?|(?:your |co-op )?bazaar orders"
			+ "|manage bazaar orders|(?:create|confirm|cancel) (?:a )?(?:buy order|sell offer)"
			+ "|(?:buy|sell) instantly|confirm instant (?:buy|sell)|sell (?:inventory|sacks)(?: now)?"
			+ "|how many do you want\\?|how much do you want to pay\\?|how many are you selling\\?"
			+ "|at what price are you selling\\?|instasell ignore list|order options"
			+ "|.{1,76}\\s+[➜→»➔>]\\s+(?:graphs|instant(?: buy| sell)?)");
	private static final Pattern FOLLOW_UP = Pattern.compile(
			"confirm(?:ation| .{1,85}|[!?])?|are you sure\\??|(?:manage|edit|cancel) (?:order|offer|listing)|manage orders"
			+ "|(?:select|choose|set|buy|sell) (?:an? )?(?:item|amount|quantity|price|duration)"
			+ "|how many(?: do you want to (?:buy|sell))?\\??|.{1,55}\\s+[➜→»➔>]\\s+.{1,65}");
	private static Object transitionConnection;
	private static String transitionMarket;
	private static long transitionUntil;
	private static Object categoryConnection;
	private static boolean accessoriesSelected;
	private static boolean transitionAccessories;
	private static final int QUIET = 0xC9D3E3;
	private final boolean bazaar;
	/** A menu where you put an item up: the inventory is always there. */
	private final boolean creation;
	private final String rawTitle;
	private String title;
	private int titleFor = -1;
	private boolean showInventory;
	// what a slot shows, worked out when its stack changes
	private final ItemStack[] seen = new ItemStack[54];
	private final int[] icons = new int[54];
	private final boolean[] filler = new boolean[54];
	private final String[] caption = new String[54];
	private final int[] captionWidth = new int[54];
	private final int[] captionColor = new int[54];
	private final boolean[] chosen = new boolean[54];
	private final int[] answers = new int[54];
	/** Something a slot shows changed: the dialog is looked for again. */
	private boolean changed = true;
	private int yesSlot = -1, noSlot = -1, subjectSlot = -1;
	private final List<String> dialogLines = new ArrayList<>();
	/** Product names of the Bazaar in small letters -> id (made once, for your orders). */
	private static java.util.Map<String, String> productIds;
	private static int productNames = -1;
	// the card beside the market, for the offer under the mouse
	private record Line(String left, String right, int color) {
	}

	private ItemStack detailFor;
	private List<Line> detail = List.of();
	private List<Line> fitted = List.of();
	private int detailWidth;

	private List<Line> fitDetail(int room, boolean compact) {
		List<Line> result = new ArrayList<>();
		for (Line line : detail) {
			int price = font.width(line.right());
			int space = compact || price == 0 ? room : room - price - 5;
			int limit = (int) (space / 0.65f);
			String label = line.left();
			if (compact && font.width(label) > limit) {
				int split = font.plainSubstrByWidth(label, limit).lastIndexOf(' ');
				if (split > 0) {
					result.add(new Line(label.substring(0, split), "", line.color()));
					label = label.substring(split + 1);
				}
			}
			result.add(new Line(Glass.ellipsize(font, label, limit), line.right(), line.color()));
		}
		return result;
	}

	static boolean hypixel(String address) {
		if (address == null) return false;
		String host = address.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "").replaceFirst("\\.$", "");
		return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
	}

	public static String pendingMarket() {
		var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
		return connection != null && connection == transitionConnection
				&& System.currentTimeMillis() <= transitionUntil ? transitionMarket : null;
	}

	String marketName() {
		return bazaar ? "Bazaar" : "Auction House";
	}

	static String detect(String title) {
		String name = title.strip().toLowerCase(Locale.ROOT);
		String previous = pendingMarket();
		transitionMarket = null;
		if (AH.matcher(name).matches()) return "Auction House";
		if (BAZAAR.matcher(name).matches()) return "Bazaar";
		if (previous != null && FOLLOW_UP.matcher(name).matches()) return previous;
		return null;
	}

	public static void expectFollowUp(String market) {
		if (market == null) return;
		transitionConnection = net.minecraft.client.Minecraft.getInstance().getConnection();
		transitionMarket = market;
		transitionAccessories = false;
		transitionUntil = System.currentTimeMillis() + 5_000;
	}

	public static boolean pendingAccessorySearch() {
		return "Auction House".equals(pendingMarket()) && transitionAccessories;
	}

	MarketOverlay(ContainerScreen screen, String market) {
		super(screen, null);
		bazaar = market.equals("Bazaar");
		rawTitle = screen.getTitle().getString();
		creation = !bazaar && MarketText.creatingAuction(rawTitle);
		showInventory = creation || GlassConfig.get().marketInventory;
		var connection = mc.getConnection();
		String title = screen.getTitle().getString().strip().toLowerCase(Locale.ROOT);
		if (categoryConnection != connection || title.matches("(?:co-op )?auction house")) {
			categoryConnection = connection;
			accessoriesSelected = false;
		}
		if (!bazaar && title.contains("accessories")) accessoriesSelected = true;
	}

	@Override
	protected void clickLiveSlot(int slot, int button, boolean shift) {
		if (slot < menu.getRowCount() * 9 && (button == 0 || button == 1)) {
			if (!bazaar) {
				for (int index = 0; index < menu.getRowCount() * 9; index++) {
					ItemStack stack = menu.getSlot(index).getItem();
					int icon = category(stack);
					if (icon < 2 || icon > 7) continue;
					if (MarketText.selected(ItemUtil.lore(stack))) accessoriesSelected = icon == 4;
				}
				int clicked = category(menu.getSlot(slot).getItem());
				if (clicked >= 2 && clicked <= 7) accessoriesSelected = clicked == 4;
			}
			expectFollowUp(marketName());
			transitionAccessories = !bazaar && accessoriesSelected;
		}
		super.clickLiveSlot(slot, button, shift);
	}

	private static void icon(GuiGraphicsExtractor graphics, int index, int x, int y, int size) {
		dev.skyglass.settings.App.draw(graphics, dev.skyglass.settings.App.MARKET + index, x, y, size, 0xFFFFFFFF);
	}

	private int category(ItemStack stack) {
		String name = stack.getHoverName().getString().strip().toLowerCase(Locale.ROOT);
		return switch (name) {
			case "weapons" -> bazaar ? -1 : 2;
			case "armor" -> bazaar ? -1 : 3;
			case "accessories" -> bazaar ? -1 : 4;
			case "consumables" -> bazaar ? -1 : 5;
			case "blocks" -> bazaar ? -1 : 6;
			case "tools & misc", "tools & misc." -> bazaar ? -1 : 7;
			case "farming" -> bazaar ? 8 : -1;
			case "mining" -> bazaar ? 9 : -1;
			case "combat" -> bazaar ? 10 : -1;
			case "woods & fishes", "woods and fishes" -> bazaar ? 11 : -1;
			case "oddities" -> bazaar ? 12 : -1;
			case "search", "search items" -> 13;
			case "manage orders", "manage auctions", "your bids", "manage bids" -> 14;
			case "sell inventory now", "sell sacks now" -> 15;
			default -> -1;
		};
	}

	/** What a slot shows: filler or not, a market icon, and for an offer or an order its line (once per stack). */
	private void read(int slot, ItemStack stack) {
		seen[slot] = stack;
		changed = true;
		filler[slot] = ItemUtil.isFiller(stack);
		icons[slot] = filler[slot] ? -1 : category(stack);
		caption[slot] = null;
		chosen[slot] = false;
		answers[slot] = 0;
		if (filler[slot]) return;
		List<String> lore = ItemUtil.lore(stack);
		String name = stack.getHoverName().getString();
		answers[slot] = MarketText.answer(name);
		chosen[slot] = MarketText.selected(lore);
		if (icons[slot] >= 0 || !GlassConfig.get().marketPrices) return;
		String text;
		int color = QUIET;
		MarketText.Order order = bazaar ? MarketText.order(name, lore) : null;
		if (order != null) { // one of your orders: filled, outbid, or how far it is
			MarketText.OrderState state = MarketText.state(order, GlassConfig.get().priceBazaar ? Prices.bazaar(productId(order.product())) : null);
			text = state.word.isEmpty() ? order.percent() + "%" : state.word;
			color = state.color;
		} else {
			MarketText.Price p = MarketText.price(lore);
			if (p == null) return;
			text = (p.kind().tag.isEmpty() ? "" : p.kind().tag + " ") + Prices.fmt(p.coins());
			SbKey key = SbKey.of(stack);
			// a pet below level 100 has no BIN of its own (the list knows level 1 and 100): no verdict on its colour
			if (p.kind() == MarketText.Kind.BIN && GlassConfig.get().priceBin && key != null && key.auctionMax() == null) {
				color = MarketText.dealColor(MarketText.deal(p.coins(), stack.getCount(), Prices.bin(key.auction())));
			}
		}
		caption[slot] = text;
		captionWidth[slot] = font.width(text);
		captionColor[slot] = color;
	}

	/** The id of a Bazaar product by its name, or null. */
	private static String productId(String name) {
		java.util.Map<String, String> names = Prices.names();
		if (productIds == null || productIds.isEmpty() || productNames != names.size()) {
			java.util.Map<String, String> ids = new java.util.HashMap<>();
			for (java.util.Map.Entry<String, String> e : names.entrySet()) {
				if (Prices.bazaar(e.getKey()) != null) ids.put(e.getValue().toLowerCase(Locale.ROOT), e.getKey());
			}
			productIds = ids;
			productNames = names.size();
		}
		return name == null ? null : productIds.get(name.toLowerCase(Locale.ROOT));
	}

	/**
	 * A menu that only asks yes or no (confirm a purchase, a bid, an order): which slot says yes, which no, and what it is about.
	 * Only when there is exactly one of each and little else - any other menu stays the grid.
	 */
	private void findDialog(int count) {
		changed = false;
		yesSlot = noSlot = subjectSlot = -1;
		dialogLines.clear();
		int yes = 0, no = 0, other = 0;
		for (int slot = 0; slot < count; slot++) {
			if (filler[slot]) continue;
			if (answers[slot] > 0) {
				yes++;
				yesSlot = slot;
			} else if (answers[slot] < 0) {
				no++;
				noSlot = slot;
			} else {
				other++;
				if (subjectSlot < 0) subjectSlot = slot;
			}
		}
		if (yes != 1 || no != 1 || other > 3) {
			yesSlot = noSlot = subjectSlot = -1;
			return;
		}
		for (String line : ItemUtil.lore(seen[yesSlot])) { // what you agree to, in the server's own words
			String l = line.strip();
			if (l.isEmpty() || l.toLowerCase(Locale.ROOT).startsWith("click")) continue;
			dialogLines.add(l);
			if (dialogLines.size() >= 4) break;
		}
	}

	/** One big button of the dialog; the click is the real slot's click. */
	private void answerButton(GuiGraphicsExtractor graphics, int slot, int x, int y, int w, int h, int rgb) {
		float over = hovered(x, y, w, h) ? 1f : 0f;
		Glass.begin();
		try {
			Glass.round(graphics, x, y, w, h, 7, Glass.argb(over > 0 ? 0x96 : 0x6C, rgb), Glass.argb(over > 0 ? 0x5A : 0x38, rgb));
			Glass.outline(graphics, x, y, w, h, 7, Glass.argb(0xD8, rgb));
		} finally {
			Glass.end(graphics);
		}
		String label = Glass.ellipsize(font, seen[slot].getHoverName().getString(), w - 10);
		graphics.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, true);
		addHit(x, y, w, h).slot(slot).tip(seen[slot]);
	}

	@Override
	protected boolean premium() {
		return true;
	}

	/** Classic's sheet around it all; in Glassy one clear pane under the head, as in the other overlays. */
	private static void ground(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		OverlayStyle.window(g, x, y, w, h);
		if (!dev.skyglass.gui.Theme.classic()) OverlayStyle.card(g, x, y + OverlayStyle.HEAD, w, h - OverlayStyle.HEAD, 0, false, 0);
	}

	/** The yes-or-no menu as a dialog: what it is about, what the server says, two large buttons. */
	private void drawDialog(GuiGraphicsExtractor graphics, int count) {
		int width = Math.min(280, graphics.guiWidth() - 16);
		int extras = 0;
		for (int slot = 0; slot < count; slot++) if (!filler[slot] && slot != yesSlot && slot != noSlot && slot != subjectSlot) extras++;
		int height = OverlayStyle.HEAD + 40 + dialogLines.size() * 10 + 44 + (extras > 0 ? 22 : 0);
		int x = (graphics.guiWidth() - width) / 2, y = Math.max(2, (graphics.guiHeight() - height) / 2);
		ground(graphics, x, y, width, height);
		if (titleFor != -width) { // the dialog fits its title differently from the grid
			titleFor = -width;
			title = Glass.ellipsize(font, rawTitle, Math.max(20, (width - 114) * 4 / 7));
		}
		drawHead(graphics, x, y, width - 62, ItemStack.EMPTY, title, "");
		icon(graphics, bazaar ? 1 : 0, x + 12, y + 10, 20);
		OverlayStyle.button(graphics, font, x + width - 58, OverlayStyle.controlY(y), 51, OverlayStyle.CONTROL, "Vanilla", false, hovered(x + width - 58, OverlayStyle.controlY(y), 51, OverlayStyle.CONTROL) ? 1f : 0f);
		addHit(x + width - 58, OverlayStyle.controlY(y), 51, OverlayStyle.CONTROL).onClick((button, shift, ctrl) -> {
			if (button == 0) vanilla = true;
		});
		int ty = y + OverlayStyle.HEAD + 6;
		if (subjectSlot >= 0) {
			ItemStack subject = seen[subjectSlot];
			drawStack(graphics, subject, x + 10, ty, 24, true);
			int rarity = Rarity.colorOf(subject);
			graphics.text(font, Glass.ellipsize(font, subject.getHoverName().getString(), width - 52), x + 42, ty + 3,
					Glass.argb(0xFF, rarity >= 0 ? rarity & 0xFFFFFF : 0xFFFFFF), true);
			if (caption[subjectSlot] != null) graphics.text(font, caption[subjectSlot], x + 42, ty + 14, Glass.argb(0xFF, captionColor[subjectSlot]), true);
			addHit(x + 8, ty - 2, width - 16, 28).slot(subjectSlot).tip(subject);
		}
		ty += 34;
		for (String line : dialogLines) {
			graphics.text(font, Glass.ellipsize(font, line, width - 20), x + 10, ty, Glass.argb(0xFF, QUIET), true);
			ty += 10;
		}
		int bw = (width - 30) / 2, by = y + height - 34;
		answerButton(graphics, noSlot, x + 10, by, bw, 24, 0xFF453A);
		answerButton(graphics, yesSlot, x + 20 + bw, by, bw, 24, 0x30D158);
		// whatever else the menu holds stays reachable, small, in the dialog's corner
		int ox = x + 10;
		for (int slot = 0; slot < count; slot++) {
			if (filler[slot] || slot == yesSlot || slot == noSlot || slot == subjectSlot) continue;
			OverlayStyle.slot(graphics, ox, by - 22, 18, 18, hovered(ox, by - 22, 18, 18) ? 1f : 0f);
			drawStack(graphics, seen[slot], ox + 1, by - 21, 16, false);
			addHit(ox, by - 22, 18, 18).slot(slot).tip(seen[slot]);
			ox += 20;
		}
	}

	/** The lines of the card beside the market for one offer; empty when SkyGlass knows nothing to compare with. */
	private List<Line> detailOf(ItemStack stack) {
		GlassConfig cfg = GlassConfig.get();
		List<Line> out = new ArrayList<>();
		SbKey key = SbKey.of(stack); // pets, books, runes and potions are listed under keys of their own
		if (key == null) return out;
		MarketText.Price p = MarketText.price(ItemUtil.lore(stack));
		Double bin = cfg.priceBin ? Prices.bin(key.auction()) : null;
		Double binMax = cfg.priceBin && key.auctionMax() != null ? Prices.bin(key.auctionMax()) : null;
		Double avg = cfg.priceAvg ? Prices.avg(key.auction(), 3) : null;
		double[] bz = cfg.priceBazaar ? Prices.bazaar(key.bazaar()) : null;
		Double npc = Prices.npc(key.id());
		String worthKey = key.auction() != null ? key.auction() : key.bazaar() != null ? key.bazaar() : key.id();
		double worth = p == null && stack.getCount() > 1 ? dev.skyglass.data.ItemValue.unit(worthKey) * stack.getCount() : 0;
		if (p == null && bin == null && avg == null && bz == null && npc == null) return out;
		int rarity = Rarity.colorOf(stack);
		out.add(new Line(stack.getHoverName().getString(), "", rarity >= 0 ? rarity & 0xFFFFFF : 0xFFFFFF));
		if (p != null) {
			out.add(new Line(p.kind().label, Prices.fmt(p.coins()), 0xFFFFFF));
			if (stack.getCount() > 1) out.add(new Line("each", Prices.fmt(p.coins() / stack.getCount()), QUIET));
		}
		if (bin != null && bin > 0) {
			out.add(new Line(key.note().isEmpty() ? "Lowest BIN" : "BIN " + key.note(), Prices.fmt(bin), QUIET));
			if (p != null && p.kind() == MarketText.Kind.BIN && key.auctionMax() == null) {
				Integer d = MarketText.deal(p.coins(), stack.getCount(), bin);
				if (d != null) out.add(new Line(MarketText.dealWords(d), "", MarketText.dealColor(d)));
			}
		}
		if (binMax != null && binMax > 0) out.add(new Line("BIN Lvl 100", Prices.fmt(binMax), QUIET));
		if (avg != null && avg > 0) out.add(new Line("3-day average", Prices.fmt(avg), QUIET));
		if (bz != null && bz.length > 0 && bz[0] > 0) {
			out.add(new Line("Bazaar buy", Prices.fmt(bz[0]), QUIET));
			if (bz.length > 1 && bz[1] > 0) out.add(new Line("Bazaar sell", Prices.fmt(bz[1]), QUIET));
		}
		if (npc != null && npc > 0) out.add(new Line("NPC", Prices.fmt(npc), QUIET));
		if (worth > 0) out.add(new Line("This stack (" + stack.getCount() + ")", Prices.fmt(worth), 0xFFFFFF));
		return out.size() > 1 ? out : List.of();
	}

	/** In a narrow margin, put prices below their labels without moving the market slots. */
	private void drawDetail(GuiGraphicsExtractor graphics, int x, int y, int width) {
		if (detail.isEmpty()) return;
		int px = x + width + 4;
		int w = Math.min(132, graphics.guiWidth() - px - 3);
		if (w < 36) return;
		boolean compact = w < 112;
		int pad = compact ? 4 : 6, room = w - 2 * pad;
		if (detailWidth != w) {
			fitted = fitDetail(room, compact);
			detailWidth = w;
		}
		int h = pad * 2;
		for (Line line : fitted) h += compact && !line.right().isEmpty() ? 19 : 10;
		int top = Math.max(2, Math.min(y + OverlayStyle.HEAD, graphics.guiHeight() - h - 2));
		OverlayStyle.card(graphics, px, top, w, h, 0, false, 0);
		int ty = top + pad;
		for (Line line : fitted) {
			int price = font.width(line.right());
			int space = compact || price == 0 ? room : room - price - 5;
			String label = line.left();
			float scale = Math.min(1f, space / (float) Math.max(1, font.width(label)));
			int color = Glass.argb(0xFF, dev.skyglass.ui.Texts.bright(line.color()));
			Glass.textScaled(graphics, font, label, px + pad, ty, scale, color);
			if (price > 0) {
				if (compact) ty += 9;
				float size = Math.min(1f, room / (float) price);
				Glass.textScaled(graphics, font, line.right(), px + w - pad - price * size, ty, size, 0xFFFFFFFF);
			}
			ty += 10;
		}
	}

	@Override
	public void extract(GuiGraphicsExtractor graphics, int mx, int my) {
		beginFrame(graphics, mx, my);
		int rows = menu.getRowCount();
		int count = Math.min(rows * 9, seen.length);
		for (int slot = 0; slot < count; slot++) {
			ItemStack stack = menu.getSlot(slot).getItem();
			if (seen[slot] != stack) read(slot, stack);
		}
		if (changed) findDialog(count);
		if (yesSlot >= 0) { // a yes-or-no menu: a dialog instead of a grid with two items in it
			drawDialog(graphics, count);
			endFrame(graphics, mx, my);
			return;
		}
		int cell = Math.clamp((graphics.guiHeight() - 60 - (showInventory ? 12 : 0)) / (rows + (showInventory ? 4 : 0)), 14, 30);
		int stride = Math.min(42, (graphics.guiWidth() - 24) / 9);
		int width = inventoryWidth(stride);
		int height = OverlayStyle.HEAD + rows * cell + 7;
		int x = (graphics.guiWidth() - width) / 2;
		int totalHeight = height + (showInventory ? 5 + inventoryHeight(cell) : 0);
		int y = Math.max(2, (graphics.guiHeight() - totalHeight) / 2);
		ground(graphics, x, y, width, height);
		if (titleFor != width) { // fitted once per width, not per frame
			titleFor = width;
			title = Glass.ellipsize(font, rawTitle, Math.max(20, (width - 180) * 4 / 7));
		}
		drawHead(graphics, x, y, width - 128, ItemStack.EMPTY, title, "");
		icon(graphics, bazaar ? 1 : 0, x + 12, y + 10, 20);
		OverlayStyle.button(graphics, font, x + width - 58, OverlayStyle.controlY(y), 51, OverlayStyle.CONTROL, "Vanilla", false,
				hovered(x + width - 58, OverlayStyle.controlY(y), 51, OverlayStyle.CONTROL) ? 1f : 0f);
		addHit(x + width - 58, OverlayStyle.controlY(y), 51, OverlayStyle.CONTROL).onClick((button, shift, ctrl) -> {
			if (button == 0) vanilla = true;
		});
		int buttonX = x + width - 124;
		OverlayStyle.button(graphics, font, buttonX, OverlayStyle.controlY(y), 60, OverlayStyle.CONTROL, creation ? "Select item" : "Inventory", showInventory,
				hovered(buttonX, OverlayStyle.controlY(y), 60, OverlayStyle.CONTROL) ? 1f : 0f);
		addHit(buttonX, OverlayStyle.controlY(y), 60, OverlayStyle.CONTROL).onClick((button, shift, ctrl) -> {
			if (button != 0) return;
			showInventory = !showInventory;
			if (!creation) { // remembered for the next market menu
				GlassConfig.get().marketInventory = showInventory;
				GlassConfig.save();
			}
		});

		int hover = -1;
		// every cell as one element for the game, then what lies on them
		Glass.begin();
		try {
			for (int slot = 0; slot < count; slot++) {
				if (filler[slot]) continue;
				int sx = x + 4 + slot % 9 * stride;
				int sy = y + OverlayStyle.HEAD + 4 + slot / 9 * cell;
				boolean over = hovered(sx, sy, stride - 2, cell - 2);
				if (over) hover = slot;
				OverlayStyle.slot(graphics, sx, sy, stride - 2, cell - 2, over ? 1f : 0f);
				// the chosen category or sort order: a ring in the accent colour
				if (chosen[slot]) Glass.outline(graphics, sx, sy, stride - 2, cell - 2, 3, Glass.argb(0xE0, GlassConfig.get().accent));
			}
		} finally {
			Glass.end(graphics);
		}
		boolean captions = cell >= 19;
		for (int slot = 0; slot < count; slot++) {
			if (filler[slot]) continue;
			ItemStack stack = seen[slot];
			int sx = x + 4 + slot % 9 * stride;
			int sy = y + OverlayStyle.HEAD + 4 + slot / 9 * cell;
			String text = captions ? caption[slot] : null;
			int size = Math.min(stride - 4, cell - 4 - (text != null ? 6 : 0));
			int ix = sx + (stride - 2 - size) / 2;
			if (icons[slot] >= 0) icon(graphics, icons[slot], ix, sy + 1, size);
			else drawStack(graphics, stack, ix, sy + 1, size, false);
			if (text != null) {
				float scale = Math.min(0.75f, (stride - 4f) / Math.max(1, captionWidth[slot]));
				graphics.pose().pushMatrix();
				graphics.pose().translate(sx + (stride - 2 - captionWidth[slot] * scale) / 2f, sy + cell - 3 - 8 * scale);
				graphics.pose().scale(scale, scale);
				graphics.text(font, text, 0, 0, Glass.argb(0xFF, captionColor[slot]), true);
				graphics.pose().popMatrix();
			}
			addHit(sx, sy, stride - 2, cell - 2).slot(slot).tip(stack);
		}
		if (showInventory) drawInventoryCard(graphics, x, y + height + 5, cell, stride, new String[0]);
		ItemStack under = hover >= 0 && icons[hover] < 0 ? seen[hover] : null;
		if (under == null && showInventory) { // an item of your own under the mouse: what it is worth
			Hit h = hitAt(mx, my);
			if (h != null && h.slot >= count && h.slot < menu.slots.size()) {
				ItemStack own = menu.getSlot(h.slot).getItem();
				if (!own.isEmpty()) under = own;
			}
		}
		if (under == null && creation) { // putting an item up: the card stays on it, so its lowest BIN is in view while you set the price
			for (int slot = 0; slot < count && under == null; slot++) {
				if (!filler[slot] && icons[slot] < 0 && answers[slot] == 0 && SbKey.idOf(seen[slot]) != null) under = seen[slot];
			}
		}
		if (under != detailFor) {
			detailFor = under;
			detailWidth = 0;
			detail = under == null || !GlassConfig.get().marketPrices ? List.of() : detailOf(under);
		}
		drawDetail(graphics, x, y, width);
		endFrame(graphics, mx, my);
	}

	public static boolean namedMarket(String title) {
		String name = title.strip().toLowerCase(Locale.ROOT);
		return AH.matcher(name).matches() || BAZAAR.matcher(name).matches();
	}
}
