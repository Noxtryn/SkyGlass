package dev.skyglass.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The Chicken Race in Jerry's Workshop, the parkour for the Frozen Chicken talisman (11.12.2026): the same guide as Guildford's races
 * ({@link HubRaces}, {@link RaceTracker}) - a line along the next stretch, a box on the next point, and above it the stretch you are on.
 * Only a display: it moves nothing. The points are in data/frozen_chicken_race.json - from the owner's own recording, as no MIT source
 * has them; while the file has none, nothing is drawn. Off by default, nothing outside Jerry's Workshop, the position checked every
 * other tick, at most a handful of lines a frame.
 */
public final class ChickenRace {
	private ChickenRace() {
	}

	static final String DATA = "/assets/skyglass/data/frozen_chicken_race.json";
	private static RaceTracker tracker;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ChickenRace::tick);
	}

	/** The race from the shipped file; empty while it has no points yet. */
	static List<RaceTracker.Route> routes() {
		try (var in = ChickenRace.class.getResourceAsStream(DATA)) {
			if (in == null) return List.of();
			return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Chicken Race points could not be read: {}", e.toString());
			return List.of();
		}
	}

	/** {"points": ["x:y:z", ...]} - the start first, the finish last. Fewer than two points: no race. */
	static List<RaceTracker.Route> parse(Reader json) {
		JsonObject o = JsonParser.parseReader(json).getAsJsonObject();
		JsonArray a = o.getAsJsonArray("points");
		if (a == null) return List.of();
		double[][] pts = HubRaces.points(a);
		return pts.length > 1 ? List.of(new RaceTracker.Route("Chicken Race", pts)) : List.of();
	}

	/** The stretch you are on, counted from one: having reached point {@code from}, you run stretch from+1 of the route's. */
	static String section(RaceTracker.Route r, int from) {
		int stretches = r.pts().length - 1;
		return (Math.min(from, stretches - 1) + 1) + " / " + stretches;
	}

	private static boolean on() {
		if (!GlassConfig.get().chickenRace) return false;
		try {
			return BoardReader.island() == Island.WINTER;
		} catch (RuntimeException e) {
			return false;
		}
	}

	private static void tick(Minecraft mc) {
		if (ticks++ % 2 != 0) return;
		if (mc.player == null || !on()) {
			if (tracker != null) tracker.clear();
			return;
		}
		if (tracker == null) tracker = new RaceTracker(routes());
		Vec3 p = mc.player.position();
		tracker.update(p.x, p.y, p.z, System.currentTimeMillis());
	}

	public static void emit() {
		if (tracker == null || !on()) return;
		HubRaces.draw(tracker, (r, from, many) -> section(r, from));
	}
}
