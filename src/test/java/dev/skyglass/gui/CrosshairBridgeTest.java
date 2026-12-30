package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import net.minecraft.client.CameraType;
import org.junit.jupiter.api.Test;

/** In which views your own crosshair is drawn: what ScaleMe's settings say, and nothing when they say nothing. */
class CrosshairBridgeTest {
	private static String choice(String json) {
		return CrosshairBridge.choice(JsonParser.parseString(json));
	}

	@Test
	void readsScaleMesChoice() {
		assertEquals("BOTH", choice("{\"modEnabled\": true, \"thirdPersonCrosshair\": \"BOTH\", \"thirdPersonDistance\": 4.0}"));
		assertEquals("BACK", choice("{\"thirdPersonCrosshair\": \"BACK\"}"));
		assertEquals("OFF", choice("{\"modEnabled\": false, \"thirdPersonCrosshair\": \"BOTH\"}"), "ScaleMe is switched off there");
		assertEquals("OFF", choice("{\"modEnabled\": true}"));
		assertEquals("OFF", choice("{\"thirdPersonCrosshair\": null}"));
		assertEquals("OFF", choice("[]"));
		assertEquals("OFF", CrosshairBridge.choice(null));
	}

	@Test
	void onlyTheViewsScaleMeShowsOneIn() {
		assertTrue(CrosshairBridge.shows("BOTH", CameraType.THIRD_PERSON_BACK) && CrosshairBridge.shows("BOTH", CameraType.THIRD_PERSON_FRONT));
		assertTrue(CrosshairBridge.shows("BACK", CameraType.THIRD_PERSON_BACK) && !CrosshairBridge.shows("BACK", CameraType.THIRD_PERSON_FRONT));
		assertTrue(CrosshairBridge.shows("FRONT", CameraType.THIRD_PERSON_FRONT) && !CrosshairBridge.shows("FRONT", CameraType.THIRD_PERSON_BACK));
		for (CameraType view : CameraType.values()) assertFalse(CrosshairBridge.shows("OFF", view) || CrosshairBridge.shows("SOMETHING_NEW", view), view.name());
		for (String all : new String[] {"BOTH", "BACK", "FRONT"}) assertFalse(CrosshairBridge.shows(all, CameraType.FIRST_PERSON), "first person needs no bridge");
	}
}
