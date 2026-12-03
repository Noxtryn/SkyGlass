package dev.skyglass.board;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DojoProgressTest {
	@Test void readsPersonalBestsAndCountsScoresAboveOneThousand() {
		var data = DojoProgress.read(Map.of(
				1, new MenuData.Item("Test of Force", List.of("Rank: S", "Personal Best: 1,220 Points")),
				2, new MenuData.Item("Test of Stamina", List.of("Click to start!")),
				3, new MenuData.Item("Unrelated challenge", List.of("Best Score: 5,000"))));
		assertEquals(Map.of(DojoProgress.Trial.FORCE, new DojoProgress.Result(1220, "S")), data);
		assertEquals(new DojoProgress.Belt("Green", 2000), DojoProgress.nextBelt(1220));
		assertEquals(new DojoProgress.Belt("Black", 7000), DojoProgress.nextBelt(6999));
		assertNull(DojoProgress.nextBelt(7000));
	}
}
