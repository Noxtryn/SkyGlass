package dev.skyglass.map;

import dev.skyglass.SkyGlass;
import dev.skyglass.board.Island;
import dev.skyglass.mining.TunnelOres;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Npcs;
import dev.skyglass.nav.Waypoints;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * What both maps ask about the place you are at (24.12.2026): the island's map - made away from the game's thread when you arrive, forgotten when nobody
 * looks at one any more -, your waypoints on it and the way you are led. On the game's thread only.
 */
final class MapHere {
	private MapHere() {
	}

	private static Island island = Island.UNKNOWN;
	/** Which world the mineshaft is that the map is of: every one of them is another. */
	private static int shaft;
	/** The island, and the part of it with paths of its own (the Glacite Tunnels). */
	private static MapData whole, tunnels;
	private static boolean coming;
	private static long asked;

	/**
	 * The map of where you are, in the Glacite Tunnels theirs; null where there is none, and for a moment after you came to another island. A dungeon and Kuudra
	 * have none, and get none (the owner, 26.12.2026) - a mineshaft has one, around the spot you came in at.
	 */
	static MapData map(Island is, Vec3 me) {
		asked = System.currentTimeMillis();
		if (is == null || is == Island.CATACOMBS || is == Island.KUUDRA) is = Island.UNKNOWN;
		if (is == Island.MINESHAFT) {
			int world = System.identityHashCode(Minecraft.getInstance().level);
			if (island != is || shaft != world) arrived(is, MapData.shaft(me.x, me.y, me.z), null);
			shaft = world;
			return whole;
		}
		if (is != island) arrive(is);
		return tunnels != null && IslandGraph.inTunnels(me) ? tunnels : whole;
	}

	/** The map of this island is being made right now. */
	static boolean coming() {
		return coming;
	}

	/** Whether this map is that of the Glacite Tunnels, not of the island they belong to. */
	static boolean tunnels(MapData d) {
		return d != null && d == tunnels;
	}

	private static void arrive(Island is) {
		island = is;
		whole = tunnels = null;
		coming = is != Island.UNKNOWN;
		if (coming) MapPainter.run(() -> { // the first time the paths of all islands are read from the jar: not on the game's thread
			MapData all = null, under = null;
			try {
				all = MapData.of(is, false);
				under = is == Island.DWARVEN ? MapData.of(is, true) : null;
			} catch (RuntimeException e) {
				SkyGlass.LOGGER.warn("The map of {} could not be made", is, e);
			}
			MapData main = all, part = under;
			Minecraft.getInstance().execute(() -> {
				if (island == is) arrived(is, main, part);
			});
		});
	}

	/** The maps of this island are there. */
	static void arrived(Island is, MapData main, MapData part) {
		island = is;
		whole = main;
		tunnels = part;
		coming = false;
	}

	/** Every few seconds: a map nobody asked for in the meantime is given back. */
	static void tidy() {
		if (island != Island.UNKNOWN && Math.abs(System.currentTimeMillis() - asked) > 15_000) arrived(Island.UNKNOWN, null, null);
	}

	/** Your waypoints on this island, each in its colour. */
	static List<MapData.Mark> own() {
		List<MapData.Mark> out = new ArrayList<>();
		for (Waypoints.Wp w : Waypoints.here()) out.add(new MapData.Mark(MapData.OWN, w.name(), w.x() + 0.5, w.y(), w.z() + 0.5, Waypoints.color(w)));
		return out;
	}

	/** Starts the way to something on the map, as {@code /sg goto} does; what to say. */
	static String go(MapData.Mark m) {
		stop();
		Vec3 to = new Vec3(m.x(), m.y(), m.z());
		int rgb = m.kind() == MapData.OWN ? m.rgb() : MapWay.LINE;
		double close = m.kind() == MapData.OWN ? 1.5 : m.kind() == MapData.NPC ? 3 : 4;
		if (!IslandGraph.goPoint(m.name(), to, rgb, close)) Navigator.go(new Navigator.Target(m.name(), to, rgb, close, false));
		return "The way to " + m.name();
	}

	/** Nobody leads you any more. */
	static void stop() {
		TunnelOres.stop();
		Npcs.stop();
		Navigator.stop();
	}

	/** The way you are led right now, its points at least {@code step} blocks apart; null when you are not. */
	static MapWay way(Vec3 me, double step) {
		Navigator.Target t = Navigator.target();
		return t == null ? null : MapWay.of(me, Navigator.ahead(me), Navigator.goal(), t.name(), step);
	}
}
