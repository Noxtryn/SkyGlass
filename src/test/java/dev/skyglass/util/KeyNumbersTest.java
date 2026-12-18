package dev.skyglass.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * 5.8 (18.12.2026): Minecraft 26.3 counts keys and mouse buttons with other numbers than 26.2 (Backspace 259 there, 42 here; the left button 0 there,
 * 1 here). Code taken over from a built jar had the numbers of one version written in, and Backspace did nothing in the Bazaar search on 26.3. A key is
 * named by its constant ({@code InputConstants.KEY_BACKSPACE}), which each version's build fills in, and a button goes through {@link Mc#button}.
 */
class KeyNumbersTest {
	private static final Pattern KEY = Pattern.compile("(?:\\.key\\(\\)|\\bk|\\bkey|keyCode)\\s*(?:==|!=)\\s*\\d{2,3}\\b");
	private static final Pattern BUTTON = Pattern.compile("\\.button\\(\\)\\s*(?:==|!=)\\s*\\d");

	@Test
	void noKeyOrButtonByNumber() throws Exception {
		Path main = Path.of("src/main/java/dev/skyglass");
		if (!Files.isDirectory(main)) return; // run from somewhere else
		List<String> found = new ArrayList<>();
		try (Stream<Path> all = Files.walk(main)) {
			for (Path p : all.filter(f -> f.toString().endsWith(".java")).toList()) {
				String[] lines = Files.readString(p).split("\n");
				for (int i = 0; i < lines.length; i++) {
					Matcher k = KEY.matcher(lines[i]), b = BUTTON.matcher(lines[i]);
					if (k.find() || b.find()) found.add(main.relativize(p) + ":" + (i + 1) + "  " + lines[i].strip());
				}
			}
		}
		assertEquals(List.of(), found, "keys and mouse buttons by their number only fit one Minecraft version");
	}
}
