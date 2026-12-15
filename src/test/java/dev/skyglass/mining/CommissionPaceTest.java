package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 15.12.2026: the commission card between two tab lists, and what the chat says first. */
class CommissionPaceTest {
	private static CommissionHud.Entry at(String name, float percent) {
		return new CommissionHud.Entry(name, percent + "%", percent / 100, false);
	}

	private static float shown(String name, float percent) {
		return CommissionPace.shown(List.of(at(name, percent))).get(0).frac() * 100;
	}

	@Test
	void itCountsOnAndDoesNotJumpBack() {
		String n = "Umber Collector (test)";
		CommissionPace.tabRead(List.of(at(n, 10)), 0);
		for (int i = 0; i < 10; i++) CommissionPace.count(n, 100 * i);
		assertEquals(10, shown(n, 10), 0.01, "not learned yet what one is worth");
		CommissionPace.tabRead(List.of(at(n, 20)), 5000); // ten blocks: 10 %
		assertEquals(20, shown(n, 20), 0.01);
		for (int i = 0; i < 5; i++) CommissionPace.count(n, 5100 + 200 * i);
		assertEquals(25, shown(n, 20), 0.01, "one percent each, at once");
		CommissionPace.tabRead(List.of(at(n, 23)), 6000); // the tab list is two blocks behind
		float after = shown(n, 23);
		assertTrue(after >= 24 && after <= 26, "the newest stay on top: " + after);
		CommissionPace.tabRead(List.of(at(n, 0)), 9000); // claimed, the same one again
		assertEquals(0, shown(n, 0), 0.01);
	}

	@Test
	void theChatIsFaster() {
		Map<String, CommissionHud.Said> said = new HashMap<>(Map.of("Onyx Gemstone Collector", new CommissionHud.Said(0.97f, 1000)));
		List<CommissionHud.Entry> tab = List.of(at("Onyx Gemstone Collector", 97), at("Umber Collector", 40));
		List<CommissionHud.Entry> l = CommissionHud.withChat(tab, said, 1500);
		assertTrue(l.get(0).done());
		assertFalse(l.get(1).done());
		assertFalse(CommissionHud.withChat(List.of(at("Onyx Gemstone Collector", 0)), said, 2000).get(0).done(), "a new one of the same name");
		assertTrue(said.isEmpty());
		said.put("Umber Collector", new CommissionHud.Said(0.4f, 1000));
		assertFalse(CommissionHud.withChat(tab, said, 12_000).get(1).done(), "ten seconds at most");
	}
}
