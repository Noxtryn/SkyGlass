package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
		assertEquals("That was all questions for today - more tomorrow.", why(429, "{\"error\":\"limit\",\"scope\":\"role\",\"left\":0}"));
		assertEquals("Too many questions at once - wait a minute.", why(429, "{\"error\":\"slow\",\"code\":\"slow\"}"));
	}
}
