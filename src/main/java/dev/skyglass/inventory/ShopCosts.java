package dev.skyglass.inventory;
import java.util.HashMap;

import dev.skyglass.board.BoardParser;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.planner.Stock;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * NPC shops (6.12.2026, docs/PHASES-53.md phase 1 - SkyHanni's idea, SkyGlass's own code): an offer you can pay for right now gets a
 * green frame, and its tooltip says what you have of each cost - for Ironman, where everything has to come from your own stock. Read
 * from the offer's lore as the owner's recorded shops show it: "Cost" or "Costs", then a line per cost ("Agatha's Coupon x40", "50,000
 * Coins", "2,500 Bits", "50 Sun Gecko Essence"), then an empty line. What you have: items in your inventory and sacks, coins in your
 * purse, bits from the scoreboard (or the Booster Cookie menu's "Bits Purse"), essence from the shop's own "Your ... Essence: 28",
 * copper (SkyMart, phase 2) from the Garden's scoreboard.
 */
public final class ShopCosts {
	private ShopCosts() {
	}

	enum Kind { COINS, BITS, COPPER, ESSENCE, ITEM }

	/** One cost of an offer: what (an item's name, an essence), how many, what kind. */
	record Cost(Kind kind, String what, long amount) {
	}

	private static final Pattern COINS = Pattern.compile("^([\\d,]+) Coins?$");
	private static final Pattern BITS = Pattern.compile("^([\\d,]+) Bits$");
	/** SkyMart (recorded 6.12.2026, phase 2): "250 Copper" - what you have stands on the Garden's scoreboard. */
	private static final Pattern COPPER = Pattern.compile("^([\\d,]+) Copper$");
	private static final Pattern ESSENCE = Pattern.compile("^([\\d,]+) (.+ Essence)$");
	private static final Pattern ITEM_X = Pattern.compile("^(.+?) x([\\d,]+)$");
	private static final Pattern YOUR = Pattern.compile("^Your (.+ Essence): ([\\d,]+)$");
	private static final Pattern BITS_PURSE = Pattern.compile("^Bits Purse: ([\\d,]+)$");
	/** The words under the costs that make an offer one you buy (and not, say, a perk that costs powder). */
	private static final Pattern BUY = Pattern.compile("^Click to (?:trade|purchase|buy|unlock)!?$");

	/** The costs in an offer's lore: the lines under "Cost" / "Costs" up to the next empty line; empty when it has none. */
	static List<Cost> costs(List<String> lore) {
		List<Cost> out = new ArrayList<>();
		int i = 0;
		while (i < lore.size() && !isHead(lore.get(i))) i++;
		for (i++; i < lore.size(); i++) {
			String l = Rx.noCodes(lore.get(i)).strip();
			if (l.isEmpty()) break;
			Matcher m;
			if ((m = COINS.matcher(l)).matches()) out.add(new Cost(Kind.COINS, "Coins", num(m.group(1))));
			else if ((m = BITS.matcher(l)).matches()) out.add(new Cost(Kind.BITS, "Bits", num(m.group(1))));
			else if ((m = COPPER.matcher(l)).matches()) out.add(new Cost(Kind.COPPER, "Copper", num(m.group(1))));
			else if ((m = ESSENCE.matcher(l)).matches()) out.add(new Cost(Kind.ESSENCE, m.group(2), num(m.group(1))));
			else if ((m = ITEM_X.matcher(l)).matches()) out.add(new Cost(Kind.ITEM, m.group(1).strip(), num(m.group(2))));
			else out.add(new Cost(Kind.ITEM, l, 1));
		}
		return out;
	}

	private static boolean isHead(String line) {
		String l = Rx.noCodes(line).strip();
		return l.equals("Cost") || l.equals("Costs") || l.equals("Cost:") || l.equals("Costs:");
	}

	private static long num(String s) {
		try {
			return Long.parseLong(s.replace(",", ""));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** Whether this is an offer you buy: its costs and "Click to trade!" (or purchase, unlock), or it stands in a shop. */
	static boolean offer(List<String> lore, String title) {
		if (title != null && title.toLowerCase(Locale.ROOT).contains("shop")) return true;
		for (String l : lore) if (BUY.matcher(Rx.noCodes(l).strip()).matches()) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ what you have

	/** The last "Bits Purse" a Booster Cookie menu showed (the scoreboard's Bits line wins when it has one). */
	private static long bitsPurse = -1;
	/** Essence by type, as the open shop says it ("Your Sun Gecko Essence: 28"); read again for each menu. */
	private static final java.util.HashMap<String, Long> essence = new java.util.HashMap<>();
	private static Screen essenceOf;
	private static long essenceAt;

	/** How many you have of a cost, or -1 when SkyGlass does not know. */
	static long have(Cost c) {
		return switch (c.kind()) {
			case COINS -> board(BoardState.Stat.PURSE);
			case BITS -> {
				long b = board(BoardState.Stat.BITS);
				yield b >= 0 ? b : bitsPurse;
			}
			case COPPER -> board(BoardState.Stat.COPPER);
			case ESSENCE -> essence.getOrDefault(c.what().toLowerCase(Locale.ROOT), -1L);
			case ITEM -> {
				String id = Stock.idOfName(c.what());
				if (id == null) yield -1;
				Long sacks = Stock.inSacks(id);
				yield Stock.inInventory(id) + (sacks == null ? 0 : sacks);
			}
		};
	}

	private static long board(BoardState.Stat s) {
		BoardState st = BoardReader.state();
		BoardState.Entry e = st == null ? null : st.stats.get(s);
		double v = e == null ? Double.NaN : BoardParser.number(e.value());
		return Double.isNaN(v) ? -1 : (long) v;
	}

	/** The menu's own numbers: the essence a shop says you have, the bits the Booster Cookie menu shows. */
	private static void readMenu(Screen screen) {
		long now = System.currentTimeMillis();
		if (screen == essenceOf && now - essenceAt < 1000) return; // read again each second: a purchase changes what you have
		essenceOf = screen;
		essenceAt = now;
		essence.clear();
		if (!(screen instanceof AbstractContainerScreen<?> s)) return;
		for (Slot slot : s.getMenu().slots) {
			if (!slot.hasItem()) continue;
			for (String l : ItemUtil.lore(slot.getItem())) {
				String p = Rx.noCodes(l).strip();
				Matcher m = YOUR.matcher(p);
				if (m.matches()) essence.put(m.group(1).toLowerCase(Locale.ROOT), num(m.group(2)));
				m = BITS_PURSE.matcher(p);
				if (m.matches()) bitsPurse = num(m.group(1));
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ per stack

	/** Per offer stack: its costs (read once). */
	private static final Map<ItemStack, List<Cost>> COSTS = new WeakHashMap<>();

	private static List<Cost> costsOf(ItemStack s, String title) {
		return COSTS.computeIfAbsent(s, k -> {
			List<String> lore = ItemUtil.lore(k);
			return offer(lore, title) ? costs(lore) : List.of();
		});
	}

	/** Whether every cost is there: true, false, or null when one of them is not known. */
	static Boolean affordable(List<Cost> cs) {
		if (cs.isEmpty()) return null;
		for (Cost c : cs) {
			long h = have(c);
			if (h < 0) return null;
			if (h < c.amount()) return false;
		}
		return true;
	}

	private static String title(Screen screen) {
		return screen == null ? "" : Rx.noCodes(screen.getTitle().getString());
	}

	/** In a menu, after a slot's item: a green frame around an offer you can pay for now. */
	public static void paint(GuiGraphicsExtractor g, Screen screen, Slot slot) {
		if (!GlassConfig.get().shopCosts || !slot.hasItem() || !(screen instanceof AbstractContainerScreen<?>)) return;
		if (slot.container == Minecraft.getInstance().player.getInventory()) return;
		readMenu(screen);
		List<Cost> cs = costsOf(slot.getItem(), title(screen));
		if (cs.isEmpty() || !Boolean.TRUE.equals(affordable(cs))) return;
		Glass.outline(g, slot.x - 1, slot.y - 1, 18, 18, 3, Glass.argb(0xE0, 0x6BE68A));
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			if (!GlassConfig.get().shopCosts) return;
			Screen screen = Minecraft.getInstance().gui.screen();
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			List<Cost> cs = costsOf(stack, title(screen));
			if (cs.isEmpty()) return;
			readMenu(screen);
			lines.add(Component.empty());
			lines.add(Component.literal("You have").withStyle(ChatFormatting.GRAY));
			for (Cost c : cs) {
				long h = have(c);
				String have = h < 0 ? "?" : String.format(Locale.ROOT, "%,d", h);
				ChatFormatting col = h < 0 ? ChatFormatting.GRAY : h >= c.amount() ? ChatFormatting.GREEN : ChatFormatting.RED;
				String need = String.format(Locale.ROOT, "%,d", c.amount());
				lines.add(Component.literal((h >= c.amount() ? "✔ " : h < 0 ? "· " : "✘ ") + c.what() + ": " + have + " / " + need).withStyle(col));
				// 27.12.2026: Lukas' shop in the Year of the Seal - what that still means in beach balls
				if (h >= 0 && h < c.amount() && c.what().startsWith("Fishy Treat"))
					lines.add(Component.literal("  " + dev.skyglass.seal.SealYear.balls(c.amount() - h)).withStyle(ChatFormatting.GRAY));
			}
		});
	}
}
