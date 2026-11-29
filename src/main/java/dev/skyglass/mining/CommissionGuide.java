package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.Areas;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Sight;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * The commission guide ({@code /skyglass comm}, on until switched off) of the Glacite Tunnels (since 1.57.1 also of the Dwarven Mines and the
 * Crystal Hollows, see below; nowhere else is a path drawn): it picks one of
 * your Umber, Tungsten or tunnel gemstone commissions (Onyx, Aquamarine, Citrine, Peridot) and draws the path straight to the nearest
 * exposed block of it. Once there, the area is yours: no path until fewer than {@link #AREA_MIN} blocks of the material are left within
 * {@link #AREA_R} of you - then on to a new area, not to another vein of this one (1.55.4).
 * <p>
 * Which commission: the one it already follows stays until it is done. Then the new commission in the same slot is taken (the slot gets it when
 * you claim), else the next one that counts in the tunnels. Everything else is skipped: Glacite Collector (glacite is everywhere - it only
 * gets a short title), "Corpse Looter" and "Mineshaft Explorer" (they only count inside a Glacite Mineshaft, where the guide rests), event
 * commissions and (in the tunnels) the ones of the Dwarven Mines. When every commission that counts here is done, it leads to an Emissary in
 * sight to claim them.
 * <p>
 * 1.57.1: the Dwarven Mines and the Crystal Hollows too, with the same rules. In the Dwarven Mines Mithril and Titanium - anywhere in
 * the five mining areas ("Mithril Miner") or in the one the commission names ("Lava Springs Mithril"): first along the island's paths
 * into that area, then to its blocks; where an area's blocks are is worked out from its places in the island graph (SkyHanni-REPO, MIT).
 * In the Crystal Hollows the gemstone collectors - each gemstone in its area (Amber in the Goblin Holdout, Sapphire in the Precursor
 * Remnants, Jade in the Mithril Deposits, Amethyst in the Jungle, Topaz in the Magma Fields), Ruby anywhere but the Nucleus. Hard Stone
 * (everywhere) and the mob commissions get no path.
 * <p>
 * It only shows the way: it never moves, aims or mines for you.
 */
public final class CommissionGuide {
	private CommissionGuide() {
	}

	/** Where a commission counts: in the Glacite Tunnels, the Dwarven Mines or the Crystal Hollows (1.57.1), or only with an event (never followed). */
	enum Place {
		TUNNELS, DWARVEN, HOLLOWS, EVENT
	}

	/**
	 * One kind of commission: its name pattern, where it counts, its blocks and its colour - and (1.57.1) the area of the island it
	 * belongs to ("Lava Springs", "Goblin Holdout"; null: anywhere it counts).
	 */
	record Task(String what, Pattern name, Place place, Predicate<BlockState> blocks, int color, String area) {
		Task(String what, Pattern name, Place place, Predicate<BlockState> blocks, int color) {
			this(what, name, place, blocks, color, null);
		}

		boolean isEvent() {
			return place == Place.EVENT;
		}
	}

	static final List<Task> TASKS = new ArrayList<>();
	/** (1.57.1) The five areas of the Dwarven Mines that commissions name, as the scoreboard and the island graph write them. */
	static final String[] DWARVEN_AREAS = {"Lava Springs", "Royal Mines", "Cliffside Veins", "Rampart's Quarry", "Upper Mines"};
	/** The ore ESP's colours of Mithril and Titanium. */
	private static final int MITHRIL = 0x3FD08A, TITANIUM = 0xE8ECF0;

	static {
		// only with an event, or inside a Glacite Mineshaft ("Mineshaft Explorer"): never followed
		TASKS.add(new Task("Event", Pattern.compile("raid|raffle|powder ghast|2x .* powder|first event|lucky|mineshaft explorer"), Place.EVENT, null, 0xAAAAAA));
		// Glacite Tunnels (count in the tunnels and in a mineshaft)
		// "Glacite Collector" is left out: glacite is everywhere in the tunnels (no guide needed), and outlining thousands of its blocks lagged
		TASKS.add(new Task("Umber", Pattern.compile("umber"), Place.TUNNELS, CommissionGuide::umber, 0xC9824A));
		TASKS.add(new Task("Tungsten", Pattern.compile("tungsten"), Place.TUNNELS, CommissionGuide::tungsten, 0xA0A8B4));
		TASKS.add(gem("Onyx", Blocks.STAINED_GLASS.black(), Blocks.STAINED_GLASS_PANE.black(), 0x5A5A66));
		TASKS.add(gem("Aquamarine", Blocks.STAINED_GLASS.blue(), Blocks.STAINED_GLASS_PANE.blue(), 0x4E7BFF));
		TASKS.add(gem("Citrine", Blocks.STAINED_GLASS.brown(), Blocks.STAINED_GLASS_PANE.brown(), 0xB5793E));
		TASKS.add(gem("Peridot", Blocks.STAINED_GLASS.green(), Blocks.STAINED_GLASS_PANE.green(), 0x6BA83A));
		// Dwarven Mines (1.57.1): "<area> Mithril" / "<area> Titanium" in that area, "Mithril Miner" / "Titanium Miner" in any of the five
		for (String a : DWARVEN_AREAS) {
			String q = Pattern.quote(a.toLowerCase(Locale.ROOT));
			TASKS.add(new Task("Mithril", Pattern.compile(q + " mithril"), Place.DWARVEN, CommissionGuide::mithril, MITHRIL, a));
			TASKS.add(new Task("Titanium", Pattern.compile(q + " titanium"), Place.DWARVEN, CommissionGuide::titanium, TITANIUM, a));
		}
		TASKS.add(new Task("Mithril", Pattern.compile("mithril miner"), Place.DWARVEN, CommissionGuide::mithril, MITHRIL));
		TASKS.add(new Task("Titanium", Pattern.compile("titanium miner"), Place.DWARVEN, CommissionGuide::titanium, TITANIUM));
		// Crystal Hollows (1.57.1): "<gem> Gemstone Collector" - each gemstone grows in one area, Ruby everywhere
		TASKS.add(hollowsGem("Ruby", Blocks.STAINED_GLASS.red(), Blocks.STAINED_GLASS_PANE.red(), 0xFF4D4D, null));
		TASKS.add(hollowsGem("Amber", Blocks.STAINED_GLASS.orange(), Blocks.STAINED_GLASS_PANE.orange(), 0xFFA43C, "Goblin Holdout"));
		TASKS.add(hollowsGem("Sapphire", Blocks.STAINED_GLASS.lightBlue(), Blocks.STAINED_GLASS_PANE.lightBlue(), 0x5AC8FF, "Precursor Remnants"));
		TASKS.add(hollowsGem("Jade", Blocks.STAINED_GLASS.lime(), Blocks.STAINED_GLASS_PANE.lime(), 0x5BEA6A, "Mithril Deposits"));
		TASKS.add(hollowsGem("Amethyst", Blocks.STAINED_GLASS.purple(), Blocks.STAINED_GLASS_PANE.purple(), 0xB56BFF, "Jungle"));
		TASKS.add(hollowsGem("Topaz", Blocks.STAINED_GLASS.yellow(), Blocks.STAINED_GLASS_PANE.yellow(), 0xFFE14D, "Magma Fields"));
	}

	private static Task gem(String name, Block glass, Block pane, int color) {
		int pack = GemColors.ofGem(name);
		return new Task(name, Pattern.compile(name.toLowerCase(Locale.ROOT) + " gemstone"), Place.TUNNELS, s -> s.is(glass) || s.is(pane), pack >= 0 ? pack : color);
	}

	/** (1.57.1) A gemstone collector of the Crystal Hollows: the gemstone's glass and panes, in its area (null: everywhere). */
	private static Task hollowsGem(String name, Block glass, Block pane, int color, String area) {
		int pack = GemColors.ofGem(name);
		return new Task(name, Pattern.compile(name.toLowerCase(Locale.ROOT) + " gemstone"), Place.HOLLOWS, s -> s.is(glass) || s.is(pane), pack >= 0 ? pack : color, area);
	}

	/**
	 * The area rule (1.55.4): where the path led you, you stay - however few blocks the vein you mine has left - while at least AREA_MIN
	 * blocks of the material (panes count, inside ones too) are within AREA_R of you. Below that the area is done and the path leads to a
	 * new one, farther than AREA_R away - never to another vein of the same area.
	 */
	static final int AREA_MIN = 15, AREA_R = 48;

	static boolean mithril(BlockState s) {
		return s.is(Blocks.WOOL.gray()) || s.is(Blocks.WOOL.lightBlue()) || s.is(Blocks.DYED_TERRACOTTA.cyan()) || s.is(Blocks.PRISMARINE)
				|| s.is(Blocks.PRISMARINE_BRICKS) || s.is(Blocks.DARK_PRISMARINE);
	}

	static boolean umber(BlockState s) {
		return s.is(Blocks.TERRACOTTA) || s.is(Blocks.DYED_TERRACOTTA.brown()) || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.CUT_RED_SANDSTONE)
				|| s.is(Blocks.SMOOTH_RED_SANDSTONE);
	}

	static boolean tungsten(BlockState s) {
		return s.is(Blocks.COBBLESTONE) || s.is(Blocks.COBBLESTONE_SLAB) || s.is(Blocks.COBBLESTONE_STAIRS) || s.is(Blocks.CLAY);
	}

	/** Titanium is polished diorite (as the ore ESP knows it). */
	static boolean titanium(BlockState s) {
		return s.is(Blocks.POLISHED_DIORITE);
	}

	// ------------------------------------------------------------------------------------------------- areas (1.57.1) --

	/**
	 * Where an area of the Dwarven Mines is: the 8-block columns within {@link #FOOT_R} of one of its places in the island graph, each with
	 * the heights of those places ({@link #FOOT_Y} more above and below). What lies outside is not that area's - the guide never leads out
	 * of the area a commission names. {@code cells} null: the graph does not know the area, everything counts.
	 */
	private record Footprint(it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> cells) {
		boolean contains(int x, int y, int z) {
			if (cells == null) return true;
			int[] h = cells.get(column(x >> 3, z >> 3));
			return h != null && y >= h[0] - FOOT_Y && y <= h[1] + FOOT_Y;
		}

		/** The spot or one of the four around it, {@code d} blocks away (for you: standing at the edge counts as in). */
		boolean near(int x, int y, int z, int d) {
			return contains(x, y, z) || contains(x + d, y, z) || contains(x - d, y, z) || contains(x, y, z + d) || contains(x, y, z - d);
		}
	}

	private static final int FOOT_R = 24, FOOT_Y = 20;
	private static final Map<String, Footprint> FOOTPRINTS = new HashMap<>();

	private static long column(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	/** The footprint of the followed commission, kept with it: the scan asks for every block it finds (no lookup by name each time). */
	private static Task footFor;
	private static Footprint foot;

	private static Footprint taskFootprint() {
		if (footFor != task) {
			footFor = task;
			foot = task == null ? new Footprint(null) : footprint(task.area());
		}
		return foot;
	}

	/** The footprint of one area, or (null) of the five mining areas together; worked out once. */
	private static Footprint footprint(String area) {
		return FOOTPRINTS.computeIfAbsent(area == null ? "" : area, k -> {
			it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> cells = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
			for (String a : area == null ? DWARVEN_AREAS : new String[] {area}) {
				for (int[] n : dev.skyglass.nav.IslandGraph.all(Island.DWARVEN, a)) {
					for (int cx = (n[0] - FOOT_R) >> 3; cx <= (n[0] + FOOT_R) >> 3; cx++) {
						for (int cz = (n[2] - FOOT_R) >> 3; cz <= (n[2] + FOOT_R) >> 3; cz++) {
							double dx = (cx << 3) + 4 - n[0], dz = (cz << 3) + 4 - n[2];
							if (dx * dx + dz * dz > (FOOT_R + 4) * (FOOT_R + 4)) continue;
							long key = column(cx, cz);
							int[] h = cells.get(key);
							if (h == null) cells.put(key, new int[] {n[1], n[1]});
							else {
								h[0] = Math.min(h[0], n[1]);
								h[1] = Math.max(h[1], n[1]);
							}
						}
					}
				}
			}
			return new Footprint(cells.isEmpty() ? null : cells);
		});
	}

	/**
	 * The area of the Crystal Hollows a spot is in, by its quarter and height as the map draws them: the Magma Fields below y 64, the
	 * Crystal Nucleus in the middle, around it the Jungle (north-west), the Mithril Deposits (north-east), the Goblin Holdout (south-west)
	 * and the Precursor Remnants (south-east).
	 */
	static String hollowsArea(double x, double y, double z) {
		if (y < 64) return "Magma Fields";
		if (Math.abs(x - 513) < 38 && Math.abs(z - 513) < 38) return "Crystal Nucleus";
		boolean east = x >= HollowsMap.MID, south = z >= HollowsMap.MID;
		return east ? (south ? "Precursor Remnants" : "Mithril Deposits") : (south ? "Goblin Holdout" : "Jungle");
	}

	/** Whether a gemstone block counts for a Crystal Hollows commission: in its area (any for Ruby), never in the Nucleus itself. */
	private static boolean inHollowsArea(Task t, BlockPos p) {
		String a = hollowsArea(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		return !a.equals("Crystal Nucleus") && (t.area() == null || t.area().equals(a));
	}

	/** You and the spots a dozen blocks around you (above and below too: the Magma Fields start at y 64), for {@link #inArea}. */
	private static final int[][] NEAR_BORDER = {{0, 0, 0}, {12, 0, 0}, {-12, 0, 0}, {0, 0, 12}, {0, 0, -12}, {0, -12, 0}, {0, 12, 0}};

	/** Letters only, in lower case: "⏣ Rampart's Quarry" and "Rampart's Quarry" are the same place. */
	private static String letters(String s) {
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = Character.toLowerCase(s.charAt(i));
			if (c >= 'a' && c <= 'z') b.append(c);
		}
		return b.toString();
	}

	/**
	 * Whether you are in the area the followed commission names: the scoreboard says it, or (so that mining at its edge does not send you
	 * back in again and again) you stand at its blocks' edge - in the Dwarven Mines inside its footprint, in the Crystal Hollows a dozen
	 * blocks from its border.
	 */
	private static boolean inArea(Task t, Minecraft mc) {
		if (t.area() == null) return true;
		int x = mc.player.getBlockX(), y = mc.player.getBlockY(), z = mc.player.getBlockZ();
		if (t.place() == Place.HOLLOWS) {
			for (int[] d : NEAR_BORDER) {
				if (t.area().equals(hollowsArea(x + 0.5 + d[0], y + d[1], z + 0.5 + d[2]))) return true;
			}
			return false;
		}
		return letters(location()).equals(letters(t.area())) || (t == task ? taskFootprint() : footprint(t.area())).near(x, y, z, 8);
	}

	/** Places of the Dwarven Mines island that belong to the Glacite Tunnels. */
	private static final String[] TUNNEL_AREAS = {"glacite", "tunnels", "dwarven base camp", "fossil research", "great glacite lake"};

	// ------------------------------------------------------------------------------------------------- state --

	private static boolean on;
	/** The followed commission: its slot in the tab list and its name. */
	private static int slot = -1;
	private static String name;
	private static Task task;
	/** The block / mob / spot the path goes to, and the target given to the navigator. */
	private static BlockPos block;
	private static Navigator.Target mine;
	/**
	 * The path leads to an Emissary to claim the commissions (all that count here are done): it stays while no commission is followed
	 * (1.56.29: it was let go again in the tick it was made, so it never showed).
	 */
	private static boolean claiming;
	private static String lastNote = "";
	private static int ticks;
	/** When the followed commission turned done: its slot is kept a few seconds for the new one (claimed with a Royal Pigeon). */
	private static long doneAt;
	private static final long GRACE_MS = 8000;
	/** The next blocks to box, worked out a few times a second. */
	private static List<BlockPos> shown = List.of();
	private static List<BlockPos> othersCache;
	private static final OreScan SCAN = new OreScan();

	public static void init() {
		on = GlassConfig.get().commGuide;
		ClientTickEvents.END_CLIENT_TICK.register(CommissionGuide::tick);
		// the Commissions menu (Royal Pigeon, King, Emissary): the list is read again when it opens and when it closes
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)) return;
			if (!screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("commission")) return;
			refresh();
			net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.remove(screen).register(s -> refresh());
		});
	}

	/**
	 * Where blocks of the commission can really be mined. In the Glacite Tunnels that is from z 250 on: what stands before that (the Dwarven
	 * Base Camp at the spawn) is decoration and cannot be mined. 1.57.1: in the Dwarven Mines (before the tunnels) only in the area the
	 * commission names - or in the five mining areas, not the decoration of the village or the palace; in the Crystal Hollows only in the
	 * gemstone's area, never in the Nucleus.
	 */
	static boolean mineable(BlockPos p) {
		if (task == null) return true;
		return switch (task.place()) {
			case TUNNELS -> BoardReader.island() != Island.DWARVEN || p.getZ() >= TUNNELS_MIN_Z;
			case DWARVEN -> p.getZ() < TUNNELS_MIN_Z && taskFootprint().contains(p.getX(), p.getY(), p.getZ());
			case HOLLOWS -> inHollowsArea(task, p);
			default -> true;
		};
	}

	static final int TUNNELS_MIN_Z = 250;

	/** At the vein the path led to: it stays away until the vein is mined out or the Commissions menu is opened. */
	private static boolean arrived;
	/**
	 * The vein you arrived at: a block of it, moved along to a remaining one as you mine. Only this vein decides whether "too small, on to
	 * the next one" - not the nearest block somewhere else (that sent the path to a vein right beside you and back, every tick: flicker).
	 */
	private static BlockPos anchor;
	/** The scan pass that ran when you arrived: the area is only judged by a pass that started after it. */
	private static int arrivedPass;
	/** On the way to a new area: a block in its middle (null: on the way to the nearest block, or there). */
	private static BlockPos goalArea;
	/** The scan pass of the last look for a new area: looked again only after the next pass. */
	private static int searchedPass = -1;

	/** You are at the vein of {@code b}: no path, the vein stays outlined, and the area around you is yours until it is mined out. */
	private static void arriveAt(BlockPos b) {
		arrived = true;
		anchor = b == null ? null : b.immutable();
		arrivedPass = SCAN.started;
		goalArea = null;
		release();
	}

	private static void resetArea() {
		lineTo = null;
		lineValue = 0;
		linePass = -1;
		ground = List.of();
		arrived = false;
		anchor = null;
		goalArea = null;
		searchedPass = -1;
		gate = null;
		gateFor = null;
		gatePassed = null;
	}

	/**
	 * A block of the vein you are at that is still there: the anchor itself, else the nearest block of the material within three blocks of it
	 * (looked up in the world: mined blocks leave the inside of a vein open, the scan only knows the surface). Null once it is mined out.
	 */
	private static BlockPos anchorBlock(Minecraft mc) {
		if (anchor == null || task == null || task.blocks() == null) return null;
		if (task.blocks().test(mc.level.getBlockState(anchor))) return anchor;
		BlockPos best = liveNearest(mc, anchor, 3);
		if (best != null) anchor = best; // the vein moves along as you mine it
		return best;
	}

	/** The block of the commission's material nearest to {@code center} within {@code r} blocks, looked up in the world itself. */
	private static BlockPos liveNearest(Minecraft mc, BlockPos center, int r) {
		Predicate<BlockState> want = task.blocks();
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (!mineable(p) || !want.test(mc.level.getBlockState(p))) continue;
			double d = p.distSqr(center);
			if (d < bd) {
				bd = d;
				best = p.immutable();
			}
		}
		return best;
	}

	/**
	 * The whole vein to box: every block of the commission's material that hangs together with the block the path leads to (or, once you
	 * are there, with the nearest one) - the ones inside and behind as well, not only the surface. At most 256 blocks, 14 blocks around.
	 */
	private static List<BlockPos> vein(Minecraft mc) {
		ClientLevel level = mc.level;
		Predicate<BlockState> want = task.blocks();
		BlockPos start = block != null && want.test(level.getBlockState(block)) ? block : arrived ? anchorBlock(mc) : null;
		if (start == null && lineTo != null && want.test(level.getBlockState(lineTo))) start = lineTo; // 2.1: the vein the line leads to
		if (start == null) start = SCAN.nearest(mc.player.position(), level);
		if (start == null) return List.of();
		List<BlockPos> out = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		open.add(start);
		seen.add(start);
		while (!open.isEmpty() && out.size() < 96) { // the vein's outline: enough to see it, not hundreds of glowing blocks
			BlockPos p = open.poll();
			out.add(p);
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dy == 0 && dz == 0) continue;
				BlockPos n = p.offset(dx, dy, dz);
				if (Math.abs(n.getX() - start.getX()) > 14 || Math.abs(n.getY() - start.getY()) > 14 || Math.abs(n.getZ() - start.getZ()) > 14) continue;
				if (seen.add(n) && mineable(n) && want.test(level.getBlockState(n))) open.add(n);
			}
		}
		return out;
	}

	/** The commissions may have changed (claimed, new ones): choose again right away instead of waiting. */
	public static void refresh() {
		resetArea(); // opening the menu starts the path again, done or not
		block = null;
		refreshUntil = System.currentTimeMillis() + 3000; // the tab list follows the menu a moment later
		lastNote = "";
	}

	private static long refreshUntil;

	/** The commission the guide follows (null when none). */
	public static String following() {
		return on ? name : null;
	}

	public static void setOn(boolean v) {
		if (v != on) toggle();
	}

	/** /skyglass comm: switch the guide on or off. */
	public static String toggle() {
		on = !on;
		GlassConfig.get().commGuide = on;
		GlassConfig.save();
		if (!on) {
			release();
			resetArea();
			slot = -1;
			name = null;
			task = null;
			SCAN.reset(null);
			MITHRIL_SCAN.reset(null);
			clearHull();
			return "Commission guide off.";
		}
		lastNote = "";
		refresh(); // choose and aim in the very next tick
		return "Commission guide on - it follows one commission until it is done, then the next one that counts here.";
	}

	private static void clearHull() {
		shown = List.of();
		othersCache = null;
		BlockGlow.clear("commissions");
	}

	private static void release() {
		if (mine != null && Navigator.target() == mine) Navigator.stop();
		mine = null;
		block = null;
		claiming = false;
		stopAreaRoute();
	}

	/**
	 * (1.57.1) The route along the island's paths into the followed commission's area, while it runs: the name the island graph gave it
	 * (the navigator's target is called so). Null: none of ours.
	 */
	private static String areaRoute;

	/** Whether the navigator's target is the route into the area this guide started. */
	private static boolean ownRoute(Navigator.Target t) {
		return t != null && areaRoute != null && t.name().equals(areaRoute);
	}

	private static void stopAreaRoute() {
		if (areaRoute == null) return;
		if (ownRoute(Navigator.target())) Navigator.stop();
		areaRoute = null;
	}

	/**
	 * (1.57.1) You are not in the area the followed commission names: the way there along the island's paths (the island graph), else
	 * straight to where you were in it before (areas.json). Its blocks stay outlined as they come in sight.
	 */
	private static void toArea(String label) {
		Navigator.Target cur = Navigator.target();
		String straight = label + " (" + task.area() + ")";
		if (ownRoute(cur) || cur != null && cur == mine && mine.name().equals(straight)) return; // on the way
		release();
		if (dev.skyglass.nav.IslandGraph.go(task.area(), task.color()) != null) {
			Navigator.Target t = Navigator.target();
			areaRoute = t == null ? null : t.name();
			return;
		}
		Vec3 a = Areas.find(task.area());
		if (a != null) {
			go(straight, a, task.color(), 10);
			return;
		}
		note("Commission guide: " + name + " counts in " + task.area() + " - walk in once, then the guide knows the way.");
	}

	private static int hintTicks;
	/** The Glacite commissions that already got their title (slot and name), while you stay in the tunnels. */
	private static final Set<String> TITLED = new HashSet<>();

	/**
	 * A Glacite commission has no path (glacite is everywhere in the tunnels): the guide leads to the next other commission that can be done in
	 * the tunnels. Only when the Glacite one is the last of those (the others are done, or only count in a mineshaft or with an event) it gets a
	 * short title - once when that happens, and again when you come back into the tunnels with it still open.
	 */
	private static void glaciteHint() {
		if (!GlassConfig.get().commGlaciteTitle) return;
		Island is = BoardReader.island();
		boolean tunnels = is == Island.MINESHAFT || placesHere().contains(Place.TUNNELS); // 1.57.1: the Dwarven Mines count as a place of their own now
		if (!tunnels) {
			TITLED.clear();
			return;
		}
		List<CommissionHud.Entry> list = CommissionHud.current();
		if (list.isEmpty()) return; // the tab list was not readable this time: nothing changes
		boolean otherInTunnels = false;
		for (CommissionHud.Entry e : list) {
			if (!e.done() && !glacite(e.name()) && taskFor(e.name(), TUNNELS_ONLY) != null) otherInTunnels = true;
		}
		Set<String> open = new HashSet<>();
		for (int i = 0; i < list.size(); i++) {
			CommissionHud.Entry e = list.get(i);
			if (e.done() || !glacite(e.name())) continue;
			String key = i + ":" + e.name();
			open.add(key);
			// while another tunnel commission is open, the path leads there and the title waits (it is not remembered as shown)
			if (!otherInTunnels && TITLED.add(key)) dev.skyglass.gui.Titles.showInstant("GLACITE COMMISSION", e.name() + " - mine glacite anywhere", 0x9FE7FF);
		}
		TITLED.retainAll(open);
	}

	private static final Set<Place> TUNNELS_ONLY = java.util.EnumSet.of(Place.TUNNELS);

	/** "Glacite Collector" - not the Glacite Walker slayer. */
	private static boolean glacite(String commission) {
		String low = commission.toLowerCase(Locale.ROOT);
		return low.contains("glacite") && !low.contains("walker");
	}

	/**
	 * Where you are: which commissions count here - the Glacite Tunnels, else (1.57.1) the Dwarven Mines themselves, or the Crystal
	 * Hollows. Nowhere else is a path drawn (and in a mineshaft the guide rests).
	 */
	static Set<Place> placesHere() {
		Island is = BoardReader.island();
		Set<Place> out = java.util.EnumSet.noneOf(Place.class);
		Minecraft mc = Minecraft.getInstance();
		if (is == Island.DWARVEN) out.add(inTunnels(location()) || mc.player != null && mc.player.getZ() >= TUNNELS_MIN_Z ? Place.TUNNELS : Place.DWARVEN);
		else if (is == Island.HOLLOWS) out.add(Place.HOLLOWS);
		return out;
	}

	/** The kind of task a commission is, as it counts where you are (null: it does not count here, or it only comes with an event). */
	static Task taskFor(String commission, Set<Place> here) {
		String low = commission.toLowerCase(Locale.ROOT);
		for (Task t : TASKS) if (t.isEvent() && t.name().matcher(low).find()) return null;
		for (Task t : TASKS) {
			if (!here.contains(t.place())) continue;
			if (t.name().matcher(low).find()) return t;
		}
		return null;
	}

	private static void tick(Minecraft mc) {
		if (mc.player != null && mc.level != null && ++hintTicks % 20 == 0) glaciteHint();
		if (!on || mc.player == null || mc.level == null) return;
		ticks++;
		Set<Place> here = placesHere();
		if (here.isEmpty() || BoardReader.island() == Island.MINESHAFT) { // in a mineshaft the guide always rests
			release();
			clearHull();
			return;
		}
		boolean fresh = System.currentTimeMillis() < refreshUntil;
		if (ticks % 4 == 0 || fresh) choose(here);
		if (task == null) {
			if (!claiming) release(); // the way to an Emissary stays (it is made by choose, right above)
			return;
		}
		SCAN.reset(task.blocks());
		// a Titanium commission also looks at the Mithril of its area: where no Titanium is loaded, the line leads to the best Mithril
		boolean titan = task.place() == Place.DWARVEN && task.what().equals("Titanium");
		MITHRIL_SCAN.reset(titan ? MITHRIL_P : null);
		if (titan) MITHRIL_SCAN.step(mc);
		if (task.blocks() != null) {
			SCAN.step(mc);
			if (ticks % 4 == 0) { // often: a mined block leaves the outline at once, a respawned one joins it
				shown = vein(mc);
				Set<BlockPos> inVein = new HashSet<>(shown);
				// the same material near you that is not part of this vein. Looking those up is the costly part (there can be thousands
				// of blocks, glacite above all), so it is done once a second; in between only mined ones are dropped
				if (ticks % 20 == 0 || othersCache == null) {
					List<BlockPos> near = new ArrayList<>();
					Vec3 me = mc.player.position();
					for (BlockPos q : SCAN.current()) {
						if (Vec3.atCenterOf(q).distanceToSqr(me) <= AREA_R * AREA_R) near.add(q);
					}
					near.sort((a, b) -> Double.compare(a.distToCenterSqr(me), b.distToCenterSqr(me)));
					othersCache = near.size() > 48 ? new ArrayList<>(near.subList(0, 48)) : near; // the rest of the area, darker
				}
				List<BlockPos> others = new ArrayList<>();
				for (BlockPos q : othersCache) if (!inVein.contains(q) && task.blocks().test(mc.level.getBlockState(q))) others.add(q);
				outline(mc, shown, others);
			}
		}
		aim(mc); // every tick: the path is there at once
		if (task != null && task.place() == Place.DWARVEN && (ticks % 4 == 0 || ground.isEmpty())) groundLine(mc);
		else if (!ground.isEmpty() && (task == null || task.place() != Place.DWARVEN)) ground = List.of();
	}

	/**
	 * Keeps the followed commission while it is not done; else the same slot's new one; else the first one that counts here (every
	 * commission the guide follows counts in the Glacite Tunnels).
	 */
	private static void choose(Set<Place> here) {
		List<CommissionHud.Entry> list = CommissionHud.current();
		if (list.isEmpty()) {
			follow(-1, null, null, "No commissions in the tab list (switch the Commissions widget on in /tab).");
			return;
		}
		if (slot >= 0 && slot < list.size()) {
			CommissionHud.Entry e = list.get(slot);
			Task t = e.done() ? null : taskFor(e.name(), here);
			if (t != null) { // still running, or the slot's new one after claiming
				doneAt = 0;
				follow(slot, e.name(), t, null);
				return;
			}
			if (e.done() && e.name().equals(name)) {
				// just finished: wait a moment for the slot's next commission (a Royal Pigeon claims at once)
				if (doneAt == 0) doneAt = System.currentTimeMillis();
				if (System.currentTimeMillis() - doneAt < GRACE_MS && System.currentTimeMillis() >= refreshUntil) {
					release();
					note("Commission guide: " + name + " done - claim it; the next one in this slot follows.");
					return;
				}
			}
		}
		doneAt = 0;
		for (int i = 0; i < list.size(); i++) {
			CommissionHud.Entry e = list.get(i);
			if (e.done()) continue;
			Task t = taskFor(e.name(), here);
			if (t == null) continue; // only counts somewhere else (a mineshaft, another island) or comes with an event
			follow(i, e.name(), t, null);
			return;
		}
		boolean anyDone = list.stream().anyMatch(CommissionHud.Entry::done);
		follow(-1, null, null, anyDone ? "Commissions done here - claim them (Emissary or Royal Pigeon)." : "None of your commissions counts here (event, other island or only in a Glacite Mineshaft).");
	}

	private static void follow(int s, String n, Task t, String note) {
		boolean changed = t != task || (n == null ? name != null : !n.equals(name));
		// another task scans afresh (1.57.1): the five area tasks of a material share its blocks, but each counts only those of its area
		if (t != task) SCAN.reset(null);
		slot = s;
		name = n;
		task = t;
		if (changed) {
			resetArea();
			clearHull();
			release();
			if (t != null) note = "Commission guide: " + n + " -> " + t.what() + ".";
		}
		if (note != null && !note.equals(lastNote)) {
			lastNote = note; // no chat line: the guide speaks through its path and outline only (asked for)
		}
		if (t == null && note != null && note.startsWith("Commissions done")) claim();
		else if (claiming && note != null && note.startsWith("None")) release(); // claimed, and none of the new ones counts here: the way goes
	}

	/** Every commission that counts here is done: an Emissary in sight to claim them. */
	private static void claim() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Navigator.Target cur = Navigator.target();
		if (cur != null && cur != mine) return; // another guide (waypoint, soul, ...) is running: it is not taken over
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String n = dev.skyglass.world.NameCache.plain(e);
			if (!n.contains("Emissary")) continue;
			double d = e.distanceToSqr(mc.player);
			if (d < bd) {
				bd = d;
				best = e.position().add(0, -2, 0);
			}
		}
		if (best != null) {
			go("Claim: Emissary", best, 0xFFD76B, 3);
			claiming = true;
		}
	}

	/** Picks what to walk to for the followed commission and hands it to the navigator. */
	private static void aim(Minecraft mc) {
		Navigator.Target cur = Navigator.target();
		if (cur != null && cur != mine && !ownRoute(cur)) return; // another guide (waypoint, soul, ...) is running: wait for it
		String label = name + " · " + task.what();
		// 2.1 (asked for): in the Dwarven Mines no path with stops - one straight line on the ground to the best vein of the area
		if (task.place() == Place.DWARVEN) {
			dwarvenAim(mc);
			return;
		}
		// a commission of one area (1.57.1): first into it, along the island's paths; once there the route has done its job
		if (task.area() != null && task.place() != Place.TUNNELS) {
			if (!inArea(task, mc)) {
				toArea(label);
				return;
			}
			stopAreaRoute();
		}
		// in the Dwarven Mines outside the tunnels: to the tunnels first
		if (task.place() == Place.TUNNELS && BoardReader.island() == Island.DWARVEN && !inTunnels(location())) {
			Vec3 a = firstKnown("Dwarven Base Camp", "Glacite Tunnels", "Great Glacite Lake");
			if (a != null) {
				go(label + " (Glacite Tunnels)", a, task.color(), 10);
				return;
			}
			note("Commission guide: " + name + " counts in the Glacite Tunnels - walk in once, then the guide knows the way.");
			return;
		}
		if (task.blocks() == null) { // (every commission the guide follows is a block)
			release();
			return;
		}
		aimBlock(mc, label);
	}

	private static void aimBlock(Minecraft mc, String label) {
		ClientLevel level = mc.level;
		Vec3 me = mc.player.position();
		BlockPos feet = mc.player.blockPosition();
		if (arrived) {
			// you are in the area the path led you to: no path while it has enough left - you mine it as you like, vein by vein
			if (!SCAN.areaFresh(arrivedPass, null) || SCAN.area() >= AREA_MIN) {
				release();
				return;
			}
			// fewer than AREA_MIN within AREA_R: this area is done - on to a new one in the tunnels, not to another vein here
			BlockPos next = searchedPass == SCAN.passes ? null : newArea(mc, feet);
			if (next == null) {
				if (searchedPass != SCAN.passes) note("Commission guide: " + task.what() + " is mined out here and no other area with it is loaded - walk on.");
				searchedPass = SCAN.passes;
				release();
				return;
			}
			searchedPass = SCAN.passes;
			arrived = false;
			anchor = null;
			block = next;
			note("Commission guide: fewer than " + AREA_MIN + " " + task.what() + " left within " + AREA_R + " blocks - on to a new area.");
		}
		if (block != null && !task.blocks().test(level.getBlockState(block))) { // mined (by you or someone else)
			block = goalArea != null ? nearestIn(mc, goalArea) : null; // on the way to a new area: another block of it
			if (block == null) goalArea = null;
		}
		if (goalArea == null) {
			// the nearest block - unless the area around you is known to be too poor: then a new area right away
			boolean poor = SCAN.areaFresh(-1, feet) && SCAN.area() < AREA_MIN;
			if (poor && searchedPass != SCAN.passes) {
				searchedPass = SCAN.passes;
				BlockPos next = newArea(mc, feet);
				if (next != null) block = next;
			}
			if (goalArea == null) {
				BlockPos best = SCAN.nearest(me, level);
				if (block == null || (best != null && !best.equals(block) && cost(me, best) < cost(me, block) * 0.45
						&& me.distanceTo(Vec3.atCenterOf(block)) > 8)) {
					block = best;
				}
			}
		}
		if (block == null) {
			release();
			if (SCAN.passes > 0) note("Commission guide: " + name + " - no " + task.what() + " in the loaded area, walk on.");
			return;
		}
		// there (a few blocks away counts): path and label go away, the vein stays outlined. 1.59.25: only with the block in sight or the
		// material under your crosshair - a vein behind a wall counted as reached, and the path ended on the wrong side of it
		if (me.distanceTo(Vec3.atCenterOf(block)) <= 6.5 && (aimedAtMaterial(mc)
				|| Sight.sees(Sight.of(level), mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), block))) {
			arriveAt(block);
			return;
		}
		if (throughGate(me, label)) return;
		go(label, new Vec3(block.getX() + 0.5, block.getY(), block.getZ() + 0.5), task.color(), 4.5); // mining reach: a block over your head counts too
		Navigator.plain(mine); // the vein has its own outline: no box around the block the path ends at
		Navigator.sight(mine, block); // the path ends where the block lies open, not at the nearest spot behind a wall
	}

	/** Your crosshair is on a block of the commission's material: you are at a vein, whatever stands in between elsewhere. */
	private static boolean aimedAtMaterial(Minecraft mc) {
		return mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
				&& task.blocks().test(mc.level.getBlockState(bh.getBlockPos()));
	}

	/**
	 * A known way in (1.59.25, from the owner's own play): where the search does not find the way to a vein, the path leads through its
	 * entrance first. {@code within}: how far from the entrance its veins lie at most.
	 */
	private record Gate(String what, BlockPos at, int within) {
	}

	/** Glacite Tunnels: the Peridot cave is entered at 92 122 398 (the search ended at the wall at 115 127 379). */
	private static final Gate[] GATES = {new Gate("Peridot", new BlockPos(92, 122, 398), 80)};
	/** The entrance the path leads through right now, the block it was taken for, and the block whose entrance you came through already. */
	private static BlockPos gate, gateFor, gatePassed;

	/** Leads through a known entrance when the straight search for the block failed; false: no entrance in play, go for the block. */
	private static boolean throughGate(Vec3 me, String label) {
		if (gate != null && (gateFor == null || gateFor.distSqr(block) > 30 * 30)) gate = null; // another vein by now
		if (gate != null && me.distanceTo(new Vec3(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5)) <= 3.5) {
			gatePassed = block; // through: from here the search finds the vein
			gate = null;
		}
		if (gate == null) {
			if (task.place() != Place.TUNNELS || mine == null || !Navigator.failed(mine)) return false;
			if (mine.pos().distanceToSqr(block.getX() + 0.5, block.getY(), block.getZ() + 0.5) > 1) return false; // the failed search was for another spot
			if (gatePassed != null && gatePassed.distSqr(block) <= 30 * 30) return false; // you came through it already
			for (Gate g : GATES) {
				double toVein = Math.sqrt(g.at().distSqr(block));
				if (!g.what().equals(task.what()) || toVein > g.within()) continue;
				if (me.distanceTo(Vec3.atCenterOf(block)) < toVein - 4) continue; // nearer to the vein than its entrance is: you are in already
				gate = g.at();
				gateFor = block;
				break;
			}
			if (gate == null) return false;
		}
		go(label, new Vec3(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5), task.color(), 2.5);
		Navigator.plain(mine);
		return true;
	}

	/**
	 * A new area for the material (1.55.4): of the places the scan found it, the nearest one that is farther than AREA_R from {@code away}
	 * and has at least AREA_MIN of it within AREA_R; when there is none, the richest one with at least 5. Sets {@link #goalArea}; the block
	 * to walk to, or null.
	 */
	private static BlockPos newArea(Minecraft mc, BlockPos away) {
		List<BlockPos> all = SCAN.current();
		if (all.isEmpty()) return null;
		ClientLevel level = mc.level;
		Predicate<BlockState> want = task.blocks();
		Map<Long, List<BlockPos>> cells = new HashMap<>(); // 16-block cells, so counting around a spot only looks at its neighbours
		for (BlockPos p : all) cells.computeIfAbsent(cell(p), k -> new ArrayList<>()).add(p);
		Vec3 me = mc.player.position();
		long r2 = (long) AREA_R * AREA_R;
		BlockPos best = null;
		double bestCost = Double.MAX_VALUE;
		int bestCount = 0;
		boolean bestRich = false;
		for (List<BlockPos> list : cells.values()) {
			BlockPos at = null; // where you would come out: the block of this cell nearest to you that is still there
			double ac = Double.MAX_VALUE;
			for (BlockPos p : list) {
				double c = cost(me, p);
				if (c < ac && want.test(level.getBlockState(p))) {
					ac = c;
					at = p;
				}
			}
			if (at == null || away != null && at.distSqr(away) <= r2) continue; // the area you are leaving
			int count = 0;
			int ax = at.getX() >> 4, ay = at.getY() >> 4, az = at.getZ() >> 4;
			for (int dx = -3; dx <= 3; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -3; dz <= 3; dz++) {
				List<BlockPos> l = cells.get(BlockPos.asLong(ax + dx, ay + dy, az + dz));
				if (l != null) for (BlockPos q : l) if (q.distSqr(at) <= r2) count++;
			}
			boolean rich = count >= AREA_MIN;
			if (!rich && count < 5) continue;
			boolean better = rich != bestRich ? rich : rich ? ac < bestCost : count > bestCount;
			if (better) {
				best = at;
				bestCost = ac;
				bestCount = count;
				bestRich = rich;
			}
		}
		goalArea = best;
		return best;
	}

	private static long cell(BlockPos p) {
		return BlockPos.asLong(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4);
	}

	/** The block of the new area nearest to you that is still there (within half an area of its middle), or null. */
	private static BlockPos nearestIn(Minecraft mc, BlockPos mid) {
		Vec3 me = mc.player.position();
		int r = AREA_R / 2;
		BlockPos best = null;
		double bc = Double.MAX_VALUE;
		for (BlockPos p : SCAN.current()) {
			if (p.distSqr(mid) > r * r) continue;
			double c = cost(me, p);
			if (c < bc && task.blocks().test(mc.level.getBlockState(p))) {
				bc = c;
				best = p;
			}
		}
		return best;
	}

	private static void go(String label, Vec3 pos, int color, double reach) {
		if (mine != null && Navigator.target() == mine && mine.name().equals(label) && mine.pos().distanceTo(pos) < 0.3) return;
		// a few blocks on (the block was mined): keep drawing the old path until the new one is there; far away: search afresh right now
		boolean same = mine != null && Navigator.target() == mine && mine.name().equals(label) && mine.pos().distanceTo(pos) < 8;
		mine = new Navigator.Target(label, pos, color, reach, true);
		if (same) Navigator.follow(mine); // the old path stays until the new one is found: nothing blinks
		else Navigator.go(mine);
	}

	/** What the guide would say - kept for the status command, never written into the chat (asked for). */
	private static void note(String s) {
		lastNote = s;
	}

	/** Same height counts more than far away sideways: miners prefer a vein on their level. */
	static double cost(Vec3 me, BlockPos b) {
		double dx = b.getX() + 0.5 - me.x, dy = b.getY() + 0.5 - (me.y + 1), dz = b.getZ() + 0.5 - me.z;
		return dx * dx + dz * dz + 4 * dy * dy;
	}

	/** The scoreboard's place as last seen, and that place without the symbol in front of it. */
	private static String locRaw, locClean = "";

	/**
	 * The place on the scoreboard without the symbol in front of it ("⏣ Glacite Tunnels" -> "Glacite Tunnels"), "" without a board. Worked
	 * out once per text (1.56.29: a regular expression every tick before); HollowsStructures asks here too.
	 */
	static String location() {
		BoardState st = BoardReader.state();
		String raw = st == null ? null : st.location;
		if (raw == null) return "";
		if (!raw.equals(locRaw)) {
			int i = 0;
			while (i < raw.length() && !isLetter(raw.charAt(i))) i++;
			locClean = raw.substring(i).strip();
			locRaw = raw;
		}
		return locClean;
	}

	/** A to Z or a to z (what the old pattern "^[^A-Za-z]+" stopped at). */
	private static boolean isLetter(char c) {
		return c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z';
	}

	static boolean inTunnels(String loc) {
		String l = loc.toLowerCase(Locale.ROOT);
		for (String t : TUNNEL_AREAS) if (l.contains(t)) return true;
		return false;
	}

	private static Vec3 firstKnown(String... areas) {
		for (String a : areas) {
			Vec3 v = Areas.find(a);
			if (v != null) return v;
		}
		return null;
	}

	// ------------------------------------------------------------------------ Dwarven Mines: one straight line (2.1) --

	private static final Predicate<BlockState> MITHRIL_P = CommissionGuide::mithril;
	private static final OreScan MITHRIL_SCAN = new OreScan();
	/** The block of the best vein the line leads to, what that vein is worth, and the scan pass it was chosen in. */
	private static BlockPos lineTo;
	private static double lineValue;
	private static int linePass = -1;
	/** The line on the ground (worked out a few times a second). */
	private static List<Vec3> ground = List.of();
	/** Where the line ends when no block of the area is loaded yet: the area itself (null: none). */
	private static Vec3 lineArea;

	/**
	 * How much a block counts for a vein: Titanium most (that is what a Titanium commission wants), then the Mithril that breaks fast -
	 * grey wool and cyan terracotta - then prismarine, and light blue wool (the hardest) least.
	 */
	static double weight(BlockState s) {
		if (s.is(Blocks.POLISHED_DIORITE)) return 20;
		if (s.is(Blocks.WOOL.gray()) || s.is(Blocks.DYED_TERRACOTTA.cyan())) return 3;
		if (s.is(Blocks.PRISMARINE) || s.is(Blocks.PRISMARINE_BRICKS) || s.is(Blocks.DARK_PRISMARINE)) return 1.2;
		if (s.is(Blocks.WOOL.lightBlue())) return 0.6;
		return 0;
	}

	/**
	 * The Dwarven Mines (2.1, asked for): no path with stops along the way - a straight line on the ground to the best vein in the
	 * commission's area. Mithril: the vein with the most fast blocks (grey wool) near you. Titanium: where Titanium is; without any loaded,
	 * the best fast Mithril. Only blocks of the area count (its footprint), so the line never leads out of it. At the vein the line goes
	 * away until it is mined out; then the next best one.
	 */
	private static void dwarvenAim(Minecraft mc) {
		release(); // no navigator path in the Dwarven Mines
		ClientLevel level = mc.level;
		if (arrived) {
			if (anchorBlock(mc) != null || anchor != null && weight(level.getBlockState(anchor)) > 0) {
				ground = List.of();
				return; // still mining this vein
			}
			arrived = false;
			anchor = null;
			lineTo = null;
		}
		boolean titan = task.what().equals("Titanium");
		List<BlockPos> own = SCAN.current();
		boolean useMithril = titan && own.isEmpty() && SCAN.passes > 0;
		List<BlockPos> pool = useMithril ? MITHRIL_SCAN.current() : own;
		int pass = useMithril ? -1000 - MITHRIL_SCAN.passes : SCAN.passes;
		boolean gone = lineTo != null && weight(level.getBlockState(lineTo)) <= 0;
		if (lineTo == null || gone || pass != linePass) {
			linePass = pass;
			BlockPos[] best = new BlockPos[1];
			double v = bestVein(mc, pool, best);
			// a new best only replaces the old one when it is clearly better (no flicker between two veins)
			if (best[0] != null && (lineTo == null || gone || v > lineValue * 1.4 || lineTo.distSqr(best[0]) < 9)) {
				lineTo = best[0];
				lineValue = v;
			} else if (best[0] == null) {
				lineTo = null;
				lineValue = 0;
			}
		}
		lineArea = null;
		if (lineTo == null) {
			if (task.area() != null && !inArea(task, mc)) lineArea = Areas.find(task.area());
			return;
		}
		Vec3 me = mc.player.position();
		if (me.distanceTo(Vec3.atCenterOf(lineTo)) <= 6.5 && (weightAimed(mc)
				|| Sight.sees(Sight.of(level), mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), lineTo))) {
			arrived = true;
			anchor = lineTo;
			ground = List.of();
		}
	}

	/** The crosshair is on a block that counts for the vein (for Titanium: on its Mithril too). */
	private static boolean weightAimed(Minecraft mc) {
		return mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
				&& weight(mc.level.getBlockState(bh.getBlockPos())) > 0;
	}

	/**
	 * The best vein of the found blocks: they are summed up in 4-block cells by {@link #weight}, a cell counts with its neighbours (a
	 * 12-block cube: one vein and what is right beside it), a little less the farther it is. Returns its value; {@code out[0]} the block to
	 * lead to - the best block of that cell, of those the nearest.
	 */
	private static double bestVein(Minecraft mc, List<BlockPos> pool, BlockPos[] out) {
		out[0] = null;
		if (pool.isEmpty()) return 0;
		ClientLevel level = mc.level;
		it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap cells = new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
		it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<BlockPos> pick = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
		it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap pickW = new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
		Vec3 me = mc.player.position();
		int n = 0;
		for (BlockPos p : pool) {
			if (++n > 6000) break;
			double w = weight(level.getBlockState(p));
			if (w <= 0) continue;
			long key = BlockPos.asLong(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2);
			cells.addTo(key, w);
			BlockPos bp = pick.get(key);
			double bw = pickW.get(key);
			if (bp == null || w > bw || w == bw && cost(me, p) < cost(me, bp)) {
				pick.put(key, p);
				pickW.put(key, w);
			}
		}
		double best = 0;
		BlockPos at = null;
		for (it.unimi.dsi.fastutil.longs.Long2DoubleMap.Entry e : cells.long2DoubleEntrySet()) {
			long k = e.getLongKey();
			int cx = BlockPos.getX(k), cy = BlockPos.getY(k), cz = BlockPos.getZ(k);
			double sum = 0;
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				sum += cells.get(BlockPos.asLong(cx + dx, cy + dy, cz + dz));
			}
			BlockPos p = pick.get(k);
			double d = Math.sqrt(cost(me, p));
			double v = sum / (1 + d / 40.0); // twice as far is worth it for a vein a good deal bigger
			if (v > best) {
				best = v;
				at = p;
			}
		}
		out[0] = at;
		return best;
	}

	/** The line from your feet to the vein along the ground: a point a block, each on the floor under the straight line. */
	private static void groundLine(Minecraft mc) {
		Vec3 end = lineTo != null ? Vec3.atCenterOf(lineTo) : lineArea;
		if (end == null || arrived) {
			ground = List.of();
			return;
		}
		ClientLevel level = mc.level;
		Vec3 me = mc.player.position();
		double dx = end.x - me.x, dz = end.z - me.z;
		double len = Math.sqrt(dx * dx + dz * dz);
		int steps = (int) Math.min(160, Math.ceil(len));
		List<Vec3> pts = new ArrayList<>(steps + 2);
		double y = me.y;
		for (int i = 0; i <= steps; i++) {
			double f = steps == 0 ? 1 : (double) i / steps;
			double x = me.x + dx * f, z = me.z + dz * f;
			double want = me.y + (end.y - 0.5 - me.y) * f; // the straight line's height here
			y = floor(level, x, Math.max(y, want) + 0.5, z, want);
			pts.add(new Vec3(x, y + 0.06, z));
		}
		if (lineTo != null) pts.add(end); // up (or down) to the block itself
		ground = pts;
	}

	/** The top of the floor under (x, z): looked for from {@code from} down seven blocks; none found: the straight line's height. */
	private static double floor(ClientLevel level, double x, double from, double z, double fallback) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		int top = (int) Math.floor(from);
		for (int up = 0; up < 3 && !level.getBlockState(m.set(bx, top, bz)).isAir(); up++) top++; // inside a wall: up to its top
		for (int yy = top; yy > top - 7; yy--) {
			if (!level.getBlockState(m.set(bx, yy, bz)).isAir() && level.getBlockState(m.set(bx, yy + 1, bz)).isAir()) return yy + 1;
		}
		return fallback;
	}

	/** Draws the line (in the gizmo collection of the frame, see mixin/LevelRendererMixin). */
	public static void emit() {
		List<Vec3> pts = ground;
		if (!on || task == null || task.place() != Place.DWARVEN || pts.size() < 2) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		int c = 0xFF000000 | dev.skyglass.gui.Glass.lighten(task.color(), 0.2f);
		// the first point follows you every frame (the line itself was worked out a moment ago)
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		Vec3 feet = new Vec3(cam.x, pts.get(0).y, cam.z);
		net.minecraft.gizmos.Gizmos.line(feet, pts.get(1), c, 3.5f).setAlwaysOnTop();
		for (int i = 1; i + 1 < pts.size(); i++) net.minecraft.gizmos.Gizmos.line(pts.get(i), pts.get(i + 1), c, 3.5f).setAlwaysOnTop();
		Vec3 end = pts.get(pts.size() - 1);
		net.minecraft.gizmos.Gizmos.circle(end.add(0, lineTo != null ? -0.45 : 0.1, 0), 0.7f, net.minecraft.gizmos.GizmoStyle.stroke(c, 3f)).setAlwaysOnTop();
		String what = lineTo == null ? String.valueOf(task.area()) : task.what();
		int dist = (int) Math.round(mc.player.position().distanceTo(end));
		net.minecraft.gizmos.Gizmos.billboardText(what + "  " + dist + "m", end.add(0, 1.2, 0),
				net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(c).withScale(0.4f)).setAlwaysOnTop();
	}

	// --------------------------------------------------------------------------------------------- world --

	/**
	 * The vein as one glowing contour (see {@link BlockGlow}): around what you see of the blocks, in the accent colour - or, if chosen, in
	 * the colour of the block itself. Blocks of the material that do not hang together with the vein get the same contour, darker. Blocks
	 * that are closed in by others on all six sides add nothing to a contour and are left out.
	 */
	private static void outline(Minecraft mc, List<BlockPos> vein, List<BlockPos> others) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.commHighlight) {
			BlockGlow.clear("commissions");
			return;
		}
		Set<BlockPos> all = new HashSet<>(vein);
		all.addAll(others);
		Map<BlockPos, Integer> want = new HashMap<>();
		int accent = cfg.accent & 0xFFFFFF;
		for (int pass = 0; pass < 2; pass++) {
			for (BlockPos p : pass == 0 ? vein : others) {
				boolean inside = true;
				for (Direction d : Direction.values()) {
					if (!all.contains(p.relative(d))) {
						inside = false;
						break;
					}
				}
				if (inside) continue;
				// gemstones are outlined in their own colour, everything else in the accent colour (or its own, if chosen); all equally bright
				BlockState st = mc.level.getBlockState(p);
				int c = accent;
				int gem = GemColors.ofState(st);
				if (gem >= 0) { // a gemstone: exactly the colour of its glass in the texture pack (the others darker)
					want.put(p, pass == 0 ? gem : dev.skyglass.gui.Glass.lerp(gem, 0x000000, 0.35f));
					continue;
				}
				if (cfg.commGlowBlockColor) {
					int own = st.getMapColor(mc.level, p).col & 0xFFFFFF;
					if (own != 0) c = own;
				}
				want.put(p, dev.skyglass.gui.Glass.lighten(c, 0.25f));
			}
		}
		BlockGlow.show("commissions", want);
	}

	// ------------------------------------------------------------------------------------------- ore search --

	/**
	 * Exposed blocks of one kind (at least one side open to air) in the loaded chunks around you, found a few chunks per tick: a whole pass over
	 * the area, then the results replace the old ones and the next pass starts.
	 */
	static final class OreScan {
		private Predicate<BlockState> want;
		private final ArrayDeque<int[]> queue = new ArrayDeque<>();
		private List<BlockPos> found = List.of();
		private final List<BlockPos> next = new ArrayList<>();
		private boolean scanning;
		private int wait;
		int passes;
		/** Passes started so far; the one whose area count is known; where that pass was centred. */
		int started;
		private int areaPass = -1;
		private int area;
		private BlockPos areaAt;
		/** The pass now running: its centre, its count so far and how many chunks within AREA_R are still to look at. */
		private int cx, cy, cz, nextArea, areaChunksLeft;

		void reset(Predicate<BlockState> p) {
			if (p == want) return;
			want = p;
			queue.clear();
			next.clear();
			found = List.of();
			scanning = false;
			passes = 0;
			wait = 0;
			areaPass = -1;
			areaAt = null;
		}

		/** Every block of the material (inside ones too) within AREA_R of where the last pass started, or -1 when not known yet. */
		int area() {
			return areaPass < 0 ? -1 : area;
		}

		/** The area count belongs to a pass that started after pass {@code after} and around {@code near} (within 16 blocks). */
		boolean areaFresh(int after, BlockPos near) {
			return areaPass > after && areaAt != null && (near == null || areaAt.distSqr(near) <= 16 * 16);
		}

		void step(Minecraft mc) {
			if (want == null) return;
			if (queue.isEmpty()) {
				if (scanning) { // a pass is complete: its blocks replace the old ones
					found = new ArrayList<>(next);
					next.clear();
					scanning = false;
					passes++;
					wait = 6; // the next pass a moment later
				}
				if (wait > 0) {
					wait--;
					return;
				}
				int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
				cx = mc.player.getBlockX();
				cy = mc.player.getBlockY();
				cz = mc.player.getBlockZ();
				nextArea = 0;
				areaChunksLeft = 0;
				started++;
				int r = Math.min(6, mc.options.getEffectiveRenderDistance());
				int ar = (AREA_R + 15) / 16; // the rings that hold everything within AREA_R
				for (int d = 0; d <= r; d++) { // nearest chunks first
					for (int dx = -d; dx <= d; dx++) {
						for (int dz = -d; dz <= d; dz++) {
							if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
							queue.add(new int[] {pcx + dx, pcz + dz, d <= ar ? 1 : 0});
							if (d <= ar) areaChunksLeft++;
						}
					}
				}
				scanning = true;
			}
			ClientLevel level = mc.level;
			for (int n = 0; n < 3 && !queue.isEmpty(); n++) { // three chunks a tick: the scan never makes a frame wait
				int[] c = queue.poll();
				ChunkAccess ch = level.getChunk(c[0], c[1], ChunkStatus.FULL, false);
				if (ch != null) scanChunk(level, ch, c[0], c[1], c[2] == 1);
				if (c[2] == 1 && --areaChunksLeft == 0) { // everything within AREA_R seen: the count is known
					area = nextArea;
					areaPass = started;
					areaAt = new BlockPos(cx, cy, cz);
				}
			}
		}

		private void scanChunk(ClientLevel level, ChunkAccess ch, int chx, int chz, boolean areaChunk) {
			LevelChunkSection[] secs = ch.getSections();
			int r2 = AREA_R * AREA_R;
			for (int si = 0; si < secs.length; si++) {
				int y0 = (level.getMinSectionY() + si) << 4;
				if (y0 + 16 < cy - 28 || y0 > cy + 28) continue;
				LevelChunkSection sec = secs[si];
				if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(want)) continue;
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						for (int x = 0; x < 16; x++) {
							if (!want.test(sec.getBlockState(x, y, z))) continue;
							BlockPos p = new BlockPos((chx << 4) + x, y0 + y, (chz << 4) + z);
							if (!mineable(p)) continue;
							if (areaChunk) { // every block counts for the area, the ones inside a vein too
								int dx = p.getX() - cx, dy = p.getY() - cy, dz = p.getZ() - cz;
								if (dx * dx + dy * dy + dz * dz <= r2) nextArea++;
							}
							if (next.size() < 6000 && exposed(level, p)) next.add(p);
						}
					}
				}
			}
		}

		/** Before the first pass is through, what it found so far. */
		private List<BlockPos> current() {
			return passes == 0 ? next : found;
		}

		private static boolean exposed(ClientLevel level, BlockPos p) {
			for (Direction d : Direction.values()) if (level.getBlockState(p.relative(d)).isAir()) return true;
			return false;
		}

		/** The nearest found block that still is what we look for. */
		private BlockPos nearCache;
		private long nearAt;

		BlockPos nearest(Vec3 me, ClientLevel level) {
			// asked for every tick; going through all found blocks five times a second is enough, unless the last answer was mined
			long now = System.currentTimeMillis();
			if (nearCache != null && now - nearAt < 200 && want != null && want.test(level.getBlockState(nearCache))) return nearCache;
			nearAt = now;
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos p : current()) {
				double d = cost(me, p);
				if (d < bd && want.test(level.getBlockState(p))) {
					bd = d;
					best = p;
				}
			}
			nearCache = best;
			return best;
		}
	}
}
