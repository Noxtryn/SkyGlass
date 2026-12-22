package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.util.Rx;
import org.junit.jupiter.api.Test;

/** 5.8.2: the co-op chat - its tab, and which lines are a member's message (the forms are those of real logs, the names are not). */
class CoopChatTest {
	private static final String ME = "Steve_200";

	private static boolean member(String line) {
		return CoopChat.fromMember(Rx.noCodes(line).strip(), ME, 1_000_000);
	}

	@Test void theTab() {
		assertEquals(ChatChannel.COOP, ChatClassifier.classify("Co-op > [MVP++] Alex: hi", () -> -1));
		assertEquals(ChatChannel.PARTY, ChatClassifier.classify("Party > [MVP++] Alex: hi", () -> -1));
		assertNull(ChatClassifier.classify("Co-op Bank Account", () -> -1));
	}

	@Test void aMembersMessage() {
		assertTrue(member("Co-op > [MVP++] Alex: hi"));
		assertTrue(member("Co-op > Alex: look: here"));
		assertTrue(member("Co-op > [MVP++] \uFFFCI \u2665 ALEX: hi"));
		assertTrue(member("\u00a7bCo-op > \u00a7b\u00a70\u00a7bAlex\u00a7f: hi"));
		assertTrue(member("Co-op > [VIP] Steve_2001: hi"), "a longer name is another player");
	}

	@Test void notAMembersMessage() {
		assertFalse(member("Co-op > [MVP++] Steve_200: hi"), "your own");
		assertFalse(member("\u00a7bCo-op > \u25c6 steve_200\u00a7f: hi"), "your own, with a sign");
		assertFalse(member("[312] [MVP+] Alex: Co-op > Bob: hi"), "public chat that quotes one");
		assertFalse(member("Party > [MVP+] Alex: hi"));
		assertFalse(member("Co-op Auction House"));
	}

	@Test void yourOwnLineUnderAnotherName() {
		CoopChat.sent("on my way", 1_000_000);
		assertFalse(CoopChat.fromMember("Co-op > Captain: on my way", ME, 1_001_000));
		assertTrue(CoopChat.fromMember("Co-op > Alex: on my way", ME, 1_002_000), "only once: the next one is a member's");
		CoopChat.sent("gg", 1_000_000);
		assertTrue(CoopChat.fromMember("Co-op > Alex: gg", ME, 1_020_000), "too late to be the echo");
		CoopChat.sent("", 0);
	}

	@Test void theSoundIsThere() throws Exception {
		try (var list = CoopChat.class.getResourceAsStream("/assets/skyglass/sounds.json"); var ogg = CoopChat.class.getResourceAsStream("/assets/skyglass/sounds/coop_message.ogg")) {
			assertNotNull(list);
			assertTrue(new String(list.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("\"coop_message\""));
			assertNotNull(ogg);
			byte[] b = ogg.readAllBytes();
			assertEquals("OggS", new String(b, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
			assertTrue(new String(b, 0, 64, java.nio.charset.StandardCharsets.ISO_8859_1).contains("vorbis"));
		}
	}
}
