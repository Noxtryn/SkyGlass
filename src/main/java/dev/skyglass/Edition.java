package dev.skyglass;

/**
 * Which SkyGlass this is. This is the GitHub edition; the store edition (Modrinth, CurseForge; {@code gradlew build -Pstore})
 * replaces this class with its own from src/store (4.27, docs/STORE.md).
 */
public final class Edition {
	private Edition() {
	}

	public static final String NAME = "GitHub";

	public static void init() {
	}

	/** What this edition changes about the settings a new player starts with: nothing. */
	public static void start(dev.skyglass.config.GlassConfig c) {
	}

	/** Whether the player has been asked about the online features (the GitHub edition does not ask first). */
	public static boolean online() {
		return true;
	}
}
