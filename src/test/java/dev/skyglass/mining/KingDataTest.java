package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** data/kings.json: names from SkyblockRepo (MIT); no rotation until the owner's recordings fill it in. */
class KingDataTest {
	@Test void theShippedFileHasNamesButNoGuessedOrder() throws Exception {
		try (var in = new InputStreamReader(KingTalisman.class.getResourceAsStream("/assets/skyglass/data/kings.json"), StandardCharsets.UTF_8)) {
			var d = KingTalisman.parse(JsonParser.parseReader(in).getAsJsonObject());
			assertTrue(d.names().contains("Emkam"));
			assertEquals(129.5, d.spot().x);
			assertNull(d.rotation(), "the order is not recorded yet");
		}
		assertNotNull(KingTalisman.class.getResource("/assets/skyglass/data/kings.LICENSE.txt"));
	}

	@Test void aRecordedOrderIsUsed() {
		JsonObject o = JsonParser.parseString("{\"names\":[\"A\"],\"order\":[\"A\",\"B\"],\"anchorDay\":10}").getAsJsonObject();
		var d = KingTalisman.parse(o);
		assertEquals("B", d.rotation().kingOn(11));
		assertTrue(d.names().contains("B"));
	}
}
