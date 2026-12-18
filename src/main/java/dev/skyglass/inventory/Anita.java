package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.planner.Stock;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class Anita {
	private static final Pattern MEDAL = Pattern.compile("^(?:(\\d[\\d,]*) )?(Bronze|Silver|Gold) Medals?(?: x(\\d[\\d,]*))?$");
	private static final Pattern FORTUNE = Pattern.compile("^You have: \\+(\\d{1,2})\\s*\\p{Co}?\\s*Farming Fortune$");
	private static final int[] GOLD = new int[]{0, 1, 2, 3, 5, 7, 10, 13, 17, 21, 26, 32, 39, 46, 54, 64};
	private static final int[] TICKETS = new int[]{0, 0, 50, 100, 200, 300, 450, 600, 800, 1000, 1250, 1550, 1900, 2300, 2750, 3750};

	private Anita() {
	}

	static Anita.Upgrade upgrade(List<String> lore) {
		for (String raw : lore) {
			Matcher m = FORTUNE.matcher(Rx.noCodes(raw).strip());
			if (m.matches()) {
				int fortune = Integer.parseInt(m.group(1));
				int tier = fortune / 4;
				if (fortune % 4 == 0 && tier < GOLD.length) {
					int next = Math.min(tier + 1, GOLD.length - 1);
					return new Anita.Upgrade(
						tier, GOLD[next] - GOLD[tier], TICKETS[next] - TICKETS[tier], GOLD[GOLD.length - 1] - GOLD[tier], TICKETS[TICKETS.length - 1] - TICKETS[tier]
					);
				}

				return null;
			}
		}

		return null;
	}

	static long bronzeEquivalent(ShopCosts.Cost cost) {
		if (cost.kind() != ShopCosts.Kind.ITEM) {
			return 0L;
		} else {
			Matcher m = MEDAL.matcher(cost.what());
			if (!m.matches()) {
				return 0L;
			} else {
				long count = cost.amount();
				String written = m.group(1) == null ? m.group(3) : m.group(1);
				if (written != null) {
					try {
						count = Long.parseLong(written.replace(",", ""));
					} catch (NumberFormatException var7) {
						return 0L;
					}
				}

				if (count > 0L && count <= 100000L) {
					String ignored = m.group(2);

					return count * switch (ignored) {
						case "Silver" -> 2;
						case "Gold" -> 8;
						default -> 1;
					};
				} else {
					return 0L;
				}
			}
		}
	}

	static void tooltip(ItemStack item, List<Component> lines) {
		GlassConfig cfg = GlassConfig.get();
		if (cfg.anitaHelper) {
			List<String> lore = ItemUtil.lore(item);
			if (Rx.noCodes(ItemUtil.name(item)).strip().equals("Extra Farming Fortune")) {
				appendUpgrade(lore, lines);
			} else if (cfg.shopValue && ShopCosts.offer(lore, "Anita")) {
				appendValue(item, lore, lines, ShopValue.ironman());
			}
		}
	}

	private static void appendUpgrade(List<String> lore, List<Component> out) {
		Anita.Upgrade upgrade = upgrade(lore);
		if (upgrade != null) {
			int max = GOLD.length - 1;
			out.add(Component.literal("Fortune tier: " + upgrade.tier + "/" + max).withStyle(ChatFormatting.GOLD));
			if (upgrade.tier != max) {
				out.add(Component.literal("Next +4 · " + cost(upgrade.nextGold, upgrade.nextTickets) + " base").withStyle(ChatFormatting.GRAY));
				out.add(Component.literal("To max · " + cost(upgrade.goldLeft, upgrade.ticketsLeft) + " base").withStyle(ChatFormatting.GRAY));
			}
		}
	}

	private static String cost(int gold, int tickets) {
		return gold + (gold == 1 ? " Gold Medal" : " Gold Medals") + (tickets == 0 ? "" : " + " + tickets + " Jacob's Tickets");
	}

	private static void appendValue(ItemStack item, List<String> lore, List<Component> out, boolean ironman) {
		List<ShopCosts.Cost> costs = ShopCosts.costs(lore);
		long medals = costs.stream().mapToLong(Anita::bronzeEquivalent).sum();
		if (medals > 0L) {
			double value = ShopValue.value(item);
			if (!(value <= 0.0)) {
				for (ShopCosts.Cost cost : costs) {
					if (bronzeEquivalent(cost) <= 0L) {
						if (cost.kind() != ShopCosts.Kind.COINS) {
							String id = cost.kind() == ShopCosts.Kind.ITEM ? Stock.idOfName(cost.what()) : null;
							if (id == null) {
								return;
							}

							Double price = Prices.npc(id);
							if (!ironman) {
								double[] bazaar = Prices.bazaar(id);
								Double buy = bazaar != null && bazaar[0] > 0.0 ? bazaar[0] : Prices.bin(id);
								if (buy != null && buy > 0.0) {
									price = buy;
								}
							}

							if (price == null || price <= 0.0) {
								return;
							}

							value -= price * cost.amount();
						} else {
							value -= cost.amount();
						}
					}
				}

				out.add(Component.literal("≈ " + Prices.fmt(value / medals) + " net coins per Bronze Medal" + (ironman ? " (NPC)" : "")).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	record Upgrade(int tier, int nextGold, int nextTickets, int goldLeft, int ticketsLeft) {
	}
}
