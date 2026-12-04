package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.config.GlassConfig;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** 4.14: the rules for settings that are easy to break without noticing. */
class SettingsRulesTest {
	/** The settings list names blocks and items: Minecraft's registries have to be there first. */
	@org.junit.jupiter.api.BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test void everyKeyOfTheStartSettingsIsASetting() throws Exception {
		JsonObject start;
		try (Reader in = new InputStreamReader(GlassConfig.class.getResourceAsStream("/assets/skyglass/default-config.json"), StandardCharsets.UTF_8)) {
			start = JsonParser.parseReader(in).getAsJsonObject();
		}
		List<String> unknown = new ArrayList<>();
		for (String key : start.keySet()) {
			try {
				Field f = GlassConfig.class.getField(key);
				if (Modifier.isStatic(f.getModifiers()) || Modifier.isTransient(f.getModifiers())) unknown.add(key);
			} catch (NoSuchFieldException e) {
				unknown.add(key);
			}
		}
		assertEquals(List.of(), unknown, "keys of default-config.json that no field of GlassConfig takes");
	}

	@Test void noSettingStandsInTheAppTwice() {
		Map<String, List<String>> byTitleAndPage = new TreeMap<>();
		for (Opt o : Catalog.all()) {
			if (!o.feature) continue;
			byTitleAndPage.computeIfAbsent(o.title, k -> new ArrayList<>()).add(o.owner().title);
		}
		byTitleAndPage.values().removeIf(pages -> pages.size() < 2);
		assertEquals("{}", byTitleAndPage.toString(), "features that are listed more than once");
	}
}
