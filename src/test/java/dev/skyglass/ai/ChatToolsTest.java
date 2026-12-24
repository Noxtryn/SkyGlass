package dev.skyglass.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 16: what the mod says to the service about itself, and the round trip when Claude asks a tool of the mod. */
class ChatToolsTest {
	private static final String INSTALL = "0123456789abcdef0123456789abcdef";

	private static JsonObject json(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	@Test
	void theQuestionSaysWhatTheModCanDo() {
		JsonObject o = ChatRequest.body(INSTALL, "3.1", "ctx", List.of(new ChatRequest.Turn("user", "hi")), null, "Steve", "Banana", List.of("skyforge", "my_items"), "26.2");
		assertEquals("md", o.get("fmt").getAsString());
		assertEquals("[\"skyforge\",\"my_items\"]", o.get("tools").toString());
		assertEquals("26.2", o.get("game").getAsString());
		assertEquals("Steve", o.getAsJsonObject("player").get("name").getAsString());
		// no tools, an odd version: the fields stay away (the service would turn them down)
		JsonObject plain = ChatRequest.body(INSTALL, "3.1", "ctx", List.of(new ChatRequest.Turn("user", "hi")), null, null, null, List.of(), "26.2-pre1");
		assertEquals("md", plain.get("fmt").getAsString());
		assertNull(plain.get("tools"));
		assertNull(plain.get("game"));
		assertNull(plain.get("player"));
		// the context is cut to what the service takes
		assertEquals(ChatRequest.MAX_CONTEXT, ChatRequest.body(INSTALL, "3.1", "x".repeat(9000), List.of(new ChatRequest.Turn("user", "hi")), null).get("context").getAsString().length());
	}

	@Test
	void theServiceAsksTheMod() {
		JsonObject o = json("{\"need\":[{\"id\":\"toolu_1\",\"name\":\"skyforge\",\"input\":{\"say\":\"what is missing\"}},{\"id\":\"toolu_2\",\"name\":\"my_items\",\"input\":{\"name\":\"Mithril\"}},"
				+ "{\"id\":\"\",\"name\":\"x\"},{\"name\":\"no id\"},7],\"state\":\"{\\\"t\\\":1}\",\"sig\":\"ab12\",\"left\":-1}");
		ChatRequest.Need need = ChatRequest.need(o);
		assertNotNull(need);
		assertEquals(2, need.calls().size());
		assertEquals("skyforge", need.calls().get(0).name());
		assertEquals("what is missing", need.calls().get(0).arg("say"));
		assertEquals("", need.calls().get(0).arg("nothing"));
		assertEquals("Mithril", need.calls().get(1).arg("name"));
		assertEquals("{\"t\":1}", need.state());
		assertNull(ChatRequest.answer(o), "not an answer yet");

		JsonObject back = ChatRequest.resume(INSTALL, "3.1", need, List.of(new ChatRequest.Done("toolu_1", "Missing: 12 Titanium"), new ChatRequest.Done("toolu_2", "")));
		assertEquals(1, back.get("v").getAsInt());
		assertEquals("skyglass", back.get("app").getAsString());
		assertEquals("{\"t\":1}", back.get("state").getAsString(), "the state goes back untouched");
		assertEquals("ab12", back.get("sig").getAsString());
		assertEquals(2, back.getAsJsonArray("results").size());
		assertEquals("Missing: 12 Titanium", back.getAsJsonArray("results").get(0).getAsJsonObject().get("text").getAsString());
		assertEquals("(nothing)", back.getAsJsonArray("results").get(1).getAsJsonObject().get("text").getAsString(), "every call gets a result");
		assertNull(back.get("messages"));
		// a long result is cut to what the service takes
		JsonObject big = ChatRequest.resume(INSTALL, "3.1", need, List.of(new ChatRequest.Done("toolu_1", "x".repeat(50_000))));
		assertEquals(ChatRequest.MAX_RESULT, big.getAsJsonArray("results").get(0).getAsJsonObject().get("text").getAsString().length());
	}

	@Test
	void whatIsNoNeed() {
		assertNull(ChatRequest.need(null));
		assertNull(ChatRequest.need(json("{\"text\":\"an answer\"}")));
		assertNull(ChatRequest.need(json("{\"need\":[],\"state\":\"s\",\"sig\":\"x\"}")));
		assertNull(ChatRequest.need(json("{\"need\":[{\"id\":\"a\",\"name\":\"skyforge\"}],\"sig\":\"x\"}")), "no state");
		assertNull(ChatRequest.need(json("{\"need\":\"skyforge\",\"state\":\"s\",\"sig\":\"x\"}")));
	}

	@Test
	void whatWasLookedUp() {
		JsonObject o = json("{\"text\":\"## Plan\\nDo this.\",\"sources\":[{\"title\":\"Forge\",\"url\":\"https://hypixelskyblock.minecraft.wiki/w/Forge\"}],"
				+ "\"tools\":[\"wiki\",\"item\",\"skyforge\",\"wiki\",\"strange_tool\"],\"searches\":4,\"fetches\":1,\"left\":-1}");
		ChatRequest.Answer a = ChatRequest.answer(o);
		assertNotNull(a);
		assertEquals("Wiki · Items · SkyForge · 4 web searches · 1 page read", a.used());
		assertEquals(1, a.sources().size());
		assertEquals("", ChatRequest.answer(json("{\"text\":\"short\"}")).used());
		assertEquals("1 web search", ChatRequest.used(json("{\"searches\":1,\"tools\":[]}")));
		// the note is kept with the answer
		ChatLog c = new ChatLog("20261130-153012-a1b2", "skyglass", 1);
		c.add(new ChatLog.Message("user", "q", 2, null, null));
		c.add(new ChatLog.Message("assistant", a.text(), 3, "cloud", null, null, a.sources(), a.used(), a.by().line()));
		ChatLog back = ChatLog.fromJson(c.toJson());
		assertEquals(a.used(), back.messages().get(1).used());
		assertNull(back.messages().get(0).used());
	}

	@Test
	void oldAnswersGoBackWithoutTheirRoutes() {
		ChatLog c = new ChatLog("20261130-153012-a1b2", "skyglass", 1);
		c.add(new ChatLog.Message("user", "ruby route", 2, null, null));
		c.add(new ChatLog.Message("assistant", "Here it is.\n\n```route crystal_hollows\n[" + "{\"x\":513,\"y\":106,\"z\":524},".repeat(400) + "{\"x\":1,\"y\":2,\"z\":3}]\n```", 3, "cloud", null));
		c.add(new ChatLog.Message("user", "long one", 4, null, null));
		c.add(new ChatLog.Message("assistant", "word ".repeat(3000), 5, "cloud", null));
		List<ChatRequest.Turn> turns = ChatRequest.history(c.messages(), "and now?");
		assertEquals(5, turns.size());
		assertEquals("Here it is.\n\n(a route was attached here)", turns.get(1).text());
		assertEquals(ChatRequest.MAX_ASSISTANT, turns.get(3).text().length());
		assertEquals("and now?", turns.get(4).text());
		int total = 0;
		for (ChatRequest.Turn t : turns) total += t.text().length();
		assertTrue(total <= ChatRequest.MAX_TOTAL);
	}

	@Test
	void wordsForFailures() {
		assertEquals("That took too long - ask again.", ChatRequest.why(409, json("{\"error\":\"state\",\"code\":\"state\"}")));
		assertTrue(ChatRequest.why(400, json("{\"error\":\"unknown field fmt\"}")).contains("older than this build"));
		assertEquals("No answer in time - try again.", ChatRequest.why(504, json("{\"error\":\"provider timeout\",\"code\":\"timeout\"}")));
	}
}
