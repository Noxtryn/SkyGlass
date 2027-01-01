package dev.skyglass.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.skyglass.board.Island;
import java.io.InputStreamReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AmbienceTest {
	@BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	/** Every loop is in the jar, streamed (twenty seconds are not kept in memory) and small. */
	@Test void everyAirIsInTheJar() throws Exception {
		var list = JsonParser.parseReader(new InputStreamReader(Ambience.class.getResourceAsStream("/assets/skyglass/sounds.json"))).getAsJsonObject();
		int all = 0;
		for (var air : Ambience.Air.values()) {
			String path = air.event.location().getPath();
			var sound = list.getAsJsonObject(path).getAsJsonArray("sounds").get(0).getAsJsonObject();
			assertEquals("skyglass:" + path, sound.get("name").getAsString());
			assertTrue(sound.get("stream").getAsBoolean());
			try (var in = Ambience.class.getResourceAsStream("/assets/skyglass/sounds/" + path + ".ogg")) {
				assertNotNull(in, path);
				byte[] b = in.readAllBytes();
				assertEquals("OggS", new String(b, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
				all += b.length;
			}
		}
		assertTrue(all < 2_200_000, "all of them are " + all + " bytes");
	}

	@Test void eachIslandHasItsAir() {
		assertEquals(Ambience.Air.ICE, Ambience.of(Island.MINESHAFT));
		assertEquals(Ambience.Air.EMBER, Ambience.of(Island.CRIMSON));
		assertNull(Ambience.of(Island.UNKNOWN));
	}
}
