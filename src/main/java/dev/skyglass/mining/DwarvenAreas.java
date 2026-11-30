package dev.skyglass.mining;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Which area of the Dwarven Mines a block is in (2.5, asked for: the guide led to veins outside the commission's area). There are no
 * published borders, so two sources, the better first:
 * <ol>
 * <li><b>What the game says</b>: where you walk, the scoreboard names the area ("⏣ Lava Springs"). Every 4-block cell you stand in is
 * remembered with that name ({@code config/skyglass/dwarven_areas.json}); a block counts for the area most of the cells around it
 * (12 blocks) were seen in.</li>
 * <li><b>The island's map</b> (SkyHanni-REPO island graph, MIT): every place of an area or a small area - Lava Springs, Royal Mines, but
 * also the Dwarven Village, the Great Ice Wall, the Far Reserve, the Goblin Burrows ... - and a block belongs to the nearest of them.
 * Height counts more than distance sideways, so the Upper Mines do not reach down into Rampart's Quarry under them. Nothing is nearer
 * than 48 blocks: no area.</li>
 * </ol>
 * The answer per cell is kept (the ore scan asks for thousands of blocks).
 */
public final class DwarvenAreas {
	private DwarvenAreas() {
	}

	/** Cell -> area (lower case letters only), learned from the scoreboard. */
	private static final Map<Long, String> LEARNED = new HashMap<>();
	/** Cell -> area (or "" for none), worked out. */
	private static final Long2ObjectOpenHashMap<String> CACHE = new Long2ObjectOpenHashMap<>();
	private static List<Object[]> nodes;
	private static boolean dirty;
	private static long savedAt;
	private static int ticks;
	private static final double MAX_D2 = 48 * 48, Y_WEIGHT = 2.5;

	public static void init() {
		load();
		ClientTickEvents.END_CLIENT_TICK.register(DwarvenAreas::tick);
	}

	private static long cell(int x, int y, int z) {
		return BlockPos.asLong(x >> 2, y >> 2, z >> 2);
	}

	/** Letters only, lower case: "⏣ Rampart's Quarry" and "rampart's quarry" are the same. */
	static String key(String s) {
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = Character.toLowerCase(s.charAt(i));
			if (c >= 'a' && c <= 'z') b.append(c);
		}
		return b.toString();
	}

	/** Whether a block is in the area named {@code area}. */
	public static boolean in(String area, int x, int y, int z) {
		return key(area).equals(at(x, y, z));
	}

	/** Whether a block is in one of the five mining areas (for "Mithril Miner" and "Titanium Miner"). */
	public static boolean inMiningArea(int x, int y, int z) {
		String a = at(x, y, z);
		if (a.isEmpty()) return false;
		for (String m : CommissionGuide.DWARVEN_AREAS) if (key(m).equals(a)) return true;
		return false;
	}

	/** The area of a block (letters only, lower case), "" for none. */
	static String at(int x, int y, int z) {
		long c = cell(x, y, z);
		String hit = CACHE.get(c);
		if (hit != null) return hit;
		String a = learned(x >> 2, y >> 2, z >> 2);
		if (a == null) a = nearest(x, y, z);
		if (CACHE.size() > 200_000) CACHE.clear();
		CACHE.put(c, a);
		return a;
	}

	/** The area most cells around this one were seen in, or null when none around was seen. */
	private static String learned(int cx, int cy, int cz) {
		if (LEARNED.isEmpty()) return null;
		Map<String, Integer> votes = null;
		for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
			String a = LEARNED.get(BlockPos.asLong(cx + dx, cy + dy, cz + dz));
			if (a == null) continue;
			if (votes == null) votes = new HashMap<>();
			votes.merge(a, dx == 0 && dy == 0 && dz == 0 ? 3 : 1, Integer::sum); // its own cell counts most
		}
		if (votes == null) return null;
		String best = null;
		int most = 0;
		for (Map.Entry<String, Integer> e : votes.entrySet()) if (e.getValue() > most) {
			most = e.getValue();
			best = e.getKey();
		}
		return best;
	}

	/** The area of the nearest place of an area on the island's map, "" when none is within 48 blocks. */
	private static String nearest(int x, int y, int z) {
		if (nodes == null) nodes = dev.skyglass.nav.IslandGraph.areaNodes(Island.DWARVEN);
		String best = "";
		double bd = MAX_D2;
		for (Object[] n : nodes) {
			int[] p = (int[]) n[1];
			double dx = p[0] - x, dy = (p[1] - y) * Y_WEIGHT, dz = p[2] - z;
			double d = dx * dx + dy * dy + dz * dz;
			if (d < bd) {
				bd = d;
				best = (String) n[0];
			}
		}
		return best.isEmpty() ? "" : key(best);
	}

	// ------------------------------------------------------------------------------------------------ learning

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 10 != 0 || BoardReader.island() != Island.DWARVEN) {
			if (dirty && System.currentTimeMillis() - savedAt > 60_000) save();
			return;
		}
		String loc = CommissionGuide.location();
		if (loc.isEmpty()) return;
		String a = key(loc);
		if (a.isEmpty()) return;
		int x = mc.player.getBlockX(), y = mc.player.getBlockY(), z = mc.player.getBlockZ();
		// where you stand and the cell under your feet (what you mine at your feet belongs there too)
		for (int dy : new int[] {0, -2}) {
			long c = cell(x, y + dy, z);
			if (!a.equals(LEARNED.put(c, a))) {
				dirty = true;
				CACHE.clear(); // the cells around it may answer differently now
			}
		}
		if (dirty && System.currentTimeMillis() - savedAt > 60_000) save();
	}

	private static Path file() {
		return GlassConfig.dir().resolve("dwarven_areas.json");
	}

	private static void load() {
		try {
			if (!Files.exists(file())) return;
			Map<String, String> m = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), new TypeToken<Map<String, String>>() {
			}.getType());
			if (m != null) for (Map.Entry<String, String> e : m.entrySet()) LEARNED.put(Long.parseLong(e.getKey()), e.getValue().toLowerCase(Locale.ROOT));
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Could not read dwarven_areas.json", e);
		}
	}

	private static void save() {
		savedAt = System.currentTimeMillis();
		dirty = false;
		Map<String, String> m = new HashMap<>();
		for (Map.Entry<Long, String> e : LEARNED.entrySet()) m.put(Long.toString(e.getKey()), e.getValue());
		try {
			Files.writeString(file(), new Gson().toJson(m), StandardCharsets.UTF_8);
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Could not save dwarven_areas.json", e);
		}
	}
}
