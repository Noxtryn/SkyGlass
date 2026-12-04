package dev.skyglass.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 4.26: what the pet says of a ready answer. */
class AiNotifyTest {
	@Test void theFirstSentence() {
		assertEquals("Glacite Walker findest du in den Glacite Tunnels.", AiNotify.firstSentence("Glacite Walker findest du in den Glacite Tunnels. Dort brauchst du Kälteschutz."));
		assertEquals("Ja. Dein Drill reicht dafür völlig aus.", AiNotify.firstSentence("Ja. Dein Drill reicht dafür völlig aus. Mehr dazu unten."), "a very short one takes the next along");
		assertEquals("Das kostet etwa 1.5M Coins im Bazaar!", AiNotify.firstSentence("Das kostet etwa 1.5M Coins im Bazaar! Und dann?"), "a number's point ends nothing");
		assertEquals("Ohne Punkt am Ende", AiNotify.firstSentence("Ohne Punkt\nam Ende"));
		String longOne = AiNotify.firstSentence("wort ".repeat(80));
		assertTrue(longOne.length() <= 150 && longOne.endsWith("…"), longOne);
		assertEquals("", AiNotify.firstSentence(null));
	}
}
