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
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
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
}
