package dev.skyglass.events;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.nav.Navigator;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where Hoppity's eggs can lie (3.2, phase 1 of docs/PHASES-3X.md): every island has fifteen places an egg may appear at (the Hub
 * seventeen) - the SkyHanni-REPO's list (MIT, data/hoppity_eggs.json). {@code /skyglass eggs} shows them on the island you are on as
 * pink boxes and guides you to the nearest one you have not been to; a place where you just found an egg (or were told you already
 * collected it) goes dim until the next egg appears. It shows where to look - it does not know at which of the places the egg is.
 */
public final class EggSpots {
	private EggSpots() {
	}

	private static final int PINK = 0xFF7AD9;
	private static final String TARGET = "Egg place";
	private static Map<Island, List<Vec3>> spots;
	/** Places you have been to since the last egg appeared. */
	private static final Set<Long> visited = new HashSet<>();
	private static boolean guiding;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(EggSpots::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay) return;
			String t = msg.getString();
			if (t.indexOf("Chocolate") < 0) return;
			if (t.contains("Egg has appeared")) visited.clear(); // a new egg: every place is worth a look again
			else if (t.contains("HOPPITY'S HUNT You found a Chocolate") || t.contains("already collected this Chocolate")) markNearest();
		});
	}

	private static Island keyIsland(String key) {
		return switch (key) {
			case "HUB" -> Island.HUB;
			case "CRIMSON_ISLE" -> Island.CRIMSON;
			case "GOLD_MINES" -> Island.GOLD_MINE;
			case "DEEP_CAVERNS" -> Island.DEEP_CAVERNS;
			case "DUNGEON_HUB" -> Island.DUNGEON_HUB;
			case "SPIDER_DEN" -> Island.SPIDER;
			case "DWARVEN_MINES" -> Island.DWARVEN;
			case "THE_END" -> Island.END;
			case "THE_PARK" -> Island.PARK;
			case "CRYSTAL_HOLLOWS" -> Island.HOLLOWS;
			case "THE_FARMING_ISLANDS" -> Island.FARMING;
			case "BACKWATER_BAYOU" -> Island.BAYOU;
			case "GALATEA" -> Island.GALATEA;
			case "LOTUS_ATOLL" -> Island.LOTUS;
			case "TORRHUS_CANYON" -> Island.TORRHUS;
			default -> null;
		};
	}

	private static List<Vec3> here() {
		if (spots == null) {
			Map<Island, List<Vec3>> m = new EnumMap<>(Island.class);
			try (var in = EggSpots.class.getResourceAsStream("/assets/skyglass/data/hoppity_eggs.json")) {
				if (in != null) {
					JsonObject o = JsonParser.parseReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
					for (var e : o.entrySet()) {
						Island isl = keyIsland(e.getKey());
						if (isl == null) continue;
						List<Vec3> l = new ArrayList<>();
						for (JsonElement p : e.getValue().getAsJsonArray()) {
							var a = p.getAsJsonArray();
							l.add(new Vec3(a.get(0).getAsInt() + 0.5, a.get(1).getAsInt() + 0.5, a.get(2).getAsInt() + 0.5));
						}
						m.put(isl, l);
					}
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Hoppity's egg places could not be read: {}", e.toString());
			}
			spots = m;
		}
		try {
			List<Vec3> l = spots.get(BoardReader.island());
			return l == null ? List.of() : l;
		} catch (RuntimeException e) {
			return List.of();
		}
	}

	private static boolean seen(Vec3 v) {
		return visited.contains(BlockPos.containing(v).asLong());
	}

	private static Vec3 nearestOpen(Vec3 me, List<Vec3> list) {
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (Vec3 s : list) {
			if (seen(s)) continue;
			double d = s.distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		return best;
	}

	private static void tick(Minecraft mc) {
		if (!guiding || mc.player == null || ticks++ % 20 != 0) return;
		List<Vec3> list = here();
		Navigator.Target t = Navigator.target();
		boolean mine = t != null && t.name().equals(TARGET);
		Vec3 me = mc.player.position();
		for (Vec3 s : list) if (!seen(s) && s.distanceToSqr(me) < 3 * 3) visited.add(BlockPos.containing(s).asLong()); // you stood at it: nothing here
		Vec3 next = nearestOpen(me, list);
		if (next == null) {
			if (mine) Navigator.stop();
		} else if (!mine || t.pos().distanceTo(next) > 0.5) Navigator.go(new Navigator.Target(TARGET, next, PINK, 2.0, true));
	}

	private static void markNearest() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 me = mc.player.position();
		for (Vec3 s : here()) if (s.distanceToSqr(me) < 8 * 8) visited.add(BlockPos.containing(s).asLong());
	}

	/** /skyglass eggs: show the egg places of this island and guide to the nearest - or, the second time, hide them again. */
	public static String toggle() {
		if (!guiding && here().isEmpty()) return "SkyGlass knows no egg places on this island.";
		guiding = !guiding;
		if (!guiding) {
			Navigator.Target t = Navigator.target();
			if (t != null && t.name().equals(TARGET)) Navigator.stop();
			return "Egg places off.";
		}
		ticks = 0;
		return "Showing the " + here().size() + " places an egg can lie at on this island - the way leads to the nearest one you have not been to. /sg eggs again turns it off.";
	}

	public static void emit() {
		if (!guiding) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 me = mc.player.position();
		for (Vec3 s : here()) {
			if (s.distanceToSqr(me) > 160 * 160) continue;
			boolean f = seen(s);
			int c = f ? 0x8A94A6 : PINK;
			Gizmos.cuboid(new AABB(s.x - 0.3, s.y - 0.3, s.z - 0.3, s.x + 0.3, s.y + 0.3, s.z + 0.3),
					GizmoStyle.strokeAndFill((f ? 0x70000000 : 0xF0000000) | c, 2.2f, (f ? 0x18000000 : 0x50000000) | c)).setAlwaysOnTop();
		}
	}
}
