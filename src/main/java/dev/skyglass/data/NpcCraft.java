package dev.skyglass.data;

import dev.skyglass.planner.ForgeData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * (11.12.2026, Ironman) NPC money: what an item is worth at the NPC, and whether it is worth more crafted up first - 160 Diamonds sell
 * for less than one Enchanted Diamond. Only recipes made of this one item count (the compactors' recipes); worked out once from the item
 * list and the NPC prices, again when the prices are newer. Tooltip lines, nothing on the screen.
 */
public final class NpcCraft {
	private NpcCraft() {
	}

	/** Craft {@code into} from {@code per} of the item: each one is then worth {@code unit} at the NPC instead of {@code base}. */
	public record Better(String into, int per, double unit, double base) {
	}

	private static Map<String, Better> best = Map.of();
	private static long madeAt;

	/** The best way up for an item, or null when selling it as it is pays the most. */
	public static Better of(String id) {
		if (id == null) return null;
		if (System.currentTimeMillis() - madeAt > 10 * 60_000L) build();
		return best.get(id);
	}

	private static void build() {
		madeAt = System.currentTimeMillis();
		Map<String, Better> out = new HashMap<>();
		for (String target : ForgeData.targets()) {
			ForgeData.Recipe r = ForgeData.recipe(target);
			if (r == null || r.npc() || r.inputs().isEmpty()) continue;
			String only = null;
			int n = 0;
			boolean one = true;
			for (ForgeData.Ing i : r.inputs()) {
				if (only == null) only = i.id();
				else if (!only.equals(i.id())) {
					one = false;
					break;
				}
				n += i.amount();
			}
			if (!one || only == null || n <= 0 || ForgeData.COINS.equals(only)) continue;
			Double in = Prices.npc(only), made = Prices.npc(target);
			if (in == null || in <= 0 || made == null || made <= 0) continue;
			double unit = made * Math.max(1, r.count()) / n;
			if (unit <= in * 1.01) continue; // not worth the crafting
			Better was = out.get(only);
			if (was == null || unit > was.unit()) out.put(only, new Better(target, n, unit, in));
		}
		best = out;
	}

	/** "Sell crafted: Enchanted Diamond +25%" under the NPC price. */
	public static void lines(String id, int count, List<Component> out) {
		Better b = of(id);
		if (b == null) return;
		int pct = (int) Math.round((b.unit() / b.base() - 1) * 100);
		var l = Component.literal("NPC: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal("craft into " + ForgeData.name(b.into())).withStyle(ChatFormatting.WHITE))
				.append(Component.literal(" +" + pct + "%").withStyle(ChatFormatting.GREEN));
		if (count >= b.per()) l.append(Component.literal(String.format(Locale.ROOT, "  (%s more)", Prices.fmt((b.unit() - b.base()) * (count - count % b.per())))).withStyle(ChatFormatting.DARK_GRAY));
		out.add(l);
	}
}
