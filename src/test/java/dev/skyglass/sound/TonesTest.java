package dev.skyglass.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import net.minecraft.sounds.SoundEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyGlass 7, phase 3: every own sound is there, small and playable, and two of them never speak at once. */
class TonesTest {
	@BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test void everyToneIsInTheJar() throws Exception {
		var list = JsonParser.parseReader(new InputStreamReader(Tone.class.getResourceAsStream("/assets/skyglass/sounds.json"))).getAsJsonObject();
		int all = 0;
		for (SoundPack p : SoundPack.values()) for (Tone t : Tone.values()) {
			String path = t.event(p).location().getPath();
			assertEquals("skyglass:" + path, list.getAsJsonObject(path).getAsJsonArray("sounds").get(0).getAsString());
			try (var in = Tone.class.getResourceAsStream("/assets/skyglass/sounds/" + path + ".ogg")) {
				assertNotNull(in, path);
				byte[] b = in.readAllBytes();
				assertEquals("OggS", new String(b, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
				assertEquals(2, b[28 + 11], path + ": both ears");
				assertEquals(48_000, (b[40] & 255) | (b[41] & 255) << 8 | (b[42] & 255) << 16, path);
				all += b.length;
			}
		}
		assertTrue(all < 1_400_000, "all of them are " + all + " bytes");
	}

	@Test void gemstoneBreakIsPositionalAndOnlyPlaysOnce() throws Exception {
		var list = JsonParser.parseReader(new InputStreamReader(Tone.class.getResourceAsStream("/assets/skyglass/sounds.json"))).getAsJsonObject();
		var files = new java.util.HashSet<java.nio.ByteBuffer>();
		for (var event : Tones.GEMS) {
			String path = event.location().getPath();
			assertEquals("skyglass:" + path, list.getAsJsonObject(path).getAsJsonArray("sounds").get(0).getAsString());
			try (var in = Tone.class.getResourceAsStream("/assets/skyglass/sounds/" + path + ".ogg")) {
				assertNotNull(in, path);
				byte[] data = in.readAllBytes();
				assertEquals("OggS", new String(data, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
				assertEquals(1, data[39], "mono for the game's positional sound");
				assertEquals(48_000, java.nio.ByteBuffer.wrap(data).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt(40));
				files.add(java.nio.ByteBuffer.wrap(data));
			}
		}
		assertEquals(4, files.size());
		var breaks = new Tones.Breaks();
		var pos = new net.minecraft.core.BlockPos(1, 2, 3);
		assertTrue(breaks.first(pos, 1000));
		assertFalse(breaks.first(pos, 1050));
		assertTrue(breaks.first(pos.above(), 1051));
	}

	@Test void theMiningSoundsAreInTheJar() throws Exception {
		var list = JsonParser.parseReader(new InputStreamReader(Tone.class.getResourceAsStream("/assets/skyglass/sounds.json"))).getAsJsonObject();
		var all = new java.util.ArrayList<net.minecraft.sounds.SoundEvent>();
		Tones.STYLES.forEach(all::addAll);
		assertEquals(Tones.GEM_NAMES.length * 4, all.size());
		for (var m : Tones.Mining.values()) all.add(m.event);
		for (int i = 0; i < all.size(); i++) {
			String path = all.get(i).location().getPath();
			assertEquals("skyglass:" + path, list.getAsJsonObject(path).getAsJsonArray("sounds").get(0).getAsString());
			try (var in = Tone.class.getResourceAsStream("/assets/skyglass/sounds/" + path + ".ogg")) {
				assertNotNull(in, path);
				byte[] b = in.readAllBytes();
				assertEquals("OggS", new String(b, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
				assertEquals(i < Tones.GEM_NAMES.length * 4 ? 1 : 2, b[39], path + ": a break is heard where it is, so it is mono");
			}
		}
	}

	/** Every mineshaft another one: never the same twice in a row, never the kick, and each of the nine within nine draws of a full bag. */
	@Test void aNewBreakInEveryMineshaft() {
		var bag = new java.util.ArrayList<Integer>();
		var random = new java.util.Random(5);
		int now = 1;
		var heard = new java.util.HashSet<Integer>();
		for (int i = 0; i < 500; i++) {
			int next = Tones.draw(bag, now, random);
			assertTrue(next != now && next != 2 && next >= 0 && next < Tones.GEM_NAMES.length);
			heard.add(now = next);
		}
		assertEquals(Tones.GEM_NAMES.length - 1, heard.size());
	}

	@Test void fourDifferentBreaksAndNoRepeatBetweenGroups() {
		var variants = new Tones.Variants();
		var random = new java.util.Random(27);
		int previous = -1;
		for (int group = 0; group < 100; group++) {
			var played = new java.util.HashSet<Integer>();
			for (int i = 0; i < Tones.GEMS.size(); i++) {
				int next = variants.next(random);
				assertTrue(next >= 0 && next < Tones.GEMS.size());
				assertTrue(played.add(next));
				assertFalse(previous == next);
				previous = next;
			}
			assertEquals(4, played.size());
		}
	}

	@Test void delayedGemstoneUpdatesSurviveSwitchingAimButNotChangingWorlds() {
		var breaks = new Tones.Breaks();
		var a = new net.minecraft.core.BlockPos(4, 10, 290);
		var b = a.above();
		breaks.world(new Object());
		breaks.aim(a, 1000);
		breaks.aim(b, 1050);
		assertTrue(breaks.recent(a, 1220));
		assertFalse(breaks.recent(a.below(), 1220));
		assertTrue(breaks.first(a, 1220));
		assertTrue(breaks.first(b, 1230));
		assertFalse(breaks.first(a, 1250));
		assertFalse(breaks.recent(a, 1501));
		breaks.world(new Object());
		assertFalse(breaks.recent(b, 1501));
	}

	@Test void aPackThatIsNotThereIsTheFirst() {
		var c = dev.skyglass.config.GlassConfig.get();
		String was = c.soundPack;
		try {
			c.soundPack = "rave";
			assertEquals(SoundPack.RAVE, SoundPack.chosen());
			c.soundPack = "no such";
			assertEquals(SoundPack.NEON, SoundPack.chosen());
			c.soundPack = null;
			assertEquals(SoundPack.NEON, SoundPack.chosen());
		} finally {
			c.soundPack = was;
		}
	}

	@Test void eachSoundOfTheGameHasItsOwn() {
		assertEquals(Tone.DONE, Tones.of(SoundEvents.PLAYER_LEVELUP));
		assertEquals(Tone.ALERT, Tones.of(SoundEvents.NOTE_BLOCK_PLING.value()));
		assertEquals(Tone.TICK, Tones.of(SoundEvents.UI_BUTTON_CLICK.value()));
		assertEquals(null, Tones.of(SoundEvents.NOTE_BLOCK_HAT.value()), "a beat stays the game's");
	}

	@Test void ofTwoAtOnceTheOneWithMoreToSayIsHeard() {
		Tones.Gate g = new Tones.Gate();
		assertTrue(g.lets(Tone.RARE, 1, 1000));
		assertFalse(g.lets(Tone.DONE, 1, 1000));
		assertTrue(g.lets(Tone.ALERT, 1, 1010), "a warning always");
		assertFalse(g.lets(Tone.TICK, 1, 1100));
		assertTrue(g.lets(Tone.TICK, 1, 1200));
		assertFalse(g.lets(Tone.TICK, 1, 1210), "the same one twice");
		assertTrue(g.lets(Tone.TICK, 1.2f, 1215), "a melody goes through");
	}

	/** Whoever plays past this one place would sound foreign beside the others. */
	@Test void nobodyPlaysPastIt() throws Exception {
		java.nio.file.Path src = java.nio.file.Path.of("src/main/java/dev/skyglass");
		if (!java.nio.file.Files.isDirectory(src)) return;
		java.util.Set<String> may = java.util.Set.of("Tones.java", "Professor.java", "Livid.java"); // the last two count beats
		try (var files = java.nio.file.Files.walk(src)) {
			for (var f : files.filter(p -> p.toString().endsWith(".java") && !may.contains(p.getFileName().toString())).toList())
				assertFalse(java.nio.file.Files.readString(f).contains(".playSound("), f.toString());
		}
	}
}
