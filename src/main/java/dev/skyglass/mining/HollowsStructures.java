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
 * In the world each structure gets a dot in its own colour with name and distance, seen through walls ({@code Mining > Crystal Hollows});
 * the map shows what it covers (7.12.2026, {@link #shown}): where its blocks are loaded exactly that, else a square of its usual size.
 */
public final class HollowsStructures {
	private HollowsStructures() {
	}

	/**
	 * One kind of structure. {@code label}: its word on the map; {@code size}: about how many blocks it is wide and long; {@code areas}: its
	 * name on the scoreboard; {@code npcs}: name tags that are exactly this (NPC holograms); {@code mobs}: words in a mob name tag (one with
	 * health, so pets of that name do not count).
	 */
	public record Def(String name, String label, String tag, int size, int color, String crystal, String[] areas, String[] npcs, String[] mobs) {
		/** Whether it can lie under the borders of the four areas: what is in the Magma Fields, and what every area can have. */
		boolean anywhere() {
			return name.startsWith("Khazad") || name.equals("Fairy Grotto") || name.equals("Dragon's Lair");
		}
	}

	private static final String[] NONE = {};

	public static final Def[] DEFS = {
			new Def("Jungle Temple", "Temple", "JT", 104, 0xB56BFF, "Amethyst", new String[] {"Jungle Temple"}, new String[] {"Kalhuiki Door Guardian"}, NONE),
			new Def("Mines of Divan", "Divan", "MoD", 104, 0x5BEA6A, "Jade", new String[] {"Mines of Divan"}, NONE, new String[] {"Keeper of"}),
			new Def("Goblin Queen's Den", "Queen", "GQ", 104, 0xFFA43C, "Amber", new String[] {"Goblin Queen's Den"}, NONE, new String[] {"Goblin Queen"}),
			new Def("Lost Precursor City", "City", "LPC", 104, 0x5AC8FF, "Sapphire", new String[] {"Lost Precursor City"}, new String[] {"Professor Robot"}, NONE),
			new Def("Khazad-dûm", "Bal", "KD", 104, 0xFFE14D, "Topaz", new String[] {"Khazad-dûm", "Khazad-dum"}, NONE, new String[] {"Bal"}),
			new Def("Fairy Grotto", "Grotto", "FG", 48, 0xFF6BD8, null, new String[] {"Fairy Grotto"}, NONE, NONE),
			new Def("Dragon's Lair", "Dragon", "DL", 64, 0xFFC832, null, new String[] {"Dragon's Lair"}, new String[] {"Golden Dragon"}, NONE),
			new Def("King Yolkar", "King", "King", 56, 0xFF8A3C, null, NONE, new String[] {"King Yolkar"}, NONE),
			new Def("Odawa", "Odawa", "Oda", 56, 0x8BE36B, null, NONE, new String[] {"Odawa"}, NONE),
			new Def("Xalx", "Xalx", "Xalx", 32, 0xD8B07A, null, NONE, new String[] {"Xalx"}, NONE),
			new Def("Boss Corleone", "Corleone", "Cor", 56, 0xFF5A5A, null, NONE, NONE, new String[] {"Boss Corleone"}),
			new Def("Key Guardian", "Key", "Key", 32, 0xFFD76B, null, NONE, NONE, new String[] {"Key Guardian"})};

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
	/** The same without the letters ("city 655 120 710"): only a spot of the Hollows counts. */
	private static final Pattern PLAIN = Pattern.compile("(?<![\\d.-])(\\d{3})[\\s,;/]+(\\d{2,3})[\\s,;/]+(\\d{3})(?![\\d.])");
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

	/** Name tags of the NPCs and bosses that live in the structures; of several of one (the four Keepers) the spot in their middle. */
	private static void scanEntities(Minecraft mc) {
		AABB[] seen = new AABB[DEFS.length];
		String[] who = new String[DEFS.length];
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String name = dev.skyglass.world.NameCache.plain(e); // colour codes off and trimmed already
			if (name.isEmpty()) continue;
			boolean mob = name.contains("❤") || MOB_LEVEL.matcher(name).find(); // "[Lv100] Bal" is a mob, "[Lvl 100] Bal" a pet - once per name
			for (int i = 0; i < DEFS.length; i++) {
				if (!matches(DEFS[i], name, mob)) continue;
				Vec3 p = feet(mc.level, e);
				AABB at = new AABB(p, p);
				seen[i] = seen[i] == null ? at : seen[i].minmax(at);
				who[i] = name;
			}
		}
		for (int i = 0; i < DEFS.length; i++) {
			if (seen[i] == null) continue;
			Found f = entry(DEFS[i]);
			Vec3 p = seen[i].getCenter();
			if (f.point == null || f.point.distanceToSqr(p) > 1) {
				f.point = p;
				version++;
			}
			f.source = "seen: " + who[i].replaceAll("\\s+", " ");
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
		Vec3 p = coords(t);
		Def d = p == null ? null : called(t);
		if (d == null) return;
		Found f = entry(d);
		if (f.point != null && !f.source.equals("chat coordinates")) return; // seen with your own eyes: that counts more
		f.point = p;
		f.source = "chat coordinates";
		version++;
	}

	/** The spot a chat line gives ("x: 655 y: 120 z: 710", or just the numbers when they lie in the Hollows), or null. */
	static Vec3 coords(String t) {
		Matcher m = COORDS.matcher(t);
		if (m.find()) return new Vec3(Integer.parseInt(m.group(1)) + 0.5, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)) + 0.5);
		m = PLAIN.matcher(t);
		while (m.find()) {
			int x = Integer.parseInt(m.group(1)), y = Integer.parseInt(m.group(2)), z = Integer.parseInt(m.group(3));
			if (x >= HollowsMap.MIN && x <= HollowsMap.MAX && z >= HollowsMap.MIN && z <= HollowsMap.MAX && y >= 30 && y <= 190) return new Vec3(x + 0.5, y, z + 0.5);
		}
		return null;
	}

	/** The structure a chat line speaks of, as players call them ("mines of divan", "mod", "city", "bal"), or null. */
	static Def called(String t) {
		String low = t.toLowerCase(Locale.ROOT);
		for (Def d : DEFS) {
			String n = d.name().toLowerCase(Locale.ROOT);
			if (low.contains(n) || word(low, d.tag()) || word(low, d.label()) || n.startsWith("khazad") && low.contains("khazad")
					|| n.startsWith("lost precursor") && low.contains("precursor")) return d;
		}
		return null;
	}

	private static boolean word(String low, String w) {
		return Rx.p("\\b" + Pattern.quote(w.toLowerCase(Locale.ROOT)) + "\\b").matcher(low).find();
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
						long key = chunkKey(pcx + dx, pcz + dz);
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

	/** A structure seen by its blocks: its box, how many built blocks, and for a big one what is built there (null: it can be anything). */
	public record Building(AABB box, int blocks, Def guess) {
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
			boolean big = count >= 1500 || n >= 12; // the big one of an area is most likely its main structure
			out.add(new Building(box, count, !big ? null : def(cy < 64 ? "Khazad-dûm" : !east && !south ? "Jungle Temple" : east && !south ? "Mines of Divan" : !east ? "Goblin Queen's Den" : "Lost Precursor City")));
		}
		buildings = out;
		version++;
	}

	private static long chunkKey(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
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

	// --------------------------------------------------------------------------------------------------- map --

	/** What a structure covers, seen from above (blocks). */
	public record Area(double x0, double z0, double x1, double z1) {
		boolean holds(Vec3 p) {
			return p.x >= x0 && p.x <= x1 && p.z >= z0 && p.z <= z1;
		}

		double size() {
			return (x1 - x0) * (z1 - z0);
		}
	}

	/**
	 * A structure on the map: which one it is, what it covers and how high it lies. {@code sure}: not only its blocks were seen - then it is
	 * a guess at what is built there.
	 */
	public record Shown(Def def, Area area, double y, boolean sure) {
		/** Whether a building belongs to it: it lies over the same ground at about the same height. */
		boolean has(Building b) {
			return area.holds(b.center()) && Math.abs(b.center().y - y) <= 56;
		}
	}

	private static List<Shown> shown = List.of();
	private static int shownVersion = -1;
	private static long shownAt;

	/**
	 * Everything the map shows, the biggest first; worked out again when something changed, at most four times a second. Of what only its
	 * blocks tell of, the biggest of an area is its main structure (unless that one was found elsewhere); the small buildings are left out.
	 */
	static List<Shown> shown() {
		long now = System.currentTimeMillis();
		if (shownVersion == version || now >= shownAt && now - shownAt < 250) return shown;
		shownVersion = version;
		shownAt = now;
		List<Shown> out = new ArrayList<>();
		for (Found f : FOUND.values()) {
			Vec3 a = f.anchor();
			if (a == null) continue;
			AABB box = f.box();
			Area area = f.def.name().equals("Fairy Grotto") && box != null ? around(a, 28, true, box) // its jasper says where it is
					: cover(a, f.def.size(), f.def.anywhere(), box, BUILT, SCANNED.keySet());
			out.add(new Shown(f.def, area, a.y, true));
		}
		List<Building> rest = new ArrayList<>(unnamed());
		rest.sort(java.util.Comparator.comparingInt(b -> -b.blocks()));
		for (Building b : rest) {
			Def d = b.guess();
			if (d == null || FOUND.containsKey(d.name()) || out.stream().anyMatch(s -> s.def() == d || s.has(b))) continue;
			out.add(new Shown(d, cover(b.center(), d.size(), d.anywhere(), null, BUILT, SCANNED.keySet()), b.center().y, false));
		}
		out.sort(java.util.Comparator.comparingDouble(s -> -s.area().size()));
		shown = List.copyOf(out);
		return shown;
	}

	/**
	 * What a structure of about {@code size} blocks covers that has the spot {@code at} in it. Once all the chunks there were looked at: of the
	 * squares it fits in the one with the most built blocks, cut to where those are - and where more than one structure can be is built there,
	 * the thinner edges go. Before that, or where hardly anything is built: {@link #around}.
	 */
	static Area cover(Vec3 at, int size, boolean anywhere, AABB walked, Map<Long, List<int[]>> built, java.util.Set<Long> looked) {
		int n = (size + 30) / 16, m = 2 * n - 1; // the chunks it can lie in each way, and the ones it can reach from the spot
		int cx = ((int) Math.floor(at.x) >> 4) - n + 1, cz = ((int) Math.floor(at.z) >> 4) - n + 1;
		int[][] blocks = new int[m][m];
		for (int i = 0; i < m; i++) {
			for (int j = 0; j < m; j++) {
				for (int[] c : built.getOrDefault(chunkKey(cx + i, cz + j), List.of())) if (atHeight(c, at)) blocks[i][j] += c[3];
			}
		}
		int best = 0, i0 = 0, j0 = 0;
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				int sum = count(blocks, i, j, i + n - 1, j + n - 1);
				if (sum <= best) continue;
				best = sum;
				i0 = i;
				j0 = j;
			}
		}
		Area square = around(at, size, anywhere, walked);
		if (best < size * 8) return square;
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (!looked.contains(chunkKey(cx + i0 + i, cz + j0 + j))) return square;
		int i1 = i0 + n - 1, j1 = j0 + n - 1;
		while (true) {
			double x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
			for (int i = i0; i <= i1; i++) {
				for (int j = j0; j <= j1; j++) {
					for (int[] c : built.getOrDefault(chunkKey(cx + i, cz + j), List.of())) {
						if (!atHeight(c, at)) continue;
						x0 = Math.min(x0, c[4]);
						z0 = Math.min(z0, c[6]);
						x1 = Math.max(x1, c[7] + 1);
						z1 = Math.max(z1, c[9] + 1);
					}
				}
			}
			if (x1 - x0 > size * 1.15) {
				if (count(blocks, i0, j0, i0, j1) <= count(blocks, i1, j0, i1, j1)) i0++;
				else i1--;
			} else if (z1 - z0 > size * 1.15) {
				if (count(blocks, i0, j0, i1, j0) <= count(blocks, i0, j1, i1, j1)) j0++;
				else j1--;
			} else {
				Area a = new Area(x0, z0, x1, z1);
				boolean part = x1 - x0 < size / 3.0 || z1 - z0 < size / 3.0; // only a piece of it, or something else
				return part || at.x < x0 - 16 || at.x > x1 + 16 || at.z < z0 - 16 || at.z > z1 + 16 ? square : a;
			}
		}
	}

	/** The built blocks in the chunks from (i0, j0) to (i1, j1). */
	private static int count(int[][] blocks, int i0, int j0, int i1, int j1) {
		int sum = 0;
		for (int i = i0; i <= i1; i++) for (int j = j0; j <= j1; j++) sum += blocks[i][j];
		return sum;
	}

	/** Whether a cube of built blocks belongs to a structure at that height: what lies far over or under it is another one. */
	private static boolean atHeight(int[] cell, Vec3 at) {
		return Math.abs(cell[1] * 16 + 8 - at.y) <= 56;
	}

	/** A square of {@code size} blocks around a spot, with the part you walked through in it, moved into its area of the map ({@code anywhere}: into the map). */
	static Area around(Vec3 at, int size, boolean anywhere, AABB walked) {
		double[] x = {at.x - size / 2.0, at.x + size / 2.0}, z = {at.z - size / 2.0, at.z + size / 2.0};
		if (walked != null) {
			x = new double[] {Math.min(x[0], walked.minX), Math.max(x[1], walked.maxX)};
			z = new double[] {Math.min(z[0], walked.minZ), Math.max(z[1], walked.maxZ)};
		}
		into(x, at.x, anywhere);
		into(z, at.z, anywhere);
		return new Area(x[0], z[0], x[1], z[1]);
	}

	private static void into(double[] r, double at, boolean anywhere) {
		double lo = anywhere || at < HollowsMap.MID ? HollowsMap.MIN : HollowsMap.MID, hi = anywhere || at >= HollowsMap.MID ? HollowsMap.MAX : HollowsMap.MID;
		double by = r[0] < lo ? lo - r[0] : r[1] > hi ? hi - r[1] : 0;
		r[0] = Math.max(lo, r[0] + by);
		r[1] = Math.min(hi, r[1] + by);
	}

	// ------------------------------------------------------------------------------------------------- guide --

	public static String guide(String name) {
		String low = name.toLowerCase(Locale.ROOT);
		for (Found f : FOUND.values()) {
			Def d = f.def;
			if (d.name().toLowerCase(Locale.ROOT).contains(low) || d.tag().equalsIgnoreCase(name) || d.label().equalsIgnoreCase(name)) {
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
