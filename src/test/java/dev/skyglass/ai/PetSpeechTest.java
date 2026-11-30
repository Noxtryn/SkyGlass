package dev.skyglass.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 10.2: the pet reads only its bubble, and plays the service's WAV as it is. */
class PetSpeechTest {
	@Test
	void cleanText() {
		assertEquals("Geh zum Hub.", PetSpeech.clean("Geh zum **Hub**…  (alles: /sg ai)"));
		assertEquals("See", PetSpeech.clean("See https://wiki.hypixel.net/X  (all of it: /sg ai)"));
		assertEquals(PetSpeech.MAX_TEXT, PetSpeech.clean("a".repeat(900)).length());
	}

	@Test
	void parseWav() {
		byte[] pcm = new byte[4800];
		pcm[0] = 7;
		// the service's format: 24 kHz, 16 bit, mono (built the same way as the mod's own recordings)
		PetSpeech.Wav w = PetSpeech.Wav.parse(PetVoice.wav(pcm, 24000));
		assertNotNull(w);
		assertEquals(24000, w.rate());
		assertEquals(1, w.channels());
		assertEquals(4800, w.pcm().length);
		assertEquals(7, w.pcm()[0]);
		assertNull(PetSpeech.Wav.parse(new byte[100]));
		assertNull(PetSpeech.Wav.parse("{\"error\":\"off\"}".getBytes()));
	}
}
