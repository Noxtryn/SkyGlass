package dev.skyglass.board;

/** Lets a test in another package reach {@link SbXp#gain}. */
public final class SbXpAccess {
	private SbXpAccess() {
	}

	public static String gain(String plain) {
		return SbXp.gain(plain);
	}
}
