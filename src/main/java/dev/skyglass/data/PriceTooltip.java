package dev.skyglass.data;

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
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (untouched()) return; // the Loadouts menu: its tooltips stay as Hypixel writes them
				add(stack, lines);
			} catch (RuntimeException ignored) {
				// a strange item must never break its tooltip
			}
		});
	}

	/**
	 * Menus whose tooltips stay exactly as Hypixel writes them (1.56.1, asked for): the Loadouts menu - no value, no prices, nothing added
	 * and nothing changed by SkyGlass.
	 */
	public static boolean untouched() {
		net.minecraft.client.gui.screens.Screen s = net.minecraft.client.Minecraft.getInstance().gui.screen();
		if (s != untouchedFor) { // once per screen, not in every frame of a tooltip
			untouchedFor = s;
			untouchedNow = s != null && s.getTitle().getString().toLowerCase(Locale.ROOT).contains("loadout");
		}
		return untouchedNow;
	}

	private static net.minecraft.client.gui.screens.Screen untouchedFor;
	private static boolean untouchedNow;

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
		if (key == null) { // pets in menus can come without SkyBlock data: only their XP
			List<Component> pet = new ArrayList<>();
			PetXp.lines(stack, pet);
			if (!pet.isEmpty()) {
				lines.add(Component.empty());
				lines.addAll(pet);
			}
			return;
		}
		int n = Math.max(1, stack.getCount());
		List<Component> out = new ArrayList<>();
		if (cfg.prices && cfg.priceNpc) {
			Double v = Prices.npc(key.id());
			if (v != null && v > 0) out.add(withStack(label("NPC sell: ").append(value(v)), v, n));
		}
		if (cfg.prices && cfg.priceMotes && BoardReader.island() == Island.RIFT) {
			Double v = Prices.motes(key.id());
			if (v != null && v > 0) out.add(withStack(label("Motes: ").append(Component.literal(Prices.fmt(v)).withStyle(ChatFormatting.LIGHT_PURPLE)), v, n));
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
			Double v = Prices.bin(key.auction());
			if (v != null && v > 0) out.add(withStack(label("Lowest BIN" + note + ": ").append(value(v)), v, n));
			Double max = Prices.bin(key.auctionMax());
			if (max != null && max > 0) out.add(label("Lowest BIN (Lvl 100): ").append(value(max)));
		}
		if (cfg.prices && cfg.priceAvg) {
			Double a1 = Prices.avg(key.auction(), 1), a3 = Prices.avg(key.auction(), 3);
			if ((a1 != null && a1 > 0) || (a3 != null && a3 > 0)) {
				MutableComponent l = label("Avg BIN: ");
				if (a1 != null && a1 > 0) l.append(value(a1)).append(dim(" 1d"));
				if (a1 != null && a1 > 0 && a3 != null && a3 > 0) l.append(dim("  ·  "));
				if (a3 != null && a3 > 0) l.append(value(a3)).append(dim(" 3d"));
				out.add(l);
			}
		}
		CompoundTag data = SbKey.data(stack);
		if (cfg.itemMuseum) {
			Prices.MuseumItem m = Prices.museum().get(key.id());
			if (m != null && !m.category().isBlank()) {
				MutableComponent l = label("Museum: ").append(Component.literal(title(m.category())).withStyle(ChatFormatting.AQUA));
				if (!m.set().isBlank()) l.append(dim(" (" + title(m.set()) + " set)"));
				if (Museum.donated(stack.getHoverName().getString())) l.append(Component.literal("  ✔ donated").withStyle(ChatFormatting.GREEN));
				out.add(l);
			}
		}
		if (cfg.itemObtained && data != null) {
			String date = obtained(data);
			if (date != null) out.add(label("Obtained: ").append(Component.literal(date).withStyle(ChatFormatting.WHITE)));
		}
		if (cfg.itemStacking && data != null) stacking(data, out);
		if (cfg.itemStars) stars(key.id(), data, out);
		if (cfg.itemGemSlots) gemSlots(key.id(), data, out);
		PetXp.lines(stack, out);
		if (cfg.prices && cfg.itemEstValue) {
			ItemValue.Result r = ItemValue.of(stack);
			if (r != null && !r.parts().isEmpty() && r.total() > 0) {
				out.add(label("Est. value: ").append(value(r.total())));
				for (int i = 0; i < Math.min(3, r.parts().size()); i++) {
					ItemValue.Part p = r.parts().get(i);
					out.add(dim("  + " + p.name() + " ").append(Component.literal(Prices.fmt(p.coins())).withStyle(ChatFormatting.YELLOW)));
				}
				if (r.parts().size() > 3) out.add(dim("  + " + (r.parts().size() - 3) + " more"));
			}
		}
		if (cfg.priceShowId) out.add(dim("ID: " + key.id()));
		if (out.isEmpty()) return;
		lines.add(Component.empty());
		lines.addAll(out);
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
	 * From Hypixel's item list (1.55.3): what each gemstone slot still locked on this item costs to unlock ("Unlock Amber slot: 50,000
	 * coins + 1 Flawless Amber Gemstone (have 3)" - the item's own data says which are open), and what a Kuudra armor piece's next
	 * prestige costs.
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
				MutableComponent l = label("Unlock " + title(s.type()) + " slot: ");
				boolean first = true;
				if (s.coins() > 0) {
					l.append(Component.literal(Prices.fmt(s.coins()) + " coins").withStyle(ChatFormatting.GOLD));
					first = false;
				}
				for (Prices.Cost c : s.costs()) {
					if (!first) l.append(dim(" + "));
					first = false;
					String what = c.essence() != null ? title(c.essence()) + " Essence" : dev.skyglass.planner.ForgeData.name(c.item());
					l.append(Component.literal(String.format(Locale.ROOT, "%,d ", c.amount()) + what).withStyle(ChatFormatting.LIGHT_PURPLE));
					long have = c.item() != null ? dev.skyglass.planner.Stock.seen(c.item()) : 0;
					if (have > 0) l.append(dim(" (have " + Prices.fmt(have) + ")"));
				}
				out.add(l);
			}
			if (locked > 3) out.add(dim("  + " + (locked - 3) + " more locked slots"));
		}
		Prices.Prestige p = Prices.prestige(id);
		if (p != null && !p.costs().isEmpty())
			out.add(label("Prestige to " + dev.skyglass.planner.ForgeData.name(p.next()) + ": ").append(Component.literal(costs(p.costs())).withStyle(ChatFormatting.LIGHT_PURPLE)));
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
			MutableComponent l = label(e.name() + " " + EnchantColors.roman(lvl) + ": ");
			if (lvl < e.max() && lvl < e.steps().length) {
				long next = e.steps()[lvl];
				l.append(Component.literal(String.format(Locale.ROOT, "%,d", count)).withStyle(ChatFormatting.YELLOW))
						.append(dim(" / ")).append(Component.literal(String.format(Locale.ROOT, "%,d", next)).withStyle(ChatFormatting.GOLD))
						.append(dim(" " + unit + " to " + EnchantColors.roman(lvl + 1)));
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
}
