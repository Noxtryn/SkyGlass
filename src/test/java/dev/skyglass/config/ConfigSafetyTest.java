package dev.skyglass.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 4.10: what protects a player's config - the kept unreadable files, and what a reset leaves alone. */
class ConfigSafetyTest {
	@Test
	void onlyTheNewestUnreadableConfigsStay() {
		List<String> names = List.of("config.json", "config.last-good.json", "config.broken-20261201-101500.json", "config.broken-20261203-090000.json",
				"config.broken-20261202-235959.json", "config.broken-20261130-080000.json", "profiles", "config.broken-notes.txt");
		assertEquals(List.of("config.broken-20261130-080000.json"), GlassConfig.brokenToDrop(names, 3));
		assertEquals(List.of(), GlassConfig.brokenToDrop(names, 4));
		assertEquals(List.of(), GlassConfig.brokenToDrop(List.of("config.json"), 3));
		assertTrue(GlassConfig.brokenName("20261203-090000").startsWith("config.broken-"));
	}

	@Test
	void resetKeepsWhatBelongsToThePlayer() {
		JsonObject start = JsonParser.parseString("{\"rev\":12,\"effects\":1,\"slayerBest\":{},\"favoritePages\":[]}").getAsJsonObject();
		JsonObject now = JsonParser.parseString("{\"rev\":17,\"effects\":2,\"slayerBest\":{\"zombie\":41},\"favoritePages\":[\"Mining\"],\"softCheats\":true}")
				.getAsJsonObject();
		JsonObject out = GlassConfig.resetJson(start, now, Profiles.DATA);
		assertEquals(1, out.get("effects").getAsInt(), "a setting goes back to its start value");
		assertEquals(41, out.getAsJsonObject("slayerBest").get("zombie").getAsInt(), "the player's bests stay");
		assertEquals("Mining", out.getAsJsonArray("favoritePages").get(0).getAsString());
		assertTrue(out.get("softCheats").getAsBoolean(), "what was unlocked stays unlocked");
		assertEquals(12, out.get("rev").getAsInt(), "the start settings keep their own rev, so they are brought up to date");
	}

	@Test
	void playerDataNamesAreFieldsOfTheConfig() throws Exception {
		for (String k : Profiles.DATA) {
			GlassConfig.class.getField(k); // a name that is no field any more would silently protect nothing
		}
		assertFalse(Profiles.DATA.contains("effects"));
	}
}
