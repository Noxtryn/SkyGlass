package dev.skyglass.nav;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Guildford's races in the Dungeon Hub (5.6): a line along the next stretch and a box on the next point, from the SkyHanni-REPO's
 * points (MIT, data/dungeon_hub_races.json - only the "no items, no way back" setting has points). Only a display: it moves nothing.
 * Stand on the start plate and every race is armed; as you run, the ways you leave drop away (see {@link RaceTracker}). Off by
 * default, nothing outside the Dungeon Hub, at most a few lines a frame, the position checked every other tick.
 */
public final class HubRaces {
	private HubRaces() {
	}

	/** The setting with points: no pearls or abilities, no way back. */
	static final String VARIANT = "nothing:no_return";
	private static final int[] COLORS = {0xFFC14D, 0x5EC8FF, 0x6BE68A, 0xFF7AC6};
	/** How many stretches ahead are drawn. */
	private static final int SHOWN = 5;
	private static RaceTracker tracker;
	private static int ticks;
	/** The race the action bar names ("Precursor Ruins") and when it last did; the timer there ticks while you run. */
	private static volatile String named;
	private static volatile long namedAt;
	/** The name is trusted this long after the action bar last showed it. */
	static final long NAMED_MS = 3000;
	/** "PRECURSOR RUINS RACE 00:05.443" - the name in capitals, then RACE and the running time. */
	private static final java.util.regex.Pattern RACE_BAR = java.util.regex.Pattern.compile("\\b([A-Z][A-Z ]*[A-Z]) RACE \\d+:\\d+");

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HubRaces::tick);
	}

	static List<RaceTracker.Route> routes() {
		List<RaceTracker.Route> out = new ArrayList<>();
		try (var in = HubRaces.class.getResourceAsStream("/assets/skyglass/data/dungeon_hub_races.json")) {
			if (in == null) return out;
			JsonObject races = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("races");
			for (var e : races.entrySet()) {
				JsonElement v = e.getValue().getAsJsonObject().get(VARIANT);
				if (v == null) continue;
				double[][] pts = points(v.getAsJsonArray());
				if (pts.length > 1) out.add(new RaceTracker.Route(title(e.getKey()), pts));
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Dungeon Hub races could not be read: {}", e.toString());
		}
		return out;
	}

	/** Points written "x:y:z" (a block; x and z go to its middle), as in the SkyHanni-REPO. Also used by {@link ChickenRace}. */
	static double[][] points(com.google.gson.JsonArray a) {
		List<double[]> pts = new ArrayList<>();
		for (JsonElement p : a) {
			String[] s = p.getAsString().split(":");
			if (s.length == 3) pts.add(new double[]{Double.parseDouble(s[0]) + 0.5, Double.parseDouble(s[1]), Double.parseDouble(s[2]) + 0.5});
		}
		return pts.toArray(new double[0][]);
	}

	/** Called with each action bar (plain text): remembers the race it names. */
	public static void onActionBar(String plain) {
		String name = raceIn(plain);
		if (name == null) return;
		named = name;
		namedAt = System.currentTimeMillis();
	}

	/** "PRECURSOR RUINS RACE 00:05.443   1577/1577✎ Mana" -> "Precursor Ruins"; null when no race is running. */
	static String raceIn(String plain) {
		if (plain == null || plain.indexOf("RACE") < 0) return null;
		java.util.regex.Matcher m = RACE_BAR.matcher(plain.replaceAll("§.", ""));
		return m.find() ? title(m.group(1).trim().toLowerCase(java.util.Locale.ROOT).replace(' ', '_')) : null;
	}

	/** "precursor_ruins" -> "Precursor Ruins". */
	static String title(String key) {
		StringBuilder b = new StringBuilder();
		for (String w : key.split("_")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}

	private static boolean on() {
		if (!GlassConfig.get().hubRaces) return false;
		try {
			return BoardReader.island() == Island.DUNGEON_HUB;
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
		long now = System.currentTimeMillis();
		tracker.update(p.x, p.y, p.z, now);
		String race = named;
		if (race != null && now - namedAt < NAMED_MS) tracker.only(race); // the game says which race: only its way
	}

	public static void emit() {
		if (tracker == null || !on()) return;
		draw(tracker, (r, from, many) -> from == 0 || many ? r.name() : null); // which way is which, while it is not clear yet
	}

	/** What is written above the next point: the route, where you are on it, and whether more than one way is still followed. */
	interface Label {
		String of(RaceTracker.Route route, int from, boolean many);
	}

	/** The races followed: the next stretches as fading lines, a box on the next point, the label above it (none when null). */
	static void draw(RaceTracker tracker, Label label) {
		List<int[]> live = tracker.live();
		for (int[] l : live) {
			RaceTracker.Route r = tracker.route(l[0]);
			double[][] pts = r.pts();
			int c = COLORS[l[0] % COLORS.length];
			int from = l[1];
			int to = Math.min(pts.length - 1, from + SHOWN);
			for (int k = from; k < to; k++) {
				int a = k == from ? 0xF0 : Math.max(0x50, 0xF0 - (k - from) * 0x28); // fades further ahead
				Gizmos.line(at(pts[k]), at(pts[k + 1]), (a << 24) | c, 3f).setAlwaysOnTop();
			}
			Vec3 next = at(pts[Math.min(pts.length - 1, from + 1)]);
			Gizmos.cuboid(new AABB(next.x - 0.5, next.y - 0.3, next.z - 0.5, next.x + 0.5, next.y + 0.7, next.z + 0.5),
					GizmoStyle.strokeAndFill(0xF0000000 | c, 2.4f, 0x40000000 | c)).setAlwaysOnTop();
			String text = label.of(r, from, live.size() > 1);
			if (text != null)
				Gizmos.billboardText(text, next.add(0, 1.2, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.5f)).setAlwaysOnTop();
		}
	}

	/** A point a little above the ground, so the line is not hidden in the floor. */
	private static Vec3 at(double[] p) {
		return new Vec3(p[0], p[1] + 0.2, p[2]);
	}
}
