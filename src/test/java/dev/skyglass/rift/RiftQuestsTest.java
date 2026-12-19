package dev.skyglass.rift;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RiftQuestsTest {
	@Test void dataIsComplete() {
		assertEquals(52, RiftQuests.RACE.size());
		assertEquals(14, RiftQuests.SPOTS.size());
		assertEquals(RiftQuests.BUTTONS, RiftQuests.SPOTS.stream().mapToInt(s -> s.buttons().size()).sum());
		assertEquals(5, RiftQuests.SPOTS.stream().map(RiftQuests.Spot::house).distinct().count());
	}

	@Test void raceMessages() {
		assertEquals(0, RiftQuests.raceEvent("RIFT RACING Race started! Good luck!"));
		assertEquals(1, RiftQuests.raceEvent("RIFT RACING Race finished in 01:12.345! Personal best!"));
		assertEquals(2, RiftQuests.raceEvent("RIFT RACING Race cancelled! You left the track."));
		assertEquals(-1, RiftQuests.raceEvent("Player: RIFT RACING Race started! Good luck!"));
	}

	@Test void raceSkipsPassedPoints() {
		var route = List.of(new Vec3(0, 0, 0), new Vec3(5, 0, 0), new Vec3(10, 0, 0), new Vec3(15, 0, 0));
		assertEquals(0, RiftQuests.advance(route, 0, new Vec3(-4, 0, 0)));
		assertEquals(1, RiftQuests.advance(route, 0, new Vec3(.5, 0, 0)));
		assertEquals(3, RiftQuests.advance(route, 1, new Vec3(10, 0, 1)));
		assertEquals(4, RiftQuests.advance(route, 3, new Vec3(15, 1, 0)));
	}

	@Test void buttonCounts() {
		assertEquals(12, RiftQuests.buttonCount("You have hit 12/56 of the wooden buttons!"));
		assertEquals(56, RiftQuests.buttonCount("You've hit all 56 wooden buttons!"));
		assertEquals(-1, RiftQuests.buttonCount("You have hit 12/56 of the wooden buttons"));
	}

	@Test void clock() {
		assertEquals("1:02:03", RiftQuests.clock(3_723_000));
		assertEquals("0:09", RiftQuests.clock(9_500));
		assertEquals("0:00", RiftQuests.clock(-5));
	}

	@Test void killZoneAndPunchcard() {
		assertEquals(3, RiftQuests.killLevel("⚠ Get back in the arena or you will DIE!!! ⚠"));
		assertEquals(0, RiftQuests.killLevel("Get back in the arena"));
		assertEquals("Steve", RiftQuests.punchedName("PUNCHCARD! You punched [MVP+] Steve and both regained +25ф Rift Time!"));
		assertEquals("Alex", RiftQuests.punchedName("PUNCHCARD! You punched Alex and both regained +25ф Rift Time!"));
		assertEquals("", RiftQuests.punchedName("AWKWARD! This player has already been punched by you... somehow!"));
	}
}
