package dev.skyglass;

/**
 * Which SkyGlass this is. This is the cheat edition (GitHub only); the legit edition - on GitHub, Modrinth and CurseForge;
 * {@code gradlew build -Pedition=legit} - replaces this class with its own from src/legit (docs/EDITIONS.md).
 */
public final class Edition {
	private Edition() {
	}

	public static final String NAME = "Cheat";

	/** Settings (their fields) this edition does not have: none. */
	public static final java.util.Set<String> WITHOUT = java.util.Set.of();

	public static void init() {
	}

	/** What this edition changes about the settings a new player starts with: nothing. */
	public static void start(dev.skyglass.config.GlassConfig c) {
	}

	/** Whether the player has been asked about the online features (this edition does not ask first). */
	public static boolean online() {
		return true;
	}
}
