package dev.skyglass.map;

import dev.skyglass.board.Island;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

/** Made-up land of real blocks: chunks one can put blocks into, and a landscape along the ways of an island - what the maps show in tests and in the pictures of the themes. */
final class BlockLand {
	static {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	/** Where the world begins, and how many sections it has. */
	static final int LOW = -64, HIGH = 24;
	private static final Strategy<BlockState> STRATEGY = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	final Map<Long, PalettedContainer<BlockState>[]> chunks = new LinkedHashMap<>();

	BlockLand put(int x, int y, int z, Block b) {
		return put(x, y, z, b.defaultBlockState());
	}

	@SuppressWarnings("unchecked")
	BlockLand put(int x, int y, int z, BlockState s) {
		PalettedContainer<BlockState>[] c = chunks.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), k -> new PalettedContainer[HIGH]);
		int i = y - LOW >> 4;
		if (c[i] == null) c[i] = air();
		c[i].getAndSetUnchecked(x & 15, y & 15, z & 15, s);
		return this;
	}

	/** Fills everything from one block to another one. */
	BlockLand box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) put(x, y, z, b);
		return this;
	}

	/** A part of a chunk with nothing in it. */
	static PalettedContainer<BlockState> air() {
		return new PalettedContainer<>(AIR, STRATEGY);
	}

	/** A chunk with nothing in it. */
	@SuppressWarnings("unchecked")
	BlockLand empty(int cx, int cz) {
		chunks.putIfAbsent(ChunkPos.pack(cx, cz), new PalettedContainer[HIGH]);
		return this;
	}

	/** As the maps know it. */
	Map<Long, BlockTile> tiles() {
		BlockTile.Reader r = new BlockTile.Reader(BlockModels.tops());
		Map<Long, BlockTile> out = new HashMap<>();
		chunks.forEach((at, c) -> out.put(at, r.read(c.clone(), LOW, ChunkPos.getX(at), ChunkPos.getZ(at), biome())));
		return out;
	}

	/** One biome everywhere, a plain. */
	static BlockAndTintGetter biome() {
		return (BlockAndTintGetter) Proxy.newProxyInstance(BlockLand.class.getClassLoader(), new Class<?>[] {BlockAndTintGetter.class}, (o, m, a) -> {
			if (!m.getName().equals("getBlockTint")) throw new UnsupportedOperationException(m.toString());
			return tint(a[1]);
		});
	}

	static int tint(Object of) {
		return of == BiomeColors.WATER_COLOR_RESOLVER ? 0x3F76E4 : of == BiomeColors.GRASS_COLOR_RESOLVER ? 0x91BD59 : 0x77AB2F;
	}

	// ------------------------------------------------------------------------------------------------ landscapes

	private static final Map<Island, Map<Long, BlockTile>> KNOWN = new HashMap<>();

	/** Land along the ways of an island: a path, what grows beside it, houses at its places; in the mines a cave. Made once. */
	static synchronized Map<Long, BlockTile> of(Island is) {
		return KNOWN.computeIfAbsent(is, k -> {
			BlockLand land = new BlockLand();
			if (is == Island.PRIVATE) land.own();
			else if (is == Island.GARDEN) land.garden();
			else if (is == Island.MINESHAFT) land.shaft();
			else for (boolean tunnels : is == Island.DWARVEN ? new boolean[] {false, true} : new boolean[] {false}) land.along(MapData.of(is, tunnels), is);
			return land.tiles();
		});
	}

	/** A mineshaft: rooms and corridors in the rock, their floors of ice and stone, rails, some gems at the walls. */
	private void shaft() {
		box(-60, 30, -60, 70, 74, 60, Blocks.STONE);
		int[][] rooms = {{-7, -9, 9, 8}, {-16, 8, -3, 19}, {22, -6, 38, 10}, {-4, -38, 12, -24}, {28, -36, 44, -20}, {9, -2, 22, 2}, {1, -24, 5, -9}, {12, -32, 28, -28}, {33, -20, 37, -6}, {4, 8, 20, 30}};
		for (int i = 0; i < rooms.length; i++) {
			int[] r = rooms[i];
			int floor = i == 9 ? 37 : 59, roof = i < 5 ? 68 : 64;
			for (int z = r[1]; z <= r[3]; z++) for (int x = r[0]; x <= r[2]; x++) {
				int dice = Math.floorMod(new java.util.Random(x * 734287L ^ z * 912931L).nextInt(), 100);
				put(x, floor, z, dice < 40 ? Blocks.PACKED_ICE : dice < 55 ? Blocks.BLUE_ICE : dice < 90 ? Blocks.STONE : Blocks.PRISMARINE);
				box(x, floor + 1, z, x, (i == 9 ? 46 : roof) - 1, z, Blocks.AIR);
				if ((x == r[0] || x == r[2] || z == r[1] || z == r[3]) && i < 5 && dice > 86) box(x, floor + 1, z, x, floor + 3, z, dice > 93 ? Blocks.LAPIS_BLOCK : Blocks.DIAMOND_BLOCK);
			}
		}
		for (int x = -6; x <= 38; x++) put(x, 60, 0, Blocks.RAIL);
	}

	/** Somebody's own island: a field, water, some trees, a house, minions. */
	private void own() {
		for (int z = -50; z <= 60; z++) for (int x = -45; x <= 55; x++) {
			double r = Math.hypot(x - 5, z - 5) + 6 * Math.sin(Math.atan2(z - 5, x - 5) * 5);
			if (r > 46) continue;
			box(x, 94, z, x, 98, z, Blocks.DIRT);
			boolean field = x > 12 && x < 36 && z > -20 && z < 16;
			put(x, 99, z, !field ? Blocks.GRASS_BLOCK : x % 9 == 4 ? Blocks.WATER : Blocks.FARMLAND);
			if (field && x % 9 != 4) put(x, 100, z, Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7));
		}
		for (int i = 0; i < 9; i++) tree(-24 + i * 7 % 23, 100, 14 + i * 5 % 19, i % 3);
		house(-14, 99, -14, 2);
		for (int i = 0; i < 5; i++) for (int k = 0; k < 4; k++) box(-2 + i * 2, 100, 18 + k * 2, -2 + i * 2, 100, 18 + k * 2, k % 2 == 0 ? Blocks.COBBLESTONE : Blocks.DIAMOND_BLOCK);
	}

	/** A garden: its plots, some of them planted. */
	private void garden() {
		Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.MELON, Blocks.PUMPKIN};
		for (int z = -240; z < 240; z++) for (int x = -240; x < 240; x++) {
			int px = Math.floorDiv(x + 240, 96), pz = Math.floorDiv(z + 240, 96), kind = (px * 3 + pz * 5) % 7;
			put(x, 66, z, Blocks.DIRT).put(x, 69, z, kind < 4 ? Blocks.FARMLAND : Blocks.GRASS_BLOCK);
			if (kind < 4 && Math.floorMod(x, 12) != 0) put(x, 70, z, crops[kind]);
		}
		house(0, 69, 0, 0);
	}

	private static final int REACH = 13;

	private void along(MapData d, Island is) {
		int west = (int) d.west - REACH, north = (int) d.north - REACH, w = (int) d.east + REACH - west + 1, h = (int) d.south + REACH - north + 1;
		float[] far = new float[w * h], high = new float[w * h];
		java.util.Arrays.fill(far, 99);
		for (int i = 0; i < d.ways.length; i += 6) {
			float ax = d.ways[i] - west, ay = d.ways[i + 1], az = d.ways[i + 2] - north, bx = d.ways[i + 3] - west, by = d.ways[i + 4], bz = d.ways[i + 5] - north, dx = bx - ax, dz = bz - az;
			for (int z = Math.max(0, (int) Math.min(az, bz) - REACH); z < Math.min(h, Math.max(az, bz) + REACH); z++) for (int x = Math.max(0, (int) Math.min(ax, bx) - REACH); x < Math.min(w, Math.max(ax, bx) + REACH); x++) {
				float t = dx == 0 && dz == 0 ? 0 : Math.clamp(((x + 0.5f - ax) * dx + (z + 0.5f - az) * dz) / (dx * dx + dz * dz), 0, 1), away = (float) Math.hypot(x + 0.5f - ax - t * dx, z + 0.5f - az - t * dz), y = ay + t * (by - ay);
				int k = z * w + x;
				if (away >= REACH || (away < 4 && far[k] < 4 ? y < high[k] : away > far[k])) continue; // where two ways cross one sees the upper one
				far[k] = away;
				high[k] = y;
			}
		}
		boolean cave = is.mining() && is != Island.GOLD_MINE;
		Block path = is == Island.HUB || is == Island.PARK || is == Island.FARMING ? Blocks.DIRT_PATH : is == Island.CRIMSON ? Blocks.BLACKSTONE : is == Island.END ? Blocks.OBSIDIAN : is == Island.RIFT ? Blocks.PURPUR_BLOCK : Blocks.COBBLESTONE,
				top = is == Island.CRIMSON ? Blocks.NETHERRACK : is == Island.END ? Blocks.END_STONE : is == Island.RIFT ? Blocks.MYCELIUM : is == Island.GALATEA ? Blocks.MOSS_BLOCK : is == Island.SPIDER ? Blocks.COARSE_DIRT : cave ? Blocks.STONE : Blocks.GRASS_BLOCK,
				below = cave || is == Island.SPIDER ? Blocks.STONE : is == Island.CRIMSON || is == Island.END ? top : Blocks.DIRT;
		for (int z = 0, k = 0; z < h; z++) for (int x = 0; x < w; x++, k++) {
			if (far[k] >= REACH) continue;
			int wx = west + x, wz = north + z, y = Math.round(high[k]) - 1 - Math.round(Math.max(0, far[k] - 9) * 1.4f), dice = Math.floorMod(new java.util.Random(wx * 734287L ^ wz * 912931L).nextInt(), 1000);
			boolean lake = far[k] > 3.5f && Math.sin(wx / 23.0) + Math.cos(wz / 31.0) > 1.45;
			box(wx, y - 3, wz, wx, y - 1, wz, below);
			put(wx, y, wz, lake ? is == Island.CRIMSON ? Blocks.LAVA : Blocks.WATER : far[k] < 1.9f ? path : far[k] > 11 ? below : top);
			if (cave) {
				box(wx, y + 9, wz, wx, y + 11, wz, Blocks.STONE);
				if (dice < 25) box(wx, y + 1, wz, wx, y + 2, wz, dice < 12 ? Blocks.PRISMARINE : Blocks.DIAMOND_ORE);
			} else if (!lake && top == Blocks.GRASS_BLOCK && far[k] > 2) {
				if (dice < 90) put(wx, y + 1, wz, Blocks.SHORT_GRASS);
				else if (dice < 100) put(wx, y + 1, wz, dice < 95 ? Blocks.POPPY : Blocks.DANDELION);
				else if (dice < 112 && far[k] > 4.5f) tree(wx, y + 1, wz, dice % 3);
			} else if (!lake && dice < 12 && far[k] > 3) box(wx, y + 1, wz, wx, y + 2 + dice % 3, wz, is == Island.END ? Blocks.OBSIDIAN : is == Island.CRIMSON ? Blocks.MAGMA_BLOCK : Blocks.COBBLESTONE_WALL);
		}
		if (!cave) for (MapData.Mark m : d.places) { // where there is the most room beside its ways, so one stands before it
			int best = -1;
			for (int dz = -10; dz <= 10; dz += 2) for (int dx = -10; dx <= 10; dx += 2) {
				int k = ((int) m.z() + dz - north) * w + (int) m.x() + dx - west;
				if (far[k] < REACH && (best < 0 || far[k] > far[best])) best = k;
			}
			if (best >= 0 && far[best] > 5) house(west + best % w, Math.round(high[best]) - 1, north + best / w, m.name().hashCode() & 3);
		}
	}

	private void tree(int x, int y, int z, int of) {
		Block leaves = of == 0 ? Blocks.OAK_LEAVES : of == 1 ? Blocks.BIRCH_LEAVES : Blocks.DARK_OAK_LEAVES;
		box(x, y, z, x, y + 4, z, Blocks.OAK_LOG);
		for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) for (int c = 0; c < 3; c++) if (a * a + b * b <= (3 - c) * (3 - c) - 1 + (a + b & 1)) put(x + a, y + 3 + c, z + b, leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
	}

	private void house(int x, int y, int z, int of) {
		Block roof = of == 0 ? Blocks.BRICKS : of == 1 ? Blocks.DARK_OAK_PLANKS : of == 2 ? Blocks.SPRUCE_PLANKS : Blocks.STONE_BRICKS;
		box(x - 5, y, z - 4, x + 5, y, z + 4, Blocks.OAK_PLANKS);
		box(x - 5, y + 1, z - 4, x + 5, y + 4, z + 4, Blocks.OAK_PLANKS);
		for (int c = 0; c < 5; c++) box(x - 6, y + 5 + c, z - 5 + c, x + 6, y + 5 + c, z + 5 - c, roof);
	}
}
