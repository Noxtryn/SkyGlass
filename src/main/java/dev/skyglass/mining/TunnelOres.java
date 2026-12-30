package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import dev.skyglass.world.BlockScan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/**
 * The way to an ore or gemstone of the Glacite Tunnels (7.12.2026, asked for): {@code /sg goto jade} leads along the tunnels' paths to the
 * nearest place it is mined at, the same once more to the next one. From anywhere else it offers the warp to the Base Camp and starts by
 * itself once you are there. The places are the SkyHanni-REPO's (MIT, {@code tunnels_graph.json.gz}): every gemstone but Jasper and Opal,
 * Umber, Tungsten and Mithril - Titanium turns up in the Mithril, Glacite is everywhere.
 * <p>
 * 27.12.2026: Jasper and Opal were said not to be in the tunnels, because no list has a place for them there. A list is not the world: now the blocks around
 * you are looked at. The way leads to the nearest vein; with none in sight it starts as soon as one is loaded while you walk. In a mineshaft, which is
 * another one each time, every gemstone is looked for like that.
 */
public final class TunnelOres {
	private TunnelOres() {
	}

	/** What can be asked for: its name, whose places it has (Titanium: the Mithril's; null: none is known) and the colour it is named in. */
	record Ore(String name, String places, int color) {
		String low() {
			return name.toLowerCase(Locale.ROOT);
		}

		/** The colour of a gemstone's glass, null for an ore. */
		DyeColor glass() {
			return GemColors.dyeOf(name);
		}
	}

	private static Ore gem(String name) {
		return new Ore(name, name.toLowerCase(Locale.ROOT), GemColors.bright(name.toUpperCase(Locale.ROOT)));
	}

	static final List<Ore> ORES = List.of(gem("Amber"), gem("Amethyst"), gem("Aquamarine"), gem("Citrine"), gem("Jade"), gem("Onyx"), gem("Peridot"),
			gem("Ruby"), gem("Sapphire"), gem("Topaz"), new Ore("Umber", "umber", 0xC9824A), new Ore("Tungsten", "tungsten", 0xA0A8B4),
			new Ore("Mithril", "mithril", CommissionGuide.MITHRIL), new Ore("Titanium", "mithril", CommissionGuide.TITANIUM));

	/** No place of these is known in the tunnels: their blocks are looked for around you. */
	static final List<Ore> UNLISTED = List.of(new Ore("Jasper", null, GemColors.bright("JASPER")), new Ore("Opal", null, GemColors.bright("OPAL")));
	private static final List<Ore> ALL = Stream.concat(ORES.stream(), UNLISTED.stream()).toList();
	/** Where those are for sure. */
	private static final Map<String, String> SURE = Map.of("Jasper", "in Jasper mineshafts and in the Crystal Hollows' Fairy Grotto",
			"Opal", "in Opal mineshafts and in the Smoldering Tomb");

	/** Words around the name: "jade gemstone", "umber ore". */
	private static final Set<String> FILLER = Set.of("gemstone", "gemstones", "gem", "gems", "ore", "ores", "vein", "veins");

	/** So close to its place an ore is there: the place itself can lie in the blocks. */
	private static final double REACH = 4;
	/** So far to walk (or less) and you stand at the place. */
	private static final double AT = 12;
	/** A mined gemstone is back after three minutes: so long a place you were at is not the next one. */
	private static final long BACK_MS = 180_000, WAIT_MS = 120_000, LOOK_MS = 600_000;
	/** So far around you the loaded blocks are looked at, and blocks so near to each other are one vein. */
	private static final int LOOK = 256, VEIN = 10;

	/** The ore of the running way, the place it leads to (null: none runs) and the places passed over by asking for the next one. */
	private static Ore ore;
	private static Vec3 goal;
	private static final Set<Vec3> SKIPPED = new HashSet<>();
	/** The places you were at and when, in the world you are in ({@link #world}). */
	private static final Map<Vec3, Long> BEEN = new HashMap<>();
	private static int world;
	/** Asked for from elsewhere: the way starts when you are in the tunnels, until then at the latest. */
	private static Ore waiting;
	private static long waitUntil;
	/** None of it was in sight when it was asked for: looked for while you walk, until then at the latest. */
	private static Ore looking;
	private static long lookUntil;
	/** The veins that were seen in the world you are in: a vein keeps its place, whichever of its blocks is the nearest by now. */
	private static final Map<String, List<Vec3>> VEINS = new HashMap<>();

	public static void init() {
		Beat.end("mining.TunnelOres", TunnelOres::tick);
	}

	/** The names of what has its places in the tunnels. */
	public static List<String> names() {
		return ORES.stream().map(Ore::low).toList();
	}

	/** The names of what is looked for in the blocks around you. */
	public static List<String> lookedFor() {
		return UNLISTED.stream().map(Ore::low).toList();
	}

	/** The names that can be asked for, as they are suggested. */
	public static List<String> suggestions() {
		return ALL.stream().map(Ore::low).toList();
	}

	// ------------------------------------------------------------------------------------------------ the name

	/** The typed words in small letters, without what only stands around the name. */
	private static String words(String typed) {
		List<String> out = new ArrayList<>();
		for (String w : typed.toLowerCase(Locale.ROOT).split("[^a-z]+")) if (!w.isEmpty() && !FILLER.contains(w)) out.add(w);
		return String.join(" ", out);
	}

	/** What a player means: the one of that name, else all that start so, else the nearest with a slip in it ("topas", "saphir"); empty: none. */
	static List<Ore> match(String typed) {
		String q = words(typed);
		if (q.isEmpty()) return List.of();
		List<Ore> start = new ArrayList<>();
		for (Ore o : ALL) {
			if (o.low().equals(q)) return List.of(o);
			if (o.low().startsWith(q)) start.add(o);
		}
		if (!start.isEmpty()) return start;
		int best = q.length() < 4 ? 0 : q.length() == 4 ? 1 : 2;
		List<Ore> near = new ArrayList<>();
		for (Ore o : ALL) {
			int d = slips(q, o.low());
			if (d == 0 || d > best) continue;
			if (d < best) near.clear();
			best = d;
			near.add(o);
		}
		return near;
	}

	/** How many letters are wrong, missing or too much (Levenshtein). */
	private static int slips(String a, String b) {
		int[] row = new int[b.length() + 1];
		for (int j = 0; j < row.length; j++) row[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			int diagonal = row[0];
			row[0] = i;
			for (int j = 1; j < row.length; j++) {
				int up = row[j];
				row[j] = Math.min(Math.min(row[j], row[j - 1]) + 1, diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
				diagonal = up;
			}
		}
		return row[b.length()];
	}

	// ------------------------------------------------------------------------------------------------ the way

	/** {@code /sg goto <name>}: starts the way, or waits for you to be in the tunnels; what to say back. */
	public static Component go(String typed) {
		if (words(typed).equals("glacite")) return Component.literal("Glacite is everywhere in the Glacite Tunnels - no way needed.");
		List<Ore> m = match(typed);
		if (m.isEmpty()) return Component.literal("No ore or gemstone \"" + typed.strip() + "\" is known. You can ask for " + join(ALL) + ".");
		if (m.size() > 1) return Component.literal("Which one: " + join(m) + "?");
		Minecraft mc = Minecraft.getInstance();
		Ore o = m.get(0);
		waiting = null; // only the last wish counts
		looking = null;
		String way = looksHere(mc, o) || o.places() != null && inTunnels(mc) ? start(mc, o) : null;
		if (way != null) return Component.literal(way);
		if (leading()) Navigator.stop(); // the way to what was asked for before
		if (o.places() == null) {
			String sure = SURE.get(o.name());
			if (!looksHere(mc, o)) return Component.literal(o.name() + " is " + sure + ". Ask again in the Glacite Tunnels or a mineshaft: there the mod looks for it around you.");
			looking = o;
			lookUntil = System.currentTimeMillis() + LOOK_MS;
			return Component.literal("No " + o.name() + " in sight. The way starts as soon as the mod sees some while you walk. It is sure to be " + sure + ".");
		}
		waiting = o;
		waitUntil = System.currentTimeMillis() + WAIT_MS;
		return Component.literal(waiting.name() + " is in the Glacite Tunnels. ")
				.append(Component.literal("[Warp to the Base Camp]").withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withBold(true)
						.withClickEvent(new ClickEvent.RunCommand("/warp base")).withHoverEvent(new HoverEvent.ShowText(Component.literal("/warp base")))))
				.append(Component.literal(" The way starts as soon as you are there."));
	}

	/** The same for the AI: null when the words name no single ore or gemstone of the tunnels. */
	public static String guide(String name) {
		return match(name).size() == 1 ? go(name).getString() : null;
	}

	/** Whether the way only starts after a warp to the tunnels. */
	public static boolean waits() {
		return waiting != null;
	}

	/** Whether a way of ours is shown right now. */
	public static boolean leading() {
		Navigator.Target t = Navigator.target();
		return goal != null && t != null && t.name().equals(ore.name());
	}

	/** {@code /sg goto stop}: nothing starts by itself any more. */
	public static void stop() {
		waiting = null;
		looking = null;
		goal = null;
	}

	private static String join(List<Ore> l) {
		return String.join(", ", l.stream().map(Ore::name).toList());
	}

	private static boolean inTunnels(Minecraft mc) {
		return mc.player != null && BoardReader.island() == Island.DWARVEN && IslandGraph.inTunnels(mc.player.position());
	}

	/** Whether its blocks are looked for where you are: every gemstone in a mineshaft, and what no place is known of. */
	private static boolean looksHere(Minecraft mc, Ore o) {
		if (mc.level == null || mc.player == null || o.glass() == null) return false;
		Island is = BoardReader.island();
		return is == Island.MINESHAFT || o.places() == null && (inTunnels(mc) || is == Island.HOLLOWS && o.glass() == DyeColor.MAGENTA);
	}

	/** The veins of a gemstone in what is loaded around you, the shortest way first; the place of a new one is its open block nearest to you. */
	private static List<IslandGraph.Walk> veins(Minecraft mc, Ore o) {
		ClientLevel level = mc.level;
		Island is = BoardReader.island();
		Vec3 me = mc.player.position();
		List<BlockPos> open = new ArrayList<>();
		BlockScan.around(level, BlockPos.containing(me), LOOK, 512, 512, GemColors.glassOf(o.glass()), (p, s) -> {
			if (mined(is, p) && CommissionSearch.OreScan.exposed(level, p)) open.add(p);
		}, 20_000);
		open.sort(Comparator.comparingDouble(p -> p.distToCenterSqr(me)));
		List<Vec3> known = VEINS.computeIfAbsent(o.name(), n -> new ArrayList<>());
		Set<Vec3> there = new LinkedHashSet<>();
		for (BlockPos p : open) there.add(vein(known, new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5)));
		IslandGraph.Ways ways = is == Island.DWARVEN ? IslandGraph.tunnelWays(me, null) : null;
		List<IslandGraph.Walk> out = new ArrayList<>();
		for (Vec3 v : there) {
			double d = ways == null ? Double.MAX_VALUE : ways.blocks(v);
			out.add(new IslandGraph.Walk(v, d == Double.MAX_VALUE ? me.distanceTo(v) : d));
		}
		out.sort(Comparator.comparingDouble(IslandGraph.Walk::blocks));
		return out;
	}

	/** While you walk one of {@value #PIECES} x {@value #PIECES} pieces of the land around you is looked at in a tick: all of it in two and a half seconds, and no frame waits for it. */
	private static final int PIECES = 7, PIECE = 2 * LOOK / PIECES + 1;

	private static boolean inSight(Minecraft mc, Ore o) {
		ClientLevel level = mc.level;
		Island is = BoardReader.island();
		int i = ticks % (PIECES * PIECES), half = PIECES / 2;
		boolean[] seen = new boolean[1];
		BlockScan.around(level, BlockPos.containing(mc.player.position()).offset((i % PIECES - half) * PIECE, 0, (i / PIECES - half) * PIECE), PIECE / 2, 512, 512, GemColors.glassOf(o.glass()),
				(p, s) -> seen[0] |= !seen[0] && mined(is, p) && CommissionSearch.OreScan.exposed(level, p), 20_000);
		return seen[0];
	}

	/** Not the glass that is decoration: in the Base Camp before the tunnels and in the Crystal Nucleus. */
	private static boolean mined(Island is, BlockPos p) {
		return is == Island.DWARVEN ? p.getZ() >= CommissionGuide.TUNNELS_MIN_Z
				: is != Island.HOLLOWS || !CommissionGuide.hollowsArea(p.getX() + 0.5, p.getY(), p.getZ() + 0.5).equals("Crystal Nucleus");
	}

	/** The place of the vein this block belongs to: the one already known, else a new one here. */
	static Vec3 vein(List<Vec3> known, Vec3 block) {
		for (Vec3 v : known) if (v.distanceToSqr(block) <= VEIN * VEIN) return v;
		known.add(block);
		return block;
	}

	/** Starts the way and says so; null when it is looked for in the blocks around you and none of it is in sight. */
	private static String start(Minecraft mc, Ore o) {
		waiting = null;
		int now = System.identityHashCode(mc.level);
		if (world != now) { // another lobby: nothing is mined there yet
			world = now;
			BEEN.clear();
			VEINS.clear();
		}
		boolean look = looksHere(mc, o);
		List<IslandGraph.Walk> places = look ? veins(mc, o) : IslandGraph.tunnelWalks(o.places(), mc.player.position());
		if (places.isEmpty()) return look ? null : "The places of " + o.name() + " could not be read.";
		looking = null;
		if (leading() && ore == o) SKIPPED.add(goal); // asked for again on the way: another one
		else SKIPPED.clear();
		IslandGraph.Walk next = next(places, SKIPPED, BEEN, System.currentTimeMillis());
		if (SKIPPED.contains(next.to())) SKIPPED.clear(); // once round
		ore = o;
		goal = next.to();
		if (!IslandGraph.goPoint(o.name(), goal, o.color(), REACH)) {
			Navigator.Target t = new Navigator.Target(o.name(), goal, o.color(), REACH, false);
			Navigator.go(t);
			if (look) Navigator.sight(t, BlockPos.containing(goal)); // the way ends where the vein lies open, not behind a wall
		}
		return (o.places() == null || o.places().equals(o.low()) ? "Showing the way to " + o.name() : o.name() + " turns up where Mithril is mined: showing the way there") + ", "
				+ Math.round(next.blocks()) + " blocks. " + (places.size() > 1 ? "Once more for the next of " + places.size() + " places, " : "") + "/sg goto stop ends it.";
	}

	/**
	 * The next place: the shortest way, but none passed over, none you stand at and none you were at in the last three minutes. When that
	 * leaves nothing, the one you were at longest ago.
	 */
	static IslandGraph.Walk next(List<IslandGraph.Walk> places, Set<Vec3> skipped, Map<Vec3, Long> been, long now) {
		IslandGraph.Walk oldest = null;
		long when = Long.MAX_VALUE;
		for (IslandGraph.Walk w : places) {
			long at = w.blocks() <= AT ? Long.MAX_VALUE : been.getOrDefault(w.to(), 0L); // where you stand comes last of all
			if (!skipped.contains(w.to()) && now - at > BACK_MS) return w;
			if (oldest == null || at < when) {
				when = at;
				oldest = w;
			}
		}
		return oldest;
	}

	private static int ticks = dev.skyglass.pace.Beat.phase();

	private static void tick(Minecraft mc) {
		if (mc.player == null) return;
		ticks++;
		if (waiting != null && ticks % 10 == 0) {
			if (System.currentTimeMillis() > waitUntil) waiting = null;
			else if (inTunnels(mc)) start(mc, waiting);
		}
		if (looking != null) {
			if (System.currentTimeMillis() > lookUntil) looking = null;
			else if (looksHere(mc, looking) && inSight(mc, looking)) start(mc, looking);
		}
		if (goal == null) return;
		if (mc.player.position().distanceTo(goal) <= REACH + 2) BEEN.put(goal, System.currentTimeMillis());
		if (!leading()) goal = null; // there, stopped, or another way was asked for
	}
}
