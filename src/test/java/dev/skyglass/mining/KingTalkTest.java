package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Recognising a palace King. The "[NPC] Name: text" form and "[NPC] King Yolkar: ..." are from the SkyHanni-REPO (MIT); the talisman line
 * too. What a palace King really says is not recorded yet - the lines with "King Emkam" below test the rule, not a recorded message.
 */
class KingTalkTest {
	private static final Set<String> KNOWN = Set.of("Emkam", "Emmor", "Erren", "Grandan", "Redros");

	@Test void aKingSpeaking() {
		assertEquals("Emkam", KingTalk.speaker("[NPC] King Emkam: Hello there.", KNOWN));
		assertEquals("Redros", KingTalk.speaker("[NPC] Redros: Hello there.", KNOWN));
		// an unknown name with "King" is learned, without it it is anyone
		assertEquals("Newking", KingTalk.speaker("[NPC] King Newking: Hi!", KNOWN));
		assertNull(KingTalk.speaker("[NPC] Garry: Hi!", KNOWN));
	}

	@Test void notAPalaceKing() {
		assertNull(KingTalk.speaker("[NPC] King Yolkar: This egg will help me stomach my pain.", KNOWN));
		assertNull(KingTalk.speaker("Emkam: hi", KNOWN)); // a player, not an NPC
		assertNull(KingTalk.speaker("[NPC] King Emkam", KNOWN));
		assertNull(KingTalk.speaker("Mithril Miner Commission Complete! Visit the King to claim your rewards!", KNOWN));
		assertNull(KingTalk.speaker(null, KNOWN));
	}

	@Test void nameTags() {
		assertEquals("Emmor", KingTalk.onTag("King Emmor", KNOWN));
		assertEquals("Erren", KingTalk.onTag("  Erren ", KNOWN));
		assertNull(KingTalk.onTag("CLICK", KNOWN));
		assertNull(KingTalk.onTag("Garry", KNOWN));
		assertNull(KingTalk.onTag("King Yolkar", KNOWN));
	}

	@Test void theTalisman() {
		assertTrue(KingTalk.talisman("You have received a King Talisman!"));
		assertFalse(KingTalk.talisman("You have received a Hotspot Talisman!"));
	}
}
