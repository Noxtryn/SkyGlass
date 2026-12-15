package dev.skyglass.nav;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.gui.LuckShow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Every NPC with its place (15.12.2026, asked for): the list behind {@link NpcScreen}, and the way to one. On the NPC's island the way
 * runs along the island's paths ({@link IslandGraph}); from anywhere else the choice sends the one warp there and the way starts by itself
 * on arrival. The NPCs are the SkyHanni-REPO's (MIT, the graphs' nodes tagged "npc").
 */
public final class Npcs {
	private Npcs() {
	}

	/** {@code part}: the Glacite Tunnels, a part of the Dwarven Mines with paths and a warp of its own. */
	public record Npc(String name, Island island, boolean tunnels, Vec3 pos, String words) {
		/** The island as the list names it. */
		public String place() {
			return tunnels ? "Glacite Tunnels" : island.display;
		}

		public int x() {
			return (int) Math.floor(pos.x);
		}

		public int y() {
			return (int) Math.floor(pos.y);
		}

		public int z() {
			return (int) Math.floor(pos.z);
		}
	}

	/** The islands in the order of the list. */
	private static final Island[] ORDER = {Island.HUB, Island.FARMING, Island.PARK, Island.GALATEA, Island.TORRHUS, Island.SAFARI, Island.SPIDER,
			Island.GOLD_MINE, Island.DEEP_CAVERNS, Island.DWARVEN, Island.HOLLOWS, Island.END, Island.CRIMSON, Island.DUNGEON_HUB, Island.BAYOU,
			Island.LOTUS, Island.WINTER, Island.RIFT};
	private static final int COLOR = 0x62C4FF;
	private static final double REACH = 3;
	private static final long WAIT_MS = 180_000;

	private static List<Npc> all;

	/** Chosen on another island: the way starts once you are there. */
	private static Npc waiting;
	private static long waitUntil;
	private static int there, ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Npcs::tick);
	}

	/** Every NPC, by island and name; read once, the first time it is asked for. */
	public static List<Npc> all() {
		if (all != null) return all;
		List<Npc> out = new ArrayList<>();
		for (Island is : ORDER) {
			add(out, is, false);
			if (is == Island.DWARVEN) add(out, is, true);
		}
		all = List.copyOf(out);
		return all;
	}

	private static void add(List<Npc> out, Island is, boolean tunnels) {
		List<Npc> here = new ArrayList<>();
		String place = tunnels ? "glacite tunnels" : is.display.toLowerCase(Locale.ROOT);
		for (IslandGraph.Place p : IslandGraph.npcs(is, tunnels)) {
			// the same NPC twice within a few blocks is one NPC
			boolean twice = false;
			for (Npc o : here) if (o.name().equals(p.name()) && o.pos().distanceTo(p.pos()) < 6) twice = true;
			if (!twice) here.add(new Npc(p.name(), is, tunnels, p.pos(), p.name().toLowerCase(Locale.ROOT) + " " + place));
		}
		here.sort(Comparator.comparing(n -> n.name().toLowerCase(Locale.ROOT)));
		out.addAll(here);
	}

	/** Whether you are where its paths are. */
	public static boolean here(Npc n) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || BoardReader.island() != n.island()) return false;
		return n.island() != Island.DWARVEN || IslandGraph.inTunnels(mc.player.position()) == n.tunnels();
	}

	/** The warp to its island, or null where there is none. */
	static String warp(Npc n) {
		if (n.tunnels()) return "base";
		return switch (n.island()) {
			case HUB -> "hub";
			case FARMING -> "barn";
			case PARK -> "park";
			case GALATEA -> "galatea";
			case TORRHUS -> "torrhus";
			case SPIDER -> "spider";
			case GOLD_MINE -> "gold";
			case DEEP_CAVERNS -> "deep";
			case DWARVEN -> "mines";
			case HOLLOWS -> "ch";
			case END -> "end";
			case CRIMSON -> "crimson";
			case DUNGEON_HUB -> "dungeon_hub";
			case BAYOU -> "bayou";
			case LOTUS -> "lotus";
			case WINTER -> "workshop";
			case RIFT -> "rift";
			default -> null;
		};
	}

	/**
	 * The way to an NPC: at once on its island, else the warp first (one press, one command) and the way on arrival. Returns what to say.
	 */
	public static String go(Npc n) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return null;
		dev.skyglass.mining.TunnelOres.stop();
		waiting = null;
		if (here(n)) return lead(n);
		Navigator.stop();
		waiting = n;
		waitUntil = System.currentTimeMillis() + WAIT_MS;
		there = 0;
		String warp = warp(n);
		if (warp == null) return n.name() + " is on " + n.place() + " - the way starts there";
		mc.player.connection.sendCommand("warp " + warp);
		return "First to " + n.place() + " - then the way to " + n.name();
	}

	private static String lead(Npc n) {
		waiting = null;
		if (!IslandGraph.goPoint(n.name(), n.pos(), COLOR, REACH)) Navigator.go(new Navigator.Target(n.name(), n.pos(), COLOR, REACH, false));
		return "The way to " + n.name() + " · " + n.x() + " " + n.y() + " " + n.z();
	}

	/** Nothing starts by itself any more ({@code /sg goto stop}). */
	public static void stop() {
		waiting = null;
	}

	/** The NPC a name means: exactly that one, else the first that starts with it, else one that contains it; the nearest island first. */
	public static Npc find(String typed) {
		String q = typed.toLowerCase(Locale.ROOT).strip();
		Npc best = null;
		int rank = 99;
		for (Npc n : all()) {
			String low = n.name().toLowerCase(Locale.ROOT);
			int r = low.equals(q) ? 0 : low.startsWith(q) ? 2 : low.contains(q) ? 4 : 99;
			if (r == 99) continue;
			if (!here(n)) r++;
			if (r < rank) {
				rank = r;
				best = n;
			}
		}
		return best;
	}

	private static void tick(Minecraft mc) {
		if (waiting == null || ++ticks % 10 != 0) return;
		if (System.currentTimeMillis() > waitUntil) {
			waiting = null;
			return;
		}
		// three looks in a row (1.5 s): after a warp the place is there before you stand in it
		if (mc.player == null || !here(waiting)) there = 0;
		else if (++there >= 3) LuckShow.say(lead(waiting), COLOR);
	}
}
