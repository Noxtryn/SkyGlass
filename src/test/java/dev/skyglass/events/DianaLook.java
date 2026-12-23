package dev.skyglass.events;

/** Diana's titles for the pictures of look/LookTest (the drawing itself is package private). */
public final class DianaLook {
	private DianaLook() {
	}

	public static final String[] RARE = Diana.RARE;

	public static void shared(String mob) {
		DianaColors.title(mob, "", "Steve  ·  102 71 -45");
	}

	public static void down(String mob) {
		DianaColors.title(mob, "down", "in 12.3s  ·  best 9.8s");
	}
}
