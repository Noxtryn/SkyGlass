package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * 5.2 (5.12.2026): the service's daily budgets against draining the owner's credits - what SkyGlass AI says when one is spent, and
 * when the service brakes a flood.
 */
class ChatBudgetTest {
	private static String why(int status, String json) {
		return ChatRequest.why(status, JsonParser.parseString(json).getAsJsonObject());
	}

	@Test
	void eachBudgetSaysWhatHelps() {
		assertTrue(why(429, "{\"error\":\"limit\",\"scope\":\"budget\",\"left\":0}").contains("budget for today"));
		assertTrue(why(429, "{\"error\":\"limit\",\"scope\":\"guest-budget\",\"left\":0}").contains("Roles online"));
		assertTrue(why(429, "{\"error\":\"limit\",\"scope\":\"ip-budget\",\"left\":0}").contains("connection"));
		assertTrue(why(429, "{\"error\":\"limit\",\"scope\":\"free\",\"left\":3}").contains("free AI answers"));
		assertEquals("That was all questions for today - more tomorrow.", why(429, "{\"error\":\"limit\",\"scope\":\"role\",\"left\":0}"));
		assertEquals("Too many questions at once - wait a minute.", why(429, "{\"error\":\"slow\",\"code\":\"slow\"}"));
	}

	/** "As Legend you have 40" only helps whoever has used up their own questions - not when the day's budget or the free answers are gone. */
	@Test
	void onlyYourOwnLimitTalksAboutRoles() {
		for (String scope : new String[] {"role", "install", "ip", "guest", "global", ""})
			assertTrue(ChatRequest.ownLimit(429, JsonParser.parseString("{\"error\":\"limit\",\"scope\":\"" + scope + "\"}").getAsJsonObject()), scope);
		for (String scope : new String[] {"free", "budget", "guest-budget", "ip-budget"})
			assertFalse(ChatRequest.ownLimit(429, JsonParser.parseString("{\"error\":\"limit\",\"scope\":\"" + scope + "\"}").getAsJsonObject()), scope);
		assertFalse(ChatRequest.ownLimit(429, JsonParser.parseString("{\"error\":\"slow\"}").getAsJsonObject()));
		assertFalse(ChatRequest.ownLimit(502, null));
	}
}
