package dev.skyglass.dungeon;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Professor's fight as far as it can be counted, in server ticks: his lines and the name tags go in, what comes next and when comes out. No game in here.
 * <p>
 * <b>Fire Freeze.</b> The staff freezes what stands in its circle five seconds after the cast. The Professor says that his Guardians are beaten, floats down out
 * of his barrier and stands on the floor 175 ticks after that line (measured 26.12.2026 on Master Mode runs); only there does it hold him. So the staff has to be
 * cast 100 ticks before that - and your ping earlier, because his line needs its way to you and your click its way back.
 */
final class ProfessorFight {
	/** Counted from the line that his Guardians are beaten: his next line, his landing, and how long he may stand before the freeze has him. */
	static final int SECOND_LINE = 61, LANDING = 175, SETTLE = 5;
	/** The staff: from the cast to the freeze, how long that lasts, its circle. */
	static final int CHARGE = 100, FROZEN = 200;
	static final double CIRCLE = 5;
	/** From "I see. You have forced me ..." until the giant can be hit. */
	static final int GIANT = 174;

	static final String BOSS = "[BOSS] The Professor: ";
	private static final String BEATEN = "Oh? You found my Guardians' one weakness?", NEXT = "Even if you took my barrier down, I can still fight.",
			ULTIMATE = "I see. You have forced me to use my ultimate technique.";
	/** "☠ 06s ☠" over a Guardian that comes back, "⚠ CHARGING BEAM 08s ⚠" over the Laser Guardian. */
	private static final Pattern BACK = Pattern.compile("[^\\p{L}\\p{N}]*(\\d{1,2})s[^\\p{L}\\p{N}]*"), BEAM = Pattern.compile("CHARGING BEAM (\\d{1,2})s");

	enum Kind { CAST, CHARGING, FROZEN, MISSED, GIANT, DOWN, ATTACK }

	/** What the timer shows: seconds left of how many. */
	record Timer(Kind kind, String label, double left, double of) {
	}

	/** An attack that was announced: what to do about it. */
	enum Attack {
		DISCHARGE("Chaos Guardian is preparing to use Discharge", "MOVE AWAY", "Chaos Guardian: Discharge", 0xB678FF),
		HEAL("is preparing to heal its teammates with Giga Heal", "GIGA HEAL", "Hit the Healthy Guardian", 0x6BE68A),
		TNT("is preparing a volley of TNT", "TNT RAIN", "Keep moving", 0xFFA94A),
		BEAM("Laser Guardian is charging up their Focus Beam", "FOCUS BEAM", "The Laser Guardian charges", 0xFF6B6B);

		final String said, title, todo;
		final int rgb;

		Attack(String said, String title, String todo, int rgb) {
			this.said = said;
			this.title = title;
			this.todo = todo;
			this.rgb = rgb;
		}

		static Attack of(String line) {
			for (Attack a : values()) if (line.contains(a.said)) return a;
			return null;
		}
	}

	private final boolean master;
	private double beaten = Double.NaN, ultimate = Double.NaN, healAt = Double.NaN, cast = Double.NaN;
	private boolean tooFar;
	private int down, first, beam;

	ProfessorFight(boolean master) {
		this.master = master;
	}

	/** A line of the chat, with the moment it came. */
	void line(String text, double at) {
		if (text.startsWith(BOSS)) {
			String said = text.substring(BOSS.length());
			if (said.startsWith(BEATEN)) begin(at);
			else if (said.startsWith(NEXT) && !(at - beaten < 200)) begin(at - SECOND_LINE); // the first one was missed
			else if (said.startsWith(ULTIMATE)) {
				beaten = cast = Double.NaN;
				ultimate = at;
			}
		} else if (Attack.of(text) == Attack.HEAL) healAt = at + heal();
		else if (text.startsWith("This ability is on cooldown") || text.startsWith("You do not have enough mana")) {
			if (at - cast < 40) cast = Double.NaN; // that click was none
		}
	}

	private void begin(double at) {
		beaten = at;
		ultimate = cast = healAt = Double.NaN;
		tooFar = false;
		down = first = beam = 0;
	}

	/** Seconds until the heal goes off after its warning. */
	private int heal() {
		return (master ? 8 : 10) * 20;
	}

	/** The name tags around: how many Guardians are down, when the first one is back, whether the beam charges. */
	void tags(Iterable<String> tags) {
		int n = 0, min = Integer.MAX_VALUE, charging = 0;
		for (String t : tags) {
			Matcher m = BACK.matcher(t);
			if (m.matches()) {
				n++;
				min = Math.min(min, Integer.parseInt(m.group(1)));
				continue;
			}
			Matcher b = BEAM.matcher(t);
			if (b.find()) charging = Integer.parseInt(b.group(1));
		}
		down = n;
		first = n == 0 ? 0 : min;
		beam = charging;
	}

	/** Ticks since his Guardians were beaten (NaN: they are not). */
	double since(double now) {
		return now - beaten;
	}

	/** Ticks until the staff has to be cast, for a landing that many ticks after his line, your ping and what you add yourself. NaN: nothing to count. */
	double castIn(double now, double landing, double pingTicks, double earlier) {
		return beaten + landing + SETTLE - CHARGE - pingTicks - earlier - now;
	}

	/** You used the staff. */
	void cast(double at) {
		if (since(at) >= 0 && since(at) < 400 && !(at - cast < CHARGE)) {
			cast = at;
			tooFar = false;
		}
	}

	boolean casting() {
		return cast == cast;
	}

	/** The moment the freeze shows on your screen. */
	double freezeAt(double pingTicks) {
		return cast + pingTicks + CHARGE;
	}

	/** Where he was when it froze: outside your circle, or not down yet. */
	void missed() {
		tooFar = true;
	}

	/** What counts most right now, or null. */
	Timer timer(double now, double landing, double pingTicks, double earlier, boolean freeze, boolean others) {
		if (freeze) {
			if (casting()) {
				double in = freezeAt(pingTicks) - now;
				if (in > 0) return new Timer(Kind.CHARGING, "Freezes in", in / 20, CHARGE / 20.0);
				if (in > -30 && tooFar) return new Timer(Kind.MISSED, "Missed him", 0, 0);
				if (in > -FROZEN && !tooFar) return new Timer(Kind.FROZEN, "Frozen", (FROZEN + in) / 20, FROZEN / 20.0);
			} else {
				double in = castIn(now, landing, pingTicks, earlier);
				if (in > -24) return new Timer(Kind.CAST, "Fire Freeze", Math.max(0, in) / 20, (landing + SETTLE - CHARGE) / 20);
			}
		}
		if (!others) return null;
		double giant = ultimate + GIANT - now;
		if (giant > 0) return new Timer(Kind.GIANT, "Giant", giant / 20, GIANT / 20.0);
		if (beaten == beaten || ultimate == ultimate) return null; // the Guardians are done with
		if (down > 0 && down < 4) return new Timer(Kind.DOWN, down + " of 4 down", first, master ? 7 : 10);
		double heal = healAt - now;
		if (heal > 0) return new Timer(Kind.ATTACK, "Giga Heal", heal / 20, heal() / 20.0);
		if (beam > 0) return new Timer(Kind.ATTACK, "Focus Beam", beam, master ? 10 : 15);
		return null;
	}

	/**
	 * Finds the moment he stands: he floats, drops at least two blocks and rests. Only a moment near the known one counts, so a wrong tag cannot spoil the timer.
	 */
	static final class Landing {
		private static final int FROM = 140, EARLIEST = 160, LATEST = 200, REST = 4;
		private double top = Double.NEGATIVE_INFINITY, last = Double.NaN, rest = Double.NaN;
		private boolean done;

		/** @return the tick of his landing, once it is sure; NaN until then and ever after */
		double feed(double since, double y) {
			if (done || !(since >= FROM)) return Double.NaN;
			if (since > LATEST + REST) {
				done = true;
				return Double.NaN;
			}
			boolean still = Math.abs(y - last) < 0.02;
			last = y;
			top = Math.max(top, y);
			if (!still || top - y < 2) {
				rest = since; // the first look at a new height: from here on he may rest
				return Double.NaN;
			}
			if (since - rest < REST) return Double.NaN;
			done = true;
			return rest >= EARLIEST && rest <= LATEST ? rest : Double.NaN;
		}
	}

	/** The middle of what was measured, the known value being the first of them. */
	static double middle(List<Double> seen) {
		List<Double> all = new ArrayList<>(seen);
		if (all.size() < 3) all.add((double) LANDING);
		all.sort(null);
		int n = all.size();
		return n % 2 == 1 ? all.get(n / 2) : (all.get(n / 2 - 1) + all.get(n / 2)) / 2;
	}
}
