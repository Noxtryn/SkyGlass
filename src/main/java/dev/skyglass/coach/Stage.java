package dev.skyglass.coach;

import java.util.Locale;

/** How far a profile is, by its SkyBlock level (docs/COACH-PLAN.md; the guide "stages" explains them to the player). */
public enum Stage {
	START("Start", 0), EARLY("Early", 10), MID("Mid", 50), LATE("Late", 150), ENDGAME("Endgame", 280);

	public final String title;
	/** The SkyBlock level it begins with. */
	public final int from;

	Stage(String title, int from) {
		this.title = title;
		this.from = from;
	}

	/** The stage of a SkyBlock level. */
	public static Stage of(double level) {
		Stage at = START;
		for (Stage s : values()) if (level >= s.from) at = s;
		return at;
	}

	/** The stage after this one, or null after the last. */
	Stage next() {
		return this == ENDGAME ? null : values()[ordinal() + 1];
	}

	/** "mid" as the coach's files write it; null for any other word. */
	static Stage named(String word) {
		for (Stage s : values()) if (s.name().toLowerCase(Locale.ROOT).equals(word)) return s;
		return null;
	}

	/** The stage of these facts: by the level; while that is not known, by what else says it (the furthest of them counts). */
	static Stage of(CoachFacts f) {
		double level = f.num("level");
		if (!Double.isNaN(level)) return of(level);
		double hotm = f.atLeast("hotm"), skills = f.atLeast("skillavg"), cata = f.atLeast("cata"), ap = f.atLeast("ap");
		if (hotm >= 7 || skills >= 40 || cata >= 24 || ap >= 900) return LATE;
		if (hotm >= 5 || skills >= 25 || cata >= 9 || ap >= 400) return MID;
		return EARLY;
	}

	/** How many stages this one lies outside of {@code from} .. {@code to}: 0 inside, below it negative, beyond it positive. */
	int outside(Stage from, Stage to) {
		return ordinal() < from.ordinal() ? ordinal() - from.ordinal() : ordinal() > to.ordinal() ? ordinal() - to.ordinal() : 0;
	}
}
