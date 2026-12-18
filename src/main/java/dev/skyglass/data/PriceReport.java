package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.SignHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public final class PriceReport {
	private static final String HELP = "/sg quote [quantity] <item or ID> · example: /sg quote 3st Enchanted Coal";

	private PriceReport() {
	}

	static List<String> resolve(Map<String, String> names, String name) {
		String key = name.toUpperCase(Locale.ROOT);
		if (names.containsKey(key)) {
			return List.of(key);
		} else {
			List<String> exact = new ArrayList<>();
			List<String> partial = new ArrayList<>();

			for (Entry<String, String> entry : names.entrySet()) {
				String title = entry.getValue();
				if (title.equalsIgnoreCase(name)) {
					exact.add(entry.getKey());
				} else if (title.toUpperCase(Locale.ROOT).contains(key) || entry.getKey().contains(key)) {
					partial.add(entry.getKey());
				}
			}

			return (exact.isEmpty() ? partial : exact).stream().sorted().limit(6L).toList();
		}
	}

	public static List<String> quote(String query) {
		if (!query.isBlank() && !query.equalsIgnoreCase("help")) {
			String[] words = query.strip().split("\\s+", 2);
			Double amount = words.length == 2 ? SignHelper.quantity(words[0], 0L) : null;
			int n = amount == null ? 1 : amount.intValue();
			String name = amount == null ? query.strip() : words[1];
			Map<String, String> names = Prices.names();
			List<String> ids = resolve(names, name);
			if (ids.size() > 1) {
				return List.of("Choose an ID · " + String.join(", ", ids));
			} else {
				String id = ids.isEmpty() ? name.toUpperCase(Locale.ROOT).replace(' ', '_') : ids.getFirst();
				boolean market = !GlassConfig.get().ironman();
				List<String> lines = new ArrayList<>();
				lines.add(names.getOrDefault(id, id) + " × " + n + " · base item · before fees");
				double[] bz = market ? Prices.bazaar(id) : null;
				lines.addAll(compare(n, bz, Prices.npc(id), Prices.motes(id)));
				Double bin = market ? Prices.freshBin(id) : null;
				if (valid(bin)) {
					lines.add(amount("Lowest BIN", bin, n));

					for (int days : new int[]{1, 3}) {
						Double avg = Prices.avg(id, days);
						if (valid(avg)) {
							lines.add(String.format(Locale.ROOT, "%dd average %s · BIN %+.1f%%", days, Prices.fmt(avg), 100.0 * (bin / avg - 1.0)));
						}
					}
				}

				return lines.size() == 1 ? List.of("No available prices for " + id, "/sg quote [quantity] <item or ID> · example: /sg quote 3st Enchanted Coal") : lines;
			}
		} else {
			return List.of("/sg quote [quantity] <item or ID> · example: /sg quote 3st Enchanted Coal");
		}
	}

	private static boolean valid(Double price) {
		return price != null && Double.isFinite(price) && price > 0.0;
	}

	private static String amount(String label, double price, int n) {
		return label + " · " + Prices.fmt(price) + " each" + (n > 1 ? " · " + Prices.fmt(price * n) + " total" : "");
	}

	static List<String> compare(int n, double[] bz, Double npc, Double motes) {
		List<String> lines = new ArrayList<>();
		double buy = bz != null && bz.length > 0 ? bz[0] : 0.0;
		double sell = bz != null && bz.length > 1 ? bz[1] : 0.0;
		if (valid(buy)) {
			lines.add(amount("Instant buy", buy, n));
		}

		if (valid(sell)) {
			lines.add(amount("Instant sell", sell, n));
		}

		if (valid(buy) && valid(sell)) {
			lines.add(String.format(Locale.ROOT, "Spread · %s coins total · %.2f%% of buy", Prices.fmt((buy - sell) * n), 100.0 * (buy - sell) / buy));
		}

		if (valid(npc)) {
			lines.add(amount("NPC coins", npc, n));
			if (valid(sell)) {
				lines.add("NPC vs instant sell · " + (npc > sell ? "+" : "") + Prices.fmt((npc - sell) * n) + " coins total");
			}
		}

		if (valid(motes)) {
			lines.add(amount("Motes", motes, n));
		}

		return lines;
	}
}
