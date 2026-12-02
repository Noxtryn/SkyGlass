package dev.skyglass.board;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CrimsonReputationTest {
	@Test void readsBothTabShapesAndRetainsLastKnownTotals() {
		var tab = new TabInfo();
		tab.kv.put("barbarian reputation", "§6Friendly: 1,900");
		tab.widgets.put("mage reputation", new TabInfo.Widget("mage reputation", "", List.of("Honored: 11,250")));
		var state = new CrimsonReputation.State();
		assertTrue(CrimsonReputation.observe(state, tab));
		assertEquals(1900, state.totals.get(CrimsonReputation.Faction.BARBARIAN));
		assertEquals(11250, state.totals.get(CrimsonReputation.Faction.MAGE));
		assertFalse(CrimsonReputation.observe(state, new TabInfo()));
		assertNull(CrimsonReputation.parseTotal("1.2k"));
	}

	@Test void tracksRankBoundariesAndResetsOnlyTheChecklistAtNewYorkMidnight() {
		assertEquals("Honored", CrimsonReputation.rank(7000).name());
		assertEquals(12000, CrimsonReputation.next(11999).required());
		assertNull(CrimsonReputation.next(12000));
		assertEquals(.5f, CrimsonReputation.progress(9500), .001f);
		var state = new CrimsonReputation.State();
		assertTrue(state.reset(CrimsonReputation.day(Instant.parse("2026-07-14T03:59:59Z"))));
		state.totals.put(CrimsonReputation.Faction.MAGE, 7000);
		state.quests.put(CrimsonReputation.Faction.MAGE, 4);
		state.checked.add("boss:Ashfang");
		assertTrue(state.reset(CrimsonReputation.day(Instant.parse("2026-07-14T04:00:00Z"))));
		assertTrue(state.quests.isEmpty());
		assertTrue(state.checked.isEmpty());
		assertEquals(7000, state.totals.get(CrimsonReputation.Faction.MAGE));
	}
}
