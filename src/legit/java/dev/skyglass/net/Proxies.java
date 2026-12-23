package dev.skyglass.net;

/** Legit edition: no proxies - the game speaks to its servers as Minecraft does, and nothing hooks into its connections. */
public final class Proxies {
	static final String STUB = "skyglass-store-stub";

	private Proxies() {
	}

	/** Whether this edition has proxies at all. */
	public static boolean here() {
		return false;
	}

	public static boolean on() {
		return false;
	}
}
