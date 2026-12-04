package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import dev.skyglass.roles.Role;
import org.junit.jupiter.api.Test;

/** 4.21: what the mod says about the AI questions of a role, from what the service sends. */
class AiQuotaTest {
	private static final String TIERS = "\"tiers\":{\"NONE\":5,\"NEW\":5,\"MEMBER\":10,\"REGULAR\":15,\"VETERAN\":20,\"ELITE\":30,\"LEGEND\":40,\"MYTHIC\":50}";

	private static AiQuota quota(String role, int limit, boolean signed) {
		return AiQuota.read(JsonParser.parseString("{\"role\":\"" + role + "\",\"limit\":" + limit + ",\"signed\":" + signed + "," + TIERS + "}"));
	}

	@Test void saysWhatIsLeftAndWhatTheNextRoleHas() {
		assertEquals("12 of 30 left today · Legend: 40", quota("ELITE", 30, true).line(12));
		assertEquals("3 of 5 left today · Member: 10", quota("NEW", 5, true).line(3));
		assertEquals("50 of 50 left today · Mythic", quota("MYTHIC", 50, true).line(50));
		assertEquals("No questions left today · sign in under Roles for more", quota("NONE", 5, false).line(0));
	}

	@Test void friendAndOwnerAreUnlimited() {
		assertEquals("Unlimited questions · Friend", quota("FRIEND", -1, true).line(-1));
		assertNull(quota("OWNER", -1, true).better());
		assertEquals("AI questions: unlimited", quota("OWNER", -1, true).forRole(Role.OWNER));
	}

	@Test void anOlderServiceStillGetsThePlainLine() {
		AiQuota old = AiQuota.read(JsonParser.parseString("{\"left\":4,\"limit\":20,\"enabled\":true}"));
		assertEquals(AiQuota.UNKNOWN, old);
		assertEquals("4 questions left today", old.line(4));
		assertEquals("", old.line(-1));
		assertEquals("", old.forRole(Role.NEW));
		assertEquals("That was all questions for today - more tomorrow.", old.usedUp());
	}

	@Test void theRolesPageAndTheUsedUpWords() {
		assertEquals("AI questions a day: 30  ·  Legend: 40", quota("ELITE", 30, true).forRole(Role.ELITE));
		assertEquals("AI questions a day: 5  ·  Member: 10", quota("NEW", 5, true).forRole(Role.NEW));
		assertEquals("AI questions a day: 50", quota("MYTHIC", 50, true).forRole(Role.MYTHIC));
		assertEquals("That was all questions for today - as Legend you have 40.", quota("ELITE", 30, true).usedUp());
		assertEquals("That was all questions for today. Sign in under Settings > Roles to have more.", quota("NONE", 5, false).usedUp());
	}
}
