package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 24.12.2026: what the blocks look like from straight above, out of Minecraft's own models and textures. */
class BlockTopsTest {
	private static BlockTops tops;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		tops = BlockModels.tops();
	}

	/** Red, green and blue (0..255) of a block, its tint being {@code tint}. */
	static int[] colour(BlockTops.Top t, int tint) {
		int c = BlockTops.rgb((t.r + t.tr * BlockTops.light(tint >> 16)) / t.cover, (t.g + t.tg * BlockTops.light(tint >> 8)) / t.cover, (t.b + t.tb * BlockTops.light(tint)) / t.cover);
		return new int[] {c >> 16 & 255, c >> 8 & 255, c & 255};
	}

	private static BlockTops.Top of(Block b) {
		return tops.of(b.defaultBlockState());
	}

	@Test
	void grassIsGreenAndItsSideIsNotSeen() {
		BlockTops.Top grass = of(Blocks.GRASS_BLOCK);
		assertTrue(grass.solid());
		assertNotNull(grass.tint, "in the colour of its biome");
		int[] c = colour(grass, 0x91BD59);
		assertTrue(c[1] > c[0] + 20 && c[0] > c[2], c[0] + " " + c[1] + " " + c[2]);
		assertEquals(0, grass.r, 1e-6, "nothing of the brown side");
	}

	@Test
	void everyBlockHasItsOwnColour() {
		Object[][] all = {{Blocks.CONCRETE.red(), 142, 33, 33}, {Blocks.CONCRETE.white(), 207, 213, 214}, {Blocks.CONCRETE.black(), 8, 10, 15}, {Blocks.GOLD_BLOCK, 246, 208, 61}, {Blocks.STONE, 126, 126, 126}, {Blocks.LAVA, 217, 111, 34}};
		for (Object[] o : all) {
			BlockTops.Top t = of((Block) o[0]);
			assertTrue(t.solid(), o[0].toString());
			int[] c = colour(t, 0);
			for (int i = 0; i < 3; i++) assertEquals((int) o[i + 1], c[i], 9, o[0] + ": " + c[0] + " " + c[1] + " " + c[2]);
		}
	}

	/** One looks down on it: the top of a log, of a furnace and of a farm's wheat, not their sides. */
	@Test
	void itIsTheTopThatCounts() {
		int[] log = colour(of(Blocks.OAK_LOG), 0), bark = colour(tops.of(Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X)), 0);
		assertTrue(log[0] > bark[0] + 25, "the rings are lighter than the bark: " + log[0] + " " + bark[0]);
	}

	/** Glass lets through what is below it, leaves some of it; a fence and a flower are small and yet to be seen. */
	@Test
	void whatIsBelowShinesThrough() {
		assertTrue(of(Blocks.GLASS).cover < 0.5f);
		assertTrue(of(Blocks.OAK_LEAVES).leaves && of(Blocks.OAK_LEAVES).cover > 0.5f && !of(Blocks.OAK_LEAVES).solid());
		for (Block b : new Block[] {Blocks.OAK_FENCE, Blocks.POPPY, Blocks.SHORT_GRASS, Blocks.CHEST, Blocks.OAK_SIGN, Blocks.COBBLESTONE_WALL, Blocks.BED.white(), Blocks.ENCHANTING_TABLE}) {
			BlockTops.Top t = of(b);
			assertTrue(t.cover > 0.15f, b + " is to be seen: " + t.cover);
		}
		assertTrue(of(Blocks.AIR).nothing() && of(Blocks.BARRIER).nothing(), "and nothing is nothing");
		assertTrue(of(Blocks.WATER).water && of(Blocks.WATER).nothing() == false);
		int[] water = colour(tops.water(), 0x3F76E4);
		assertTrue(water[2] > water[1] + 40 && water[1] > water[0], "water is blue");
		assertTrue(tops.water().cover > 0.6f && tops.water().cover < 0.95f, "and one sees that it has a bottom");
		assertTrue(tops.of(Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM).setValue(SlabBlock.WATERLOGGED, true)).water);
		assertTrue(tops.of(Blocks.OAK_SLAB.defaultBlockState()).solid(), "a slab covers its block");
	}

	/** Every block of the game, in every state: none of them makes trouble, and a colour is a colour. */
	@Test
	void everyStateHasALook() {
		List<String> hidden = new ArrayList<>();
		int states = 0;
		for (BlockState s : Block.BLOCK_STATE_REGISTRY) {
			BlockTops.Top t = tops.of(s);
			states++;
			assertTrue(t.cover >= 0 && t.cover <= 1.0001f, s + ": " + t.cover);
			for (float part : new float[] {t.r, t.g, t.b, t.tr, t.tg, t.tb}) assertTrue(part >= 0 && part <= t.cover + 0.001f, s + ": " + part);
			if (t.solid()) assertTrue(t.r + t.g + t.b + t.tr + t.tg + t.tb > 0, s + " is not a hole");
			if (t.nothing() && s.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO)) hidden.add(s.toString());
		}
		assertTrue(states > 20_000, states + " states");
		assertTrue(hidden.stream().allMatch(s -> s.contains("barrier") || s.contains("light")), "a whole block one does not see: " + hidden);
		assertSame(of(Blocks.STONE), of(Blocks.STONE), "looked at once");
		assertNull(of(Blocks.STONE).tint);
	}
}
