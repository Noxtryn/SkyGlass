package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Heart of the Mountain as pipes: what a perk is, read from its item and its lore. The lore lines are the game's own, from the
 * recorded menu (heart-of-the-mountain, 2026-12-04). gem: 1 coal, 2 emerald, 3 diamond, 0 another item.
 */
class TreePipesTest {
	private static final int NONE = 0, LOCKED = 1, OPEN = 2, MAXED = 3;

	@Test void byTheGamesOwnItem() {
		// Blockhead: coal - not unlocked, though its lore shows a level
		assertEquals(LOCKED, TreePipes.perk(1, List.of("Level 1/20", "", "Grants +5 Block Fortune.", "", "Cost", "1 Token of the Mountain")));
		// Keep It Cool: emerald - unlocked, more levels to buy
		assertEquals(OPEN, TreePipes.perk(2, List.of("Level 1/50", "", "=====[ UPGRADE ]=====", "Level 2/50", "Cost", "29 Gemstone Powder", "ENABLED", "Left-click to upgrade!")));
		// Professional: diamond - maxed
		assertEquals(MAXED, TreePipes.perk(3, List.of("Level 140", "", "ENABLED")));
		// Front Loaded: diamond, a perk with one level and no level line
		assertEquals(MAXED, TreePipes.perk(3, List.of("Grants +100 Mining Speed.", "ENABLED")));
	}

	@Test void anAbilityAndASwitchedOffPerk() {
		// Tunnel Vision: a coal block, an ability that is not unlocked
		assertEquals(LOCKED | TreePipes.IS_ABILITY, TreePipes.perk(1, List.of("Pickaxe Ability: Tunnel Vision", "Cooldown: 120s", "Cost", "1 Token of the Mountain", "Requires Blockhead")));
		// Mining Speed Boost: an emerald block, the chosen ability
		assertEquals(OPEN | TreePipes.IS_ABILITY, TreePipes.perk(2, List.of("Pickaxe Ability: Mining Speed Boost", "SELECTED")));
		assertEquals(OPEN | TreePipes.OFF, TreePipes.perk(2, List.of("Level 3/50", "DISABLED", "Right-click to enable!")));
	}

	@Test void anotherItemIsJudgedByItsLore() {
		// Core of the Mountain: a redstone block at its last level
		assertEquals(MAXED, TreePipes.perk(0, List.of("Level 10", "", "+1 Pickaxe Ability Level", "UNLOCKED")));
		assertEquals(OPEN, TreePipes.perk(0, List.of("Level 4/10", "UNLOCKED")));
		assertEquals(LOCKED, TreePipes.perk(0, List.of("Level 1/20", "Cost", "1 Token of the Forest")));
		assertEquals(LOCKED, TreePipes.perk(0, List.of("Requires Old-School")));
		// what is no perk: a filler pane, the tier's pane, a button
		assertEquals(NONE, TreePipes.perk(0, List.of()));
		assertEquals(NONE, TreePipes.perk(0, List.of("Left-click to scroll up!", "", "Right-click to go to the top tier!")));
		assertEquals(NONE, TreePipes.perk(0, List.of("You have unlocked this tier.", "Rewards", "+2 Token of the Mountain")));
	}
}
