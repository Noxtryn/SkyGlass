package dev.skyglass.overlay;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.gui.LuckShow;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;

import dev.skyglass.board.BoardParser;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.ItemValue;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Trading helpers (5.2, phase 10 of {@code docs/PHASES-5X.md}) - one switch for all of them, and off by itself on an Ironman profile, where
 * there is no market. The menus' words are the ones in the owner's recorded menus:
 * <ul>
 * <li><b>Create BIN Auction</b>: when you put an item in, its lowest BIN minus one coin goes to the clipboard (paste it into the price).</li>
 * <li><b>A Bazaar product</b> ("Emerald ➜ Enchanted Emerald"): "Buy Instantly" says how many your purse buys and what a buy order would
 * cost instead, "Sell Instantly" what a sell offer would bring instead - from the menu's own "Top Orders" / "Top Offers".</li>
 * <li><b>A trade</b>: what each side is worth, beside the names in the menu's title.</li>
 * <li><b>Your key over an item</b> (none until you pick one): it is looked up in the Bazaar, or else in the Auction House.</li>
 * </ul>
 */
public final class MarketHelpers {
	private MarketHelpers() {
	}

	private static final Pattern PER_UNIT = Pattern.compile("^Price per unit: ([\\d,.]+) coins$");
	private static final Pattern ORDER = Pattern.compile("^- ([\\d,.]+) coins each \\|");
	private static final Pattern COINS = Pattern.compile("^([\\d,.]+[kKmMbB]?) [Cc]oins$");

	/** Whether the helpers work: their switch, and never on an Ironman profile. */
	public static boolean on() {
		GlassConfig c = GlassConfig.get();
		return c.tradingHelpers && !c.ironman();
	}

	// ------------------------------------------------------------------------------------------------ the game's words (tested)

	/** "Price per unit: 1,292.9 coins" in a lore - the price; -1 when none. */
	static double perUnit(List<String> lore) {
		for (String l : lore) {
			Matcher m = PER_UNIT.matcher(l.strip());
			if (m.matches()) return number(m.group(1));
		}
		return -1;
	}

	/** The first line of "Top Orders" / "Top Offers" ("- 1,050.0 coins each | 63,001x in 1 order") - its price; -1 when none. */
	static double first(List<String> lore) {
		for (String l : lore) {
			Matcher m = ORDER.matcher(l.strip());
			if (m.find()) return number(m.group(1));
		}
		return -1;
	}

	/** A stack of coins in a trade ("1.2M coins", "250,000 Coins") - the coins; -1 for anything else. */
	static double coins(String name) {
		Matcher m = COINS.matcher(name.strip());
		if (!m.matches()) return -1;
		String v = m.group(1).replace(",", "");
		char u = Character.toLowerCase(v.charAt(v.length() - 1));
		double mul = u == 'k' ? 1e3 : u == 'm' ? 1e6 : u == 'b' ? 1e9 : 1;
		if (mul > 1) v = v.substring(0, v.length() - 1);
		return number(v) * mul;
	}

	/** The price to paste for a BIN auction of {@code count}: lowest BIN times count, minus one coin; -1 when not known. */
	static long underbid(double lowestBin, int count) {
		double total = lowestBin * Math.max(1, count);
		return Double.isFinite(total) && total > 0.0 && total < 9.223372E18F ? Math.max(1L, Math.round(total) - 1L) : -1L;
	}

	/** The command that looks an item up: "bz <name>" when the Bazaar sells it, else "ahs <name>". */
	static String searchCommand(String name, boolean bazaar) {
		return (bazaar ? "bz " : "ahs ") + name.strip();
	}

	/** "+23.1%" / "-18.8%" - how much {@code b} lies over {@code a}. */
	static String pct(double a, double b) {
		double p = (b - a) / a * 100;
		return (p >= 0 ? "+" : "") + String.format(Locale.ROOT, "%.1f%%", p);
	}

	private static double number(String s) {
		double v = BoardParser.number(s);
		return Double.isNaN(v) ? -1 : v;
	}

	// ------------------------------------------------------------------------------------------------ in the game

	private static Screen binScreen;
	private static ItemStack binItem;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BazaarOrders::tick);
		ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
			if (mc.gui.screen() instanceof AbstractContainerScreen<?> cs && on() && binCreation(cs)) {
				if (cs != binScreen) {
					binScreen = cs;
					binItem = null;
				}

				ItemStack listed = cs.getMenu().getSlot(13).getItem();
				if (listed.isEmpty()) {
					binItem = null;
				} else if (binItem == null || !ItemStack.matches(listed, binItem)) {
					Double bin = listedBin(listed);
					long price = underbid(bin == null ? -1.0 : bin, listed.getCount());
					if (price > 0L) {
						binItem = listed.copy();
						mc.keyboardHandler.setClipboard(String.valueOf(price));
						LuckShow.say("Lowest BIN - 1 copied: " + String.format(Locale.ROOT, "%,d", price), 16766827);
					}
				}
			} else {
				binScreen = null;
				binItem = null;
			}
		});
		ItemTooltipCallback.EVENT.register((ItemTooltipCallback)(stack, ctx, flag, lines) -> {
			if (on()) {
				String name = Rx.noCodes(stack.getHoverName().getString()).strip();
				BazaarOrders.tooltip(stack, lines);
				if (Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> cs && binCreation(cs) && stack == cs.getMenu().getSlot(13).getItem()) {
					Double bin = listedBin(stack);
					if (bin != null) {
						lines.add(Component.literal("Fresh lowest BIN · " + Prices.fmt(bin) + " each").withStyle(ChatFormatting.GOLD));
					}
				}

				boolean buy = name.equals("Buy Instantly");
				boolean sell = name.equals("Sell Instantly");
				if (buy || sell) {
					try {
						bazaarLines(stack, buy, lines);
					} catch (RuntimeException var8) {
						DebugLog.error("overlay.MarketHelpers", var8);
					}
				}
			}
		});
	}

	private static void bazaarLines(ItemStack stack, boolean buy, List<Component> lines) {
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> cs) || !cs.getTitle().getString().contains("➜")) return;
		double unit = perUnit(ItemUtil.lore(stack));
		if (unit <= 0) return;
		double orders = -1, offers = -1;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container instanceof Inventory || !slot.hasItem()) continue;
			String n = Rx.noCodes(slot.getItem().getHoverName().getString()).strip();
			if (n.equals("Create Buy Order")) orders = first(ItemUtil.lore(slot.getItem()));
			else if (n.equals("Create Sell Offer")) offers = first(ItemUtil.lore(slot.getItem()));
		}
		if (buy) {
			BoardState st = BoardReader.state();
			BoardState.Entry purse = st == null ? null : st.stats.get(BoardState.Stat.PURSE);
			double coins = purse == null ? Double.NaN : BoardParser.number(purse.value());
			if (!Double.isNaN(coins)) {
				long n = (long) Math.floor(coins / unit);
				lines.add(Component.literal("Your purse buys: " + (n > 0 ? String.format(Locale.ROOT, "%,d", n) : "none")).withStyle(ChatFormatting.GOLD));
			}
			if (orders > 0) {
				double at = orders + 0.1;
				lines.add(Component.literal("A buy order instead: " + String.format(Locale.ROOT, "%,.1f", at) + " each (" + pct(unit, at) + ")").withStyle(ChatFormatting.GRAY));
			}
		} else if (offers > 0) {
			double at = offers - 0.1;
			lines.add(Component.literal("A sell offer instead: " + String.format(Locale.ROOT, "%,.1f", at) + " each (" + pct(unit, at) + ")").withStyle(ChatFormatting.GRAY));
		}
	}

	// ------------------------------------------------------------------------------------------------ trade value

	private static Screen tradeScreen;
	private static int tradeState = Integer.MIN_VALUE;
	private static double mine, theirs;

	/**
	 * Over a trade's title ("You          Name"): what each side is worth, after its name. Your side is the left four columns of the
	 * top four rows, theirs the right four; coins count as coins. Worked out once per change of the menu.
	 */
	public static void tradeLabels(Screen screen, GuiGraphicsExtractor g, int titleX, int titleY, int width) {
		if (!on() || !(screen instanceof AbstractContainerScreen<?> cs)) return;
		String title = screen.getTitle().getString();
		if (!title.startsWith("You ")) return;
		int st = cs.getMenu().getStateId();
		if (screen != tradeScreen || st != tradeState) {
			tradeScreen = screen;
			tradeState = st;
			mine = theirs = 0;
			List<Slot> slots = cs.getMenu().slots;
			for (int i = 0; i < Math.min(36, slots.size()); i++) {
				Slot s = slots.get(i);
				if (s.container instanceof Inventory || !s.hasItem()) continue;
				int col = i % 9;
				if (col == 4 || i / 9 > 3) continue;
				ItemStack it = s.getItem();
				double c = coins(Rx.noCodes(it.getHoverName().getString()));
				double v = c >= 0 ? c : ItemValue.stack(it);
				if (col < 4) mine += v;
				else theirs += v;
			}
		}
		Font font = Minecraft.getInstance().font;
		int other = 3;
		while (other < title.length() && title.charAt(other) == ' ') other++;
		String a = "≈ " + Prices.fmt(mine), b = "≈ " + Prices.fmt(theirs);
		g.text(font, a, titleX + font.width("You") + 5, titleY, 0xFFFFD76B, false);
		if (other < title.length()) {
			int x = titleX + font.width(title) + 5;
			if (x + font.width(b) > width - 6) x = width - 6 - font.width(b);
			g.text(font, b, x, titleY, 0xFFFFD76B, false);
		}
	}

	// ------------------------------------------------------------------------------------------------ the search key

	private static long keyAt;

	/** Your key over an item in a menu: one /bz or /ahs for it. True when it was used. */
	public static boolean key(Screen screen, int key, Slot hovered) {
		Integer bind = GlassConfig.get().keybinds.get("@marketSearch");
		if (bind == null || bind < 0 || key != bind || hovered == null || !hovered.hasItem() || !on()) return false;
		long now = System.currentTimeMillis();
		boolean fresh = now - keyAt > 600;
		keyAt = now;
		if (!fresh) return true;
		ItemStack s = hovered.getItem();
		String id = SbKey.idOf(s);
		String name = id.isEmpty() ? null : Prices.names().get(id);
		if (name == null) name = Rx.noCodes(s.getHoverName().getString()).strip();
		name = Rx.noCodes(name).strip();
		if (name.isEmpty()) return true;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getConnection() == null) return true;
		String cmd = searchCommand(name, !id.isEmpty() && Prices.bazaar(id) != null);
		mc.player.connection.sendCommand(cmd);
		dev.skyglass.gui.LuckShow.say("/" + cmd, 0xFFD76B);
		return true;
	}

	private static boolean binCreation(AbstractContainerScreen<?> screen) {
		return screen.getMenu().slots.size() > 13 && Rx.noCodes(screen.getTitle().getString()).strip().equals("Create BIN Auction");
	}

	private static Double listedBin(ItemStack stack) {
		SbKey key = SbKey.of(stack);
		if (key != null && key.auction() != null) {
			Double price = Prices.freshBin(key.auction());
			return price != null && Double.isFinite(price) && price > 0.0 ? price : null;
		} else {
			return null;
		}
	}
}
