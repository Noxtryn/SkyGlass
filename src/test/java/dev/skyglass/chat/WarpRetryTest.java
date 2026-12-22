package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 5.2: a warp on cooldown is sent again (cheat edition only since 6.0). */
class WarpRetryTest {
	@Test void theWarpsSecondTry() {
		assertTrue(WarpRetry.warp("warp garden"));
		assertTrue(WarpRetry.warp("is"));
		assertTrue(WarpRetry.warp("visit Steve"));
		assertFalse(WarpRetry.warp("w Steve hi"), "a whisper is no warp");
		assertEquals(4300, WarpRetry.wait("You may only use this command after 4s on the server!"));
		assertEquals(1200, WarpRetry.wait("Command Failed: This command is on cooldown! Try again in about a second!"));
		assertEquals(-1, WarpRetry.wait("This ability is on cooldown for 3s."));
	}
}
