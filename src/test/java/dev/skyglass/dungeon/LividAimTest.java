package dev.skyglass.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.skyglass.dungeon.LividAim.Body;
import dev.skyglass.dungeon.LividFight.Trait;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** You stand at 0 0 0 and look south (+z, yaw 0): west (-x) is to your right. */
class LividAimTest {
	private static final Vec3 EYE = new Vec3(0, 1.62, 0), SOUTH = new Vec3(0, 0, 1);
	private static final BiPredicate<Vec3, Vec3> OPEN = (a, b) -> true;

	private static Body body(Trait t, double x, double z, double dx) {
		return new Body(t, new AABB(x - 0.3, 0, z - 0.3, x + 0.3, 1.8, z + 0.3), new Vec3(dx, 0, 0));
	}

	@Test
	void anArrowMeetsWhoStandsFirst() {
		Body real = body(Trait.FROG, 0, 15, 0), shadow = body(Trait.HOCKEY, 0, 9, 0);
		assertSame(shadow, LividAim.arrow(EYE, SOUTH, List.of(real, shadow), 0, OPEN));
		assertSame(real, LividAim.arrow(EYE, SOUTH, List.of(real), 0, OPEN));
		assertNull(LividAim.arrow(EYE, SOUTH, List.of(body(Trait.FROG, 4, 15, 0)), 0, OPEN));
	}

	@Test
	void anArrowTakesItsTime() {
		// 15 blocks are five ticks: who is in the line now is out of it then, and who runs into it is hit
		Body away = body(Trait.HOCKEY, 0, 15, 0.3), into = body(Trait.SMILE, -1.5, 15, 0.3);
		assertNull(LividAim.arrow(EYE, SOUTH, List.of(away), 0, OPEN));
		assertSame(into, LividAim.arrow(EYE, SOUTH, List.of(into), 0, OPEN));
		assertNull(LividAim.arrow(EYE, SOUTH, List.of(into), 8, OPEN)); // with a slow connection they are gone again
	}

	@Test
	void aBlockStopsAnArrow() {
		Body behind = body(Trait.HOCKEY, 0, 15, 0);
		assertNull(LividAim.arrow(EYE, SOUTH, List.of(behind), 0, (a, b) -> b.z < 10));
		Body before = body(Trait.HOCKEY, 0, 10.5, 0); // in the same tick as the wall, but in front of it
		assertSame(before, LividAim.arrow(EYE, SOUTH, List.of(before), 0, (a, b) -> b.z < 11.2));
	}

	@Test
	void whatHelpsWhenAShadowIsInTheWay() {
		Body shadow = body(Trait.HOCKEY, 0, 6, 0);
		Body left = body(Trait.FROG, 8, 8, 0), right = body(Trait.FROG, -8, 8, 0), behind = body(Trait.FROG, 0, 12, 0);
		assertEquals(new LividAim.Way(LividAim.LEFT, false), LividAim.way(EYE, 0, left, List.of(shadow, left), 0));
		assertEquals(new LividAim.Way(LividAim.RIGHT, false), LividAim.way(EYE, 0, right, List.of(shadow, right), 0));
		Body beside = body(Trait.SMILE, 0.7, 6, 0); // the shadows cover the middle and what is left of it
		assertEquals(new LividAim.Way(LividAim.RIGHT, true), LividAim.way(EYE, 0, behind, List.of(shadow, beside, behind), 0));
		Body north = body(Trait.FROG, 0, -12, 0); // the same two, seen from the other side: you look north, so they cover what is right of the middle
		assertEquals(new LividAim.Way(LividAim.LEFT, true), LividAim.way(EYE, 180, north, List.of(body(Trait.HOCKEY, 0, -6, 0), body(Trait.SMILE, 0.7, -6, 0), north), 0));
		List<Body> wall = new ArrayList<>(List.of(behind));
		for (double x = -3; x <= 3; x += 0.5) wall.add(body(Trait.HOCKEY, x, 6, 0));
		assertNull(LividAim.way(EYE, 0, behind, wall, 0)); // nothing helps
	}

	@Test
	void theArrowStandsOnItsSide() {
		assertEquals("\u25c4 DODGE", LividAim.with("DODGE", LividAim.LEFT));
		assertEquals("DODGE \u25ba", LividAim.with("DODGE", LividAim.RIGHT));
		assertEquals("DODGE \u25bc", LividAim.with("DODGE", LividAim.BACK));
	}

	@Test
	void outOfASkullsLine() {
		Vec3 me = new Vec3(0, 0.9, 0);
		assertEquals(LividAim.RIGHT, LividAim.dodge(me, 0, new Vec3(0, 0.9, 20), new Vec3(0, 0.9, -20))); // straight at you
		assertEquals(LividAim.LEFT, LividAim.dodge(me, 0, new Vec3(-1, 0.9, 20), new Vec3(-1, 0.9, -20))); // it passes on your right
		assertEquals(LividAim.RIGHT, LividAim.dodge(me, 0, new Vec3(1, 0.9, 20), new Vec3(1, 0.9, -20)));
		assertEquals(LividAim.BACK, LividAim.dodge(me, 0, new Vec3(0, 12, 14), new Vec3(0, 0, 2))); // it comes down in front of you
		assertNull(LividAim.dodge(me, 0, new Vec3(5, 0.9, 20), new Vec3(5, 0.9, -20))); // far enough
		assertNull(LividAim.dodge(me, 0, new Vec3(0, 0.9, -5), new Vec3(0, 0.9, -20))); // past you
		assertNull(LividAim.dodge(me, 0, new Vec3(0, 0.9, 20), new Vec3(0, 0.9, 8))); // a wall stops it
	}

	@Test
	void whereSomethingIsSeenFromYou() {
		assertEquals(0, LividAim.bearing(new Vec3(0, 0, 5), 0), 0.01);
		assertEquals(90, LividAim.bearing(new Vec3(-5, 0, 0), 0), 0.01);
		assertEquals(-90, LividAim.bearing(new Vec3(5, 0, 0), 0), 0.01);
		assertEquals(180, Math.abs(LividAim.bearing(new Vec3(0, 0, -5), 0)), 0.01);
		assertEquals(90, LividAim.bearing(new Vec3(0, 0, 5), -90), 0.01); // you look east: south is to your right
		assertEquals(LividAim.AHEAD, LividAim.arrow(new Vec3(0, 0, 5), 0));
		assertEquals(LividAim.BACK, LividAim.arrow(new Vec3(1, 0, -5), 0));
		assertEquals(LividAim.LEFT, LividAim.arrow(new Vec3(5, 0, 1), 0));
	}
}
