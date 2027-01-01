package dev.skyglass.mmm;

import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Saver;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * What the tracker's own numbers do not say about gemstones (31.12.2026), kept in config/skyglass/gemshaft.json: how long you were at them
 * since they have a card of their own, what was there before (its time is not known, so it is in no hourly rate), and the lifetime milestone
 * reached last - a price that jumps or a restart never celebrates one twice.
 */
final class GemLedger {
	/** The way to five trillion: always a next one in sight. */
	static final double[] MILESTONES = {1e6, 5e6, 10e6, 25e6, 50e6, 100e6, 250e6, 500e6, 1e9, 2.5e9, 5e9, 10e9, 25e9, 50e9, 100e9, 250e9, 500e9, 1e12, 2.5e12, 5e12};

	static final class Data {
		/** null: never looked. */
		Map<String, Long> before;
		long ms;
		/** The milestone reached last; -1: not known yet. */
		double reached = -1;
	}

	private static Data data;
	private static boolean dirty;
	private static long savedAt;

	private GemLedger() {
	}

	private static Path file() {
		return GlassConfig.dir().resolve("gemshaft.json");
	}

	static Data get() {
		if (data != null) return data;
		try {
			if (Files.exists(file())) data = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("The gemstone numbers could not be read: {}", e.toString());
		}
		if (data == null) data = new Data();
		return data;
	}

	/** The first look: what is there now was mined in a time nobody measured. */
	static void begin(Map<String, Long> counts) {
		if (get().before != null) return;
		data.before = new HashMap<>(counts);
		dirty = true;
	}

	static void time(long ms) {
		get().ms += ms;
		dirty = true;
		if (System.currentTimeMillis() - savedAt > 60_000) flush();
	}

	static void clear() {
		data = new Data();
		data.before = new HashMap<>();
		data.reached = 0;
		dirty = true;
		flush();
	}

	static void flush() {
		if (!dirty || data == null) return;
		dirty = false;
		savedAt = System.currentTimeMillis();
		Saver.write(file(), new Gson().toJson(data));
	}

	/** The highest milestone {@code value} has passed, 0 below the first. */
	static double passed(double value) {
		double p = 0;
		for (double m : MILESTONES) if (value >= m) p = m;
		return p;
	}

	/** The next one, the last once all are passed. */
	static double next(double value) {
		for (double m : MILESTONES) if (value < m) return m;
		return MILESTONES[MILESTONES.length - 1];
	}

	/**
	 * The milestone to celebrate now, or 0. {@code priced}: the prices are there - before that everything is worth nothing, and the first look would
	 * take the whole past for a gain. {@code mining}: something came in just now.
	 */
	static double reach(Data d, double value, boolean priced, boolean mining) {
		if (!priced) return 0;
		double p = passed(value);
		if (d.reached < 0) {
			d.reached = p;
			dirty = true;
			return 0;
		}
		if (p <= d.reached || !mining) return 0;
		d.reached = p;
		dirty = true;
		return p;
	}
}
