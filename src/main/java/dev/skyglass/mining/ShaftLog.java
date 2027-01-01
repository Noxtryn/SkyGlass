package dev.skyglass.mining;

import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.util.Saver;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What pays best at Gemstone Shafting (1.1.2027, phase 5): only the gemstones of the tunnels, the mineshafts on top, or their corpses too. Made of
 * your own rounds alone, kept in config/skyglass/shaftlog.json. Money and time are added up and divided once, so a short lucky round weighs
 * no more than it lasted, and the search for a mineshaft is part of its price - portals you missed included. It says nothing before there
 * are enough rounds. {@code /sg shafting} lists it, the gemstone card names the best way.
 */
public final class ShaftLog {
	private ShaftLog() {
	}

	/** Some rounds of one kind together. */
	static final class Sum {
		int n;
		long ms;
		double coins;

		void add(long ms, double coins) {
			n++;
			this.ms += ms;
			this.coins += coins;
		}
	}

	static final class Data {
		/** In the tunnels: {@code n} is the portals found. */
		Sum search = new Sum();
		/** Visits without a corpse looted, and with. */
		Sum plain = new Sum(), corpses = new Sum();
		Map<String, Sum> types = new TreeMap<>(), stones = new TreeMap<>();
		/** What the last visits brought, for the one in the middle. */
		List<Double> visits = new ArrayList<>();

		private boolean whole() {
			return search != null && plain != null && corpses != null && types != null && stones != null && visits != null && !types.containsValue(null) && !stones.containsValue(null)
					&& !visits.contains(null);
		}
	}

	/** One way to spend the time: coins an hour. */
	public record Way(String name, double perHour, int rounds) {
	}

	static final long ENOUGH_MS = 20 * 60_000, STONE_MS = 10 * 60_000;
	static final int ENOUGH = 3, KEPT = 100;

	private static Data data;
	private static boolean dirty;
	private static long savedAt;

	private static Path file() {
		return GlassConfig.dir().resolve("shaftlog.json");
	}

	static Data get() {
		if (data != null) return data;
		try {
			if (Files.exists(file())) data = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("The mineshaft rounds could not be read: {}", e.toString());
		}
		if (data == null || !data.whole()) data = new Data();
		return data;
	}

	public static void clear() {
		data = new Data();
		dirty = true;
		flush();
	}

	public static void flush() {
		if (!dirty || data == null) return;
		dirty = false;
		savedAt = System.currentTimeMillis();
		Saver.write(file(), new Gson().toJson(data));
	}

	private static void changed() {
		dirty = true;
		if (System.currentTimeMillis() - savedAt > 60_000) flush();
	}

	// ------------------------------------------------------------------------------------------------- what comes in --

	static void searched(String gem, long ms) {
		time(get(), gem, ms);
		changed();
	}

	static void time(Data d, String gem, long ms) {
		d.search.ms += ms;
		if (!gem.isEmpty()) d.stones.computeIfAbsent(gem, k -> new Sum()).ms += ms;
	}

	static void earned(String id, double coins) {
		money(get(), id, coins);
		changed();
	}

	/** {@code id} "FINE_ONYX_GEM" is Onyx' money, whatever you break right now: the sacks tell late. */
	static void money(Data d, String id, double coins) {
		d.search.coins += coins;
		if (!id.endsWith("_GEM")) return;
		for (Map.Entry<String, Sum> e : d.stones.entrySet()) if (id.contains("_" + e.getKey().toUpperCase(java.util.Locale.ROOT) + "_")) e.getValue().coins += coins;
	}

	static void portal() {
		get().search.n++;
		changed();
	}

	static void visited(String type, int corpses, long ms, double coins) {
		visit(get(), type, corpses, ms, coins);
		dirty = true;
		flush();
	}

	static void visit(Data d, String type, int corpses, long ms, double coins) {
		(corpses > 0 ? d.corpses : d.plain).add(ms, coins);
		if (!type.isEmpty()) d.types.computeIfAbsent(type, k -> new Sum()).add(ms, coins);
		d.visits.add(coins);
		if (d.visits.size() > KEPT) d.visits.remove(0);
	}

	// --------------------------------------------------------------------------------------------------- what it says --

	static double perHour(double coins, double ms) {
		return ms <= 0 ? 0 : coins * 3_600_000 / ms;
	}

	/** The ways known well enough, the best first. */
	static List<Way> ways(Data d) {
		List<Way> out = new ArrayList<>();
		if (d.search.ms >= ENOUGH_MS) {
			out.add(new Way("Gemstones only", perHour(d.search.coins, d.search.ms), 0));
			if (d.search.n >= ENOUGH) {
				way(out, "Mineshafts", d, d.plain);
				way(out, "With corpses", d, d.corpses);
			}
		}
		out.sort((a, b) -> Double.compare(b.perHour(), a.perHour()));
		return out;
	}

	/** An average search and an average visit of this kind. */
	private static void way(List<Way> out, String name, Data d, Sum s) {
		if (s.n < ENOUGH) return;
		out.add(new Way(name, perHour(d.search.coins / d.search.n + s.coins / s.n, d.search.ms / (double) d.search.n + s.ms / (double) s.n), s.n));
	}

	/** The best way, once there are two to compare; else null. */
	public static Way best() {
		List<Way> w = ways(get());
		return w.size() < 2 ? null : w.get(0);
	}

	static double median(List<Double> l) {
		if (l.isEmpty()) return 0;
		List<Double> s = new ArrayList<>(l);
		s.sort(null);
		int m = s.size() / 2;
		return s.size() % 2 == 1 ? s.get(m) : (s.get(m - 1) + s.get(m)) / 2;
	}

	/** The answer to /sg shafting. */
	public static List<String> lines() {
		return lines(get());
	}

	static List<String> lines(Data d) {
		List<String> out = new ArrayList<>();
		int visits = d.plain.n + d.corpses.n;
		if (d.search.ms < 60_000 && visits == 0) {
			out.add("No rounds yet - mine gemstones in the Glacite Tunnels and SkyGlass measures them.");
			return out;
		}
		out.add("Gemstone Shafting: " + minutes(d.search.ms) + " in the tunnels, " + d.search.n + (d.search.n == 1 ? " portal, " : " portals, ") + visits + (visits == 1 ? " visit" : " visits"));
		List<Way> ways = ways(d);
		for (Way w : ways) out.add((w == ways.get(0) && ways.size() > 1 ? "Best: " : "") + w.name() + " ≈ " + coins(w.perHour()) + "/h" + (w.rounds() > 0 ? " (" + w.rounds() + " visits, search included)" : ""));
		if (ways.size() < 3) out.add("To compare all ways: 20 min in the tunnels, 3 portals, 3 visits without and 3 with corpses.");
		if (visits >= ENOUGH) out.add("A usual visit brings ≈ " + coins(median(d.visits)) + " (the middle of the last " + d.visits.size() + ")");
		list(out, "Stones by money: ", d.stones, STONE_MS, 1, false);
		list(out, "Mineshafts by money: ", d.types, 0, 2, true);
		return out;
	}

	/** The three that pay most an hour, of those seen long or often enough. */
	private static void list(List<String> out, String head, Map<String, Sum> of, long ms, int n, boolean shaft) {
		List<Map.Entry<String, Sum>> l = new ArrayList<>(of.entrySet());
		l.removeIf(e -> e.getValue().ms < ms || shaft && e.getValue().n < n || e.getValue().coins <= 0);
		if (l.isEmpty()) return;
		l.sort((a, b) -> Double.compare(perHour(b.getValue().coins, b.getValue().ms), perHour(a.getValue().coins, a.getValue().ms)));
		StringBuilder b = new StringBuilder(head);
		for (int i = 0; i < Math.min(3, l.size()); i++) {
			Sum s = l.get(i).getValue();
			String name = l.get(i).getKey();
			b.append(i > 0 ? " · " : "").append(shaft ? ShaftType.name(name) : name).append(' ').append(coins(perHour(s.coins, s.ms))).append("/h");
			if (shaft) b.append(" (").append(s.n).append(')');
		}
		out.add(b.toString());
	}

	private static String coins(double v) {
		return (v < 0 ? "-" : "") + Prices.fmt(Math.abs(v));
	}

	private static String minutes(long ms) {
		long m = ms / 60_000;
		return m < 60 ? m + " min" : m / 60 + "h " + m % 60 + "m";
	}
}
