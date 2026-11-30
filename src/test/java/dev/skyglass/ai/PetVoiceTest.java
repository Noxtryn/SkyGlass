package dev.skyglass.ai;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 10.1: the pet's voice goes out as a plain 16 kHz mono WAV (the service checks the header). */
class PetVoiceTest {
	@Test
	void wavHeader() {
		byte[] pcm = new byte[3200];
		byte[] w = PetVoice.wav(pcm, 16000);
		assertEquals(44 + pcm.length, w.length);
		assertEquals("RIFF", new String(w, 0, 4, StandardCharsets.US_ASCII));
		assertEquals("WAVE", new String(w, 8, 4, StandardCharsets.US_ASCII));
		assertEquals("data", new String(w, 36, 4, StandardCharsets.US_ASCII));
		ByteBuffer b = ByteBuffer.wrap(w).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals(36 + pcm.length, b.getInt(4));
		assertEquals(1, b.getShort(22)); // mono
		assertEquals(16000, b.getInt(24));
		assertEquals(32000, b.getInt(28)); // bytes per second
		assertEquals(16, b.getShort(34));
		assertEquals(pcm.length, b.getInt(40));
	}

	@Test
	void followUpWithinTwoMinutes() {
		long t = 1_000_000L;
		assertTrue(AgentPet.continues(t, t + 30_000));
		assertTrue(AgentPet.continues(t, t + AgentPet.FOLLOW_UP_MS));
		assertFalse(AgentPet.continues(t, t + AgentPet.FOLLOW_UP_MS + 1));
		assertFalse(AgentPet.continues(0, t)); // no chat yet
	}

	@Test
	void heardSentenceForThePet() {
		// what Whisper writes back goes the same way as typed text: "Hey Glassy, öffne Storage 2." → the command part
		assertEquals("öffne Storage 2.", AgentPet.forPet("Hey Glassy, öffne Storage 2.", "Glassy"));
	}
}
