package dev.skyglass.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SkyGlass AI without Minecraft: pictures and sources in the chat format, the projects file, the request the service accepts. */
class AiChatTest {
	@TempDir
	Path dir;

	@Test
	void picturesAndSourcesRoundTrip() {
		ChatLog c = ChatLog.start("skyglass", 1_000);
		c.add(new ChatLog.Message("user", "was ist das", 2_000, null, null, List.of("abc-1.jpg", "../x.jpg"), null));
		c.add(new ChatLog.Message("assistant", "Ein Drill.", 3_000, "cloud", null, null,
				List.of(new ChatLog.Source("Fever", "https://wiki.hypixel.net/Fever"), new ChatLog.Source("bad", "javascript:alert(1)"))));
		ChatLog back = ChatLog.fromJson(JsonParser.parseString(c.toJson().toString()).getAsJsonObject());
		assertEquals(List.of("abc-1.jpg"), back.messages().get(0).images(), "no paths in picture names");
		assertEquals(List.of(new ChatLog.Source("Fever", "https://wiki.hypixel.net/Fever")), back.messages().get(1).sources());
	}

	@Test
	void projects() throws Exception {
		Path f = dir.resolve("ai/projects.json");
		Projects p = new Projects(f);
		ChatLog a = new ChatLog("a", "skyglass", 1), b = new ChatLog("b", "skyforge", 1);
		assertEquals("Bingo", p.add("  Bingo "));
		assertEquals("Bingo", p.add("bingo"), "no second project of the same name");
		assertNull(p.add("   "));
		p.put(a, "Bingo");
		p.put(b, "Bingo");
		p.put(a, "Unknown");
		assertEquals("", p.of(a), "an unknown project takes the chat out");
		p.put(a, "Bingo");
		p.save();
		Projects q = new Projects(f);
		assertEquals(List.of("Bingo"), q.names());
		assertEquals("Bingo", q.of(b), "a chat of another mod can be in a project");
		q.rename("Bingo", "Bingo Dezember");
		assertEquals("Bingo Dezember", q.of(a));
		q.remove("Bingo Dezember");
		assertEquals("", q.of(a));
		assertTrue(q.names().isEmpty());
		Files.writeString(f, "{broken");
		assertTrue(new Projects(f).names().isEmpty());
	}

	@Test
	void historyTakesTurnsAndFitsTheLimits() {
		List<ChatLog.Message> m = new ArrayList<>();
		m.add(new ChatLog.Message("user", "q1", 1, null, null));
		m.add(new ChatLog.Message("assistant", "a1", 2, "cloud", null));
		m.add(new ChatLog.Message("user", "q2 failed", 3, null, null));
		m.add(new ChatLog.Message("assistant", "Claude is busy", 4, "error", null));
		m.add(new ChatLog.Message("user", "q3 no answer", 5, null, null));
		List<ChatRequest.Turn> t = ChatRequest.history(m, "  new  ");
		assertEquals(List.of("user:q1", "assistant:a1", "user:new"), t.stream().map(x -> x.role() + ":" + x.text()).toList());

		List<ChatLog.Message> many = new ArrayList<>();
		for (int i = 0; i < 20; i++) {
			many.add(new ChatLog.Message("user", "q" + i, i, null, null));
			many.add(new ChatLog.Message("assistant", "x".repeat(2500), i, "cloud", null));
		}
		List<ChatRequest.Turn> h = ChatRequest.history(many, "last");
		assertTrue(h.size() <= ChatRequest.MAX_MESSAGES);
		assertEquals("user", h.getFirst().role());
		assertEquals("last", h.getLast().text());
		assertTrue(h.stream().mapToInt(x -> x.text().length()).sum() <= ChatRequest.MAX_TOTAL);
		assertEquals("q19", h.get(h.size() - 3).text(), "the newest pairs are kept");
	}

	@Test
	void bodyAndAnswer() {
		JsonObject b = ChatRequest.body("a".repeat(32), "2.6", "Island now: Hub.", List.of(new ChatRequest.Turn("user", "hi")), "/9j/AAAA");
		assertEquals("skyglass", b.get("app").getAsString());
		JsonArray msgs = b.getAsJsonArray("messages");
		assertEquals("/9j/AAAA", msgs.get(0).getAsJsonObject().get("image").getAsString());
		ChatRequest.Answer a = ChatRequest.answer(JsonParser.parseString(
				"{\"text\":\"Hi\",\"sources\":[{\"title\":\"Wiki\",\"url\":\"https://wiki.hypixel.net/X\"}],\"left\":19}").getAsJsonObject());
		assertEquals("Hi", a.text());
		assertEquals(19, a.left());
		assertEquals("https://wiki.hypixel.net/X", a.sources().getFirst().url());
		assertNull(ChatRequest.answer(JsonParser.parseString("{\"error\":\"limit\",\"left\":0}").getAsJsonObject()));
		assertTrue(ChatRequest.why(429, JsonParser.parseString("{\"error\":\"limit\",\"scope\":\"install\",\"left\":0}").getAsJsonObject()).contains("today"));
		assertTrue(ChatRequest.why(503, JsonParser.parseString("{\"code\":\"busy\"}").getAsJsonObject()).contains("busy"));
	}

	@Test
	void lastTalkOfAnotherMod() {
		ChatLog c = new ChatLog("x", "skyforge", 1);
		c.user("was soll ich jetzt forgen", 2);
		c.assistant("Mithril Drill.\nDann Titanium.", 3, "cloud", null);
		c.user("und dann?", 4);
		c.add(new ChatLog.Message("assistant", "Claude is busy", 5, "error", null));
		String t = AiCloud.lastTalk(new AiChats.Item(c, "skyforge", false));
		assertTrue(t.startsWith("Last SkyForge chat (was soll ich jetzt forgen): asked \"und dann?\""), t);
		assertTrue(t.contains("answered \"Mithril Drill. Dann Titanium.\""), "failed answers are left out: " + t);
	}

	@Test
	void playerForSkyCrypt() {
		List<ChatRequest.Turn> t = List.of(new ChatRequest.Turn("user", "schau mein profil an"));
		JsonObject b = ChatRequest.body("a".repeat(32), "2.6", "", t, null, "Some_Player1", "Banana");
		assertEquals("Some_Player1", b.getAsJsonObject("player").get("name").getAsString());
		assertEquals("Banana", b.getAsJsonObject("player").get("profile").getAsString());
		JsonObject odd = ChatRequest.body("a".repeat(32), "2.6", "", t, null, "Some_Player1", "Ban ana");
		assertFalse(odd.getAsJsonObject("player").has("profile"), "a profile the service would turn away is left out");
		assertFalse(ChatRequest.body("a".repeat(32), "2.6", "", t, null, "x y", null).has("player"));
		assertFalse(ChatRequest.body("a".repeat(32), "2.6", "", t, null).has("player"), "off: no name");
	}
}
