package dev.skyglass.data;

/** Store edition: no updater of its own - the platform it came from keeps it up to date. */
public final class UpdateCheck {
	static final String STUB = "skyglass-store-stub";

	private UpdateCheck() {
	}

	public static final String PAGE = "";

	public static void init() {
	}

	public static void ask() {
	}

	public static boolean available() {
		return false;
	}

	public static String latest() {
		return null;
	}

	public static String status() {
		return "Updates come from where you got SkyGlass";
	}
}
