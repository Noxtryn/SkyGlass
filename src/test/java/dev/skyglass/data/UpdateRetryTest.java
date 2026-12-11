package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 4.10: a download that failed is left alone for longer each time - never again every minute. */
class UpdateRetryTest {
	private static final long MIN = 60_000;

	@Test
	void waitsLongerEachTime() {
		assertEquals(10 * MIN, UpdateCheck.retryAfterMs(1));
		assertEquals(20 * MIN, UpdateCheck.retryAfterMs(2));
		assertEquals(40 * MIN, UpdateCheck.retryAfterMs(3));
		assertEquals(160 * MIN, UpdateCheck.retryAfterMs(5));
	}

	@Test
	void sixHoursAtMostAndNeverLessThanTenMinutes() {
		assertEquals(360 * MIN, UpdateCheck.retryAfterMs(7));
		assertEquals(360 * MIN, UpdateCheck.retryAfterMs(500));
		assertEquals(10 * MIN, UpdateCheck.retryAfterMs(0));
		assertEquals(10 * MIN, UpdateCheck.retryAfterMs(-3));
		for (int n = 1; n < 40; n++) assertTrue(UpdateCheck.retryAfterMs(n + 1) >= UpdateCheck.retryAfterMs(n));
	}

	/** 8.12.2026: every Minecraft version gets its own jar - and only one that starts there. */
	@Test
	void takesTheJarOfItsMinecraft() throws Exception {
		assertEquals("skyglass-5.5.jar", UpdateCheck.remote("5.5", "26.2"));
		assertEquals("skyglass-5.5%2Bmc26.3.jar", UpdateCheck.remote("5.5", "26.3"));
		assertEquals("skyglass-5.5%2Bmc26.4.jar", UpdateCheck.remote("5.5", "26.4"));
		net.minecraft.SharedConstants.tryDetectVersion();
		String game = net.minecraft.SharedConstants.getCurrentVersion().name();
		assertTrue(game.equals(UpdateCheck.MINECRAFT) || game.startsWith(UpdateCheck.MINECRAFT + "."), "built for " + UpdateCheck.MINECRAFT + ", the game is " + game);
		var mod = com.google.gson.JsonParser.parseString("{\"depends\": {\"minecraft\": \"~26.4\"}}").getAsJsonObject();
		for (String yes : new String[] {"26.4", "26.4.1"}) assertTrue(UpdateCheck.starts(mod, net.fabricmc.loader.api.Version.parse(yes)), yes);
		for (String no : new String[] {"26.2", "26.3", "26.5", "27.1"}) assertTrue(!UpdateCheck.starts(mod, net.fabricmc.loader.api.Version.parse(no)), no);
	}

	@Test
	void versionsCompareByNumber() {
		assertTrue(UpdateCheck.compare("4.10", "4.9") > 0, "4.10 is newer than 4.9");
		assertTrue(UpdateCheck.compare("4.9", "4.9") == 0);
		assertTrue(UpdateCheck.compare("5.0", "4.10") > 0);
	}
}
