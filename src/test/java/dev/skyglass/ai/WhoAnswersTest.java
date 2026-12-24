package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.config.GlassConfig;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 24.12.2026: Claude for Friends and the owner, a free model for everyone else - every answer says who wrote it. */
class WhoAnswersTest {
	private static JsonObject json(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	private static ChatRequest.By by(String fields) {
		return ChatRequest.answer(json("{\"text\":\"hi\"" + fields + "}")).by();
	}

	@Test
	void theLineUnderAnAnswer() {
		assertEquals("Claude Opus 5.5", by(",\"by\":\"claude\",\"model\":\"Claude Opus 5.5\"").line());
		assertEquals("Reserve · GPT-OSS 120B", by(",\"by\":\"reserve\",\"model\":\"GPT-OSS 120B\"").line());
		assertEquals("Free model · Gemma 4 26B", by(",\"by\":\"free\",\"model\":\"Gemma 4 26B\"").line());
		assertEquals("Free model", by(",\"by\":\"free\"").line());
		assertEquals("Claude", by("").line(), "a service that says nothing asks Claude");
		assertEquals("Claude", ChatRequest.By.read(null).line());
		assertEquals("Used up for today", ChatRequest.By.read(json("{\"by\":\"\",\"model\":\"\"}")).line());

		assertEquals("Free model · Gemma 4 26B  ·  Looked up: Wiki · Prices", ChatRequest.foot("Free model · Gemma 4 26B", "Wiki · Prices"));
		assertEquals("Claude Opus 5.5", ChatRequest.foot("Claude Opus 5.5", null));
		assertEquals("Looked up: Wiki", ChatRequest.foot(null, "Wiki"), "an answer from before");
		assertEquals("", ChatRequest.foot(null, null));
	}

	@Test
	void theOwnerIsToldWhatKeepsClaudeAway() {
		assertEquals("", by(",\"by\":\"reserve\",\"model\":\"GPT-OSS 120B\"").trouble(), "nobody else is");
		ChatRequest.By credit = by(",\"by\":\"reserve\",\"model\":\"GPT-OSS 120B\",\"why\":\"credit\"");
		assertEquals("Claude has no credit left - the reserve answers", credit.trouble());
		assertTrue(credit.stuck());
		ChatRequest.By key = by(",\"by\":\"free\",\"model\":\"Gemma 4 26B\",\"why\":\"key\"");
		assertEquals("Claude does not take the key - the free model answers", key.trouble());
		assertTrue(key.stuck());
		ChatRequest.By busy = by(",\"by\":\"reserve\",\"why\":\"busy\"");
		assertEquals("Claude did not answer - the reserve answers", busy.trouble());
		assertFalse(busy.stuck(), "that passes by itself");
	}

	@Test
	void itStaysWithTheSavedChat() {
		ChatLog c = new ChatLog("20261224-120000-ab12", "skyglass", 1);
		c.user("hi", 2);
		c.add(new ChatLog.Message("assistant", "Hello.", 3, "cloud", null, null, null, "Wiki", "Free model · Gemma 4 26B"));
		c.add(new ChatLog.Message("assistant", "Older.", 4, "cloud", null));
		ChatLog back = ChatLog.fromJson(c.toJson());
		assertEquals("Free model · Gemma 4 26B", back.messages().get(1).by());
		assertEquals("Wiki", back.messages().get(1).used());
		assertNull(back.messages().get(0).by());
		assertNull(back.messages().get(2).by());
		assertEquals(List.of("user", "assistant", "assistant"), back.messages().stream().map(ChatLog.Message::role).toList());
	}

	/** Who had allowed questions when only Claude answered is asked once more; the switch in the settings says the same as the window. */
	@Test
	void aNewTextIsAskedForAgain() {
		GlassConfig cfg = new GlassConfig();
		assertFalse(AiCloud.allowed(cfg));
		cfg.aiConsent = true; // as saved by 6.4
		assertFalse(AiCloud.allowed(cfg));
		AiCloud.allow(cfg, true);
		assertTrue(AiCloud.allowed(cfg));
		AiCloud.allow(cfg, false);
		assertFalse(AiCloud.allowed(cfg));
		assertFalse(cfg.aiConsent);
	}

	@Test
	void theComputerReadsOnceTheMonthIsUsedUp() {
		assertTrue(PetSpeech.monthOver("{\"error\":\"limit\",\"scope\":\"month\",\"left\":0}".getBytes(StandardCharsets.UTF_8)));
		assertFalse(PetSpeech.monthOver("{\"error\":\"limit\",\"scope\":\"ip\"}".getBytes(StandardCharsets.UTF_8)));
		assertFalse(PetSpeech.monthOver("{\"error\":\"slow\"}".getBytes(StandardCharsets.UTF_8)));
		assertFalse(PetSpeech.monthOver("<html>".getBytes(StandardCharsets.UTF_8)));
	}
}
