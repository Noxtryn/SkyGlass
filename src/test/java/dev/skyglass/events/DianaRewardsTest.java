package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DianaRewardsTest {
	@Test
	void burrowProgressAndMobSpawnsNeverProduceTreasure() {
		String burrow = "You dug out a Griffin Burrow! (3/8)";
		assertEquals(0, DianaRewards.coins(burrow));
		assertNull(DianaRewards.treasure(burrow));
		assertNull(DianaRewards.treasure("Uh oh! You dug out Siamese Lynxes!"));
		assertNull(DianaRewards.mobDrop("RARE DROP! You dug out a Griffin Feather!"));
		assertNull(DianaRewards.treasure("RARE DROP! You dug out a Griffin Feather! (2)"));
	}

	@Test
	void countsOnlyAmountsInConfirmedTreasureMessages() {
		assertEquals(2_500, DianaRewards.coins("Wow! You dug out 2,500 coins!"));
		assertEquals(2_500.75, DianaRewards.coins("Wow! You dug out 2,500.75 coins!"));
		assertEquals(0, DianaRewards.coins("Wow! You dug out 2,500 coins! (2)"));
		assertEquals(new DianaRewards.Item("GRIFFIN_FEATHER", "Griffin Feather", 1, -1),
				DianaRewards.treasure("RARE DROP! You dug out a Griffin Feather!"));
		assertEquals(new DianaRewards.Item("GRIFFIN_FEATHER", "Griffin Feather", 3, -1),
				DianaRewards.treasure("RARE DROP! You dug out 3x Griffin Feathers!"));
		assertEquals("MYTHOS_FRAGMENT", DianaRewards.treasure("RARE DROP! You dug out a Mythos Fragment!").key());
	}

	@Test
	void recognizesMobDropsWithMagicFindOrLootShare() {
		assertEquals(new DianaRewards.Item("CRETAN_URN", "Cretan Urn", 1, 105),
				DianaRewards.mobDrop("RARE DROP! Cretan Urn (+105\ue01a Magic Find)"));
		assertEquals("WASHED_UP_SOUVENIR", DianaRewards.mobDrop("RARE DROP! Washed-up Souvenir (+113\ue01a Magic Find)").key());
		assertEquals("HILT_OF_REVELATIONS", DianaRewards.mobDrop("RARE DROP! Hilt of Revelations (+114\ue01a Magic Find)").key());
		assertEquals(new DianaRewards.Item("ANCIENT_CLAW", "Ancient Claws", 16, -1),
				DianaRewards.mobDrop("LOOT SHARE! You received 16x Ancient Claws for assisting a Minos Inquisitor!"));
		assertEquals(DianaRewards.CHIMERA, DianaRewards.mobDrop("VERY RARE DROP! (Enchanted Book (Chimera I)) (+320% ✯ Magic Find)").key());
		assertEquals(DianaRewards.LOOTING, DianaRewards.mobDrop("RARE DROP! Enchanted Book (Looting VII) (+120 Magic Find)").key());
		assertEquals(DianaRewards.CHIMERA, DianaRewards.canonicalKey("ULTIMATE_CHIMERA;1"));
		assertEquals("SHARD_SPHINX", DianaRewards.canonicalKey("ATTRIBUTE_SHARD_BIG_GAME_HUNTER;1"));
		assertNull(DianaRewards.mobDrop("RARE DROP! Foul Flesh (+120 Magic Find)"));
	}

	@Test
	void hiltAndFeathersRemainTrackedButNeverEnterTheLootRoll() {
		for (String key : new String[] {DianaRewards.HILT, DianaRewards.FEATHER}) {
			assertTrue(DianaRewards.known(key));
			assertFalse(DianaRewards.canRoll(key));
		}
		assertFalse(DianaRewards.canRoll("CRETAN_URN"));
		assertFalse(DianaRewards.canRoll("ANTIQUE_REMEDIES"));
		assertTrue(DianaRewards.canRoll("MINOS_RELIC"));
	}

	@Test
	void rollPoolsAreSpecificToTheSixMobs() {
		assertEquals(DianaRollLoot.CHAMPION, DianaRollLoot.uniqueDrop("MINOS_RELIC"));
		assertEquals(DianaRollLoot.MINOTAUR, DianaRollLoot.uniqueDrop("DAEDALUS_STICK"));
		assertEquals(3000, DianaRollLoot.MINOTAUR.duration);
		assertEquals(5000, DianaRollLoot.MANTICORE.duration);
		assertTrue(DianaRollLoot.SPHINX.pool.contains(DianaRewards.LOOTING));
		assertFalse(DianaRollLoot.SPHINX.pool.contains(DianaRewards.CHIMERA));
		assertNull(DianaRollLoot.uniqueDrop("DYE_MYTHOLOGICAL"));
	}

	@Test
	void reconcilesBothOrdersAndRetainsConsecutiveDrops() {
		var receipts = new DianaRewards.Receipts();
		String key = DianaRewards.FEATHER;
		assertEquals(1, receipts.newAmount(key, 1, true, 1_000));
		assertEquals(1, receipts.newAmount(key, 1, true, 2_000));
		assertEquals(0, receipts.newAmount(key, 2, false, 5_000));
		assertEquals(3, receipts.newAmount(key, 3, false, 10_000));
		assertEquals(0, receipts.newAmount(key, 2, true, 10_001));
		assertEquals(1, receipts.newAmount(key, 2, true, 10_002));
		assertEquals(1, receipts.newAmount(key, 1, false, 20_000));
	}
}
