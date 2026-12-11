package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;

/**
 * The way to an ore or gemstone of the Glacite Tunnels (7.12.2026, asked for): {@code /sg goto jade} leads along the tunnels' paths to the
 * nearest place it is mined at, the same once more to the next one. From anywhere else it offers the warp to the Base Camp and starts by
 * itself once you are there. The places are the SkyHanni-REPO's (MIT, {@code tunnels_graph.json.gz}): every gemstone but Jasper and Opal,
 * Umber, Tungsten and Mithril - Titanium turns up in the Mithril, Glacite is everywhere.
 */
public final class TunnelOres {
	private TunnelOres() {
	}

	/** What can be asked for: its name, whose places it has (Titanium: the Mithril's) and the colour it is named in. */
	record Ore(String name, String places, int color) {
		String low() {
			return name.toLowerCase(Locale.ROOT);
		}
	}

	private static Ore gem(String name) {
		return new Ore(name, name.toLowerCase(Locale.ROOT), GemColors.bright(name.toUpperCase(Locale.ROOT)));
	}

	static final List<Ore> ORES = List.of(gem("Amber"), gem("Amethyst"), gem("Aquamarine"), gem("Citrine"), gem("Jade"), gem("Onyx"), gem("Peridot"),
			gem("Ruby"), gem("Sapphire"), gem("Topaz"), new Ore("Umber", "umber", 0xC9824A), new Ore("Tungsten", "tungsten", 0xA0A8B4),
			new Ore("Mithril", "mithril", CommissionGuide.MITHRIL), new Ore("Titanium", "mithril", CommissionGuide.TITANIUM));

	/** What has no places in the tunnels, and what to say instead. */
	private static final Map<String, String> ELSEWHERE = Map.of(
			"glacite", "Glacite is everywhere in the Glacite Tunnels - no way needed.",
			"jasper", "Jasper is not in the Glacite Tunnels: only in their mineshafts and in the Crystal Hollows' Fairy Grotto.",
			"opal", "Opal is not in the Glacite Tunnels: only in their mineshafts and in the Smoldering Tomb.");

	/** Words around the name: "jade gemstone", "umber ore". */
	private static final Set<String> FILLER = Set.of("gemstone", "gemstones", "gem", "gems", "ore", "ores", "vein", "veins");

	/** So close to its place an ore is there: the place itself can lie in the blocks. */
	private static final double REACH = 4;
	/** So far to walk (or less) and you stand at the place. */
	private static final double AT = 12;
	/** A mined gemstone is back after three minutes: so long a place you were at is not the next one. */
	private static final long BACK_MS = 180_000, WAIT_MS = 120_000;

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

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(TunnelOres::tick);
	}

	/** The names that can be asked for, as they are suggested. */
	public static List<String> names() {
		return ORES.stream().map(Ore::low).toList();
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
		for (Ore o : ORES) {
			if (o.low().equals(q)) return List.of(o);
			if (o.low().startsWith(q)) start.add(o);
		}
		if (!start.isEmpty()) return start;
		int best = q.length() < 4 ? 0 : q.length() == 4 ? 1 : 2;
		List<Ore> near = new ArrayList<>();
		for (Ore o : ORES) {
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
		String no = ELSEWHERE.get(words(typed));
		if (no != null) return Component.literal(no);
		List<Ore> m = match(typed);
		if (m.isEmpty()) return Component.literal("No ore or gemstone \"" + typed.strip() + "\" in the Glacite Tunnels. There are " + join(ORES) + ".");
		if (m.size() > 1) return Component.literal("Which one: " + join(m) + "?");
		Minecraft mc = Minecraft.getInstance();
		if (inTunnels(mc)) return Component.literal(start(mc, m.get(0)));
		waiting = m.get(0);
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

	/** Whether a way of ours is shown right now. */
	public static boolean leading() {
		Navigator.Target t = Navigator.target();
		return goal != null && t != null && t.name().equals(ore.name());
	}

	/** {@code /sg goto stop}: nothing starts by itself any more. */
	public static void stop() {
		waiting = null;
		goal = null;
	}

	private static String join(List<Ore> l) {
		return String.join(", ", l.stream().map(Ore::name).toList());
	}

	private static boolean inTunnels(Minecraft mc) {
		return mc.player != null && BoardReader.island() == Island.DWARVEN && IslandGraph.inTunnels(mc.player.position());
	}

	private static String start(Minecraft mc, Ore o) {
		waiting = null;
		int now = System.identityHashCode(mc.level);
		if (world != now) { // another lobby: nothing is mined there yet
			world = now;
			BEEN.clear();
		}
		List<IslandGraph.Walk> places = IslandGraph.tunnelWalks(o.places(), mc.player.position());
		if (places.isEmpty()) return "The places of " + o.name() + " could not be read.";
		if (leading() && ore == o) SKIPPED.add(goal); // asked for again on the way: another one
		else SKIPPED.clear();
		IslandGraph.Walk next = next(places, SKIPPED, BEEN, System.currentTimeMillis());
		if (SKIPPED.contains(next.to())) SKIPPED.clear(); // once round
		ore = o;
		goal = next.to();
		if (!IslandGraph.goPoint(o.name(), goal, o.color(), REACH)) Navigator.go(new Navigator.Target(o.name(), goal, o.color(), REACH, false));
		return (o.places().equals(o.low()) ? "Showing the way to " + o.name() : o.name() + " turns up where Mithril is mined: showing the way there") + ", "
				+ Math.round(next.blocks()) + " blocks. Once more for the next of " + places.size() + " places, /sg goto stop ends it.";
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

	private static int ticks;

	private static void tick(Minecraft mc) {
		if (mc.player == null) return;
		if (waiting != null && ++ticks % 10 == 0) {
			if (System.currentTimeMillis() > waitUntil) waiting = null;
			else if (inTunnels(mc)) start(mc, waiting);
		}
		if (goal == null) return;
		if (mc.player.position().distanceTo(goal) <= REACH + 2) BEEN.put(goal, System.currentTimeMillis());
		if (!leading()) goal = null; // there, stopped, or another way was asked for
	}
}
