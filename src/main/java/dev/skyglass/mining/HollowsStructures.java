package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.Navigator;
import dev.skyglass.util.Rx;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Every structure of the Crystal Hollows this lobby has, found while you play and kept until the lobby changes:
 * <ul>
 * <li><b>by who lives there</b> - the name tags of their NPCs and bosses, seen as far as the server sends entities (Kalhuiki Door Guardian =
 * Jungle Temple, Keepers = Mines of Divan, Goblin Queen = her den, Professor Robot = Lost Precursor City, Bal = Khazad-dûm, Golden Dragon =
 * Dragon's Lair, King Yolkar, Odawa, Xalx, Boss Corleone, Key Guardian). Their position is exact, height included;</li>
 * <li><b>by walking in</b> - the place on the scoreboard; the part you walked through becomes the structure's box;</li>
 * <li><b>by its crystal</b> - "CRYSTAL FOUND" in chat marks where the crystal was;</li>
 * <li><b>by coordinates in chat</b> - "x y z" next to a structure's name;</li>
 * <li><b>by its blocks</b> - the jasper (magenta glass) of a Fairy Grotto, searched in every loaded chunk.</li>
 * </ul>
 * In the world each structure gets a box in its own colour at its real height and a label with name, height and distance, seen through
 * walls ({@code Mining > Crystal Hollows > Structure ESP}); the map shows them as coloured dots.
 */
public final class HollowsStructures {
	private HollowsStructures() {
	}

	/**
	 * One kind of structure. {@code areas}: its name on the scoreboard; {@code npcs}: name tags that are exactly this (NPC holograms);
	 * {@code mobs}: words in a mob name tag (one with health, so pets of that name do not count).
	 */
	public record Def(String name, String tag, int color, String crystal, String[] areas, String[] npcs, String[] mobs) {
	}

	private static final String[] NONE = {};

	public static final Def[] DEFS = {
			new Def("Jungle Temple", "JT", 0xB56BFF, "Amethyst", new String[] {"Jungle Temple"}, new String[] {"Kalhuiki Door Guardian"}, NONE),
			new Def("Mines of Divan", "MoD", 0x5BEA6A, "Jade", new String[] {"Mines of Divan"}, NONE, new String[] {"Keeper of"}),
			new Def("Goblin Queen's Den", "GQ", 0xFFA43C, "Amber", new String[] {"Goblin Queen's Den"}, NONE, new String[] {"Goblin Queen"}),
			new Def("Lost Precursor City", "LPC", 0x5AC8FF, "Sapphire", new String[] {"Lost Precursor City"}, new String[] {"Professor Robot"}, NONE),
			new Def("Khazad-dûm", "KD", 0xFFE14D, "Topaz", new String[] {"Khazad-dûm", "Khazad-dum"}, NONE, new String[] {"Bal"}),
			new Def("Fairy Grotto", "FG", 0xFF6BD8, null, new String[] {"Fairy Grotto"}, NONE, NONE),
			new Def("Dragon's Lair", "DL", 0xFFC832, null, new String[] {"Dragon's Lair"}, new String[] {"Golden Dragon"}, NONE),
			new Def("King Yolkar", "King", 0xFF8A3C, null, NONE, new String[] {"King Yolkar"}, NONE),
			new Def("Odawa", "Oda", 0x8BE36B, null, NONE, new String[] {"Odawa"}, NONE),
			new Def("Xalx", "Xalx", 0xD8B07A, null, NONE, new String[] {"Xalx"}, NONE),
			new Def("Boss Corleone", "Cor", 0xFF5A5A, null, NONE, NONE, new String[] {"Boss Corleone"}),
			new Def("Key Guardian", "Key", 0xFFD76B, null, NONE, NONE, new String[] {"Key Guardian"})};

	/** What is known of one structure: an exact point (and how it was found) and the box of the part you walked through. */
	public static final class Found {
		public final Def def;
		Vec3 point;
		String source = "";
		double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
		double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
		double sx, sy, sz;
		int samples;

		Found(Def def) {
			this.def = def;
		}

		void sample(Vec3 p) {
			minX = Math.min(minX, p.x);
			minY = Math.min(minY, p.y);
			minZ = Math.min(minZ, p.z);
			maxX = Math.max(maxX, p.x);
			maxY = Math.max(maxY, p.y);
			maxZ = Math.max(maxZ, p.z);
			sx += p.x;
			sy += p.y;
			sz += p.z;
			samples++;
		}

		/** The exact point if there is one, else the middle of where you walked in it. */
		public Vec3 anchor() {
			if (point != null) return point;
			return samples > 0 ? new Vec3(sx / samples, sy / samples, sz / samples) : null;
		}

		/** The walked-through part, a little bigger, or null. */
		public AABB box() {
			if (samples < 2) return null;
			return new AABB(minX - 2, minY - 1, minZ - 2, maxX + 2, maxY + 3, maxZ + 2);
		}

		public String source() {
			return source;
		}
	}

	private static final Map<String, Found> FOUND = new LinkedHashMap<>();
	private static final Pattern COORDS = Pattern.compile("(?i)x:?\\s*(-?\\d{1,4})[,\\s]+y:?\\s*(-?\\d{1,3})[,\\s]+z:?\\s*(-?\\d{1,4})");
	private static final Pattern BAL = Pattern.compile("(^|[\\s\\]])Bal(\\s|$)");
	private static final Pattern MOB_LEVEL = Pattern.compile("^\\[Lv\\d");
	private static String lobby = "";
	private static int ticks;
	private static long crystalAt;
	/**
	 * Goes up whenever a structure's place or the buildings change: what is worked out from them (the map's unnamed buildings) is worked out
	 * again only then (1.56.29: every building against every structure, every frame).
	 */
	private static int version;
	/** Jasper search: chunks still to look at, when each chunk was looked at last, the jasper found in each chunk. */
	private static final ArrayDeque<long[]> QUEUE = new ArrayDeque<>();
	private static final Map<Long, Long> SCANNED = new java.util.HashMap<>();
	private static final Map<Long, List<int[]>> JASPER = new java.util.HashMap<>();
	private static final long RESCAN_MS = 10_000;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HollowsStructures::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (!overlay && inHollows()) onChat(msg.getString());
		});
	}

	/** In the Crystal Hollows - for the map too. */
	static boolean inHollows() {
		return BoardReader.island() == Island.HOLLOWS;
	}

	public static Map<String, Found> found() {
		return FOUND;
	}

	public static Found get(String name) {
		return FOUND.get(name);
	}

	private static Found entry(Def d) {
		return FOUND.computeIfAbsent(d.name(), k -> new Found(d));
	}

	private static void reset() {
		FOUND.clear();
		QUEUE.clear();
		SCANNED.clear();
		JASPER.clear();
		BUILT.clear();
		KIND.clear(); // another server may tag blocks differently
		buildings = List.of();
		version++;
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !inHollows()) return;
		BoardState st = BoardReader.state();
		if (st != null && st.lobby != null && !st.lobby.isEmpty() && !st.lobby.equals(lobby)) {
			lobby = st.lobby;
			reset(); // every lobby has its own structures
		}
		ticks++;
		// the place on the scoreboard: you are inside that structure
		if (ticks % 10 == 0) {
			String loc = CommissionGuide.location();
			if (!loc.isEmpty()) {
				for (Def d : DEFS) {
					for (String a : d.areas()) {
						if (loc.equalsIgnoreCase(a)) {
							Found f = entry(d);
							if (f.samples < 2000) {
								f.sample(mc.player.position());
								version++;
							}
							if (f.source.isEmpty()) f.source = "walked in";
						}
					}
				}
			}
		}
		if (ticks % 4 == 1) scanEntities(mc);
		scanJasper(mc);
	}

	/** Name tags of the NPCs and bosses that live in the structures. */
	private static void scanEntities(Minecraft mc) {
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String name = dev.skyglass.world.NameCache.plain(e); // colour codes off and trimmed already
			if (name.isEmpty()) continue;
			boolean mob = name.contains("❤") || MOB_LEVEL.matcher(name).find(); // "[Lv100] Bal" is a mob, "[Lvl 100] Bal" a pet - once per name
			for (Def d : DEFS) {
				if (matches(d, name, mob)) {
					Found f = entry(d);
					Vec3 p = feet(mc.level, e);
					if (!p.equals(f.point)) {
						f.point = p;
						version++;
					}
					f.source = "seen: " + name.replaceAll("\\s+", " ");
				}
			}
		}
	}

	/** Whether a name tag is one of this structure's: an NPC by its exact name, or a mob ({@code mob}: the tag has health or a level). */
	static boolean matches(Def d, String name, boolean mob) {
		for (String n : d.npcs()) if (name.equalsIgnoreCase(n)) return true;
		if (!mob) return false;
		for (String m : d.mobs()) {
			if (m.equals("Bal") ? BAL.matcher(name).find() : name.contains(m)) return true;
		}
		return false;
	}

	/** A name tag floats over its NPC or mob: the point under it (its feet), or the tag lowered by a body height. */
	private static Vec3 feet(ClientLevel level, Entity tag) {
		AABB below = new AABB(tag.getX() - 1.2, tag.getY() - 4, tag.getZ() - 1.2, tag.getX() + 1.2, tag.getY() + 0.5, tag.getZ() + 1.2);
		LivingEntity best = null;
		for (Entity e : level.getEntities(tag, below)) {
			if (e instanceof LivingEntity le && !(e instanceof ArmorStand) && (best == null || e.getY() > best.getY())) best = le;
		}
		return best != null ? best.position() : tag.position().add(0, -2, 0);
	}

	private static void onChat(String text) {
		String t = Rx.noCodes(text).strip();
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (t.contains("CRYSTAL FOUND")) crystalAt = now;
		if (mc.player != null && now - crystalAt < 3000) {
			for (Def d : DEFS) {
				if (d.crystal() != null && t.contains(d.crystal() + " Crystal")) {
					Found f = entry(d);
					f.point = mc.player.position(); // the crystal is where you picked it up
					f.source = "crystal found";
					version++;
				}
			}
		}
		// an NPC talking to you is right next to you
		if (mc.player != null && t.startsWith("[NPC] ")) {
			for (Def d : DEFS) {
				for (String n : d.npcs()) {
					if (t.startsWith("[NPC] " + n + ":")) {
						Found f = entry(d);
						if (f.point == null) {
							f.point = mc.player.position();
							f.source = "talked to " + n;
							version++;
						}
					}
				}
			}
		}
		Matcher m = COORDS.matcher(t);
		if (!m.find()) return;
		String low = t.toLowerCase(Locale.ROOT);
		for (Def d : DEFS) {
			String n = d.name().toLowerCase(Locale.ROOT);
			boolean named = low.contains(n) || low.matches(".*\\b" + Pattern.quote(d.tag().toLowerCase(Locale.ROOT)) + "\\b.*")
					|| (n.startsWith("khazad") && low.contains("khazad")) || (n.startsWith("goblin queen") && low.contains("queen"))
					|| (n.startsWith("lost precursor") && low.contains("precursor")) || (n.startsWith("king") && low.contains("king"));
			if (named) {
				Found f = entry(d);
				f.point = new Vec3(Integer.parseInt(m.group(1)) + 0.5, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) + 0.5);
				f.source = "chat coordinates";
				version++;
				return;
			}
		}
	}

	// ------------------------------------------------------------------------------------------- jasper scan --

	/** What a block state is for the search - 1 jasper, 2 built, 0 neither - worked out once per state (1.56.29: some twenty checks per block). */
	private static final IdentityHashMap<BlockState, Byte> KIND = new IdentityHashMap<>();
	private static final byte JASPER_BIT = 1, BUILT_BIT = 2;
	private static final Predicate<BlockState> HAS_JASPER = s -> (kind(s) & JASPER_BIT) != 0;
	private static final Predicate<BlockState> HAS_BUILT = s -> (kind(s) & BUILT_BIT) != 0;

	private static byte kind(BlockState s) {
		Byte k = KIND.get(s);
		if (k == null) {
			k = (byte) ((jasper(s) ? JASPER_BIT : 0) | (built(s) ? BUILT_BIT : 0));
			KIND.put(s, k);
		}
		return k;
	}

	/**
	 * Jasper only grows in Fairy Grottos. Every loaded chunk in your view distance is looked at (a few per tick, at most about a millisecond
	 * of it; cheap: a chunk part without magenta glass or built blocks in its palette is skipped at once), nearest first, and again every 10
	 * seconds; the biggest cluster is the grotto.
	 */
	private static void scanJasper(Minecraft mc) {
		ClientLevel level = mc.level;
		if (QUEUE.isEmpty() && (ticks % 40 == 0 || SCANNED.isEmpty())) {
			long now = System.currentTimeMillis();
			int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
			int r = Math.min(16, mc.options.getEffectiveRenderDistance());
			for (int d = 0; d <= r; d++) { // nearest chunks first
				for (int dx = -d; dx <= d; dx++) {
					for (int dz = -d; dz <= d; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
						long key = ((long) (pcx + dx) << 32) ^ ((pcz + dz) & 0xFFFFFFFFL);
						Long at = SCANNED.get(key);
						if (at == null || now - at > RESCAN_MS) QUEUE.add(new long[] {pcx + dx, pcz + dz, key});
					}
				}
			}
		}
		boolean changed = false, builtChanged = false;
		long t0 = System.nanoTime();
		// everything loaded within a few ticks, at most about a millisecond a tick (1.56.29: 64 chunks a tick, however long they took)
		for (int n = 0; n < 64 && !QUEUE.isEmpty() && System.nanoTime() - t0 < 1_000_000L; n++) {
			long[] c = QUEUE.poll();
			ChunkAccess ch = level.getChunk((int) c[0], (int) c[1], ChunkStatus.FULL, false);
			if (ch == null) continue; // not loaded yet: asked again later
			SCANNED.put(c[2], System.currentTimeMillis());
			List<int[]> here = new ArrayList<>();
			List<int[]> cells = new ArrayList<>();
			LevelChunkSection[] secs = ch.getSections();
			for (int si = 0; si < secs.length; si++) {
				LevelChunkSection sec = secs[si];
				if (sec == null || sec.hasOnlyAir()) continue;
				boolean hasJasper = sec.maybeHas(HAS_JASPER), hasBuilt = sec.maybeHas(HAS_BUILT);
				if (!hasJasper && !hasBuilt) continue;
				int y0 = (level.getMinSectionY() + si) << 4;
				int x0 = (int) c[0] << 4, z0 = (int) c[1] << 4;
				// built blocks of this 16-block cube: count and bounds
				int[] cell = {(int) c[0], y0 >> 4, (int) c[1], 0, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						for (int x = 0; x < 16; x++) {
							byte k = kind(sec.getBlockState(x, y, z));
							if (k == 0 || inNucleus(x0 + x, z0 + z)) continue;
							if (hasJasper && (k & JASPER_BIT) != 0) here.add(new int[] {x0 + x, y0 + y, z0 + z});
							if (hasBuilt && (k & BUILT_BIT) != 0) {
								cell[3]++;
								cell[4] = Math.min(cell[4], x0 + x);
								cell[5] = Math.min(cell[5], y0 + y);
								cell[6] = Math.min(cell[6], z0 + z);
								cell[7] = Math.max(cell[7], x0 + x);
								cell[8] = Math.max(cell[8], y0 + y);
								cell[9] = Math.max(cell[9], z0 + z);
							}
						}
					}
				}
				if (cell[3] >= CELL_MIN) cells.add(cell);
			}
			List<int[]> oldCells = BUILT.get(c[2]);
			if (cells.isEmpty() ? oldCells != null : oldCells == null || oldCells.size() != cells.size()) builtChanged = true;
			if (cells.isEmpty()) BUILT.remove(c[2]);
			else BUILT.put(c[2], cells);
			List<int[]> before = JASPER.get(c[2]);
			if (here.isEmpty() ? before != null : before == null || before.size() != here.size()) changed = true;
			if (here.isEmpty()) JASPER.remove(c[2]);
			else JASPER.put(c[2], here);
		}
		if (changed) placeGrotto();
		if (builtChanged) groupBuildings();
	}

	// ----------------------------------------------------------------------------------------- built blocks --

	/** A structure seen by its blocks: its box, how many built blocks, and a guess at what it is ("" for none). */
	public record Building(AABB box, int blocks, String guess, int color) {
		public Vec3 center() {
			return box.getCenter();
		}
	}

	private static final int CELL_MIN = 24;
	private static final Map<Long, List<int[]>> BUILT = new java.util.HashMap<>();
	private static volatile List<Building> buildings = List.of();
	/** The buildings no named structure lies in, and the {@link #version} they were worked out for. */
	private static List<Building> unnamedList = List.of();
	private static int unnamedVersion = -1;

	/** The buildings in which no named structure lies (the map's small dots), worked out again only when something changed. */
	static List<Building> unnamed() {
		if (unnamedVersion != version) {
			unnamedVersion = version;
			List<Building> out = new ArrayList<>();
			for (Building b : buildings) if (!named(b)) out.add(b);
			unnamedList = out;
		}
		return unnamedList;
	}

	/**
	 * Blocks that only structures are made of - the caves themselves are stone, ores, gemstone glass, dirt and plants: planks, wooden stairs,
	 * slabs and fences, stone bricks, quartz, bookshelves, sea lanterns, iron bars and blocks, chiseled / smooth / polished building stone.
	 */
	static boolean built(BlockState s) {
		return s.is(net.minecraft.tags.BlockTags.PLANKS) || s.is(net.minecraft.tags.BlockTags.WOODEN_STAIRS) || s.is(net.minecraft.tags.BlockTags.WOODEN_SLABS)
				|| s.is(net.minecraft.tags.BlockTags.WOODEN_FENCES) || s.is(net.minecraft.tags.BlockTags.STONE_BRICKS) || s.is(Blocks.QUARTZ_BLOCK)
				|| s.is(Blocks.QUARTZ_PILLAR) || s.is(Blocks.CHISELED_QUARTZ_BLOCK) || s.is(Blocks.SMOOTH_QUARTZ) || s.is(Blocks.BOOKSHELF) || s.is(Blocks.SEA_LANTERN)
				|| s.is(Blocks.IRON_BARS) || s.is(Blocks.IRON_BLOCK) || s.is(Blocks.STONE_BRICK_STAIRS) || s.is(Blocks.STONE_BRICK_SLAB) || s.is(Blocks.SMOOTH_STONE)
				|| s.is(Blocks.SMOOTH_STONE_SLAB) || s.is(Blocks.POLISHED_ANDESITE) || s.is(Blocks.POLISHED_GRANITE);
	}

	/** The Crystal Nucleus (always in the middle) is not a structure to find. */
	static boolean inNucleus(int x, int z) {
		return Math.abs(x - HollowsMap.MID) <= 64 && Math.abs(z - HollowsMap.MID) <= 64;
	}

	/** Cubes with built blocks that touch each other are one structure. */
	private static void groupBuildings() {
		Map<Long, int[]> cells = new java.util.HashMap<>();
		for (List<int[]> l : BUILT.values()) for (int[] c : l) cells.put(cellKey(c[0], c[1], c[2]), c);
		java.util.Set<Long> seen = new java.util.HashSet<>();
		List<Building> out = new ArrayList<>();
		for (Map.Entry<Long, int[]> e : cells.entrySet()) {
			if (!seen.add(e.getKey())) continue;
			ArrayDeque<int[]> open = new ArrayDeque<>();
			open.add(e.getValue());
			int n = 0, count = 0;
			int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
			while (!open.isEmpty()) {
				int[] c = open.poll();
				n++;
				count += c[3];
				minX = Math.min(minX, c[4]);
				minY = Math.min(minY, c[5]);
				minZ = Math.min(minZ, c[6]);
				maxX = Math.max(maxX, c[7]);
				maxY = Math.max(maxY, c[8]);
				maxZ = Math.max(maxZ, c[9]);
				for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
					long k = cellKey(c[0] + dx, c[1] + dy, c[2] + dz);
					int[] o = cells.get(k);
					if (o != null && seen.add(k)) open.add(o);
				}
			}
			if (count < 80) continue; // a few planks are no structure
			AABB box = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
			double cx = (minX + maxX) / 2.0, cy = (minY + maxY) / 2.0, cz = (minZ + maxZ) / 2.0;
			boolean east = cx >= HollowsMap.MID, south = cz >= HollowsMap.MID;
			int color = !east && !south ? 0xB56BFF : east && !south ? 0x5BEA6A : !east ? 0xFFA43C : 0x5AC8FF;
			String guess = "";
			if (count >= 1500 || n >= 12) { // the big one of an area is most likely its main structure
				guess = cy < 64 ? "Khazad-dûm?" : !east && !south ? "Jungle Temple?" : east && !south ? "Mines of Divan?" : !east ? "Goblin structure" : "Lost Precursor City?";
			}
			out.add(new Building(box, count, guess, color));
		}
		buildings = out;
		version++;
	}

	private static long cellKey(int x, int y, int z) {
		return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFF) << 24) | (z & 0xFFFFFFL);
	}

	static boolean jasper(BlockState s) {
		return s.is(Blocks.STAINED_GLASS.magenta()) || s.is(Blocks.STAINED_GLASS_PANE.magenta());
	}

	/** The biggest group of jasper (blocks within 24 of each other) becomes the grotto: its middle and its box. */
	private static void placeGrotto() {
		List<int[]> all = new ArrayList<>();
		for (List<int[]> l : JASPER.values()) all.addAll(l);
		if (all.size() > 4000) all = all.subList(0, 4000);
		List<int[]> best = List.of();
		boolean[] used = new boolean[all.size()];
		for (int i = 0; i < all.size(); i++) {
			if (used[i]) continue;
			List<int[]> group = new ArrayList<>();
			ArrayDeque<Integer> open = new ArrayDeque<>();
			open.add(i);
			used[i] = true;
			while (!open.isEmpty()) {
				int[] a = all.get(open.poll());
				group.add(a);
				for (int j = 0; j < all.size(); j++) {
					if (used[j]) continue;
					int[] b = all.get(j);
					if (Math.abs(a[0] - b[0]) <= 24 && Math.abs(a[1] - b[1]) <= 24 && Math.abs(a[2] - b[2]) <= 24) {
						used[j] = true;
						open.add(j);
					}
				}
			}
			if (group.size() > best.size()) best = group;
		}
		if (best.size() < 6) return;
		Def d = def("Fairy Grotto");
		FOUND.remove(d.name()); // the box follows the jasper that is there now
		Found f = entry(d);
		double sx = 0, sy = 0, sz = 0;
		for (int[] b : best) {
			sx += b[0] + 0.5;
			sy += b[1];
			sz += b[2] + 0.5;
			if (f.samples < 2000) f.sample(new Vec3(b[0] + 0.5, b[1], b[2] + 0.5));
		}
		f.point = new Vec3(sx / best.size(), sy / best.size(), sz / best.size());
		f.source = best.size() + " jasper blocks";
		version++;
	}

	static Def def(String name) {
		for (Def d : DEFS) if (d.name().equals(name)) return d;
		throw new IllegalArgumentException(name);
	}

	// ------------------------------------------------------------------------------------------------- guide --

	public static String guide(String name) {
		String low = name.toLowerCase(Locale.ROOT);
		for (Found f : FOUND.values()) {
			Def d = f.def;
			if (d.name().toLowerCase(Locale.ROOT).contains(low) || d.tag().equalsIgnoreCase(name)) {
				Vec3 a = f.anchor();
				if (a == null) continue;
				Navigator.go(new Navigator.Target(d.name(), a, d.color(), 6, false));
				return "Guiding to " + d.name() + ".";
			}
		}
		return "\"" + name + "\" is not found in this lobby yet.";
	}

	/** "Jungle Temple (y 132, 210m) ..." for /skyglass ch. */
	public static String list() {
		Minecraft mc = Minecraft.getInstance();
		if (FOUND.isEmpty() && buildings.isEmpty()) return "No structures found in this lobby yet.";
		StringBuilder b = new StringBuilder("Found: ");
		boolean first = true;
		for (Found f : FOUND.values()) {
			Vec3 a = f.anchor();
			if (a == null) continue;
			if (!first) b.append(", ");
			first = false;
			b.append(f.def.name()).append(" (y ").append(Math.round(a.y));
			if (mc.player != null) b.append(", ").append(Math.round(mc.player.position().distanceTo(a))).append("m");
			b.append(')');
		}
		int unnamed = unnamed().size();
		if (unnamed > 0) b.append(first ? "" : "; ").append(unnamed).append(" structure").append(unnamed == 1 ? "" : "s").append(" seen by their blocks");
		return b.toString();
	}

	// ------------------------------------------------------------------------------------------------- world --

	/** A named structure's point lies in (or right next to) this building. */
	static boolean named(Building b) {
		AABB near = b.box().inflate(12);
		for (Found f : FOUND.values()) {
			Vec3 a = f.anchor();
			if (a != null && near.contains(a)) return true;
		}
		return false;
	}

	/** Called once per frame while the gizmos are collected. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.hollowsStructEsp || !dev.skyglass.world.Soft.on() || mc.player == null || !inHollows()) return;
		// in the world only a small dot with the exact name of what was recognised; the whole area of a structure, and the guesses, are on the map
		Vec3 me = mc.player.position();
		for (Found f : FOUND.values()) {
			Vec3 a = f.anchor();
			if (a == null) continue;
			int c = f.def.color();
			double d = me.distanceTo(a);
			Vec3 at = a.add(0, 1.2, 0);
			Gizmos.point(at, 0xFF000000 | c, (float) Math.max(6, Math.min(14, 6 + d * 0.04))).setAlwaysOnTop();
			float scale = (float) Math.max(0.8, Math.min(6.0, 0.6 + d * 0.022));
			String label = f.def.name() + "  " + Math.round(d) + "m";
			Gizmos.billboardText(label, at.add(0, 0.6 + scale * 0.25, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(scale)).setAlwaysOnTop();
		}
	}
}
