package dev.skyglass.roles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.roles.Crowd.Part;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 23.12.2026: the owner's list says who really uses the mod. */
class CrowdTest {
	private static final long NOW = 1_800_000_000_000L;

	private static Part part(double days, double ago, double played, int visits) {
		return Crowd.part(RolesSample.one("Maple", Role.NEW, NOW, days, ago, played, visits, "6.4"), NOW);
	}

	@Test
	void withVisitsCounted() {
		assertEquals(Part.ONCE, part(0.02, 0.1, 0.3, 1));
		assertEquals(Part.ACTIVE, part(0.1, 0.1, 1.2, 1), "a single evening of more than an hour is use");
		assertEquals(Part.ACTIVE, part(2, 5, 0.3, 2), "came back");
		assertEquals(Part.ACTIVE, part(60, 24 * 14, 9, 30));
		assertEquals(Part.AWAY, part(60, 24 * 14 + 1, 9, 30));
		assertEquals(Part.ONCE, part(60, 24 * 60 - 0.5, 0.4, 1), "started once, long ago");
	}

	/** Before the service counts them: the time between the first and the last sight that was not played. */
	@Test
	void withoutVisits() {
		assertEquals(Part.ONCE, part(3, 71.6, 0.4, 0), "seen for 24 minutes, played all of them");
		assertEquals(Part.ACTIVE, part(3, 1, 0.4, 0), "seen again three days later");
		assertEquals(Part.AWAY, part(40, 24 * 20, 0.5, 0));
	}

	@Test
	void theListOfAPart() {
		for (boolean visits : new boolean[] {true, false}) {
			Crowd.Seen s = Crowd.of(RolesSample.all(NOW, visits), Part.ACTIVE, "", NOW);
			assertArrayEquals(new int[] {18, 30, 7, 55}, s.parts());
			assertEquals(18, s.people().size());
			assertEquals("Maple", s.people().get(0).name(), "the one seen last");
			assertEquals(List.of("6.4", "6.3", "6.1", "5.9"), s.versions().stream().map(Crowd.Version::name).toList(), "newest first");
			assertEquals(18, s.versions().stream().mapToInt(Crowd.Version::users).sum());
			assertTrue(s.today() <= s.week() && s.week() <= 18);
		}
	}

	@Test
	void oneVersion() {
		Crowd.Seen s = Crowd.of(RolesSample.all(NOW, true), Part.ACTIVE, "6.4", NOW);
		assertEquals(8, s.people().size());
		assertTrue(s.people().stream().allMatch(u -> u.mod().equals("6.4")));
		assertArrayEquals(new int[] {8, 0, 0, 8}, s.parts(), "the parts of that version");
		assertEquals(4, s.versions().size(), "the others can still be chosen");
		s = Crowd.of(RolesSample.all(NOW, true), Part.AWAY, "6.4", NOW);
		assertEquals(List.of(), s.people());
		assertEquals(new Crowd.Version("6.4", 0), s.versions().get(0), "chosen, though nobody here has it");
		assertEquals(0, s.hours());
	}

	@Test
	void versionsAreNumbers() {
		List<String> v = new java.util.ArrayList<>(List.of("5.9", "unknown", "5.10", "6.4", "5.9.1", "3.4"));
		v.sort(Crowd::newest);
		assertEquals(List.of("6.4", "5.10", "5.9.1", "5.9", "3.4", "unknown"), v);
	}
}
