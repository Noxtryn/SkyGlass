package dev.skyglass.mmm;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Your records per money making method, kept in config/skyglass/mmm.json: the best coins per hour and the best session. A record is
 * what a session is measured against - the pace turns gold when you are above it.
 */
public final class MoneyRecords {
	private MoneyRecords() {
	}

	/** One method's records (0 = none yet). */
	public static final class Rec {
		public double bestHour;
		public double bestSession;
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Map<String, Rec> all;
	private static boolean dirty;
	private static long savedAt;

	private static Path file() {
		return GlassConfig.dir().resolve("mmm.json");
	}

	public static synchronized Rec of(String method) {
		if (all == null) {
			all = new HashMap<>();
			try {
				if (Files.exists(file())) {
					Map<String, Rec> m = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), new TypeToken<Map<String, Rec>>() { }.getType());
					if (m != null) all.putAll(m);
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Money making records could not be read: {}", e.toString());
			}
		}
		return all.computeIfAbsent(method, k -> new Rec());
	}

	/** A record changed: written at most every half minute (and when the game closes). */
	static synchronized void changed() {
		dirty = true;
		if (System.currentTimeMillis() - savedAt > 30_000) flush();
	}

	public static synchronized void flush() {
		if (!dirty || all == null) return;
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			Files.writeString(file(), GSON.toJson(all), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Money making records could not be saved: {}", e.toString());
		}
	}
}
