package dev.skyglass.garden;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.planner.Stock;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

/**
 * Beside the Garden's Composter (1.55.2): what to feed it. How much organic matter and fuel one item gives is the SkyHanni-REPO's
 * ({@code composter.json}, MIT; the base crops - their enchanted forms are worked out from the recipes, 160 Wheat in an Enchanted Bread
 * give 160 times as much). With market prices the card lists the cheapest per 1,000 (Bazaar instant buy); on an Ironman profile what your
 * sacks, storage and inventory hold, the most first. Only shown - you put things in yourself.
 */
public final class ComposterCard {
	private ComposterCard() {
	}

	private static final int W = 176;
	/** Compacted crop forms that do not start with ENCHANTED_. */
	private static final Set<String> COMPACT = Set.of("HAY_BLOCK", "BOX_OF_SEEDS", "MUTANT_NETHER_STALK", "POLISHED_PUMPKIN", "TIGHTLY_TIED_HAY_BALE");
	/** Made of crops but not a crop form. */
	private static final Set<String> NOT = Set.of("ENCHANTED_PAPER", "ENCHANTED_COOKIE", "ENCHANTED_GLISTERING_MELON", "ENCHANTED_GOLDEN_CARROT");

	/** id -> organic matter / fuel one item gives (null until the Composter was first opened). */
	private static Map<String, Double> matter, fuel;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs) || !screen.getTitle().getString().strip().equals("Composter")) return;
			Widget[] card = {null};
			long[] at = {0};
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().composterCard || mc.player == null) return;
				long now = System.currentTimeMillis();
				if (card[0] == null || now - at[0] > 2000) { // prices and sacks change slowly: twice a minute would do, every 2 s is plenty
					at[0] = now;
					card[0] = build();
					card[0].layout(mc.font);
				}
				int[] box = ((GlassContainers.Access) s).skyglass$box();
				int x = box[0] + box[2] + 8; // right of the menu (the left is the shop card's)
				if (x + W > s.width - 4) x = box[0] - 8 - W;
				if (x >= 4) card[0].draw(g, mc.font, x, box[1]);
			});
		});
	}

	// ------------------------------------------------------------------------------------------------ the data

	private static void load() {
		if (matter != null) return;
		Map<String, Double> base = new HashMap<>(), f = new HashMap<>();
		try (InputStream in = ComposterCard.class.getResourceAsStream("/assets/skyglass/data/composter.json")) {
			if (in != null) {
				JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("organic").entrySet()) base.put(e.getKey(), e.getValue().getAsDouble());
				for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("fuel").entrySet()) f.put(e.getKey(), e.getValue().getAsDouble());
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Composter data could not be read: {}", e.toString());
		}
		Map<String, Double> all = new HashMap<>(base);
		Map<String, Double> memo = new HashMap<>(base);
		for (String id : ForgeData.all()) {
			if (!(id.startsWith("ENCHANTED_") || COMPACT.contains(id)) || NOT.contains(id)) continue;
			double v = derive(id, memo, new HashSet<>(), 0);
			if (v > 0) all.put(id, v);
		}
		matter = all;
		fuel = f;
	}

	/** Organic matter of an item made of one crop (form) only, from its recipe; -1 when it is not one. */
	private static double derive(String id, Map<String, Double> memo, Set<String> busy, int depth) {
		Double known = memo.get(id);
		if (known != null) return known;
		if (depth > 6 || !busy.add(id)) return -1;
		ForgeData.Recipe r = ForgeData.recipe(id);
		double v = -1;
		if (r != null && !r.npc() && !r.forge() && r.count() > 0 && !r.inputs().isEmpty()) {
			String only = null;
			long n = 0;
			for (ForgeData.Ing i : r.inputs()) {
				if (only != null && !only.equals(i.id())) { // a second ingredient: not a compacted crop
					only = null;
					break;
				}
				only = i.id();
				n += i.amount();
			}
			if (only != null && !ForgeData.COINS.equals(only)) {
				double each = derive(only, memo, busy, depth + 1);
				if (each > 0) v = each * n / r.count();
			}
		}
		busy.remove(id);
		memo.put(id, v);
		return v;
	}

	/** The amount per item of an id as the Bazaar, the sacks or NEU write it ("INK_SACK:3" / "INK_SACK-3"). */
	private static double per(Map<String, Double> m, String id) {
		Double v = m.get(id);
		if (v == null) v = m.get(id.replace(':', '-'));
		return v == null ? 0 : v;
	}

	// ------------------------------------------------------------------------------------------------ the card

	private record Pick(String id, double amount, double value) {
	}

	private static Widget build() {
		load();
		GlassConfig c = GlassConfig.get();
		boolean ironman = !c.priceBazaar && !c.priceBin && !c.priceAvg;
		Widget w = Widget.of("composter", Signs.SPROUT, Hues.FARMING, "Composter", W).trailing(ironman ? "your items" : "Bazaar");
		if (ironman) {
			List<Pick> om = held(matter), fu = held(fuel);
			double total = 0, ft = 0;
			for (Pick p : om) total += p.value();
			for (Pick p : fu) ft += p.value();
			w.hero(Prices.fmt(total), "organic matter").heroColor(0xFF000000 | Hues.FARMING);
			if (om.isEmpty()) w.caption("No crops seen yet - open your sacks once");
			w.band(Signs.SPROUT, "Organic matter", Hues.FARMING);
			for (int i = 0; i < Math.min(5, om.size()); i++) {
				Pick p = om.get(i);
				w.row(icon(p.id()), ForgeData.name(p.id()), Ui.LABEL, Prices.fmt(p.value()), Prices.fmt(p.amount()) + "x");
			}
			if (!fu.isEmpty()) {
				w.band(Signs.DROP, "Fuel", Hues.FORGE, Prices.fmt(ft));
				for (int i = 0; i < Math.min(3, fu.size()); i++) {
					Pick p = fu.get(i);
					w.row(icon(p.id()), ForgeData.name(p.id()), Ui.LABEL, Prices.fmt(p.value()), Prices.fmt(p.amount()) + "x");
				}
			}
			w.foot("Sacks, storage and inventory as SkyGlass saw them");
		} else {
			List<Pick> om = cheapest(matter), fu = cheapest(fuel);
			w.band(Signs.SPROUT, "Organic matter", Hues.FARMING, "per 1,000");
			if (om.isEmpty()) w.foot("No Bazaar prices yet");
			for (int i = 0; i < Math.min(5, om.size()); i++) {
				Pick p = om.get(i);
				w.row(icon(p.id()), ForgeData.name(p.id()), Ui.LABEL, Prices.fmt(p.value()), "");
			}
			if (!fu.isEmpty()) {
				w.band(Signs.DROP, "Fuel", Hues.FORGE, "per 1,000");
				for (int i = 0; i < Math.min(3, fu.size()); i++) {
					Pick p = fu.get(i);
					w.row(icon(p.id()), ForgeData.name(p.id()), Ui.LABEL, Prices.fmt(p.value()), "");
				}
			}
			w.foot("Instant buy, the cheapest first");
		}
		return w;
	}

	private static net.minecraft.world.item.ItemStack icon(String id) {
		net.minecraft.world.item.ItemStack st = Icons.of(id);
		return st != null ? st : Icons.of(id.replace('-', ':'));
	}

	/** Every item with a Bazaar price: coins per 1,000 organic matter (or fuel), the cheapest first. */
	private static List<Pick> cheapest(Map<String, Double> m) {
		List<Pick> out = new ArrayList<>();
		for (Map.Entry<String, Double> e : m.entrySet()) {
			double[] bz = Prices.bazaar(e.getKey().replace('-', ':'));
			if (bz == null || bz[0] <= 0 || e.getValue() <= 0) continue;
			out.add(new Pick(e.getKey(), e.getValue(), bz[0] / e.getValue() * 1000));
		}
		out.sort(Comparator.comparingDouble(Pick::value));
		return out;
	}

	/** What you hold of them (sacks, storage, inventory): how many and how much that gives, the most first. */
	private static List<Pick> held(Map<String, Double> m) {
		List<Pick> out = new ArrayList<>();
		for (Map.Entry<String, Long> e : Stock.seen().entrySet()) {
			if (e.getValue() <= 0) continue;
			double each = per(m, e.getKey());
			if (each > 0) out.add(new Pick(e.getKey().replace(':', '-'), e.getValue(), each * e.getValue()));
		}
		out.sort(Comparator.comparingDouble(Pick::value).reversed());
		return out;
	}
}
