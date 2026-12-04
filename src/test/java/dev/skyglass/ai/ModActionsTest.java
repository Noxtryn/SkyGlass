package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** 4.25: the words of the AI's own tools. */
class ModActionsTest {
	@Test void cornersAndCardsByTheirNames() {
		assertArrayEquals(new float[]{1, 0}, ModActions.corner("Top Right"));
		assertArrayEquals(new float[]{.5f, 1}, ModActions.corner("bottom"));
		assertNull(ModActions.corner("somewhere"));
		assertEquals("board", ModActions.card("scoreboard").id());
		assertEquals("pet", ModActions.card("pet").id(), "the exact id wins over names that contain it");
		assertEquals("hollows_map", ModActions.card("hollows map").id(), "one name that holds the words");
		assertNull(ModActions.card("a"), "words that fit many cards fit none");
	}

	@Test void aStepSaysWhatHappens() {
		ChatRequest.Call set = new ChatRequest.Call("1", ModActions.SETTINGS, JsonParser.parseString("{\"operation\":\"set\"}").getAsJsonObject());
		assertEquals("Changing settings", ClientTools.label(java.util.List.of(set)));
		assertEquals("Arranging the HUD", ClientTools.label(java.util.List.of(new ChatRequest.Call("2", ModActions.HUD, null))));
	}
}
