package dev.skyglass.mining;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** A lobby of the Crystal Hollows for the pictures of the themes (look/LookTest): some structures found, some only seen by their blocks. */
public final class HollowsSample {
	private HollowsSample() {
	}

	private static Field field(Class<?> c, String name) throws ReflectiveOperationException {
		Field f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	@SuppressWarnings("unchecked")
	private static <T> T get(String name) throws ReflectiveOperationException {
		return (T) field(HollowsStructures.class, name).get(null);
	}

	private static void found(String name, double x, double y, double z) {
		HollowsStructures.Found f = new HollowsStructures.Found(HollowsStructures.def(name));
		f.point = new Vec3(x, y, z);
		f.source = "seen";
		HollowsStructures.found().put(name, f);
	}

	/** A building: cubes of 16 blocks with {@code per} built blocks each, cut to the box - as the search finds it in loaded chunks. */
	static void build(Map<Long, List<int[]>> built, Set<Long> looked, int x0, int y0, int z0, int x1, int y1, int z1, int per) {
		for (int cx = (x0 >> 4) - 8; cx <= (x1 >> 4) + 8; cx++) for (int cz = (z0 >> 4) - 8; cz <= (z1 >> 4) + 8; cz++) looked.add(key(cx, cz));
		for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
			for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
				List<int[]> cells = built.computeIfAbsent(key(cx, cz), k -> new ArrayList<>());
				for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
					cells.add(new int[] {cx, cy, cz, per, Math.max(x0, cx << 4), Math.max(y0, cy << 4), Math.max(z0, cz << 4), Math.min(x1, (cx << 4) + 15), Math.min(y1, (cy << 4) + 15), Math.min(z1, (cz << 4) + 15)});
				}
			}
		}
	}

	private static long key(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	public static void fill() throws ReflectiveOperationException {
		clear();
		found("Jungle Temple", 318, 120, 330);
		found("Mines of Divan", 672, 96, 330);
		found("Lost Precursor City", 690, 120, 655);
		found("Khazad-dûm", 452, 45, 668);
		found("Fairy Grotto", 560, 90, 420);
		found("Boss Corleone", 772, 90, 432);
		found("Odawa", 410, 110, 250);
		Map<Long, List<int[]>> built = get("BUILT");
		Map<Long, Long> looked = get("SCANNED");
		Set<Long> seen = new java.util.HashSet<>();
		build(built, seen, 622, 80, 284, 727, 120, 371, 60); // the Mines of Divan: all of it loaded
		build(built, seen, 232, 100, 590, 338, 130, 690, 60); // a big one in the Goblin Holdout nobody named yet
		build(built, seen, 366, 110, 730, 396, 125, 752, 90); // and a small one
		for (long k : seen) looked.put(k, System.currentTimeMillis());
		var group = HollowsStructures.class.getDeclaredMethod("groupBuildings");
		group.setAccessible(true);
		group.invoke(null);
		var crystals = HollowsMap.class.getDeclaredMethod("crystalsDone"); // it looks at the tab list once
		crystals.setAccessible(true);
		crystals.invoke(null);
		field(HollowsMap.class, "crystalsDone").set(null, new java.util.HashSet<>(Set.of("Amethyst")));
		field(HollowsStructures.class, "shownAt").setLong(null, 0);
	}

	/** So many powder chests were opened, with what they gave. */
	public static void chests(int n, long gemstone, long mithril) {
		PowderChests.opened = n;
		PowderChests.gemstone = gemstone;
		PowderChests.mithril = mithril;
	}

	public static void clear() throws ReflectiveOperationException {
		chests(0, 0, 0);
		var reset = HollowsStructures.class.getDeclaredMethod("reset");
		reset.setAccessible(true);
		reset.invoke(null);
		field(HollowsMap.class, "crystalsDone").set(null, new java.util.HashSet<>());
		field(HollowsStructures.class, "shownAt").setLong(null, 0);
	}
}
