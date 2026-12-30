package dev.skyglass.wheel;

import java.util.Locale;

/**
 * One place on the wheel. {@code act}: a command for the server without its slash, or one of SkyGlass's own keys ("@coach"). {@code id}: what the settings keep.
 */
public record Slot(String id, String name, int sign, int rgb, String act) {
	/** Whether it takes you away from here: in a run that would end the run. */
	public boolean leaves() {
		String a = act.toLowerCase(Locale.ROOT);
		return a.startsWith("warp ") || a.equals("hub") || a.equals("is") || a.equals("lobby") || a.startsWith("visit ");
	}

	/** What it does, in the words you would type. */
	public String says() {
		return act.startsWith("@") ? "SkyGlass" : "/" + act;
	}
}
