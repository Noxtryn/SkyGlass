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

	@Test void findsYourFactionByItself() {
		var one = new TabInfo();
		one.kv.put("barbarian reputation", "1,200");
		var state = new CrimsonReputation.State();
		assertTrue(CrimsonReputation.observe(state, one));
		assertEquals(CrimsonReputation.Faction.BARBARIAN, state.shown());
		var both = new TabInfo();
		both.kv.put("barbarian reputation", "1,200");
		both.kv.put("mage reputation", "900");
		CrimsonReputation.observe(state, both);
		assertEquals(CrimsonReputation.Faction.BARBARIAN, state.shown(), "two at once say nothing new");
	}

	@Test void countsCatchesAndBossesTowardsTodaysQuests() {
		var active = CrimsonReputation.QuestStatus.ACTIVE;
		var fishing = new CrimsonReputation.Quest("Fishing", "Fish up 2x Blobfish.", 50, active);
		var boss = new CrimsonReputation.Quest("Miniboss", "Defeat Ashfang", 100, active);
		var state = new CrimsonReputation.State();
		state.townBoard.put(1, fishing);
		state.townBoard.put(2, boss);
		assertEquals(new CrimsonReputation.Supply("Blobfish", 2), CrimsonReputation.catchNeed(fishing));
		assertEquals("×2", CrimsonReputation.standing(state, fishing, -1));
		assertFalse(CrimsonReputation.caught(state, "Slugfish"), "another fish does not count");
		assertTrue(CrimsonReputation.caught(state, "Blobfish"));
		assertEquals("1/2", CrimsonReputation.standing(state, fishing, -1));
		assertTrue(CrimsonReputation.caught(state, "blobfish"));
		assertEquals("claim it", CrimsonReputation.standing(state, fishing, -1));
		assertEquals("open", CrimsonReputation.standing(state, boss, -1));
		assertTrue(CrimsonReputation.bossDown(state, "Ashfang"));
		assertTrue(CrimsonReputation.done(state, boss));
		assertTrue(state.checked.contains("boss:Ashfang"));
		assertEquals("Ashfang", CrimsonReputation.subject(boss));
		assertEquals("Blobfish", CrimsonReputation.subject(fishing));
		state.reset("2099-01-01");
		assertTrue(state.caught.isEmpty() && state.finished.isEmpty());
	}

	@Test void saysWhetherYouHaveWhatAFetchQuestWants() {
		var fetch = new CrimsonReputation.Quest("Fetch", "Bring 15x Blaze Ashes to the Town Board.", 50, CrimsonReputation.QuestStatus.ACTIVE);
		var state = new CrimsonReputation.State();
		assertEquals("4/15", CrimsonReputation.standing(state, fetch, 4));
		assertEquals("have it", CrimsonReputation.standing(state, fetch, 20));
		assertEquals("×15", CrimsonReputation.standing(state, fetch, -1));
		assertEquals("Blaze Ashes", CrimsonReputation.subject(fetch));
	}

	/** The wording of the owner's own town board (3.12.2026): the game wraps the sentences over lines. */
	@Test void readsObjectivesThatRunOverLines() {
		var fetch = CrimsonReputation.parseQuest(new MenuData.Item("Ⓑ Gazing Pearl x5",
				List.of("Bring 5x Gazing Pearl to the Town", "Board.", "", "Rewards:", "+50 Mage Reputation", "In progress")), "Fetch");
		assertEquals("Bring 5x Gazing Pearl to the Town Board.", fetch.objective());
		assertEquals(new CrimsonReputation.Supply("Gazing Pearl", 5), CrimsonReputation.fetchSupply(fetch));
		assertEquals("Gazing Pearl", CrimsonReputation.subject(fetch));
		var boss = CrimsonReputation.parseQuest(new MenuData.Item("Ⓒ Barbarian Duke X",
				List.of("Kill the Barbarian Duke X miniboss 1", "time.", "", "Rewards:", "+50 Mage Reputation")), "Miniboss");
		assertEquals("Kill the Barbarian Duke X miniboss 1 time.", boss.objective());
		assertEquals("Barbarian Duke X", CrimsonReputation.subject(boss));
		var dojo = CrimsonReputation.parseQuest(new MenuData.Item("Ⓓ Test of Force",
				List.of("§7Complete the Test of Force with a", "§7C rank or higher.", "", "Rewards:", "+30 Mage Reputation")), "Dojo");
		assertEquals("Complete the Test of Force with a C rank or higher.", dojo.objective());
		assertEquals("Test of Force", CrimsonReputation.subject(dojo));
		var fish = CrimsonReputation.parseQuest(new MenuData.Item("Ⓐ Volcanic Stonefish x4",
				List.of("Fish up 4x Volcanic Stonefish.", "Rewards:", "+100 Mage Reputation")), "Fishing");
		assertEquals(new CrimsonReputation.Supply("Volcanic Stonefish", 4), CrimsonReputation.catchNeed(fish));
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
