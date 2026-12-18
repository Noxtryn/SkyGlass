package dev.skyglass.data;

import dev.skyglass.board.BoardParser;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.inventory.ProgressDetails;
import dev.skyglass.planner.Stock;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Rx;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class HoverDetails {
	private static ItemStack last;
	private static WeakReference<Object> screen = new WeakReference<>(null);
	private static long until;
	private static int count;
	private static List<Component> cached = List.of();

	private HoverDetails() {
	}

	static void append(ItemStack stack, List<Component> lines) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.gui.screen() instanceof AbstractContainerScreen<?> menu
			&& BoardReader.onHypixel()
			&& BoardReader.state() != null
			&& BoardReader.state().skyblock
			&& !stack.isEmpty()) {
			if (cfg.progressDetails) {
				String detail = ProgressDetails.read(Rx.noCodes(ItemUtil.name(stack)), ItemUtil.lore(stack));
				if (detail != null) {
					lines.add(Component.literal(detail).withStyle(ChatFormatting.AQUA));
				}
			}

			if ((cfg.stockDetails || cfg.marketDetails) && Mc.keyDown(342)) {
				long now = System.currentTimeMillis();
				if (stack != last || screen.get() != menu || count != stack.getCount() || now >= until) {
					cached = build(stack, cfg);
					last = stack;
					screen = new WeakReference<>(menu);
					count = stack.getCount();
					until = now + 500L;
				}

				lines.addAll(cached);
			}
		}
	}

	static String space(long quantity, int size) {
		long whole = quantity / size;
		long rest = quantity % size;
		long slots = whole + (rest > 0L ? 1 : 0);
		String text = whole + " × " + size + " + " + rest + " · " + slots + " slots";
		if (rest > 0L) {
			text = text + " · " + (size - rest) + " to fill";
		}

		if (slots >= 36L) {
			text = text + " · " + slots / 36L + " × 36 + " + slots % 36L + " slots";
		}

		return text;
	}

	private static List<Component> build(ItemStack stack, GlassConfig cfg) {
		SbKey key = SbKey.of(stack);
		if (key == null) {
			return List.of();
		} else {
			List<Component> lines = new ArrayList<>();
			int size = stack.getMaxStackSize();
			if (cfg.stockDetails && size > 1 && key.id().equals(key.bazaar())) {
				long quantity = Stock.seen(key.id());
				if (quantity > 0L) {
					lines.add(Component.literal("Recorded · " + quantity).withStyle(ChatFormatting.AQUA));
					String[] locations = Stock.where(key.id()).split(" · ");

					for (int i = 0; i < Math.min(4, locations.length); i++) {
						lines.add(Component.literal(locations[i]).withStyle(ChatFormatting.GRAY));
					}

					if (locations.length > 4) {
						lines.add(Component.literal("+ " + (locations.length - 4) + " locations").withStyle(ChatFormatting.GRAY));
					}

					lines.add(Component.literal(space(quantity, size)).withStyle(ChatFormatting.GRAY));
				}
			}

			if (cfg.marketDetails && cfg.prices) {
				boolean trade = !cfg.ironman();
				double[] bz = trade && cfg.priceBazaar ? Prices.bazaar(key.bazaar()) : null;
				Double npc = cfg.priceNpc ? Prices.npc(key.id()) : null;
				BoardState.Entry purse = BoardReader.state().stats.get(BoardState.Stat.PURSE);
				double coins = purse == null ? Double.NaN : BoardParser.number(purse.value());
				List<String> prices = compare(size, stack.getCount(), bz, npc, coins);
				Double bin = trade && cfg.priceBin && cfg.priceAvg ? Prices.freshBin(key.auction()) : null;
				if (bin != null && bin > 0.0) {
					for (int days : new int[]{1, 3}) {
						Double avg = Prices.avg(key.auction(), days);
						if (avg != null && avg > 0.0) {
							prices.add(String.format(Locale.ROOT, "BIN vs %dd · %+.1f%%", days, 100.0 * (bin / avg - 1.0)));
						}
					}
				}

				for (String text : prices) {
					lines.add(Component.literal(text).withStyle(ChatFormatting.GOLD));
				}

				return lines;
			} else {
				return lines;
			}
		}
	}

	static List<String> compare(int size, int count, double[] bz, Double npc, double coins) {
		List<String> lines = new ArrayList<>();
		if (size <= 1) {
			return lines;
		} else {
			if (npc != null && npc > 0.0) {
				lines.add("NPC × " + size + " · " + Prices.fmt(npc * size));
			}

			if (bz != null && bz.length >= 2 && bz[0] > 0.0 && bz[1] > 0.0) {
				double buy = bz[0];
				double sell = bz[1];
				lines.add("Bazaar × " + size + " · buy " + Prices.fmt(buy * size) + " · sell " + Prices.fmt(sell * size));
				lines.add(String.format(Locale.ROOT, "Spread · %,.2f each · %.2f%%", buy - sell, 100.0 * (buy - sell) / buy));
				if (npc != null && npc > 0.0 && npc != sell) {
					lines.add((npc > sell ? "NPC" : "Bazaar") + " +" + Prices.fmt(Math.abs(npc - sell) * count) + " for " + count + " before fees");
				}

				if (Double.isFinite(coins) && coins >= 0.0) {
					String wallet = "Purse buys ≈ " + (long)Math.floor(coins / buy);
					if (coins < buy * size) {
						wallet = wallet + " · short " + Prices.fmt(buy * size - coins) + " for " + size;
					}

					lines.add(wallet);
				}

				return lines;
			} else {
				return lines;
			}
		}
	}
}
