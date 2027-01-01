package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Ore and gemstone ESP (1.56.0): the blocks you pick, through walls, each kind in its own colour. Since 6.0 (asked for) a vein
 * glows with one contour like the commission guide's blocks ({@link BlockGlow}) - no boxes. Gemstones of the Crystal Hollows and the Glacite Tunnels, Mithril and
 * Titanium, Umber and Tungsten, the ores of the Deep Caverns; each only on its island. A gemstone of two islands is two kinds, with a
 * switch each. A mined block loses its outline at once (the client sees the change), a new one joins within a second or two.
 * <p>
 * The chunks around you are read a few columns per tick (a section only when its palette has one of the blocks).
 */
public final class OreEsp {
	private OreEsp() {
	}

	/** Where a kind is: the Crystal Hollows, the Glacite Tunnels (and the mineshafts), the Dwarven Mines (and the Hollows), the Deep Caverns. */
	public static final int HOLLOWS = 0, TUNNELS = 1, DWARVEN = 2, DEEP = 3;

	/** One kind that can be shown: its key in the config, its name, its blocks, its colour and where it is. */
	public record Kind(String key, String name, Predicate<BlockState> blocks, int color, int area) {
	}

	public static final List<Kind> KINDS = new ArrayList<>();

	static {
		gem("ruby", "Ruby", Blocks.STAINED_GLASS.red(), Blocks.STAINED_GLASS_PANE.red(), 0xFF4D4D, HOLLOWS);
		gem("amber", "Amber", Blocks.STAINED_GLASS.orange(), Blocks.STAINED_GLASS_PANE.orange(), 0xFFA43C, HOLLOWS);
		gem("amethyst", "Amethyst", Blocks.STAINED_GLASS.purple(), Blocks.STAINED_GLASS_PANE.purple(), 0xB56BFF, HOLLOWS);
		gem("jade", "Jade", Blocks.STAINED_GLASS.lime(), Blocks.STAINED_GLASS_PANE.lime(), 0x5BEA6A, HOLLOWS);
		gem("sapphire", "Sapphire", Blocks.STAINED_GLASS.lightBlue(), Blocks.STAINED_GLASS_PANE.lightBlue(), 0x5AC8FF, HOLLOWS);
		gem("topaz", "Topaz", Blocks.STAINED_GLASS.yellow(), Blocks.STAINED_GLASS_PANE.yellow(), 0xFFE14D, HOLLOWS);
		gem("jasper", "Jasper", Blocks.STAINED_GLASS.magenta(), Blocks.STAINED_GLASS_PANE.magenta(), 0xFF6BD8, HOLLOWS);
		gem("opal", "Opal", Blocks.STAINED_GLASS.white(), Blocks.STAINED_GLASS_PANE.white(), 0xF2F5F8, HOLLOWS);
		gem("onyx", "Onyx", Blocks.STAINED_GLASS.black(), Blocks.STAINED_GLASS_PANE.black(), 0x5A5A66, TUNNELS);
		gem("aquamarine", "Aquamarine", Blocks.STAINED_GLASS.blue(), Blocks.STAINED_GLASS_PANE.blue(), 0x4E7BFF, TUNNELS);
		gem("citrine", "Citrine", Blocks.STAINED_GLASS.brown(), Blocks.STAINED_GLASS_PANE.brown(), 0xB5793E, TUNNELS);
		gem("peridot", "Peridot", Blocks.STAINED_GLASS.green(), Blocks.STAINED_GLASS_PANE.green(), 0x6BA83A, TUNNELS);
		// 7.12.2026, asked for: the Hollows' gemstones that grow in the tunnels as well, chosen there on their own. 27.12.2026: Jasper and Opal too - both have mineshafts
		gem("ruby_tunnels", "Ruby", Blocks.STAINED_GLASS.red(), Blocks.STAINED_GLASS_PANE.red(), 0xFF4D4D, TUNNELS);
		gem("amber_tunnels", "Amber", Blocks.STAINED_GLASS.orange(), Blocks.STAINED_GLASS_PANE.orange(), 0xFFA43C, TUNNELS);
		gem("amethyst_tunnels", "Amethyst", Blocks.STAINED_GLASS.purple(), Blocks.STAINED_GLASS_PANE.purple(), 0xB56BFF, TUNNELS);
		gem("jade_tunnels", "Jade", Blocks.STAINED_GLASS.lime(), Blocks.STAINED_GLASS_PANE.lime(), 0x5BEA6A, TUNNELS);
		gem("sapphire_tunnels", "Sapphire", Blocks.STAINED_GLASS.lightBlue(), Blocks.STAINED_GLASS_PANE.lightBlue(), 0x5AC8FF, TUNNELS);
		gem("topaz_tunnels", "Topaz", Blocks.STAINED_GLASS.yellow(), Blocks.STAINED_GLASS_PANE.yellow(), 0xFFE14D, TUNNELS);
		gem("jasper_tunnels", "Jasper", Blocks.STAINED_GLASS.magenta(), Blocks.STAINED_GLASS_PANE.magenta(), 0xFF6BD8, TUNNELS);
		gem("opal_tunnels", "Opal", Blocks.STAINED_GLASS.white(), Blocks.STAINED_GLASS_PANE.white(), 0xF2F5F8, TUNNELS);
		KINDS.add(new Kind("umber", "Umber", CommissionGuide::umber, 0xC9824A, TUNNELS));
		KINDS.add(new Kind("tungsten", "Tungsten", CommissionGuide::tungsten, 0xA0A8B4, TUNNELS));
		KINDS.add(new Kind("titanium", "Titanium", s -> s.is(Blocks.POLISHED_DIORITE), 0xE8ECF0, DWARVEN));
		KINDS.add(new Kind("mithril", "Mithril", CommissionGuide::mithril, 0x3FD08A, DWARVEN));
		KINDS.add(new Kind("gold", "Gold", s -> s.is(Blocks.GOLD_ORE) || s.is(Blocks.GOLD_BLOCK), 0xFFD24A, DEEP));
		KINDS.add(new Kind("lapis", "Lapis", s -> s.is(Blocks.LAPIS_ORE) || s.is(Blocks.LAPIS_BLOCK), 0x3D6BFF, DEEP));
		KINDS.add(new Kind("redstone", "Redstone", s -> s.is(Blocks.REDSTONE_ORE), 0xFF3B3B, DEEP));
		KINDS.add(new Kind("emerald", "Emerald", s -> s.is(Blocks.EMERALD_ORE), 0x3BDB6B, DEEP));
		KINDS.add(new Kind("diamond", "Diamond", s -> s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DIAMOND_BLOCK), 0x5CE8E8, DEEP));
		KINDS.add(new Kind("obsidian", "Obsidian", s -> s.is(Blocks.OBSIDIAN), 0x8A5CFF, DEEP));
	}

	private static void gem(String key, String name, Block glass, Block pane, int fallback, int area) {
		int c = GemColors.ofGem(name);
		KINDS.add(new Kind(key, name, s -> s.is(glass) || s.is(pane), c >= 0 ? c : fallback, area));
	}

	private static final int COLUMNS_PER_TICK = 24, MAX_CELLS = 3000;
	/** The most blocks outlined at a time (each is an entity to draw), and how often the nearest are chosen again while you walk (ticks). */
	private static final int MAX = 400, EVERY = 10;
	/** Chunk column -> the blocks found in it, by kind (null: none of that kind). */
	private static final Long2ObjectOpenHashMap<long[][]> COLUMNS = new Long2ObjectOpenHashMap<>();
	private static final Long2IntOpenHashMap NEXT = new Long2IntOpenHashMap();
	private static boolean[] active = new boolean[KINDS.size()];
	private static String activeKey = "";
	private static int tickNo, cursor, nextSweep;
	private static boolean dirty;
	private static long lastBuild;
	private static boolean showing;

	public static void init() {
		Beat.end("mining.OreEsp", OreEsp::tick);
	}

	/** Whether a kind belongs where you are (tunnel blocks only past the Base Camp: its glass is decoration). */
	private static boolean here(Kind k, Island is) {
		return switch (k.area()) {
			case HOLLOWS -> is == Island.HOLLOWS;
			case TUNNELS -> is == Island.DWARVEN || is == Island.MINESHAFT;
			case DWARVEN -> is == Island.DWARVEN || is == Island.HOLLOWS;
			default -> is == Island.DEEP_CAVERNS;
		};
	}

	/** Glacite Mineshafts and the mineable part of the Glacite Tunnels past the Base Camp. */
	public static boolean inTunnelMiningArea(Island is, int z) {
		return is == Island.MINESHAFT || is == Island.DWARVEN && z >= CommissionGuide.TUNNELS_MIN_Z;
	}

	private static boolean counts(Kind k, Island is, int z) {
		return k.area() != TUNNELS || inTunnelMiningArea(is, z);
	}

	/** Whether a block of this kind at this z is mined here (its island, tunnel blocks past the Base Camp; 1.57.1). */
	public static boolean belongs(Kind k, Island is, int z) {
		return here(k, is) && counts(k, is, z);
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		GlassConfig cfg = GlassConfig.get();
		if (level == null || mc.player == null || !cfg.oreEspOn && !(cfg.shaftGemEsp && BoardReader.island() == Island.MINESHAFT) || !dev.skyglass.world.Soft.on()) { // 2.0: locked soft cheats scan nothing
			if (!COLUMNS.isEmpty() || showing) clear();
			return;
		}
		Island is = BoardReader.island();
		String shaft = cfg.shaftGemEsp && is == Island.MINESHAFT ? ShaftType.current() : "", own = shaft.isEmpty() ? "" : ShaftType.name(shaft.substring(0, 4));
		boolean[] now = new boolean[KINDS.size()];
		StringBuilder key = new StringBuilder();
		for (int i = 0; i < now.length; i++) {
			Kind k = KINDS.get(i);
			now[i] = (cfg.oreEspOn && cfg.oreEsp.contains(k.key()) || k.name().equals(own) && k.area() == TUNNELS) && here(k, is);
			if (now[i]) key.append(k.key()).append(',');
		}
		boolean any = key.length() > 0;
		String k = key.append(cfg.oreEspRange).toString();
		if (!k.equals(activeKey)) { // other kinds (or reach): everything is read again
			clear();
			activeKey = k;
			active = now;
		}
		if (!any) return; // nothing to show here
		tickNo++;
		int radius = cfg.oreEspRange;
		int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
		int r = (radius >> 4) + 1, side = r * 2 + 1, total = side * side;
		int py = mc.player.getBlockY();
		long t0 = System.nanoTime();
		for (int n = 0; n < COLUMNS_PER_TICK && System.nanoTime() - t0 < 1_000_000L; n++) { // at most about a millisecond a tick
			int i = cursor++ % total;
			scan(level, is, pcx - r + i % side, pcz - r + i / side, py, radius);
		}
		if (cursor >= nextSweep) { // once a sweep: what is out of reach now (you walked on) goes, the empty columns' notes too
			nextSweep = cursor + total;
			var it = COLUMNS.long2ObjectEntrySet().iterator();
			while (it.hasNext()) {
				long c = it.next().getLongKey();
				if (Math.abs((int) (c >> 32) - pcx) > r + 1 || Math.abs((int) c - pcz) > r + 1) {
					it.remove();
					dirty = true;
				}
			}
			NEXT.keySet().removeIf(c -> Math.abs((int) (c >> 32) - pcx) > r + 1 || Math.abs((int) (long) c - pcz) > r + 1);
		}
		long t = System.currentTimeMillis();
		if (dirty && t - lastBuild > 250 || tickNo % EVERY == 0) outline(mc);
	}

	private static long colKey(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	private static void scan(ClientLevel level, Island is, int cx, int cz, int py, int radius) {
		long key = colKey(cx, cz);
		if (tickNo < NEXT.get(key)) return; // looked at a moment ago (empty columns too: they wait longer)
		ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
		if (chunk == null) {
			if (COLUMNS.remove(key) != null) dirty = true;
			return;
		}
		Predicate<BlockState> any = s -> {
			for (int i = 0; i < active.length; i++) if (active[i] && KINDS.get(i).blocks().test(s)) return true;
			return false;
		};
		LevelChunkSection[] sections = chunk.getSections();
		int minSection = level.getMinSectionY();
		LongArrayList[] found = null;
		for (int si = 0; si < sections.length; si++) {
			LevelChunkSection sec = sections[si];
			int y0 = (minSection + si) << 4;
			if (y0 + 15 < py - radius || y0 > py + radius) continue;
			if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(any)) continue;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						BlockState s = sec.getBlockState(x, y, z);
						for (int i = 0; i < active.length; i++) {
							if (!active[i] || !KINDS.get(i).blocks().test(s)) continue;
							int bz = (cz << 4) + z;
							if (!counts(KINDS.get(i), is, bz)) break;
							if (found == null) found = new LongArrayList[active.length];
							if (found[i] == null) found[i] = new LongArrayList();
							found[i].add(BlockPos.asLong((cx << 4) + x, y0 + y, bz));
							break;
						}
					}
				}
			}
		}
		long[][] old = COLUMNS.get(key);
		if (found == null) {
			if (old != null) {
				COLUMNS.remove(key);
				dirty = true;
			}
			NEXT.put(key, tickNo + 100); // nothing here: looked at again in five seconds
			return;
		}
		long[][] arr = new long[active.length][];
		for (int i = 0; i < arr.length; i++) if (found[i] != null) arr[i] = found[i].toLongArray();
		NEXT.put(key, tickNo + 60); // looked at again in three seconds: respawned gems (a mined block leaves at once anyway)
		if (old == null || !java.util.Arrays.deepEquals(old, arr)) {
			COLUMNS.put(key, arr);
			dirty = true;
		}
	}

	/** The nearest blocks of every chosen kind get their contour. */
	private static void outline(Minecraft mc) {
		dirty = false;
		lastBuild = System.currentTimeMillis();
		Long2IntOpenHashMap cells = new Long2IntOpenHashMap();
		int[] count = new int[active.length];
		// the columns nearest to you first: when a kind is everywhere (Mithril), the cap leaves out the far ones, not random ones
		int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
		List<it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry<long[][]>> cols = new ArrayList<>(COLUMNS.long2ObjectEntrySet());
		cols.sort(java.util.Comparator.comparingInt(en -> {
			int dx = (int) (en.getLongKey() >> 32) - pcx, dz = (int) en.getLongKey() - pcz;
			return dx * dx + dz * dz;
		}));
		for (var en : cols) {
			long[][] col = en.getValue();
			for (int i = 0; i < count.length && i < col.length; i++) {
				if (col[i] == null || count[i] >= MAX_CELLS) continue;
				count[i] += col[i].length;
				for (long l : col[i]) cells.put(l, KINDS.get(i).color());
			}
		}
		showing = !cells.isEmpty();
		if (showing) BlockGlow.show("ores", BlockOutline.pick(cells, mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), GlassConfig.get().oreEspRange + 8, MAX));
		else BlockGlow.clear("ores");
	}

	private static void clear() {
		COLUMNS.clear();
		NEXT.clear();
		if (showing) BlockGlow.clear("ores");
		showing = false;
		dirty = false;
		activeKey = "";
	}

	/** A block changed on the client: one of the shown blocks that is gone is not looked for any more (its outline goes this frame). */
	public static void changed(BlockPos pos, BlockState now) {
		titanium(pos, now);
		if (COLUMNS.isEmpty()) return;
		long key = colKey(pos.getX() >> 4, pos.getZ() >> 4);
		long[][] col = COLUMNS.get(key);
		if (col == null) return;
		long p = pos.asLong();
		for (int i = 0; i < col.length; i++) {
			long[] a = col[i];
			if (a == null || KINDS.get(i).blocks().test(now)) continue;
			int at = -1;
			for (int j = 0; j < a.length; j++) {
				if (a[j] == p) {
					at = j;
					break;
				}
			}
			if (at < 0) continue;
			long[] less = new long[a.length - 1];
			System.arraycopy(a, 0, less, 0, at);
			System.arraycopy(a, at + 1, less, at, a.length - at - 1);
			col[i] = less.length == 0 ? null : less;
			dirty = true;
		}
	}

	private static long titaniumAt;

	/** Titanium turned up right next to you (a block became polished diorite): a short pop, so it is not mined past (1.56.0). */
	private static void titanium(BlockPos pos, BlockState now) {
		if (!now.is(Blocks.POLISHED_DIORITE) || !GlassConfig.get().titaniumAlert) return;
		Minecraft mc = Minecraft.getInstance();
		Island is = BoardReader.island();
		if (mc.player == null || is != Island.DWARVEN && is != Island.HOLLOWS) return;
		if (mc.player.blockPosition().distSqr(pos) > 7 * 7) return;
		long t = System.currentTimeMillis();
		if (t - titaniumAt < 1500) return;
		titaniumAt = t;
		dev.skyglass.gui.LuckShow.alert("TITANIUM", "right next to you", 0xE8ECF0);
	}
}
