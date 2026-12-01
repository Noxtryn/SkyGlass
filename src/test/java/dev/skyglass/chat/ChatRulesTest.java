package dev.skyglass.chat;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 3.2: the player's own chat rules - a text or a regular expression, and what happens to a line that has it. */
class ChatRulesTest {
	@Test
	void textIsFoundInAnyCase() {
		ChatRules.set(List.of(new ChatRules.Rule("fire sale", ChatRules.Action.HIDE, "")));
		assertNotNull(ChatRules.match("A FIRE SALE has started!"));
		assertNull(ChatRules.match("Nothing of the kind"));
		assertNull(ChatRules.match("[SkyGlass] fire sale rule added"), "SkyGlass's own answers are never touched");
		assertNull(ChatRules.match(""));
	}

	@Test
	void regularExpressionsBetweenSlashes() {
		ChatRules.set(List.of(new ChatRules.Rule("/^\\[NPC\\] .*: Bal/", ChatRules.Action.TITLE, "")));
		assertEquals(ChatRules.Action.TITLE, ChatRules.match("[NPC] Kalhuiki Door Guardian: Bal is here").rule().action());
		assertNull(ChatRules.match("someone said [NPC] x: Bal"));
		// a text with signs of a regular expression is still only a text without the slashes
		ChatRules.set(List.of(new ChatRules.Rule("(2x) [boost]", ChatRules.Action.HIDE, "")));
		assertNotNull(ChatRules.match("Powder (2x) [boost] active"));
	}

	@Test
	void replaceChangesOnlyTheFoundText() {
		ChatRules.set(List.of(new ChatRules.Rule("Gemstone", ChatRules.Action.REPLACE, "Gem"), new ChatRules.Rule("Gem", ChatRules.Action.HIDE, "")));
		ChatRules.Hit h = ChatRules.match("Flawed Jade Gemstone and Fine Jade gemstone");
		assertEquals("Flawed Jade Gem and Fine Jade Gem", h.line(), "the first rule that fits decides");
		ChatRules.set(List.of(new ChatRules.Rule("coins", ChatRules.Action.REPLACE, "$1 \\ money")));
		assertEquals("5 $1 \\ money", ChatRules.match("5 coins").line(), "the new text is taken as it is");
	}

	@Test
	void whatIsNoRuleIsLeftOut() {
		ChatRules.set(List.of(new ChatRules.Rule("/([/", ChatRules.Action.HIDE, ""), new ChatRules.Rule("a", ChatRules.Action.HIDE, ""),
				new ChatRules.Rule(null, ChatRules.Action.HIDE, ""), new ChatRules.Rule("ok text", null, "")));
		assertTrue(ChatRules.rules().isEmpty());
		assertNull(ChatRules.match("anything"));
	}

	@Test
	void madeByCommand() {
		ChatRules.set(List.of());
		assertTrue(ChatRules.add("hide", "Fire Sale").startsWith("Rule 1 added"));
		assertTrue(ChatRules.add("replace", "Gemstone => Gem").contains("becomes \"Gem\""));
		assertTrue(ChatRules.add("replace", "no arrow").startsWith("Write it as"));
		assertTrue(ChatRules.add("dance", "x y").startsWith("Rules are"));
		assertTrue(ChatRules.add("hide", "/([/").contains("regular expression"));
		assertEquals(2, ChatRules.rules().size());
		assertTrue(ChatRules.remove(1).startsWith("Removed"));
		assertTrue(ChatRules.remove(9).startsWith("There are rules 1 to 1"));
		assertEquals(ChatRules.Action.REPLACE, ChatRules.rules().get(0).action());
		ChatRules.set(List.of());
	}
}
