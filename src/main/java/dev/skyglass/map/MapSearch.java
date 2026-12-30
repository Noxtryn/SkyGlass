package dev.skyglass.map;

import dev.skyglass.map.MapData.Mark;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Finds what is on the big map by its name (24.12.2026): NPCs, warps, areas, places and your waypoints. Pure, tested. */
final class MapSearch {
	private record Entry(Mark mark, String name) {
	}

	private final List<Entry> all = new ArrayList<>();

	MapSearch(List<Collection<Mark>> of) {
		for (Collection<Mark> l : of) for (Mark m : l) all.add(new Entry(m, plain(m.name())));
	}

	/** Small letters without their accents, and nothing between the words but a space: "stillgore chateau" finds "Stillgore Château", "shens" finds "Shen's". */
	static String plain(String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("[\\p{M}'’]", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9#]+", " ").strip();
	}

	/** How well a name fits: 0 it is what was typed, 1 it begins with it, 2 one of its words does, 3 it has all of the words in it, 9 it does not fit. */
	static int rank(String name, String typed) {
		if (name.equals(typed)) return 0;
		if (name.startsWith(typed)) return 1;
		if (name.contains(" " + typed)) return 2;
		for (String w : typed.split(" ")) if (!name.contains(w)) return 9;
		return 3;
	}

	/** What fits, the best first, of equally good ones the nearest to (x, z). Nothing typed: nothing. */
	List<Mark> find(String typed, double x, double z) {
		String q = plain(typed);
		if (q.isEmpty()) return List.of();
		record Hit(Mark mark, int rank, double far) {
		}
		List<Hit> out = new ArrayList<>();
		for (Entry e : all) {
			int r = rank(e.name(), q);
			if (r < 9) out.add(new Hit(e.mark(), r, Math.hypot(e.mark().x() - x, e.mark().z() - z)));
		}
		out.sort(Comparator.comparingInt(Hit::rank).thenComparingDouble(Hit::far));
		return out.stream().map(Hit::mark).toList();
	}
}
