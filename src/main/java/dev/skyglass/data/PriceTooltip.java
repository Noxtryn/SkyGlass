package dev.skyglass.data;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.garden.ToolLevel;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.inventory.XpLine;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.planner.Stock;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ListTag;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Item info at the end of SkyBlock item tooltips, like Skyblocker's: NPC sell price, motes price (in the Rift), Bazaar instant buy / sell,
 * lowest BIN, average lowest BIN of the last day / three days - per item and, for stacks, for the whole stack - then the museum category,
 * the date the item was obtained, the progress of stacking enchantments (Compact, Expertise, ...) and optionally the SkyBlock id. Each has a
 * switch in Inventory > Item info &amp; prices. The prices: {@link Prices}.
 */
public final class PriceTooltip {
	private PriceTooltip() {
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((ItemTooltipCallback)(stack, ctx, flag, lines) -> {
			try {
				if (untouched()) {
					return;
				}

				int dbgSize = lines.size();
				lines.addAll(block(stack));
				HoverDetails.append(stack, lines);
				XpLine.add(stack, lines);
				if (DebugLog.on && lines.size() != dbgSize) {
					DebugLog.hit("tip.data.PriceTooltip");
				}
			} catch (RuntimeException var5) {
				DebugLog.error("data.PriceTooltip:37", var5);
			}
		});
	}

	/** The lines added to an item's tooltip as last built, and what they were built for. */
	private record Built(List<Component> lines, long at, int count, Object data, int screen) {
	}

	/**
	 * Built lines by stack (1.56.29: the whole block was built again in every frame of a tooltip - two copies of the item data, number
	 * formatting, lookups). Built again after half a second (prices, what you have), when the count or the data of the stack changes and
	 * in another menu. Synchronized: a tooltip can also be asked for off the render thread (the creative search).
	 */
	private static final java.util.Map<ItemStack, Built> BUILT = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	private static List<Component> block(ItemStack stack) {
		long now = System.currentTimeMillis();
		Object data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		int count = stack.getCount();
		Built b = BUILT.get(stack);
		if (b != null && now - b.at() < 500 && b.count() == count && b.data() == data && b.screen() == screenGen) return b.lines();
		List<Component> out = new ArrayList<>();
		add(stack, out);
		List<Component> lines = List.copyOf(out);
		BUILT.put(stack, new Built(lines, now, count, data, screenGen)); // nothing in it points back at the stack (the map holds it weakly)
		return lines;
	}

	/**
	 * Menus whose tooltips stay exactly as Hypixel writes them (1.56.1, asked for): the Loadouts menu - no value, no prices, nothing added
	 * and nothing changed by SkyGlass.
	 */
	public static boolean untouched() {
		net.minecraft.client.gui.screens.Screen s = net.minecraft.client.Minecraft.getInstance().gui.screen();
		if (s != untouchedFor) { // once per screen, not in every frame of a tooltip
			untouchedFor = s;
			screenGen++; // the built tooltip lines are built again in another menu (the accessory line depends on it)
			String title = s == null ? "" : s.getTitle().getString().toLowerCase(Locale.ROOT);
			untouchedNow = title.contains("loadout");
			bagNow = title.contains("accessory bag");
		}
		return untouchedNow;
	}

	/** Whether the open menu is the Accessory Bag (asked once per screen). */
	private static boolean inAccessoryBag() {
		untouched();
		return bagNow;
	}

	private static net.minecraft.client.gui.screens.Screen untouchedFor;
	private static boolean untouchedNow, bagNow;
	/** Counts the screens {@link #untouched} has seen. */
	private static int screenGen;

	/**
	 * "Craft: 160 Enchanted Diamond + 32 Stick · can make 2" (1.56.11): what the item is made of, in one line - green what you have
	 * enough of (sacks, storage, inventory), red what is missing. Not for an item you carry (you have it) and not for what an NPC sells.
	 * The recipes are the NotEnoughUpdates-REPO's (via ForgeData).
	 */
	static void craft(ItemStack stack, String id, List<Component> out) {
		dev.skyglass.planner.ForgeData.Recipe r = dev.skyglass.planner.ForgeData.recipe(id);
		if (r == null || r.npc() || r.inputs().isEmpty()) return;
		net.minecraft.client.player.LocalPlayer me = net.minecraft.client.Minecraft.getInstance().player;
		if (me != null) for (int i = 0; i < 36; i++) if (me.getInventory().getItem(i) == stack) return;
		MutableComponent l = label(r.forge() ? "Forge: " : "Craft: ");
		long can = Long.MAX_VALUE;
		int shown = 0;
		for (dev.skyglass.planner.ForgeData.Ing in : r.inputs()) {
			boolean coins = dev.skyglass.planner.ForgeData.COINS.equals(in.id());
			long have = coins ? 0 : dev.skyglass.planner.Stock.seen(in.id());
			if (!coins) can = Math.min(can, have / Math.max(1, in.amount()));
			if (shown >= 4) continue;
			if (shown++ > 0) l.append(dim(" + "));
			String text = coins ? Prices.fmt(in.amount()) + " coins" : String.format(Locale.ROOT, "%,d ", in.amount()) + shortGem(dev.skyglass.planner.ForgeData.name(in.id()))
					+ (have < in.amount() && have > 0 ? String.format(Locale.ROOT, " (%,d)", have) : ""); // what you have of a missing one (11.12.2026)
			l.append(Component.literal(text).withStyle(coins ? ChatFormatting.GOLD : have >= in.amount() ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		if (r.inputs().size() > 4) l.append(dim(" + " + (r.inputs().size() - 4) + " more"));
		if (can != Long.MAX_VALUE && can >= 1) l.append(dim("  ·  ")).append(Component.literal("can make " + can * Math.max(1, r.count())).withStyle(ChatFormatting.GREEN));
		out.add(l);
	}

	private static final java.util.regex.Pattern MINION = java.util.regex.Pattern.compile("^(.+_GENERATOR)_(\\d+)$");

	/** (11.12.2026, Ironman) A minion's next tier: "Next tier: Wheat Minion VI · 16 Enchanted Wheat" with what you have, green or red. */
	static void minionNext(String id, List<Component> out) {
		java.util.regex.Matcher m = MINION.matcher(id);
		if (!m.matches()) return;
		String next = m.group(1) + "_" + (Integer.parseInt(m.group(2)) + 1);
		dev.skyglass.planner.ForgeData.Recipe r = dev.skyglass.planner.ForgeData.recipe(next);
		if (r == null || r.inputs().isEmpty()) {
			if (dev.skyglass.planner.ForgeData.known(m.group(1) + "_" + m.group(2))) out.add(dim("Minion: highest tier"));
			return;
		}
		MutableComponent l = label("Next tier: ");
		int shown = 0;
		for (dev.skyglass.planner.ForgeData.Ing in : r.inputs()) {
			if (in.id().equals(id)) continue; // the minion itself
			if (shown++ > 0) l.append(dim(" + "));
			boolean coins = dev.skyglass.planner.ForgeData.COINS.equals(in.id());
			long have = coins ? 0 : dev.skyglass.planner.Stock.seen(in.id());
			String text = coins ? Prices.fmt(in.amount()) + " coins" : String.format(Locale.ROOT, "%,d %s", in.amount(), dev.skyglass.planner.ForgeData.name(in.id()))
					+ (!coins && have < in.amount() ? String.format(Locale.ROOT, " (%,d)", have) : "");
			l.append(Component.literal(text).withStyle(coins ? ChatFormatting.GOLD : have >= in.amount() ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		out.add(l);
	}

	private static MutableComponent label(String s) {
		return Component.literal(s).withStyle(ChatFormatting.GRAY);
	}

	private static MutableComponent value(double v) {
		return Component.literal(Prices.fmt(v)).withStyle(ChatFormatting.GOLD);
	}

	private static MutableComponent dim(String s) {
		return Component.literal(s).withStyle(ChatFormatting.DARK_GRAY);
	}

	static void add(ItemStack stack, List<Component> lines) {
		GlassConfig cfg = GlassConfig.get();
		SbKey key = SbKey.of(stack);
		if (key == null) {
			List<Component> pet = new ArrayList<>();
			PetXp.lines(stack, pet);
			if (!pet.isEmpty()) {
				lines.add(Component.empty());
				lines.addAll(pet);
			}
		} else {
			int n = Math.max(1, stack.getCount());
			List<Component> out = new ArrayList<>();
			if (cfg.prices && cfg.priceNpc) {
				Double v = Prices.npc(key.id());
				if (v != null && v > 0.0) {
					out.add(withStack(label("NPC sell: ").append(value(v)), v, n));
				}

				if (cfg.itemNpcCraft && cfg.ironman()) {
					NpcCraft.lines(key.id(), n, out);
				}
			}

			if (cfg.prices && cfg.priceMotes && BoardReader.island() == Island.RIFT) {
				Double vx = Prices.motes(key.id());
				if (vx != null && vx > 0.0) {
					out.add(withStack(label("Motes: ").append(Component.literal(Prices.fmt(vx)).withStyle(ChatFormatting.LIGHT_PURPLE)), vx, n));
				}
			}

			if (cfg.prices && cfg.priceBazaar) {
				double[] b = Prices.bazaar(key.bazaar());
				if (b != null) {
					MutableComponent l = label("Bazaar: ").append(dim("buy ")).append(value(b[0])).append(dim("  sell ")).append(value(b[1]));
					out.add(withStack(l, b[1], n));
				}
			}

			if (cfg.prices && cfg.priceBin) {
				String note = key.note().isEmpty() ? "" : " (" + key.note() + ")";
				Double vx = Prices.bin(key.auction());
				if (vx != null && vx > 0.0) {
					out.add(withStack(label("Lowest BIN" + note + ": ").append(value(vx)), vx, n));
				}

				Double max = Prices.bin(key.auctionMax());
				if (max != null && max > 0.0) {
					out.add(label("Lowest BIN (Lvl 100): ").append(value(max)));
				}
			}

			if (cfg.prices && cfg.priceAvg) {
				Double a1 = Prices.avg(key.auction(), 1);
				Double a3 = Prices.avg(key.auction(), 3);
				if (a1 != null && a1 > 0.0 || a3 != null && a3 > 0.0) {
					MutableComponent l = label("Avg BIN: ");
					if (a1 != null && a1 > 0.0) {
						l.append(value(a1)).append(dim(" 1d"));
					}

					if (a1 != null && a1 > 0.0 && a3 != null && a3 > 0.0) {
						l.append(dim("  ·  "));
					}

					if (a3 != null && a3 > 0.0) {
						l.append(value(a3)).append(dim(" 3d"));
					}

					out.add(l);
				}
			}

			CompoundTag data = SbKey.data(stack);
			if (cfg.itemMuseum) {
				Prices.MuseumItem m = Prices.museum().get(key.id());
				if (m != null) {
					if (Museum.donatedId(key.id())) {
						out.add(Component.literal("Museum: donated").withStyle(ChatFormatting.GREEN));
					} else if (Museum.known()) {
						out.add(Component.literal("Museum: not donated").withStyle(ChatFormatting.RED));
					} else {
						out.add(dim("Museum: open your Museum once"));
					}
				}
			}

			if (cfg.itemObtained && data != null) {
				String date = obtained(data);
				if (date != null) {
					out.add(label("Obtained: ").append(Component.literal(date).withStyle(ChatFormatting.WHITE)));
				}
			}

			if (cfg.itemStacking && data != null && !dev.skyglass.tooltip.TipCards.on()) { // the card has it beside the enchantment
				stacking(data, out);
			}

			if (cfg.itemStars) {
				stars(key.id(), data, out);
			}

			if (cfg.itemGemSlots) {
				gemSlots(key.id(), data, out);
			}

			if (cfg.itemCraft) {
				craft(stack, key.id(), out);
			}

			if (cfg.itemMinionNext) {
				minionNext(key.id(), out);
			}

			if (cfg.itemCollection) {
				dev.skyglass.planner.Collections.lines(key.id(), out);
			}

			ItemExtras.add(stack, key.id(), data, out);
			if (cfg.accessoryHelper) {
				Accessories.Status acc = Accessories.status(key.id(), inAccessoryBag());
				if (acc != null) {
					out.add(
						label("Accessory: ")
							.append(
								Component.literal(acc.text()).withStyle(acc.kind() == 0 ? ChatFormatting.GREEN : (acc.kind() == 1 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY))
							)
					);
				}
			}

			ToolLevel.tooltip(stack, key.id(), out);
			PetXp.lines(stack, out);
			if (cfg.prices && cfg.itemEstValue) {
				ItemValue.Result r = ItemValue.of(stack);
				if (r != null && !r.parts().isEmpty() && r.total() > 0.0) {
					out.add(label("Est. value: ").append(value(r.total())));
					if (cfg.itemEstParts) {
						if (r.base() > 0.0) {
							out.add(valuePart("Base item", r.base(), r.total()));
						}

						for (ItemValue.Part part : r.parts()) {
							out.add(valuePart(part.name(), part.coins(), r.total()));
						}
					}
				}
			}

			if (cfg.priceShowId) {
				out.add(dim("ID: " + key.id()));
			}

			if (!out.isEmpty()) {
				lines.add(Component.empty());
				lines.addAll(out);
			}
		}
	}

	/**
	 * From Hypixel's item list: what the next star costs and what all stars still cost ("Next star: 300 Wither Essence", "To 5 stars:
	 * 1,200 Wither Essence"), and what salvaging the item gives.
	 */
	static void stars(String id, CompoundTag data, List<Component> out) {
		List<List<Prices.Cost>> tiers = Prices.stars(id);
		if (tiers != null && !tiers.isEmpty()) {
			int have = data == null ? 0 : Math.max(data.getIntOr("upgrade_level", 0), data.getIntOr("dungeon_item_level", 0));
			if (have < tiers.size()) {
				out.add(label("Next star: ").append(Component.literal(costs(tiers.get(have))).withStyle(ChatFormatting.LIGHT_PURPLE)));
				if (tiers.size() - have > 1) {
					java.util.Map<String, int[]> sum = new java.util.LinkedHashMap<>();
					for (int i = have; i < tiers.size(); i++)
						for (Prices.Cost c : tiers.get(i)) sum.computeIfAbsent(c.essence() != null ? "E:" + c.essence() : "I:" + c.item(), k -> new int[1])[0] += c.amount();
					List<Prices.Cost> all = new ArrayList<>();
					for (java.util.Map.Entry<String, int[]> e : sum.entrySet()) {
						String k = e.getKey().substring(2);
						all.add(e.getKey().startsWith("E:") ? new Prices.Cost(k, null, e.getValue()[0]) : new Prices.Cost(null, k, e.getValue()[0]));
					}
					out.add(label("To " + tiers.size() + " stars: ").append(Component.literal(costs(all)).withStyle(ChatFormatting.DARK_PURPLE)));
				}
			}
		}
		List<Prices.Cost> sv = Prices.salvage(id);
		if (sv != null && !sv.isEmpty()) out.add(label("Salvage: ").append(Component.literal(costs(sv)).withStyle(ChatFormatting.AQUA)));
	}

	/**
	 * From Hypixel's item list (1.55.3): what each gemstone slot still locked on this item costs to unlock, one short line per slot
	 * ("Jade slot: 100k + 20 Fine Jade", "Universal slot: 250k + 20 Fine: Jade Amber Topaz" - green what you have, red what you
	 * need; the item's own data says which slots are open).
	 */
	static void gemSlots(String id, CompoundTag data, List<Component> out) {
		List<Prices.GemSlot> slots = Prices.gemSlots(id);
		if (slots != null && !slots.isEmpty()) {
			java.util.Set<String> open = new java.util.HashSet<>();
			if (data != null) {
				net.minecraft.nbt.ListTag ul = data.getCompoundOrEmpty("gems").getListOrEmpty("unlocked_slots");
				for (int i = 0; i < ul.size(); i++) open.add(ul.getStringOr(i, ""));
			}
			java.util.Map<String, Integer> index = new java.util.HashMap<>();
			int locked = 0;
			for (Prices.GemSlot s : slots) {
				int n = index.merge(s.type(), 1, Integer::sum) - 1; // AMBER_0, AMBER_1 …: the n-th slot of its kind
				if (s.free() || open.contains(s.type() + "_" + n)) continue;
				if (++locked > 3) continue;
				// one short line per slot (1.56.10, asked for: the lines ran across the whole screen): "Universal slot: 250k + 20 Fine: Jade
				// Amber Topaz" - a gemstone you have enough of is green, one you still need red
				MutableComponent l = label(title(s.type()) + " slot: ");
				boolean first = true;
				if (s.coins() > 0) {
					l.append(Component.literal(Prices.fmt(s.coins())).withStyle(ChatFormatting.GOLD));
					first = false;
				}
				String shared = sharedGems(s.costs()); // "20 Fine" when every cost is that many gemstones of one quality
				if (shared != null) {
					if (!first) l.append(dim(" + "));
					l.append(Component.literal(shared + ":").withStyle(ChatFormatting.LIGHT_PURPLE));
					for (Prices.Cost c : s.costs()) l.append(Component.literal(" " + gemWords(c)[1]).withStyle(enough(c) ? ChatFormatting.GREEN : ChatFormatting.RED));
				} else {
					for (Prices.Cost c : s.costs()) {
						if (!first) l.append(dim(" + "));
						first = false;
						String what = c.essence() != null ? title(c.essence()) + " Essence" : shortGem(dev.skyglass.planner.ForgeData.name(c.item()));
						l.append(Component.literal(String.format(Locale.ROOT, "%,d ", c.amount()) + what)
								.withStyle(c.item() == null ? ChatFormatting.LIGHT_PURPLE : enough(c) ? ChatFormatting.GREEN : ChatFormatting.RED));
					}
				}
				out.add(l);
			}
			if (locked > 3) out.add(dim("  + " + (locked - 3) + " more locked slots"));
		}
		// (1.57.0: the line for a Kuudra armor piece's next prestige is gone - no Kuudra in SkyGlass, the owner's wish of 28.11.)
	}

	/** Whether you have what a cost asks for, by what was seen of it (sacks, inventory, storage). */
	private static boolean enough(Prices.Cost c) {
		return c.item() != null && dev.skyglass.planner.Stock.seen(c.item()) >= c.amount();
	}

	/** "Fine Jade Gemstone" -> "Fine Jade"; any other name stays. */
	private static String shortGem(String name) {
		String n = Icons.clean(name);
		return n.endsWith(" Gemstone") ? n.substring(0, n.length() - 9) : n.endsWith(" Gem") ? n.substring(0, n.length() - 4) : n;
	}

	/** A gemstone cost's {quality, gem} ("Fine", "Jade"), or null when the cost is not a gemstone. */
	private static String[] gemWords(Prices.Cost c) {
		if (c.item() == null || !c.item().endsWith("_GEM")) return null;
		String[] w = shortGem(dev.skyglass.planner.ForgeData.name(c.item())).split(" ");
		return w.length == 2 ? w : null;
	}

	/** "20 Fine" when there are several costs and each is that many gemstones of that quality; else null. */
	private static String sharedGems(List<Prices.Cost> costs) {
		if (costs.size() < 2) return null;
		String quality = null;
		for (Prices.Cost c : costs) {
			String[] w = gemWords(c);
			if (w == null || c.amount() != costs.get(0).amount() || (quality != null && !quality.equals(w[0]))) return null;
			quality = w[0];
		}
		return String.format(Locale.ROOT, "%,d ", costs.get(0).amount()) + quality;
	}

	/** "300 Wither Essence + 1 First Master Star". */
	private static String costs(List<Prices.Cost> list) {
		StringBuilder b = new StringBuilder();
		for (Prices.Cost c : list) {
			if (!b.isEmpty()) b.append(" + ");
			b.append(String.format(Locale.ROOT, "%,d ", c.amount()));
			if (c.essence() != null) b.append(title(c.essence())).append(" Essence");
			else b.append(dev.skyglass.planner.ForgeData.name(c.item()));
		}
		return b.toString();
	}

	/** "Compact VII: 123,456 / 150,000 blocks" - the counter towards the next level of each stacking enchantment on the item. */
	static void stacking(CompoundTag data, List<Component> out) {
		CompoundTag ench = data.getCompoundOrEmpty("enchantments");
		for (String nbt : ench.keySet()) {
			Enchants.Ench e = Enchants.byNbt(nbt);
			if (e == null || e.kind() != Enchants.Kind.STACKING || e.counter().isEmpty() || !data.contains(e.counter())) continue;
			long count = data.getLongOr(e.counter(), 0L);
			int lvl = ench.getIntOr(nbt, 0);
			String unit = unit(e.counter());
			GlassConfig cfg = GlassConfig.get();
			boolean numbers = cfg.enchantColors && cfg.enchantNumbers;
			String level = numbers ? Integer.toString(lvl) : EnchantColors.roman(lvl);
			MutableComponent l = label(e.name() + " " + level + ": ");
			if (lvl < e.max() && lvl < e.steps().length) {
				long next = e.steps()[lvl];
				l.append(Component.literal(String.format(Locale.ROOT, "%,d", count)).withStyle(ChatFormatting.YELLOW))
						.append(dim(" / ")).append(Component.literal(String.format(Locale.ROOT, "%,d", next)).withStyle(ChatFormatting.GOLD))
						.append(dim(" " + unit + " to " + (numbers ? Integer.toString(lvl + 1) : EnchantColors.roman(lvl + 1))));
			} else {
				l.append(Component.literal(String.format(Locale.ROOT, "%,d", count)).withStyle(ChatFormatting.YELLOW)).append(dim(" " + unit + " (max)"));
			}
			out.add(l);
		}
	}

	private static String unit(String counter) {
		return switch (counter) {
			case "compact_blocks" -> "blocks";
			case "absorb_logs_chopped" -> "logs";
			case "farmed_cultivating" -> "crops";
			case "expertise_kills" -> "kills";
			case "hecatomb_s_runs" -> "S runs";
			case "champion_combat_xp", "toxophilite_combat_xp" -> "XP";
			default -> "";
		};
	}

	/** The day the item was made or found: Hypixel keeps it as milliseconds, older items as text like "3/14/21 5:42 PM". */
	static String obtained(CompoundTag data) {
		if (!data.contains("timestamp")) return null;
		DateTimeFormatter fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault());
		long ms = data.getLongOr("timestamp", -1L);
		if (ms > 0) return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(fmt);
		String s = data.getStringOr("timestamp", "");
		if (s.isBlank()) return null;
		try {
			return LocalDate.parse(s.split(" ")[0], DateTimeFormatter.ofPattern("M/d/yy", Locale.ROOT)).format(fmt);
		} catch (RuntimeException e) {
			return s;
		}
	}

	/** "ARMOR_SETS" -> "Armor Sets". */
	static String title(String s) {
		StringBuilder b = new StringBuilder();
		for (String w : s.toLowerCase(Locale.ROOT).split("[_ ]+")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}
	private static MutableComponent withStack(MutableComponent line, double each, int n) {
		if (n > 1) line.append(dim("  (x" + n + ": ")).append(Component.literal(Prices.fmt(each * n)).withStyle(ChatFormatting.YELLOW)).append(dim(")"));
		return line;
	}

	private static Component valuePart(String name, double coins, double total) {
		return dim("  " + name + " ")
			.append(Component.literal(Prices.fmt(coins)).withStyle(ChatFormatting.YELLOW))
			.append(dim(String.format(Locale.ROOT, "  %.1f%%", 100.0 * coins / total)));
	}
}
