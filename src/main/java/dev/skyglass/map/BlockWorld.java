package dev.skyglass.map;

import dev.skyglass.pace.Beat;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.LongFunction;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * The blocks the maps are made of (24.12.2026, asked for: "every block as one pixel, as if one really looked down"). Every chunk the game gets is looked at
 * once and again when a block in it changes: the game's thread only makes a copy of it, a few in each tick, the maps' own one looks. What was seen stays on the
 * map, and is there again at the next visit ({@link BlockFile}) - but for islands that are new every time or somebody's own. Without a map on the screen
 * nothing is looked at.
 */
final class BlockWorld {
	private BlockWorld() {
	}

	/** Places without a map; and those with one that is not kept. */
	private static final Set<Island> NONE = EnumSet.of(Island.UNKNOWN, Island.CATACOMBS, Island.KUUDRA, Island.DARK_AUCTION), ONCE = EnumSet.of(Island.HOLLOWS, Island.MINESHAFT, Island.PRIVATE, Island.GARDEN);
	/** A block that changed is looked at after a while: there are mostly more of them. A chunk that has just come waits for those around it. */
	private static final long CHANGED = 2000, CAME = 250, AROUND = 1000;
	/** So long one has to be on an island before what was seen there is kept: right after a warp the last one's name may still be there. And how often it is kept. */
	private static final long SURE = 30_000, SAVE = 180_000;
	/** The big map may be opened once more. */
	private static final long LINGER = 60_000;

	/** What was seen of one island: in this visit, and in earlier ones. Any thread may ask it. */
	private static final class Seen implements LongFunction<BlockTile> {
		private final Island island;
		private final Map<Long, BlockTile> now = new ConcurrentHashMap<>();
		private volatile Map<Long, BlockTile> before = Map.of();
		/** There is something that is not on the disk. */
		private volatile boolean fresh;

		private Seen(Island island) {
			this.island = island;
		}

		@Override
		public BlockTile apply(long chunk) {
			BlockTile t = now.get(chunk);
			return t != null ? t : before.get(chunk);
		}

		private void put(long chunk, BlockTile t) {
			if (t.same(apply(chunk))) return;
			now.put(chunk, t);
			fresh = true;
			VERSION.incrementAndGet();
		}
	}

	/** Goes up whenever something new was seen. */
	private static final AtomicInteger VERSION = new AtomicInteger();
	private static volatile Seen seen = new Seen(Island.UNKNOWN);
	private static volatile boolean failed;

	// the rest is the game's thread's
	/** The world and the island you are in, and since when; when a map was on the screen last. */
	private static ClientLevel world;
	private static Island place = Island.UNKNOWN;
	private static long since, wanted;
	/** The chunks to look at next, and those that will be, with the time from which on. */
	private static final LongLinkedOpenHashSet NEXT = new LongLinkedOpenHashSet();
	private static final Long2LongOpenHashMap LATER = new Long2LongOpenHashMap();
	/** Looked at while one beside them was not there yet: the colour of grass runs from one into the other. */
	private static final LongOpenHashSet EDGE = new LongOpenHashSet();
	/** Copies the maps' thread has not looked at yet. */
	private static final AtomicInteger WAITING = new AtomicInteger();
	private static BlockTile.Reader reader;
	private static Object models;
	private static long saved;
	private static int ticks = dev.skyglass.pace.Beat.phase();

	static void init() {
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			if (level == world) came(chunk.getPos().x(), chunk.getPos().z(), System.currentTimeMillis());
		});
		Beat.end("map.BlockWorld", mc -> {
			try {
				tick(mc, System.currentTimeMillis());
			} catch (RuntimeException e) {
				fail(e);
			}
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			save(System.currentTimeMillis());
			MapPainter.flush();
		});
	}

	/** The chunks that are known here. */
	static LongFunction<BlockTile> seen() {
		return seen;
	}

	static int version() {
		return VERSION.get();
	}

	/** How far the land reaches that was seen here (west, north, east, south); null: nothing was. */
	static int[] reach() {
		Seen s = seen;
		int[] r = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
		BiConsumer<Long, BlockTile> more = (at, t) -> {
			if (t.empty()) return;
			int x = ChunkPos.getX(at) * 16, z = ChunkPos.getZ(at) * 16;
			r[0] = Math.min(r[0], x);
			r[1] = Math.min(r[1], z);
			r[2] = Math.max(r[2], x + 16);
			r[3] = Math.max(r[3], z + 16);
		};
		s.before.forEach(more);
		s.now.forEach(more);
		return r[0] > r[2] ? null : r;
	}

	/** Whether the blocks around a spot are known already. */
	static boolean knows(double x, double z) {
		return seen.apply(ChunkPos.pack((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) != null;
	}

	/** A block of the world changed. */
	static void changed(BlockPos pos, long now) {
		if (seen.island != Island.UNKNOWN) LATER.putIfAbsent(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4), now + CHANGED);
	}

	/** The server sent a chunk. */
	static void came(int x, int z, long now) {
		if (seen.island == Island.UNKNOWN) return;
		LATER.put(ChunkPos.pack(x, z), now + CAME);
		for (int i = 0; i < 9; i++) {
			long beside = ChunkPos.pack(x + i % 3 - 1, z + i / 3 - 1);
			if (EDGE.remove(beside)) LATER.putIfAbsent(beside, now + AROUND);
		}
	}

	/** Then there is a map without blocks, instead of the same trouble in every tick. */
	private static void fail(RuntimeException e) {
		if (!failed) SkyGlass.LOGGER.warn("The blocks cannot be looked at - the maps stay without them until the next start", e);
		failed = true;
	}

	static void tick(Minecraft mc, long now) {
		Island here = mc.level == null || mc.player == null ? Island.UNKNOWN : BoardReader.island();
		boolean other = mc.level != world || here != place;
		if (other) { // what was seen until now belongs to the last one
			save(now);
			world = mc.level;
			place = here;
			since = now;
		}
		if (GlassConfig.get().miniMap || MapScreen.open()) wanted = now;
		Island is = failed || NONE.contains(here) || now - wanted > LINGER ? Island.UNKNOWN : here;
		if (other || is != seen.island) arrive(mc, is, now);
		if (is == Island.UNKNOWN) return;
		var set = mc.getModelManager().getBlockStateModelSet();
		if (set != models) { // the first time, or with other packs: every block has another colour
			if (reader != null) all(mc);
			models = set;
			reader = new BlockTile.Reader(new BlockTops(set::get, mc.getBlockColors(), mc.getResourceManager()));
		}
		if (++ticks % 5 == 0) for (var i = LATER.long2LongEntrySet().fastIterator(); i.hasNext();) {
			var e = i.next();
			if (e.getLongValue() > now) continue;
			NEXT.add(e.getLongKey());
			i.remove();
		}
		long from = System.nanoTime();
		while (!NEXT.isEmpty() && WAITING.get() < 40 && System.nanoTime() - from < 500_000) look(mc.level, NEXT.removeFirstLong());
		if (now - saved > SAVE) save(now);
	}

	/** Another world, another island, or the maps were switched on or off. */
	private static void arrive(Minecraft mc, Island is, long now) {
		save(now);
		NEXT.clear();
		LATER.clear();
		EDGE.clear();
		Seen to = new Seen(is);
		seen = to;
		VERSION.incrementAndGet();
		if (is == Island.UNKNOWN) return;
		if (!ONCE.contains(is)) MapPainter.run(() -> {
			try {
				to.before = BlockFile.load(file(is));
				VERSION.incrementAndGet();
			} catch (IOException | RuntimeException e) {
				SkyGlass.LOGGER.warn("What was seen of {} before cannot be read: {}", is, e.toString());
			}
		});
		all(mc);
	}

	/** Every chunk that is there, those around you first. */
	private static void all(Minecraft mc) {
		int x = mc.player.getBlockX() >> 4, z = mc.player.getBlockZ() >> 4;
		for (int r = 0; r <= 33; r++) for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k += Math.abs(i) == r || r == 0 ? 1 : 2 * r) {
			if (mc.level.getChunkSource().getChunkNow(x + i, z + k) != null) NEXT.add(ChunkPos.pack(x + i, z + k));
		}
	}

	/** Copies a chunk's blocks and has them looked at. */
	@SuppressWarnings("unchecked")
	private static void look(ClientLevel level, long at) {
		int x = ChunkPos.getX(at), z = ChunkPos.getZ(at);
		LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
		if (chunk == null) return; // it is gone again
		for (int i = 0; i < 9; i++) if (level.getChunkSource().getChunkNow(x + i % 3 - 1, z + i / 3 - 1) == null) EDGE.add(at);
		LevelChunkSection[] from = chunk.getSections();
		PalettedContainer<BlockState>[] parts = new PalettedContainer[from.length];
		for (int i = 0; i < from.length; i++) if (!from[i].hasOnlyAir()) parts[i] = from[i].getStates().copy();
		int low = chunk.getMinY();
		Seen to = seen;
		BlockTile.Reader with = reader;
		WAITING.incrementAndGet();
		MapPainter.run(() -> {
			try {
				to.put(at, with.read(parts, low, x, z, level));
			} catch (RuntimeException e) {
				fail(e);
			} finally {
				WAITING.decrementAndGet();
			}
		});
	}

	/** Where the maps are kept; null: beside the settings. A test has a place of its own. */
	static Path folder;

	private static Path file(Island is) {
		return (folder != null ? folder : GlassConfig.dir().resolve("maps")).resolve(is.name().toLowerCase(Locale.ROOT) + ".map");
	}

	/** Keeps what was seen here, if that is certain to be this island. */
	private static void save(long now) {
		Seen s = seen;
		saved = now;
		if (!s.fresh || s.island != place || ONCE.contains(place) || now - since < SURE) return;
		s.fresh = false;
		MapPainter.run(() -> {
			Map<Long, BlockTile> all = new HashMap<>(s.before);
			all.putAll(s.now);
			try {
				BlockFile.save(file(s.island), all);
			} catch (IOException | RuntimeException e) {
				SkyGlass.LOGGER.warn("What was seen of {} cannot be kept: {}", s.island, e.toString());
			}
		});
	}

	/** For tests: these chunks are known. */
	static void show(Island is, Map<Long, BlockTile> chunks) {
		Seen s = new Seen(is);
		s.now.putAll(chunks);
		seen = s;
		VERSION.incrementAndGet();
	}
}
