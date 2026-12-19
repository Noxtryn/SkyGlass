package dev.skyglass.rift;

import static org.junit.jupiter.api.Assertions.*;
import static dev.skyglass.rift.RiftLogic.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class RiftLogicTest {
	@Test void clocks() {
		assertEquals(754, seconds("Time Left: 12m 34s"));
		assertEquals(60, seconds("Rift Time: 1:00"));
		assertEquals(9, seconds("Time Left: 9s"));
		assertEquals(180, seconds("Time Left: 3m"));
		assertEquals(-1, seconds("Time Left: 2:99"));
		assertEquals(-1, seconds("Time Left: "));
		assertEquals("1:05", clock(65));
	}
	@Test void adjustments() {
		var v = new Visit();
		v.sample(90, -1, 0); v.sample(89, -1, 1000);
		v.sample(98, -1, 2000); v.sample(92, -1, 3000);
		assertEquals(10, v.bonus);
		assertEquals(5, v.lost);
		assertEquals(98, v.peak);
		v.sample(10, -1, 15000);
		assertEquals(5, v.lost);
	}
	@Test void balance() {
		var v = new Visit();
		v.sample(50, 900, 0); v.sample(45, 1000, 5000);
		v.sample(40, -1, 10000); v.sample(35, 930, 15000);
		assertEquals(100, v.earned);
		assertEquals(70, v.spent);
		assertTrue(Double.isNaN(v.rate(14999)));
		assertEquals(24000, v.rate(15000));
	}
	@Test void transfer() {
		assertTrue(transferable("Rift-Transferable"));
		assertFalse(transferable("Not Rift-Transferable"));
		assertFalse(transferable("Non-Rift-Transferable"));
	}
	@Test void guideBadges() {
		assertEquals("!", guide(List.of("✖ Not completed yet!")));
		assertEquals("GET", guide(List.of("Click to claim!")));
		assertEquals("2", guide(List.of("Objectives: 6/8")));
		assertEquals("", guide(List.of("Damage: 6/8")));
	}
	@Test void hackingRows() {
		assertEquals(-1, hackTarget(8)); assertEquals(2, hackTarget(11));
		assertEquals(6, hackTarget(51)); assertEquals(-1, hackTarget(54));
		assertEquals("BLUE", terminal("You've set the color of this terminal to BLUE!"));
		assertEquals("", terminal("Steve: You've set the color of this terminal to BLUE!"));
	}
	@Test void catches() {
		assertEquals(0, vermin("You vacuumed a Silverfish!"));
		assertEquals(1, vermin("You vacuumed a Spider!"));
		assertEquals(2, vermin("You vacuumed a Fly!"));
		assertEquals(-1, vermin("Party > Steve: You vacuumed a Fly!"));
	}
	@Test void cruxProgress() {
		assertEquals("Shy 88/100", crux("  3 Shy: 88/100 kills"));
		assertEquals("Volt MAXED", crux(" IV Volt: MAXED"));
		assertEquals("", crux("XP: 1/5"));
		assertEquals(Warning.SHY, warning("Look away!", false, true));
	}
	@Test void danceRoom() {
		assertEquals("Move", dance(0)); assertEquals("Sneak", dance(5));
		assertEquals("Sneak + Jump", dance(13)); assertEquals("Punch", dance(48));
		assertEquals("", dance(49)); assertEquals(1, beat("block.note_block.bass", .6984f, 1));
		assertEquals(0, beat("block.note_block.bass", 1, 1));
		assertEquals(-1, beat("entity.player.burp", 1, .8f));
	}
	@Test void skullIdentification() {
		var larva = RiftHeads.texture("4ceb0ed8fc2272b3d3d820676d52a38e7b2e8da8c687a233e0dabaa16c0e96df");
		assertEquals(RiftHeads.RIFT_LARVA, larva);
		assertEquals(-1, larva.color(false, true, true, true));
		assertTrue(larva.color(true, false, false, false) >= 0);
		assertEquals(-1, RiftHeads.texture("other").color(true, true, true, true));
	}
	@Test void targets() {
		assertEquals(-1, target("Blobbercyst 10❤", false, true, true));
		assertTrue(target("Blobbercyst 10❤", true, false, false) >= 0);
		assertEquals(-1, target("Volt", true, true, true));
		assertTrue(target("Volt 20❤", false, true, false) >= 0);
	}
	@Test void vampireFight() {
		assertNull(warning("TWINCLAWS", false, true));
		assertEquals(Warning.CLAWS, warning("TWINCLAWS 1.2s", true, false));
		assertEquals(Warning.MANIA, warning("MANIA", true, false));
		assertEquals(Warning.STAKE, warning("Riftstalker Bloodfiend ҉", true, false));
		assertEquals(Warning.SPRING, warning("Killer Spring", true, false));
		assertEquals(Warning.ICHOR, warning("Blood Ichor", true, false));
	}
}
