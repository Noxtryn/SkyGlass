package dev.skyglass;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Properties;

/**
 * What only a test build has (24.12.2026): {@code gradlew build -Ppreview=map}. A release is built without it - what stands here waits for something before
 * everyone gets it, and is not shown in the settings until then.
 */
public final class Preview {
	private Preview() {
	}

	/** The minimap: Hypixel's support is to be asked first whether a map of this kind is allowed (docs/MINIMAP-PLAN.md, 5). */
	public static final boolean MAP = has("map");

	private static boolean has(String part) {
		try (InputStream in = Preview.class.getResourceAsStream("/assets/skyglass/edition.properties")) {
			Properties p = new Properties();
			if (in != null) p.load(in);
			return Arrays.asList(p.getProperty("preview", "").trim().split("[, ]+")).contains(part);
		} catch (java.io.IOException e) {
			return false;
		}
	}
}
