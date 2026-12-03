package dev.skyglass.settings;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class VisualShaderResourcesTest {
	@Test void shaderPassesUseMinecraftPostChainSchema() throws Exception {
		try (var input = getClass().getResourceAsStream("/assets/skyglass/post_effect/visuals.json")) {
			assertNotNull(input);
			var config = PostChainConfig.CODEC.parse(JsonOps.INSTANCE,
					JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))).getOrThrow();
			assertEquals(2, config.passes().size());
			assertEquals(Identifier.fromNamespaceAndPath("skyglass", "post/visuals"), config.passes().getFirst().fragmentShaderId());
			assertEquals(Identifier.withDefaultNamespace("main"), config.passes().getLast().outputTarget());
		}
	}
}
