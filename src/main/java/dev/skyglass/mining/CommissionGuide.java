package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.Areas;
import dev.skyglass.nav.Navigator;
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
import net.minecraft.network.chat.Component;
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
 * The commission guide ({@code /skyglass comm}, on until switched off): picks one of your commissions and draws the path straight to what it
 * needs - the nearest exposed block of its ore, metal or gemstone, the nearest of its mobs, a treasure chest, a frozen corpse, or its
 * area while none of that is in sight. Once there, the area is yours: no path until fewer than {@link #AREA_MIN} blocks of the material
 * are left within {@link #AREA_R} of you - then on to a new area, not to another vein of this one (1.55.4).
 * <p>
 * Which commission: the one it already follows stays until it is done. Then the new commission in the same slot is taken (the slot gets it when
 * you claim), else the next one that can be done where you are. A commission that can only be done somewhere else is skipped - "Corpse
 * Looter" and "Mineshaft Explorer" only count inside a Glacite Mineshaft, so in the Glacite Tunnels the guide takes an Umber, Tungsten
 * or gemstone commission instead (Glacite Collector is left out: glacite is everywhere); Crystal Hollows commissions only count there, Dwarven ones only in the Dwarven Mines. When every
 * commission that counts here is done, it leads to an Emissary in sight to claim them.
 * <p>
 * It only shows the way: it never moves, aims or mines for you.
 */
public final class CommissionGuide {
	private CommissionGuide() {
	}

	/** Where a commission counts. */
	enum Place {
		MINES, TUNNELS, MINESHAFT, HOLLOWS, EVENT
	}

	/** One kind of commission: its name pattern, where it counts, and what to lead to. */
	record Task(String what, Pattern name, Place place, Predicate<BlockState> blocks, String[] mobs, String area, int color) {
		boolean isEvent() {
			return place == Place.EVENT;
		}
	}

	private static final String[] NO_MOBS = {};
	private static final String MINES_AREAS = "lava springs|royal mines|cliffside veins|rampart's quarry|upper mines";

	static final List<Task> TASKS = new ArrayList<>();

	static {
		// Dwarven Mines
		TASKS.add(new Task("Mithril", Pattern.compile("(?:(" + MINES_AREAS + ") )?mithril(?! powder)"), Place.MINES, CommissionGuide::mithril, NO_MOBS, null, 0x3FD08A));
		TASKS.add(new Task("Titanium", Pattern.compile("(?:(" + MINES_AREAS + ") )?titanium"), Place.MINES, s -> s.is(Blocks.POLISHED_DIORITE), NO_MOBS, null, 0xE8ECF0));
		TASKS.add(new Task("Goblins", Pattern.compile("^goblin slayer"), Place.MINES, null, new String[] {"Goblin", "Weakling"}, "Goblin Burrows", 0x6BE68A));
		TASKS.add(new Task("Glacite Walkers", Pattern.compile("(glacite|ice) walker"), Place.MINES, null, new String[] {"Glacite Walker", "Ice Walker"}, "Great Ice Wall", 0x7FD8FF));
		TASKS.add(new Task("Treasure Hoarders", Pattern.compile("treasure hoarder"), Place.MINES, null, new String[] {"Treasure Hoarder"}, "Upper Mines", 0xFFD76B));
		TASKS.add(new Task("Star Sentries", Pattern.compile("star sentry"), Place.MINES, null, new String[] {"Crystal Sentry", "Star Sentry"}, "Royal Mines", 0x9FD3FF));
		TASKS.add(new Task("Golden Goblin", Pattern.compile("golden goblin"), Place.MINES, null, new String[] {"Golden Goblin"}, null, 0xFFC94A));
		TASKS.add(new Task("Event", Pattern.compile("raid|raffle|powder ghast|2x .* powder|first event|lucky|mineshaft explorer"), Place.EVENT, null, NO_MOBS, null, 0xAAAAAA));
		// Glacite Tunnels (count in the tunnels and in a mineshaft)
		// "Glacite Collector" is left out: glacite is everywhere in the tunnels (no guide needed), and outlining thousands of its blocks lagged
		TASKS.add(new Task("Umber", Pattern.compile("umber"), Place.TUNNELS, CommissionGuide::umber, NO_MOBS, null, 0xC9824A));
		TASKS.add(new Task("Tungsten", Pattern.compile("tungsten"), Place.TUNNELS, CommissionGuide::tungsten, NO_MOBS, null, 0xA0A8B4));
		TASKS.add(gem("Onyx", Blocks.STAINED_GLASS.black(), Blocks.STAINED_GLASS_PANE.black(), Place.TUNNELS, 0x5A5A66));
		TASKS.add(gem("Aquamarine", Blocks.STAINED_GLASS.blue(), Blocks.STAINED_GLASS_PANE.blue(), Place.TUNNELS, 0x4E7BFF));
		TASKS.add(gem("Citrine", Blocks.STAINED_GLASS.brown(), Blocks.STAINED_GLASS_PANE.brown(), Place.TUNNELS, 0xB5793E));
		TASKS.add(gem("Peridot", Blocks.STAINED_GLASS.green(), Blocks.STAINED_GLASS_PANE.green(), Place.TUNNELS, 0x6BA83A));
		// only inside a Glacite Mineshaft
		TASKS.add(new Task("Corpses", Pattern.compile("corpse"), Place.MINESHAFT, null, NO_MOBS, null, 0x5AA8FF));
		TASKS.add(new Task("Metal for scrap", Pattern.compile("scrap"), Place.MINESHAFT, s -> umber(s) || tungsten(s) || s.is(Blocks.PACKED_ICE), NO_MOBS, null, 0x7FD8FF));
		// Crystal Hollows
		TASKS.add(gem("Ruby", Blocks.STAINED_GLASS.red(), Blocks.STAINED_GLASS_PANE.red(), Place.HOLLOWS, 0xFF4D4D));
		TASKS.add(gem("Amber", Blocks.STAINED_GLASS.orange(), Blocks.STAINED_GLASS_PANE.orange(), Place.HOLLOWS, 0xFFA43C));
		TASKS.add(gem("Amethyst", Blocks.STAINED_GLASS.purple(), Blocks.STAINED_GLASS_PANE.purple(), Place.HOLLOWS, 0xB56BFF));
		TASKS.add(gem("Jade", Blocks.STAINED_GLASS.lime(), Blocks.STAINED_GLASS_PANE.lime(), Place.HOLLOWS, 0x5BEA6A));
		TASKS.add(gem("Sapphire", Blocks.STAINED_GLASS.lightBlue(), Blocks.STAINED_GLASS_PANE.lightBlue(), Place.HOLLOWS, 0x5AC8FF));
		TASKS.add(gem("Topaz", Blocks.STAINED_GLASS.yellow(), Blocks.STAINED_GLASS_PANE.yellow(), Place.HOLLOWS, 0xFFE14D));
		TASKS.add(gem("Jasper", Blocks.STAINED_GLASS.magenta(), Blocks.STAINED_GLASS_PANE.magenta(), Place.HOLLOWS, 0xFF6BD8));
		TASKS.add(new Task("Hard Stone", Pattern.compile("hard stone"), Place.HOLLOWS, s -> s.is(Blocks.STONE), NO_MOBS, null, 0xB0B0B0));
		TASKS.add(new Task("Treasure chests", Pattern.compile("chest looter|chest"), Place.HOLLOWS, null, NO_MOBS, null, 0xFFC94A));
		TASKS.add(new Task("Goblins", Pattern.compile("^goblin slayer"), Place.HOLLOWS, null, new String[] {"Goblin", "Weakling"}, "Goblin Holdout", 0x6BE68A));
		TASKS.add(new Task("Automatons", Pattern.compile("automaton"), Place.HOLLOWS, null, new String[] {"Automaton"}, "Precursor Remnants", 0x90A4AE));
		TASKS.add(new Task("Team Treasurite", Pattern.compile("treasurite"), Place.HOLLOWS, null, new String[] {"Team Treasurite"}, "Mithril Deposits", 0x26C6DA));
		TASKS.add(new Task("Yogs", Pattern.compile("^yog"), Place.HOLLOWS, null, new String[] {"Yog"}, "Magma Fields", 0xFF7A3C));
		TASKS.add(new Task("Thysts", Pattern.compile("thyst"), Place.HOLLOWS, null, new String[] {"Thyst"}, "Jungle", 0xB56BFF));
		TASKS.add(new Task("Sludges", Pattern.compile("sludge"), Place.HOLLOWS, null, new String[] {"Sludge"}, "Jungle", 0x8BE36B));
		TASKS.add(new Task("Boss Corleone", Pattern.compile("corleone"), Place.HOLLOWS, null, new String[] {"Boss Corleone"}, "Mithril Deposits", 0xFF5A5A));
	}

	private static Task gem(String name, Block glass, Block pane, Place place, int color) {
		int pack = GemColors.ofGem(name);
		return new Task(name, Pattern.compile(name.toLowerCase(Locale.ROOT) + " gemstone"), place, s -> s.is(glass) || s.is(pane), NO_MOBS, null, pack >= 0 ? pack : color);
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
	 * Base Camp at the spawn) is decoration and cannot be mined.
	 */
	static boolean mineable(BlockPos p) {
		if (task != null && task.place() == Place.TUNNELS && BoardReader.island() == Island.DWARVEN) return p.getZ() >= TUNNELS_MIN_Z;
		return true;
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
		arrived = false;
		anchor = null;
		goalArea = null;
		searchedPass = -1;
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

	public static boolean active() {
		return on;
	}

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
		BlockGlow.clear();
	}

	private static void release() {
		if (mine != null && Navigator.target() == mine) Navigator.stop();
		mine = null;
		block = null;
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
		boolean tunnels = is == Island.MINESHAFT || is == Island.DWARVEN && !placesHere().isEmpty();
		if (!tunnels) {
			TITLED.clear();
			return;
		}
		List<CommissionHud.Entry> list = CommissionHud.read(BoardReader.tab());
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

	/** Where you are: which commissions count here. */
	static Set<Place> placesHere() {
		Island is = BoardReader.island();
		Set<Place> out = new HashSet<>();
		// the guide only works in the Glacite Tunnels: nowhere else is a path drawn
		Minecraft mc = Minecraft.getInstance();
		if (is == Island.DWARVEN && (inTunnels(location()) || mc.player != null && mc.player.getZ() >= TUNNELS_MIN_Z)) out.add(Place.TUNNELS);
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

	/** Not doable anywhere around here (event-only or counts on another island / only in a mineshaft). */
	static boolean known(String commission) {
		String low = commission.toLowerCase(Locale.ROOT);
		for (Task t : TASKS) if (t.name().matcher(low).find()) return true;
		return false;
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
			release();
			return;
		}
		SCAN.reset(task.blocks());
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
	}

	/**
	 * Keeps the followed commission while it is not done; else the same slot's new one; else the first one that counts here. "Here" first
	 * means where you stand: in the Glacite Tunnels a tunnel commission comes before a Dwarven Mines one, in a mineshaft a mineshaft one.
	 */
	private static void choose(Set<Place> here) {
		List<CommissionHud.Entry> list = CommissionHud.read(BoardReader.tab());
		if (list.isEmpty()) {
			follow(-1, null, null, "No commissions in the tab list (switch the Commissions widget on in /tab).");
			return;
		}
		Set<Place> pref = preferred(here);
		boolean anyPreferred = false;
		for (CommissionHud.Entry e : list) {
			Task t = e.done() ? null : taskFor(e.name(), here);
			if (t != null && pref.contains(t.place())) anyPreferred = true;
		}
		if (slot >= 0 && slot < list.size()) {
			CommissionHud.Entry e = list.get(slot);
			Task t = e.done() ? null : taskFor(e.name(), here);
			if (t != null && (pref.contains(t.place()) || !anyPreferred)) { // still running, or the slot's new one after claiming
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
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < list.size(); i++) {
				CommissionHud.Entry e = list.get(i);
				if (e.done()) continue;
				Task t = taskFor(e.name(), here);
				if (t == null) continue; // only counts somewhere else (a mineshaft, another island) or comes with an event
				if (pass == 0 && !pref.contains(t.place())) continue;
				follow(i, e.name(), t, null);
				return;
			}
		}
		boolean anyDone = list.stream().anyMatch(CommissionHud.Entry::done);
		follow(-1, null, null, anyDone ? "Commissions done here - claim them (Emissary or Royal Pigeon)." : "None of your commissions counts here (event, other island or only in a Glacite Mineshaft).");
	}

	/** The commissions that belong where you stand right now. */
	static Set<Place> preferred(Set<Place> here) {
		Set<Place> out = new HashSet<>();
		Island is = BoardReader.island();
		if (is == Island.MINESHAFT) {
			out.add(Place.MINESHAFT);
			out.add(Place.TUNNELS);
		} else if (is == Island.DWARVEN) {
			out.add(inTunnels(location()) ? Place.TUNNELS : Place.MINES);
		} else {
			out.addAll(here);
		}
		return out;
	}

	private static void follow(int s, String n, Task t, String note) {
		boolean changed = t != task || (n == null ? name != null : !n.equals(name));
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
	}

	/** Every commission that counts here is done: an Emissary in sight to claim them. */
	private static void claim() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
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
		if (best != null) go("Claim: Emissary", best, 0xFFD76B, 3);
	}

	/** Picks what to walk to for the followed commission and hands it to the navigator. */
	private static void aim(Minecraft mc) {
		Navigator.Target cur = Navigator.target();
		if (cur != null && cur != mine) return; // another guide (waypoint, soul, ...) is running: wait for it
		Vec3 me = mc.player.position();
		String label = name + " · " + task.what();
		// a named area first when you are not in it ("Royal Mines Mithril"), and the tunnels for tunnel commissions
		String area = areaOf(name);
		String loc = location();
		if (area != null && !loc.equalsIgnoreCase(area)) {
			Vec3 a = Areas.find(area);
			if (a != null) {
				go(label + " (" + area + ")", a, task.color(), 12);
				return;
			}
		}
		if (task.place() == Place.TUNNELS && BoardReader.island() == Island.DWARVEN && !inTunnels(loc)) {
			Vec3 a = firstKnown("Dwarven Base Camp", "Glacite Tunnels", "Great Glacite Lake");
			if (a != null) {
				go(label + " (Glacite Tunnels)", a, task.color(), 10);
				return;
			}
			note("Commission guide: " + name + " counts in the Glacite Tunnels - walk in once, then the guide knows the way.");
			return;
		}
		if (task.blocks() != null) {
			aimBlock(mc, label);
			return;
		}
		Vec3 t = null;
		if (task.mobs().length > 0) t = nearestMob(mc, task.mobs());
		else if (task.what().equals("Treasure chests")) t = nearest(me, PowderChests.chests().stream().map(Vec3::atCenterOf).toList());
		else if (task.what().equals("Corpses")) t = nearest(me, MineshaftEsp.corpses());
		if (t != null) {
			go(label, t, task.color(), 2.5);
			return;
		}
		if (task.area() != null) {
			Vec3 a = Areas.find(task.area());
			if (a != null) {
				go(label + " (" + task.area() + ")", a, task.color(), 12);
				return;
			}
		}
		release();
		note("Commission guide: " + name + " - nothing of it in sight" + (task.area() != null ? ", and " + task.area() + " is not known yet" : "") + ".");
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
		if (me.distanceTo(Vec3.atCenterOf(block)) <= 6.5) { // there (a few blocks away counts): path and label go away, the vein stays outlined
			arriveAt(block);
			return;
		}
		go(label, new Vec3(block.getX() + 0.5, block.getY(), block.getZ() + 0.5), task.color(), 4.5); // mining reach: a block over your head counts too
		Navigator.plain(mine); // the vein has its own outline: no box around the block the path ends at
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

	private static String areaOf(String commission) {
		java.util.regex.Matcher m = Pattern.compile("^(" + MINES_AREAS + ") (mithril|titanium)").matcher(commission.toLowerCase(Locale.ROOT));
		if (!m.find()) return null;
		String a = m.group(1);
		StringBuilder b = new StringBuilder();
		for (String w : a.split(" ")) {
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}

	private static String location() {
		BoardState st = BoardReader.state();
		return st == null || st.location == null ? "" : st.location.replaceAll("^[^A-Za-z]+", "").strip();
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

	private static Vec3 nearest(Vec3 me, List<Vec3> pts) {
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (Vec3 p : pts) {
			double d = p.distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	/** The nearest mob whose name tag (one with health) has one of the names. */
	private static Vec3 nearestMob(Minecraft mc, String[] names) {
		Vec3 me = mc.player.position();
		Vec3 best = null;
		double bd = 140 * 140;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String n = dev.skyglass.world.NameCache.plain(e);
			if (!n.contains("❤")) continue;
			boolean hit = false;
			for (String want : names) hit |= n.contains(want);
			if (!hit || n.contains("Golden Goblin") && !names[0].equals("Golden Goblin")) continue;
			double d = e.position().distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = e.position().add(0, -2, 0);
			}
		}
		return best;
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
			BlockGlow.clear();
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
		BlockGlow.show(want);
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

		List<BlockPos> closest(Vec3 me, int n) {
			List<BlockPos> all = new ArrayList<>(current());
			all.sort((a, b) -> Double.compare(cost(me, a), cost(me, b)));
			return all.subList(0, Math.min(n, all.size()));
		}
	}
}
