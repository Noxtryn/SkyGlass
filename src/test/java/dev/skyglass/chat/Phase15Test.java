package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import org.junit.jupiter.api.Test;

/** Phases 11 and 15 (5.2): the new chat switches, with lines from the owner's logs. */
class Phase15Test {
	@Test void chocolateUpgradesAndSlayerLines() {
		GlassConfig c = GlassConfig.get();
		c.chatHideChocolateUpgrades = true;
		c.chatHideSlayerSpam = true;
		assertTrue(ChatFilter.hidden("Rabbit Bro has been promoted to [42] Employee!"));
		assertTrue(ChatFilter.hidden("You will now produce +12 Chocolate per click!"));
		assertTrue(ChatFilter.hidden("Your Rabbit Barn capacity has been increased to 340 Rabbits!"));
		assertFalse(ChatFilter.hidden("You don't have enough Chocolate!"), "only the upgrade lines");
		assertTrue(ChatFilter.hidden("SLAYER MINIBOSS! The Revenant Champion spawned!"));
		assertTrue(ChatFilter.hidden("You received kill credit for assisting on a slayer miniboss!"));
		assertTrue(ChatFilter.hidden("Your Slayer Kill gave you 160 HP healing for 8 seconds!"));
		assertFalse(ChatFilter.hidden("SLAYER BOSS! The Revenant Horror IV spawned!"), "the boss line stays");
		c.chatHideChocolateUpgrades = false;
		c.chatHideSlayerSpam = false;
		assertFalse(ChatFilter.hidden("Rabbit Bro has been promoted to [42] Employee!"));
	}
}
