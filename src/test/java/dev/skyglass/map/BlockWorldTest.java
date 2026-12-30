package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 24.12.2026: the recorder of the blocks in a world that is made up - what it looks at and when, what it keeps, and what it leaves alone. */
class BlockWorldTest {
	/** The chunks the game has: only what one asks it for. */
	private static final class Chunks extends ClientChunkCache {
		private Map<Long, LevelChunk> there;
		private int asked;

		private Chunks() {
			super(null, 0); // never called: see #world
		}

		@Override
		public LevelChunk getChunkNow(int x, int z) {
			asked++;
			return there.get(ChunkPos.pack(x, z));
		}
	}

	@TempDir
	Path dir;
	private Minecraft mc;
	private Chunks chunks;
	private long now = 50_000_000;
	private boolean was;

	@BeforeEach
	void play() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		was = GlassConfig.get().miniMap;
		GlassConfig.get().miniMap = true;
		BlockWorld.folder = dir;
		Easel.of(320, 180);
		mc = Minecraft.getInstance();
		BlockModels.into(mc);
		MapStage.on(Island.UNKNOWN);
		BlockWorld.tick(mc, now); // nobody plays yet
		Easel.player(8, 70, 8, 0);
		world(field(3, Blocks.GRASS_BLOCK));
	}

	@AfterEach
	void leave() throws Exception {
		mc.level = null;
		MapStage.on(Island.UNKNOWN);
		BlockWorld.tick(mc, now += 50);
		MapPainter.flush();
		MapStage.leave();
		Easel.leave();
		BlockWorld.folder = null;
		GlassConfig.get().miniMap = was;
	}

	/** So many chunks to each side of the middle one, flat. */
	private static BlockLand field(int far, Block b) {
		return new BlockLand().box(-16 * far, 60, -16 * far, 16 * far + 15, 69, 16 * far + 15, b);
	}

	/** Another world: this land is in it. */
	private void world(BlockLand land) {
		ClientLevel level = Easel.bare(ClientLevel.class);
		var tints = new Object2ObjectArrayMap<ColorResolver, BlockTintCache>();
		for (ColorResolver r : new ColorResolver[] {BiomeColors.GRASS_COLOR_RESOLVER, BiomeColors.FOLIAGE_COLOR_RESOLVER, BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER, BiomeColors.WATER_COLOR_RESOLVER})
			tints.put(r, new BlockTintCache(pos -> BlockLand.tint(r)));
		Easel.set(ClientLevel.class, level, "tintCaches", tints);
		var server = Easel.bare(ClientPacketListener.class); // whoever does not know the island reads the scoreboard
		Easel.set(ClientPacketListener.class, server, "scoreboard", new net.minecraft.world.scores.Scoreboard());
		Easel.set(ClientLevel.class, level, "connection", server);
		chunks = Easel.bare(Chunks.class);
		chunks.there = new HashMap<>();
		Easel.set(ClientLevel.class, level, "chunkSource", chunks);
		land.chunks.forEach((at, parts) -> chunks.there.put(at, chunk(land, at)));
		mc.level = level;
	}

	private static LevelChunk chunk(BlockLand land, long at) {
		LevelChunk c = Easel.bare(LevelChunk.class);
		var parts = land.chunks.get(at);
		LevelChunkSection[] sections = new LevelChunkSection[parts.length];
		for (int i = 0; i < parts.length; i++) sections[i] = new LevelChunkSection(parts[i] == null ? BlockLand.air() : parts[i], null);
		Easel.set(ChunkAccess.class, c, "sections", sections);
		Easel.set(ChunkAccess.class, c, "chunkPos", new ChunkPos(ChunkPos.getX(at), ChunkPos.getZ(at)));
		Easel.set(ChunkAccess.class, c, "levelHeightAccessor", LevelHeightAccessor.create(BlockLand.LOW, 16 * parts.length));
		return c;
	}

	/** The game runs for so long; the maps' thread gets the time it would have had. */
	private void run(long millis) {
		int ticks = 0;
		for (long end = now + millis; now < end;) {
			BlockWorld.tick(mc, now += 50);
			if (++ticks < 100 && ticks % 5 == 0) MapPainter.flush();
		}
		MapPainter.flush();
	}

	private static BlockTile tile(int x, int z) {
		return BlockWorld.seen().apply(ChunkPos.pack(x, z));
	}

	private static int top(int x, int z) {
		BlockTile t = tile(x >> 4, z >> 4);
		return BlockTileTest.colour(t, x & 15, z & 15, 0);
	}

	private static int height(int x, int z) {
		BlockTile t = tile(x >> 4, z >> 4);
		return t.y[t.from[(z & 15) << 4 | x & 15]];
	}

	private LevelChunkSection part(int x, int y, int z) {
		return chunks.there.get(ChunkPos.pack(x >> 4, z >> 4)).getSections()[y - BlockLand.LOW >> 4];
	}

	/** A block changes, and the game tells. */
	private void put(int x, int y, int z, Block b) {
		part(x, y, z).setBlockState(x & 15, y & 15, z & 15, b.defaultBlockState(), false);
		BlockWorld.changed(new BlockPos(x, y, z), now);
	}

	@Test
	void everyChunkIsLookedAtOnce() throws Exception {
		assertFalse(BlockWorld.knows(8, 8));
		assertNull(BlockWorld.reach());
		MapStage.on(Island.HUB);
		int version = BlockWorld.version();
		run(1500);
		Map<Long, BlockTile> all = field(3, Blocks.GRASS_BLOCK).tiles();
		assertEquals(49, all.size());
		all.forEach((at, t) -> assertTrue(t.same(BlockWorld.seen().apply(at)), "as it is, chunk " + ChunkPos.getX(at) + " " + ChunkPos.getZ(at)));
		assertNull(tile(4, 0), "there is none");
		assertTrue(BlockWorld.knows(8, 8) && !BlockWorld.knows(8, 70));
		assertTrue(BlockWorld.version() > version);
		org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] {-48, -48, 64, 64}, BlockWorld.reach());
		int asked = chunks.asked;
		version = BlockWorld.version();
		run(5000);
		assertEquals(asked, chunks.asked, "nothing changes, nothing is done");
		assertEquals(version, BlockWorld.version());
	}

	@Test
	void whatChangesIsLookedAtAgain() throws Exception {
		MapStage.on(Island.HUB);
		run(1500);
		int grass = top(5, 5);
		put(5, 70, 5, Blocks.GOLD_BLOCK);
		run(1000);
		assertEquals(grass, top(5, 5), "that may wait: there are mostly more");
		put(6, 70, 5, Blocks.GOLD_BLOCK);
		run(1500);
		assertEquals(70, height(5, 5));
		assertEquals(70, height(6, 5));
		assertTrue((top(5, 5) >> 16) > 200, "gold");
		put(5, 70, 5, Blocks.AIR);
		run(2500);
		assertEquals(grass, top(5, 5), "and gone again");
	}

	/** Chunks come one after the other while one walks, and those that are gone stay on the map. */
	@Test
	void whatComesAndWhatGoes() throws Exception {
		MapStage.on(Island.HUB);
		run(1500);
		BlockLand more = new BlockLand().box(64, 60, 0, 79, 80, 15, Blocks.STONE);
		long at = ChunkPos.pack(4, 0);
		chunks.there.put(at, chunk(more, at));
		BlockWorld.came(4, 0, now);
		run(100);
		assertNull(tile(4, 0));
		run(700);
		assertEquals(80, height(70, 5));
		chunks.there.clear(); // far away
		BlockWorld.changed(new BlockPos(70, 80, 5), now);
		run(3000);
		assertEquals(80, height(70, 5), "it stays");
		assertEquals(69, height(-40, -40));
	}

	/** What was seen is there again at the next visit - what somebody has changed since then only until one is there. */
	@Test
	void itIsKept() throws Exception {
		MapStage.on(Island.HUB);
		run(31_000);
		assertEquals(0, Files.list(dir).count(), "not all the time");
		run(180_000);
		Path file = dir.resolve("hub.map");
		assertTrue(Files.exists(file));
		assertEquals(49, BlockFile.load(file).size());
		put(5, 70, 5, Blocks.GOLD_BLOCK);
		run(2500);

		MapStage.on(Island.PARK); // another island, another world
		world(field(1, Blocks.STONE));
		run(1500);
		assertNull(tile(3, 3), "what was seen of the Hub does not belong here");
		assertTrue(BlockFile.load(file).get(ChunkPos.pack(0, 0)).y.length > 0);

		MapStage.on(Island.HUB);
		world(new BlockLand());
		run(500);
		assertEquals(69, height(-40, -40), "all of it, before anything came");
		assertEquals(70, height(5, 5), "with what was seen last");
		BlockLand other = new BlockLand().box(0, 60, 0, 15, 64, 15, Blocks.SAND);
		chunks.there.put(ChunkPos.pack(0, 0), chunk(other, ChunkPos.pack(0, 0)));
		BlockWorld.came(0, 0, now);
		run(1500);
		assertEquals(64, height(5, 5), "but what is there now is what counts");
		assertEquals(69, height(20, 5));
	}

	/** Right after a warp the last island's name may still be there: that must not get onto its map. */
	@Test
	void anotherIslandsBlocksAreNotKept() throws Exception {
		MapStage.on(Island.HUB);
		run(31_000);
		world(field(5, Blocks.NETHERRACK)); // the world is another one, its name comes later
		run(4000);
		MapStage.on(Island.CRIMSON);
		run(40_000);
		mc.level = null;
		run(50);
		assertEquals(49, BlockFile.load(dir.resolve("hub.map")).size(), "only what was seen in the Hub");
		assertEquals(121, BlockFile.load(dir.resolve("crimson.map")).size());
	}

	/** Somebody's own island and the Crystal Hollows are other ones every time; and a dungeon has no map at all. */
	@Test
	void someAreForgotten() throws Exception {
		for (Island is : new Island[] {Island.PRIVATE, Island.HOLLOWS, Island.GARDEN}) {
			MapStage.on(is);
			world(field(1, Blocks.STONE));
			run(200_000);
			assertNotNull(tile(1, 1), is + " has a map");
		}
		for (Island is : new Island[] {Island.CATACOMBS, Island.KUUDRA, Island.UNKNOWN}) {
			MapStage.on(is);
			world(field(1, Blocks.STONE));
			chunks.asked = 0;
			run(200_000);
			assertNull(tile(1, 1), is + " has none");
			assertEquals(0, chunks.asked, "and nothing is looked at");
		}
		assertEquals(0, Files.list(dir).count());
	}

	/** Without a map on the screen nothing is done, after a while; once there is one again it is all looked at anew. */
	@Test
	void nobodyLooks() throws Exception {
		GlassConfig.get().miniMap = false;
		run(61_000);
		MapStage.on(Island.HUB);
		chunks.asked = 0;
		run(5000);
		assertEquals(0, chunks.asked);
		assertNull(tile(0, 0));
		GlassConfig.get().miniMap = true;
		run(1500);
		assertNotNull(tile(3, 3));
		GlassConfig.get().miniMap = false;
		run(30_000);
		assertNotNull(tile(3, 3), "it may be switched on again at once");
		run(40_000);
		assertNull(tile(3, 3));
		assertTrue(Files.exists(dir.resolve("hub.map")), "but it was kept");
	}

	/** Every tick costs next to nothing, however many chunks there are. */
	@Test
	void aTickIsShort() throws Exception {
		world(field(12, Blocks.GRASS_BLOCK));
		MapStage.on(Island.HUB);
		long longest = 0;
		int slow = 0;
		for (int i = 0; i < 400; i++) {
			long from = System.nanoTime();
			BlockWorld.tick(mc, now += 50);
			long took = System.nanoTime() - from;
			if (i > 2 && took > 3_000_000) slow++;
			longest = Math.max(longest, took);
			if (i % 20 == 0) MapPainter.flush();
		}
		MapPainter.flush();
		assertNotNull(tile(12, 12), "all 625 of them");
		assertTrue(slow < 40, slow + " slow ticks, the longest " + longest / 1000 + " us");
	}
}
