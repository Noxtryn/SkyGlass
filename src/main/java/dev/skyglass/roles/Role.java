package dev.skyglass.roles;

/**
 * The roles of the people who use SkyGlass (3.4, docs/PARTY-ROLES-PLAN.md part B - asked for, 1.12.2026). Everyone begins as New and
 * climbs with the days since the first sign-in <b>and</b> the hours played with the mod - both have to be there. Friend is given by
 * the owner, Owner is the owner. Each role has its colour; from Legend on it is a gradient, and only Friend and Owner are bold.
 * <p>
 * What a role may do with its own name (Chroma, part C) grows with it: {@link #may}. Pure, no Minecraft (tested).
 */
public enum Role {
	NEW("New", 0, 0, false, false, 0x9AA5B1),
	MEMBER("Member", 3, 5, false, false, 0x5BEA6A),
	REGULAR("Regular", 14, 25, false, false, 0x4DA3FF),
	VETERAN("Veteran", 30, 75, false, false, 0xB07CFF),
	ELITE("Elite", 60, 200, false, false, 0xFFC93A),
	LEGEND("Legend", 120, 500, false, false, 0xFF8A3D, 0xFF4FA3),
	MYTHIC("Mythic", 240, 1000, true, false, 0x35E0FF, 0xA06BFF, 0xFF5FC8),
	FRIEND("Friend", -1, -1, false, true, 0xFF69B4, 0xFFFFFF),
	OWNER("Owner", -1, -1, true, true, 0xFF3B3B, 0xFFC93A);

	/** What a role may do with its own name. */
	public enum Right {
		COLOR, TWO_COLORS, GRADIENT, MOVING, SYMBOLS, TEXT, BOLD
	}

	public final String title;
	/** The days since the first sign-in and the hours played it takes (-1: it is given, not earned). */
	public final int days, hours;
	public final boolean moving, bold;
	private final int[] colors;

	Role(String title, int days, int hours, boolean moving, boolean bold, int... colors) {
		this.title = title;
		this.days = days;
		this.hours = hours;
		this.moving = moving;
		this.bold = bold;
		this.colors = colors;
	}

	public boolean earned() {
		return days >= 0;
	}

	public boolean gradient() {
		return colors.length > 1;
	}

	/** The role's one colour (the first of a gradient). */
	public int color() {
		return colors[0];
	}

	/**
	 * The colour at a place along a text (0 its start, 1 its end) at a time: the role's gradient, running along the text for the
	 * roles whose colours move.
	 */
	public int colorAt(float t, long ms) {
		return blend(colors, t, moving ? (ms % 4000L) / 4000f : 0f, moving);
	}

	/** The role the days and hours have earned (an achievement point counts as one more day and two more hours). */
	public static Role earned(long daysSince, double hoursPlayed, int points) {
		long d = daysSince + points;
		double h = hoursPlayed + points * 2.0;
		Role best = NEW;
		for (Role r : values()) if (r.earned() && d >= r.days && h >= r.hours) best = r;
		return best;
	}

	/** The next role to earn, or null on the last step (and for the given roles). */
	public Role next() {
		if (!earned() || this == MYTHIC) return null;
		return values()[ordinal() + 1];
	}

	/** How far towards the next role, 0..1: the smaller of the share of days and the share of hours (both are needed). */
	public static float progress(Role now, long daysSince, double hoursPlayed, int points) {
		Role n = now.next();
		if (n == null) return 1f;
		double d = (daysSince + points - now.days) / (double) Math.max(1, n.days - now.days);
		double h = (hoursPlayed + points * 2.0 - now.hours) / Math.max(1, n.hours - now.hours);
		return (float) Math.max(0, Math.min(1, Math.min(d, h)));
	}

	/** Whether a role may use a right over its own name: more with every step, everything for Friend and Owner. */
	public boolean may(Right right) {
		if (!earned()) return true;
		return switch (right) {
			case COLOR -> ordinal() >= MEMBER.ordinal();
			case TWO_COLORS -> ordinal() >= REGULAR.ordinal();
			case GRADIENT -> ordinal() >= VETERAN.ordinal();
			case MOVING -> ordinal() >= ELITE.ordinal();
			case SYMBOLS -> ordinal() >= LEGEND.ordinal();
			case TEXT, BOLD -> ordinal() >= MYTHIC.ordinal();
		};
	}

	/** The role with that name ("friend", "Mythic"), or null. */
	public static Role of(String name) {
		if (name == null) return null;
		for (Role r : values()) if (r.name().equalsIgnoreCase(name) || r.title.equalsIgnoreCase(name)) return r;
		return null;
	}

	/**
	 * A colour of a gradient: {@code t} along it (0..1), shifted by {@code shift} (0..1) when it moves - a moving gradient runs round
	 * (its end meets its start), a still one goes from the first colour to the last.
	 */
	public static int blend(int[] colors, float t, float shift, boolean loop) {
		int n = colors.length;
		if (n == 1) return colors[0];
		float p;
		int segments;
		if (loop) {
			p = t * 0.6f - shift; // a little more than half a round along the text
			p -= (float) Math.floor(p);
			segments = n;
		} else {
			p = Math.max(0f, Math.min(1f, t));
			segments = n - 1;
		}
		float x = p * segments;
		int i = Math.min(segments - 1, (int) x);
		float f = x - i;
		int a = colors[i % n], b = colors[(i + 1) % n];
		int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * f);
		int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * f);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * f);
		return r << 16 | g << 8 | bl;
	}
}
