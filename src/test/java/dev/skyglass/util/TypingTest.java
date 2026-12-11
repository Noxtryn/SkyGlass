package dev.skyglass.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 8.12.2026: from Minecraft 26.3 on a field that SkyGlass draws itself gets no letters unless it asks for them ({@link Typing}). */
class TypingTest {
	/** Whoever listens for letters in one of the game's menus also says when they are wanted there. (Windows of SkyGlass's own are known by their name.) */
	@Test
	void everyFieldInAMenuAsks() throws Exception {
		Path main = Path.of("src/main/java/dev/skyglass");
		if (!Files.isDirectory(main)) return; // run from somewhere else
		List<Path> listening;
		try (Stream<Path> all = Files.walk(main)) {
			listening = all.filter(p -> p.toString().endsWith(".java") && !p.endsWith("Typing.java") && text(p).contains("allowCharType(")).toList();
		}
		assertTrue(listening.size() >= 4, "found " + listening);
		assertEquals(List.of(), listening.stream().filter(p -> !text(p).contains("Typing.field(")).toList(), "these take letters without asking for them");
	}

	@Test
	void nobodyAsksWithoutAWindow() {
		assertFalse(Typing.wanted(null));
	}

	private static String text(Path p) {
		try {
			return Files.readString(p);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
