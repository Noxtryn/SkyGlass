package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 15.12.2026: a visit to a mineshaft - the bonus, the corpses of the tab list and the order of the way. */
class ShaftRunTest {
	@Test
	void theBonusIsWhatTheGameSaid() {
		String bye = "BYE! You got a +1,600 Glacite Powder and +500 HOTM Exp bonus for leaving a Mineshaft before you died!";
		assertEquals(1600, ShaftRun.bonusOf(bye));
		assertEquals(1600, ShaftRun.bonus(1, 0, 10));
		assertEquals(2340, ShaftRun.bonus(1, 2, 34));
		assertEquals(-1, ShaftRun.bonusOf("BYE! See you"));
	}

	@Test
	void corpsesStillClosed() {
		assertEquals(Set.of("UMBER"), ShaftRun.openIn(List.of("Lapis: LOOTED", " Umber: NOT LOOTED", "Umber: LOOTED")));
		assertEquals(Set.of(), ShaftRun.openIn(List.of("Lapis: LOOTED", "Tungsten: LOOTED")));
		assertNull(ShaftRun.openIn(List.of()), "no line: nothing is known");
	}

	@Test
	void theShortestRound() {
		Vec3 door = new Vec3(0, 0, 0);
		// the nearest one lies on the way back: the far ones come first
		List<Vec3> at = List.of(new Vec3(-12, 0, 0), new Vec3(20, 0, 0), new Vec3(40, 0, 0));
		assertEquals(1, ShaftRun.first(new Vec3(5, 0, 0), at, new Vec3(-30, 0, 0)));
		assertEquals(0, ShaftRun.first(door, List.of(new Vec3(3, 0, 0)), door));
		assertEquals(-1, ShaftRun.first(door, List.of(), door));
		assertEquals(0, ShaftRun.first(door, List.of(new Vec3(3, 0, 0), new Vec3(9, 0, 0)), null));
	}

	@Test
	void times() {
		assertEquals("1:16", ShaftRun.time(76_400));
		assertEquals("0:05", ShaftRun.time(5_000));
	}
}
