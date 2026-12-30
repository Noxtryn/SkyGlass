package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.mining.TunnelOres;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 7.12.2026: a player walks the ways of {@code /sg goto} through the Glacite Tunnels without the game - straight to each point the navigator
 * gets, as if the walls were not there. Shown is that a way comes to its end, goes on from where you are when you leave it, and that the next
 * place is another one.
 */
class WalkTest {
	private static final Vec3 WARP = new Vec3(0.5, 129, 200.5);
	private Minecraft mc;
	private LocalPlayer player;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@BeforeEach
	void aPlayerAtTheBaseCamp() throws Exception {
		Easel.of(16, 16);
		mc = Minecraft.getInstance();
		player = Easel.bare(LocalPlayer.class);
		Easel.set(Minecraft.class, mc, "player", player);
		at(WARP);
		on("Dwarven Mines");
		freshLobby();
	}

	/** Nothing was mined yet, as after a warp into another lobby. */
	private static void freshLobby() throws Exception {
		Field been = TunnelOres.class.getDeclaredField("BEEN");
		been.setAccessible(true);
		((java.util.Map<?, ?>) been.get(null)).clear();
	}

	@AfterEach
	void leave() throws Exception {
		TunnelOres.stop();
		Navigator.stop();
		on("");
		Easel.leave();
	}

	private void at(Vec3 p) {
		Easel.set(Entity.class, player, "position", p);
	}

	/** What the Hypixel Mod API says: the island you are on. */
	private static void on(String island) throws Exception {
		Method m = Class.forName("dev.skyglass.board.ModApi").getDeclaredMethod("location", String.class, String.class, String.class, String.class);
		m.setAccessible(true);
		m.invoke(null, "mini7F", "SKYBLOCK", "", island);
	}

	private void tick(Class<?> c) throws Exception {
		Method m = c.getDeclaredMethod("tick", Minecraft.class);
		m.setAccessible(true);
		m.invoke(null, mc);
	}

	/** One tick: a step towards the navigator's point, and what SkyGlass does with it. The navigator itself needs a world: there ends the way here. */
	private void step(double speed) throws Exception {
		Navigator.Target t = Navigator.target();
		if (t != null) {
			Vec3 me = player.position(), to = t.pos().subtract(me);
			at(to.length() <= speed ? t.pos() : me.add(to.normalize().scale(speed)));
			if (!t.keep() && player.position().distanceTo(t.pos()) <= t.reach() + 0.5) Navigator.stop();
		}
		tick(IslandGraph.class);
		tick(TunnelOres.class);
	}

	/** Walks until the way ends; how many blocks that were. */
	private double walk(double speed) throws Exception {
		double walked = 0;
		for (int i = 0; i < 20_000; i++) {
			if (Navigator.target() == null) return walked;
			Vec3 before = player.position();
			step(speed);
			walked += before.distanceTo(player.position());
		}
		throw new AssertionError("the way to " + Navigator.target() + " has no end, at " + player.position());
	}

	@Test
	void everyOreIsReached() throws Exception {
		for (String ore : TunnelOres.names()) {
			at(WARP);
			freshLobby();
			String said = TunnelOres.go(ore).getString();
			assertTrue(said.contains("blocks") && TunnelOres.leading(), said);
			IslandGraph.Walk nearest = IslandGraph.tunnelWalks(ore.equals("titanium") ? "mithril" : ore, WARP).get(0);
			double walked = walk(0.6);
			assertTrue(player.position().distanceTo(nearest.to()) < 5, ore + " ends at " + player.position() + ", not at " + nearest.to());
			assertTrue(walked <= nearest.blocks() * 1.05 + 5, ore + ": " + walked + " blocks for a way of " + nearest.blocks());
			assertFalse(TunnelOres.leading());
			TunnelOres.stop();
		}
	}

	@Test
	void onceThereTheNextPlaceIsAnotherOne() throws Exception {
		TunnelOres.go("topaz");
		walk(1.0);
		Vec3 first = player.position();
		TunnelOres.go("topaz");
		assertTrue(TunnelOres.leading());
		walk(1.0);
		assertTrue(player.position().distanceTo(first) > 60, "the other Topaz, not the one just mined");
		TunnelOres.go("topaz"); // both were mined: back to the first
		walk(1.0);
		assertTrue(player.position().distanceTo(first) < 8, player.position() + " / " + first);
	}

	@Test
	void whoLeavesTheWayGetsANewOneFromThere() throws Exception {
		TunnelOres.go("onyx");
		Vec3 goal = IslandGraph.tunnelWalks("onyx", WARP).get(0).to();
		for (int i = 0; i < 60; i++) step(0.6);
		at(new Vec3(-101.5, 149, 299.5)); // far in the west of the upper tunnels
		Field planned = IslandGraph.class.getDeclaredField("planned");
		planned.setAccessible(true);
		planned.setLong(null, 0); // two seconds later
		for (int i = 0; i < 5; i++) step(0);
		assertTrue(Navigator.target().pos().distanceTo(player.position()) < 25, "the next point is beside you again: " + Navigator.target());
		walk(0.6);
		assertTrue(player.position().distanceTo(goal) < 5, "and it still ends at the Onyx it was for");
	}

	@Test
	void fromElsewhereItStartsAtTheBaseCamp() throws Exception {
		on("Hub");
		at(new Vec3(-2.5, 70, -69.5));
		String said = TunnelOres.go("jade").getString();
		assertTrue(said.contains("Warp to the Base Camp"), said);
		for (int i = 0; i < 40; i++) step(0);
		assertNull(Navigator.target(), "nothing is shown in the Hub");
		on("Dwarven Mines");
		at(WARP);
		for (int i = 0; i < 12; i++) step(0);
		assertNotNull(Navigator.target(), "you are there: the way");
		assertEquals("Jade", Navigator.target().name());
		TunnelOres.stop();
		Navigator.stop();
		// stopped while it waits: it stays quiet
		on("Hub");
		at(new Vec3(-2.5, 70, -69.5));
		TunnelOres.go("jade");
		TunnelOres.stop();
		on("Dwarven Mines");
		at(WARP);
		for (int i = 0; i < 40; i++) step(0);
		assertNull(Navigator.target());
	}

	// ------------------------------------------------------------------------------------------------ what no list has a place for (27.12.2026)

	/** Air with a few blocks in it. */
	private static class World extends ClientLevel {
		private static final Strategy<BlockState> STRATEGY = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
		private static final BlockState AIR = Blocks.AIR.defaultBlockState();
		private Map<BlockPos, BlockState> blocks;

		private World() {
			// never called: see Easel#bare
			super(null, null, null, null, 0, 0, null, false, 0, 0); // #mc<26.4
			//#mc26.4 super(null, null, null, null, 0, 0, null, 0);
		}

		@Override
		public int getMinY() {
			return -64;
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public BlockState getBlockState(BlockPos p) {
			return blocks.getOrDefault(p, AIR);
		}

		@Override
		public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean load) {
			LevelChunkSection[] parts = new LevelChunkSection[24];
			for (int i = 0; i < parts.length; i++) {
				PalettedContainer<BlockState> c = new PalettedContainer<>(AIR, STRATEGY);
				boolean any = false;
				for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
					BlockPos p = e.getKey();
					if (p.getX() >> 4 != x || p.getZ() >> 4 != z || p.getY() + 64 >> 4 != i) continue;
					c.getAndSetUnchecked(p.getX() & 15, p.getY() & 15, p.getZ() & 15, e.getValue());
					any = true;
				}
				parts[i] = any ? new LevelChunkSection(c, null) : null;
			}
			LevelChunk out = Easel.bare(LevelChunk.class);
			Easel.set(ChunkAccess.class, out, "sections", parts);
			return out;
		}

		/** A small vein: a cube of the glass. */
		private void vein(int x, int y, int z, Block glass) {
			for (BlockPos p : BlockPos.betweenClosed(x, y, z, x + 2, y + 2, z + 2)) blocks.put(p.immutable(), glass.defaultBlockState());
		}
	}

	private World world() {
		World w = Easel.bare(World.class);
		w.blocks = new HashMap<>();
		mc.level = w;
		return w;
	}

	/** Jasper's glass; asked for only once the game's blocks are there. */
	private static Block jasper() {
		return Blocks.STAINED_GLASS.magenta();
	}

	@Test
	void jasperIsFoundByItsBlocks() throws Exception {
		World w = world();
		w.vein(-100, 134, 398, jasper()); // beside a path of the tunnels
		w.vein(2, 129, 210, jasper()); // before them: decoration of the Base Camp
		String said = TunnelOres.go("jasper").getString();
		assertTrue(said.startsWith("Showing the way to Jasper, ") && said.endsWith(" blocks. /sg goto stop ends it."), said);
		assertTrue(TunnelOres.leading());
		walk(0.6);
		assertTrue(player.position().distanceTo(new Vec3(-99, 135, 399)) < 6, "at the vein: " + player.position());
	}

	@Test
	void withNoneInSightItIsLookedForWhileYouWalk() throws Exception {
		World w = world();
		w.vein(2, 129, 210, jasper());
		w.vein(-100, 134, 398, Blocks.STAINED_GLASS.purple()); // that is Amethyst
		String said = TunnelOres.go("jasper").getString();
		assertTrue(said.startsWith("No Jasper in sight."), said);
		for (int i = 0; i < 100; i++) step(0);
		assertNull(Navigator.target());
		w.vein(70, 121, 344, jasper()); // it is loaded now
		for (int i = 0; i < 49; i++) step(0);
		assertNotNull(Navigator.target(), "the way starts by itself");
		assertEquals("Jasper", Navigator.target().name());
		walk(0.6);
		assertTrue(player.position().distanceTo(new Vec3(71, 122, 345)) < 6, "at the vein: " + player.position());
		for (int i = 0; i < 100; i++) step(0);
		assertNull(Navigator.target(), "there: it does not start again");
	}

	@Test
	void aSearchEndsWithTheNextWish() throws Exception {
		World w = world();
		TunnelOres.go("jasper");
		TunnelOres.stop(); // /sg goto stop
		w.vein(70, 121, 344, jasper());
		for (int i = 0; i < 100; i++) step(0);
		assertNull(Navigator.target());
		w.blocks.clear();
		TunnelOres.go("jasper");
		TunnelOres.go("topaz");
		w.vein(70, 121, 344, jasper());
		for (int i = 0; i < 100; i++) step(0);
		assertEquals("Topaz", Navigator.target().name());
		w.blocks.clear();
		TunnelOres.go("jasper");
		assertNull(Navigator.target(), "none in sight: the way to what was asked for before is over");
		assertFalse(TunnelOres.leading());
	}

	@Test
	void onceMoreLeadsToTheNextVein() throws Exception {
		World w = world();
		w.vein(-100, 134, 398, jasper());
		w.vein(70, 121, 344, jasper());
		String said = TunnelOres.go("jasper").getString();
		assertTrue(said.contains("Once more for the next of 2 places"), said);
		walk(1.0);
		Vec3 first = player.position();
		TunnelOres.go("jasper");
		walk(1.0);
		assertTrue(player.position().distanceTo(first) > 100, "the other vein");
	}

	@Test
	void inAMineshaftEveryGemstoneIsLookedFor() throws Exception {
		on("Mineshaft");
		at(new Vec3(0.5, 60, 0.5));
		World w = world();
		String said = TunnelOres.go("jade").getString();
		assertTrue(said.contains("Warp to the Base Camp"), "none here: in the tunnels there is some - " + said);
		w.vein(30, 60, 20, Blocks.STAINED_GLASS.lime());
		said = TunnelOres.go("jade").getString();
		assertTrue(said.startsWith("Showing the way to Jade, 3"), said);
		assertTrue(Navigator.target().pos().distanceTo(new Vec3(31, 61, 21)) < 3, Navigator.target().toString());
		w.vein(-20, 60, -20, Blocks.STAINED_GLASS_PANE.white());
		said = TunnelOres.go("opal").getString();
		assertTrue(said.startsWith("Showing the way to Opal, 2"), said);
	}

	@Test
	void fromElsewhereItIsSaidWhereJasperIsForSure() throws Exception {
		on("Hub");
		at(new Vec3(-2.5, 70, -69.5));
		World w = world();
		w.vein(0, 70, -60, jasper());
		TunnelOres.go("jade");
		assertTrue(TunnelOres.waits(), "it starts after the warp to the Base Camp");
		String said = TunnelOres.go("jasper").getString();
		assertTrue(said.startsWith("Jasper is in Jasper mineshafts and in the Crystal Hollows' Fairy Grotto."), said);
		assertFalse(TunnelOres.waits());
		for (int i = 0; i < 100; i++) step(0);
		assertNull(Navigator.target());
	}

	@Test
	void inTheHollowsNotTheGlassOfTheNucleus() throws Exception {
		on("Crystal Hollows");
		at(new Vec3(480.5, 110, 480.5));
		World w = world();
		w.vein(513, 110, 513, jasper());
		assertTrue(TunnelOres.go("jasper").getString().startsWith("No Jasper in sight."));
		w.vein(420, 110, 440, jasper());
		String said = TunnelOres.go("jasper").getString();
		assertTrue(said.startsWith("Showing the way to Jasper, "), said);
	}
}
