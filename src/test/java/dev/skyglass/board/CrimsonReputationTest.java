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

	@Test void parsesTownBoardTiersAndDistinguishesReadyFromClaimed() {
		var ready = CrimsonReputation.parseQuest(new MenuData.Item("§dⒶ Miniboss Quest",
				List.of("Defeat Ashfang", "§aClick to claim your reward!")));
		assertNotNull(ready);
		assertEquals("Defeat Ashfang", ready.objective());
		assertEquals(100, ready.reward());
		assertEquals(CrimsonReputation.QuestStatus.READY, ready.status());

		var claimed = CrimsonReputation.parseQuest(new MenuData.Item("Fetch (C)",
				List.of("+50 ቾ Mage Reputation", "You already claimed this reward!")));
		assertNotNull(claimed);
		assertEquals(50, claimed.reward());
		assertEquals(CrimsonReputation.QuestStatus.CLAIMED, claimed.status());

		var active = CrimsonReputation.parseQuest(new MenuData.Item("Ⓑ Fishing",
				List.of("Progress: 1/2", "You can claim when finished.")));
		assertNotNull(active);
		assertEquals(CrimsonReputation.QuestStatus.ACTIVE, active.status());
		assertNull(CrimsonReputation.parseQuest(new MenuData.Item("Close", List.of())));
	}

	@Test void recognizesTheFishingPosterWithItsItemNameAndFactionReward() {
		var lore = List.of("Fish up 5x Blobfish.", "Rewards:", "+50 Mage Reputation", "+5,000 Combat XP",
				"+2x Pyroclastic Scale", "In progress");
		var quest = CrimsonReputation.parseQuest(new MenuData.Item("Ⓒ Blobfish x5", lore), "Fishing");
		assertEquals(new CrimsonReputation.Quest("Fishing", "Fish up 5x Blobfish.", 50,
				CrimsonReputation.QuestStatus.ACTIVE), quest);
		assertNull(CrimsonReputation.parseQuest(new MenuData.Item("Ⓒ Blobfish x5", List.of("In progress")), "Fishing"));
	}

	@Test void fetchSupplyRequiresAnActiveFetchAndAnExplicitAmount() {
		var status = CrimsonReputation.QuestStatus.ACTIVE;
		assertEquals(new CrimsonReputation.Supply("Blaze Ashes", 15),
				CrimsonReputation.fetchSupply(new CrimsonReputation.Quest("Fetch", "Bring 15x Blaze Ashes to the Town Board.", 50, status)));
		assertEquals(new CrimsonReputation.Supply("Spectre Dust", 2500),
				CrimsonReputation.fetchSupply(new CrimsonReputation.Quest("Fetch", "Spectre Dust x2,500", 50, status)));
		assertNull(CrimsonReputation.fetchSupply(new CrimsonReputation.Quest("Fishing", "Blobfish x5", 50, status)));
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
