package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

/** Phase 11 (5.2): rules gray / action bar / one island, short coins, the warp's second try (lines from the owner's logs). */
class Phase11Test {
	@Test void rulesOnOneIsland() {
		ChatRules.set(List.of(new ChatRules.Rule("pesky", ChatRules.Action.GRAY, "", "GARDEN"), new ChatRules.Rule("spam", ChatRules.Action.ACTIONBAR, "")));
		assertNotNull(ChatRules.match("a pesky line", "GARDEN"));
		assertNull(ChatRules.match("a pesky line", "HUB"), "only on its island");
		assertNull(ChatRules.match("a pesky line"), "no island known: a rule of one island does not hold");
		assertEquals(ChatRules.Action.ACTIONBAR, ChatRules.match("spam spam", "HUB").rule().action());
		assertTrue(ChatRules.describe(ChatRules.rules().get(1)).contains("action bar"));
		ChatRules.set(List.of());
	}

	@Test void shortCoins() {
		assertEquals("You sold 64x Enchanted Emerald for 123M coins!", ShortCoins.shorten(Component.literal("You sold 64x Enchanted Emerald for 123,456,789 coins!")).getString());
		assertEquals("Escrow refunded 1.23M coins", ShortCoins.shorten(Component.literal("Escrow refunded 1,234,567 coins")).getString());
		assertNull(ShortCoins.shorten(Component.literal("You sold 2x Wheat for 12,345 coins!")), "under a million: as it is");
		// the number and the word in pieces of their own colours: the pieces keep their colours
		Component split = Component.empty().append(Component.literal("for ").withStyle(Style.EMPTY.withColor(0xAAAAAA)))
				.append(Component.literal("2,500,000").withStyle(Style.EMPTY.withColor(0xFFAA00))).append(Component.literal(" coins").withStyle(Style.EMPTY.withColor(0xFFFF55)));
		Component out = ShortCoins.shorten(split);
		assertEquals("for 2.5M coins", out.getString());
		assertEquals(0xFFAA00, out.getSiblings().get(1).getStyle().getColor().getValue());
	}

	@Test void theWarpsSecondTry() {
		assertTrue(WarpRetry.warp("warp garden"));
		assertTrue(WarpRetry.warp("is"));
		assertTrue(WarpRetry.warp("visit Steve"));
		assertFalse(WarpRetry.warp("w Steve hi"), "a whisper is no warp");
		assertEquals(4300, WarpRetry.wait("You may only use this command after 4s on the server!"));
		assertEquals(1200, WarpRetry.wait("Command Failed: This command is on cooldown! Try again in about a second!"));
		assertEquals(-1, WarpRetry.wait("This ability is on cooldown for 3s."));
	}

	@Test void skyBlockXp() {
		assertEquals("+5 · HOTM Progression", dev.skyglass.board.SbXpAccess.gain("+5 SkyBlock XP (HOTM Progression) (85/100)"));
		assertEquals("+20", dev.skyglass.board.SbXpAccess.gain("+20 SkyBlock XP"));
		assertNull(dev.skyglass.board.SbXpAccess.gain("+12 Combat (1,234/5,000)"));
	}
}
