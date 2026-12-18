package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.SignHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class StockReport {
	private static final Set<String> MODES = Set.of("count", "missing", "share", "stacks", "need", "value");
	private static final String HELP = "/sg sacks [value|count|missing|share|stacks] [item] or /sg sacks need 10st Wheat";

	private StockReport() {
	}

	public static List<String> sacks(String query) {
		GlassConfig cfg = GlassConfig.get();
		if (cfg.ironman() && cfg.sackBazaar) {
			List<Sacks.Row> npcRows = new ArrayList<>();

			for (Sacks.Row row : Sacks.rows()) {
				Double npc = Prices.npc(row.id());
				npcRows.add(new Sacks.Row(row.name(), row.id(), row.count(), npc == null ? 0.0 : npc * row.count()));
			}

			npcRows.sort(Comparator.comparingDouble(Sacks.Row::value).reversed());
			return inventory(npcRows, query);
		} else {
			return inventory(Sacks.rows(), query);
		}
	}

	static List<String> inventory(List<Sacks.Row> rows, String query) {
		String[] words = query.strip().toLowerCase(Locale.ROOT).split("\\s+", 2);
		if (words[0].equals("help")) {
			return List.of("/sg sacks [value|count|missing|share|stacks] [item] or /sg sacks need 10st Wheat");
		} else {
			boolean modeGiven = MODES.contains(words[0]);
			String mode = modeGiven ? words[0] : "value";
			String search = query.strip().toLowerCase(Locale.ROOT);
			if (modeGiven) {
				search = words.length == 2 ? words[1] : "";
			}

			long target = 0L;
			if (mode.equals("need")) {
				String[] request = search.split("\\s+", 2);
				Double amount = SignHelper.quantity(request[0], 0L);
				if (amount == null || request.length != 2) {
					return List.of("/sg sacks [value|count|missing|share|stacks] [item] or /sg sacks need 10st Wheat");
				}

				target = amount.longValue();
				search = request[1];
			}

			List<Sacks.Row> found = new ArrayList<>();

			for (Sacks.Row row : rows) {
				if ((!mode.equals("missing") || !(row.value() > 0.0))
					&& (row.name().toLowerCase(Locale.ROOT).contains(search) || row.id().toLowerCase(Locale.ROOT).contains(search))) {
					found.add(row);
				}
			}

			if (found.isEmpty()) {
				return List.of(
					"No matching stored records. Open your sacks to refresh.", "/sg sacks [value|count|missing|share|stacks] [item] or /sg sacks need 10st Wheat"
				);
			} else if (target > 0L) {
				String key = search;
				List<Sacks.Row> exact = found.stream().filter(r -> r.name().equalsIgnoreCase(key) || r.id().equalsIgnoreCase(key)).toList();
				if (exact.size() != 1) {
					return List.of("Use an exact item name or ID. Matches: " + found.stream().limit(5L).map(Sacks.Row::id).toList());
				} else {
					Sacks.Row rowx = exact.getFirst();
					long delta = target - rowx.count();
					return List.of(rowx.name() + " · recorded " + rowx.count() + " / " + target + (delta > 0L ? " · missing " + delta : " · spare " + -delta));
				}
			} else {
				if (mode.equals("count") || mode.equals("stacks")) {
					found.sort(Comparator.comparingLong(Sacks.Row::count).reversed());
				}

				double total = found.stream().mapToDouble(Sacks.Row::value).sum();
				long count = found.stream().mapToLong(Sacks.Row::count).sum();
				long unknown = found.stream().filter(r -> r.value() <= 0.0).count();
				List<String> lines = new ArrayList<>();
				lines.add(
					"Recorded sacks · "
						+ found.size()
						+ " types · "
						+ count
						+ " items · ≈ "
						+ Prices.fmt(total)
						+ " coins"
						+ (unknown > 0L ? " · " + unknown + " unpriced" : "")
				);

				for (Sacks.Row rowx : found.stream().limit(8L).toList()) {
					String detail = rowx.value() > 0.0 ? Prices.fmt(rowx.value()) + " coins" : "unpriced";
					if (mode.equals("share") && rowx.value() > 0.0) {
						detail = detail + String.format(Locale.ROOT, " · %.1f%%", 100.0 * rowx.value() / total);
					}

					if (mode.equals("stacks")) {
						detail = rowx.count() / 64L + " × 64 + " + rowx.count() % 64L;
					}

					lines.add(rowx.name() + " × " + rowx.count() + " · " + detail);
				}

				if (found.size() > 8) {
					lines.add("Showing 8 results. Add an item name to narrow the list.");
				}

				return lines;
			}
		}
	}
}
