package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 4.23: the service's events while a question runs. */
class AiLiveTest {
	private static JsonObject e(String json) {
		return JsonParser.parseString(json).getAsJsonObject();
	}

	@Test void gathersStepsThinkingAndText() {
		AiLive live = new AiLive();
		live.event(e("{\"t\":\"step\",\"kind\":\"think\",\"label\":\"Thinking\"}"), 1_000);
		live.event(e("{\"t\":\"think\",\"d\":\"The player asks \"}"), 1_100);
		live.event(e("{\"t\":\"think\",\"d\":\"about walkers.\"}"), 1_200);
		live.event(e("{\"t\":\"text\",\"d\":\"Let me look.\"}"), 2_000);
		live.event(e("{\"t\":\"step\",\"kind\":\"search\",\"label\":\"Searching the wiki: walker\"}"), 4_000);
		live.event(e("{\"t\":\"reset\"}"), 9_000);
		live.event(e("{\"t\":\"text\",\"d\":\"In the tunnels.\"}"), 9_500);
		AiLive.View v = live.view();
		assertEquals("The player asks about walkers.", v.thinking());
		assertEquals("In the tunnels.", v.text(), "what came before the reset was not the answer");
		assertEquals(List.of("Thinking  · 3 s", "Searching the wiki: walker  · 6 s"), AiLive.lines(v.steps(), 10_000));
		assertEquals("2 steps  · 9 s", AiLive.summary(v.steps(), 10_000));
		long before = v.version();
		live.event(e("{\"t\":\"unknown\"}"), 10_000);
		assertEquals(before, live.view().version());
		live.reset();
		assertTrue(live.view().empty());
	}

	@Test void readsTheStreamUpToItsEnd() throws Exception {
		String stream = ": still here\n\ndata: {\"t\":\"step\",\"kind\":\"think\",\"label\":\"Thinking\"}\n\ndata: not json\n\ndata: {\"t\":\"text\",\"d\":\"a\"}\n\n"
				+ "data: {\"t\":\"done\",\"status\":200,\"body\":{\"text\":\"a\"}}\n\ndata: {\"t\":\"text\",\"d\":\"late\"}\n";
		List<String> seen = new ArrayList<>();
		JsonObject done = AiLive.read(new BufferedReader(new StringReader(stream)), o -> seen.add(o.get("t").getAsString()));
		assertEquals(200, done.get("status").getAsInt());
		assertEquals(List.of("step", "text"), seen);
		assertNull(AiLive.read(new BufferedReader(new StringReader("data: {\"t\":\"text\",\"d\":\"cut\"}\n")), o -> { }), "a stream that broke off has no end");
	}
}
