package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 26.12.2026: the maps have the mobs of a Glacite Mineshaft on them, and there is none in a dungeon. */
class MapMobsTest {
	/** A world that has only these in it. */
	private static class World extends ClientLevel {
		private List<Entity> there;

		private World() {
			// never called: see Easel#bare
			super(null, null, null, null, 0, 0, null, false, 0, 0); // #mc<26.4
			//#mc26.4 super(null, null, null, null, 0, 0, null, 0);
		}

		@Override
		public Iterable<Entity> entitiesForRendering() {
			return there;
		}
	}

	private static class Beast extends LivingEntity {
		private boolean dead, hidden;

		private Beast() {
			super(null, null); // never called
		}

		@Override
		public HumanoidArm getMainArm() {
			return HumanoidArm.RIGHT;
		}

		@Override
		public float getHealth() {
			return dead ? 0 : 20;
		}

		@Override
		public boolean isAlive() {
			return !dead;
		}

		@Override
		public boolean isDeadOrDying() {
			return dead;
		}

		@Override
		public boolean isInvisible() {
			return hidden;
		}
	}

	private Minecraft mc;
	private World world;
	private boolean on;
	private int range;

	@BeforeEach
	void play() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		Easel.of(320, 180);
		mc = Minecraft.getInstance();
		on = GlassConfig.get().miniMapMobs;
		range = GlassConfig.get().espRange;
		GlassConfig.get().miniMapMobs = true;
		GlassConfig.get().espRange = 64;
		Easel.player(100, 60, 200, 0);
		arrive();
		MapMobs.forget();
	}

	@AfterEach
	void leave() throws Exception {
		MapMobs.forget();
		MapHere.arrived(Island.UNKNOWN, null, null);
		mc.level = null;
		Easel.leave();
		GlassConfig.get().miniMapMobs = on;
		GlassConfig.get().espRange = range;
	}

	private void arrive() {
		world = Easel.bare(World.class);
		world.there = new ArrayList<>();
		mc.level = world;
	}

	private <T extends Entity> T put(Class<T> what, double x, double y, double z) {
		T e = Easel.bare(what);
		Easel.set(Entity.class, e, "position", new Vec3(x, y, z));
		e.xo = x - 1;
		e.yo = y;
		e.zo = z;
		world.there.add(e);
		return e;
	}

	@Test
	void theMobsAroundYouAndNothingElse() {
		put(Beast.class, 110, 60, 205);
		put(ArmorStand.class, 111, 60, 205);
		put(Beast.class, 120, 60, 205).hidden = true;
		put(Beast.class, 130, 60, 205).dead = true;
		put(Beast.class, 100 + 70, 60, 200); // farther than one wants to see
		world.there.add(mc.player);
		MapMobs.look(mc, Island.MINESHAFT);
		assertArrayEquals(new float[] {110, 60, 205}, MapMobs.spots(1));
		assertArrayEquals(new float[] {109.25f, 60, 205}, MapMobs.spots(0.25f), "between two ticks it walks on");
	}

	@Test
	void aMobThatDiesIsGoneAtOnce() {
		Beast one = put(Beast.class, 110, 60, 205);
		put(Beast.class, 90, 55, 190);
		MapMobs.look(mc, Island.MINESHAFT);
		assertEquals(6, MapMobs.spots(1).length);
		one.dead = true;
		assertArrayEquals(new float[] {90, 55, 190}, MapMobs.spots(1));
	}

	@Test
	void onlyInAMineshaftAndOnlyWhenOneWantsThem() {
		put(Beast.class, 110, 60, 205);
		for (Island is : Island.values()) {
			MapMobs.forget();
			MapMobs.look(mc, is);
			assertEquals(is == Island.MINESHAFT ? 3 : 0, MapMobs.spots(1).length, is.name());
		}
		GlassConfig.get().miniMapMobs = false;
		MapMobs.forget();
		MapMobs.look(mc, Island.MINESHAFT);
		assertEquals(0, MapMobs.spots(1).length);
	}

	@Test
	void everyMineshaftHasAMapOfItsOwnAroundWhereYouCameIn() {
		MapData one = MapHere.map(Island.MINESHAFT, new Vec3(100.5, 60, 200.5));
		assertNotNull(one);
		assertEquals(100, (one.west + one.east) / 2);
		assertEquals(200, (one.north + one.south) / 2);
		assertTrue(one.low < 60 && one.high > 60);
		assertSame(one, MapHere.map(Island.MINESHAFT, new Vec3(150, 40, 230)), "it stays while you walk");
		arrive(); // led from one into the next
		MapData two = MapHere.map(Island.MINESHAFT, new Vec3(-30, 80, 12));
		assertNotSame(one, two);
		assertEquals(-30, (two.west + two.east) / 2);
	}

	@Test
	void noMapInADungeon() {
		assertNotNull(MapHere.map(Island.MINESHAFT, new Vec3(0, 60, 0)));
		for (Island is : new Island[] {Island.CATACOMBS, Island.KUUDRA}) {
			assertNull(MapHere.map(is, new Vec3(0, 70, 0)), is.name());
			assertFalse(MapHere.coming(), "and none is on its way");
		}
	}
}
