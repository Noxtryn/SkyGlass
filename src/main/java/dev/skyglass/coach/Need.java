package dev.skyglass.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One condition of the coach's files. A term is a number ("skill.mining>=12", "slayer.wolf<4"), an item ("item:HYPERION",
 * "item:ENCHANTED_LAVA_BUCKET*24"), any item of a line ("line:DIVAN_"), a pet ("pet:SCATHA;LEGENDARY"), a tick by hand ("tick:souls"), an
 * island you were on ("been:end"), an event running now ("event:Spooky Festival") or the mayor ("mayor:Cole"). Terms joined by " | " are
 * enough one by one; a list of conditions means all of them ({@link #all}). The answer is yes, no or unknown - never a guess.
 */
public final class Need {
	public enum Answer {
		YES, NO, UNKNOWN
	}

	/** What a condition says now: the answer, how far it is (0 .. 1; NaN when that cannot be told) and the same in words ("34 / 60", ""). */
	public record State(Answer answer, double progress, String label) {
		public boolean yes() {
			return answer == Answer.YES;
		}
	}

	private enum Kind {
		AT_LEAST, BELOW, ITEM, LINE, PET, TICK, BEEN, EVENT, MAYOR
	}

	/** One term: {@code key} is what it is about, {@code n} the number asked for (a pet: its rarity, -1 any). */
	private record Term(Kind kind, String key, double n) {
	}

	private static final Pattern NUMBER = Pattern.compile("^([a-z]+(?:\\.[a-z]+)?)(>=|<)(\\d+(?:\\.\\d+)?)$");
	private static final Pattern ITEM = Pattern.compile("^item:([A-Z0-9_:]+)(?:\\*(\\d+))?$");
	private static final Pattern PET = Pattern.compile("^pet:([A-Z0-9_]+)(?:;([A-Z]+))?$");
	private static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE");
	static final State YES = new State(Answer.YES, 1, "");

	/** The words as the file writes them (for messages and tests). */
	public final String text;
	private final List<Term> terms = new ArrayList<>();

	private Need(String text) {
		this.text = text;
	}

	/** Reads a condition; a term nobody can read is an error of the file ({@link IllegalArgumentException}). */
	public static Need of(String text) {
		Need n = new Need(text.strip());
		for (String part : n.text.split("\\s*\\|\\s*")) n.terms.add(term(part.strip()));
		return n;
	}

	private static Term term(String t) {
		Matcher m = NUMBER.matcher(t);
		if (m.matches()) return new Term(m.group(2).equals("<") ? Kind.BELOW : Kind.AT_LEAST, m.group(1), Double.parseDouble(m.group(3)));
		m = ITEM.matcher(t);
		if (m.matches()) return new Term(Kind.ITEM, m.group(1), m.group(2) == null ? 1 : Integer.parseInt(m.group(2)));
		m = PET.matcher(t);
		if (m.matches()) {
			int rarity = m.group(2) == null ? -1 : RARITIES.indexOf(m.group(2));
			if (m.group(2) == null || rarity >= 0) return new Term(Kind.PET, m.group(1), rarity);
		}
		int colon = t.indexOf(':');
		String key = colon < 0 ? "" : t.substring(colon + 1).strip();
		if (!key.isEmpty()) {
			switch (t.substring(0, colon)) {
				case "line" -> {
					return new Term(Kind.LINE, key, 1);
				}
				case "tick" -> {
					return new Term(Kind.TICK, key, 1);
				}
				case "been" -> {
					return new Term(Kind.BEEN, key, 1);
				}
				case "event" -> {
					return new Term(Kind.EVENT, key, 1);
				}
				case "mayor" -> {
					return new Term(Kind.MAYOR, key, 1);
				}
				default -> {
				}
			}
		}
		throw new IllegalArgumentException("Not a condition: " + t);
	}

	/** What it says for these facts: one term is enough; what is not known is not a no. */
	public State test(CoachFacts f) {
		State best = null;
		boolean unknown = false;
		for (Term t : terms) {
			State s = one(t, f);
			if (s.yes()) return s;
			if (s.answer() == Answer.UNKNOWN) unknown = true;
			if (best == null || order(s.progress()) > order(best.progress())) best = s;
		}
		return new State(unknown ? Answer.UNKNOWN : Answer.NO, best.progress(), best.label());
	}

	private static double order(double progress) {
		return Double.isNaN(progress) ? -1 : progress;
	}

	private static State one(Term t, CoachFacts f) {
		return switch (t.kind()) {
			case AT_LEAST -> {
				double have = f.num(t.key());
				if (Double.isNaN(have)) yield f.atLeast(t.key()) >= t.n() ? YES : new State(Answer.UNKNOWN, Double.NaN, "? / " + number(t.n()));
				if (have >= t.n()) yield new State(Answer.YES, 1, number(have) + " / " + number(t.n()));
				yield new State(Answer.NO, Math.max(0, have / t.n()), number(have) + " / " + number(t.n()));
			}
			case BELOW -> {
				double have = f.num(t.key());
				if (Double.isNaN(have)) yield new State(f.atLeast(t.key()) >= t.n() ? Answer.NO : Answer.UNKNOWN, Double.NaN, "");
				yield new State(have < t.n() ? Answer.YES : Answer.NO, have < t.n() ? 1 : 0, "");
			}
			case ITEM -> {
				long have = f.owns(t.key());
				if (have >= t.n()) yield YES;
				if (!f.itemsSeen) yield new State(Answer.UNKNOWN, Double.NaN, "");
				yield new State(Answer.NO, have / t.n(), t.n() > 1 ? number(have) + " / " + number(t.n()) : "");
			}
			case LINE -> {
				for (String id : f.items.keySet()) if (id.startsWith(t.key())) yield YES;
				yield new State(f.itemsSeen ? Answer.NO : Answer.UNKNOWN, f.itemsSeen ? 0 : Double.NaN, "");
			}
			case PET -> {
				Integer rarity = f.pets.get(t.key());
				if (rarity != null && rarity >= t.n()) yield YES;
				if (rarity == null && !f.petsSeen) yield new State(Answer.UNKNOWN, Double.NaN, "");
				yield new State(Answer.NO, rarity == null ? 0 : 0.5, "");
			}
			case TICK -> f.ticks.containsKey(t.key()) ? YES : new State(Answer.UNKNOWN, Double.NaN, "");
			case BEEN -> f.been.contains(t.key()) ? YES : new State(Answer.UNKNOWN, Double.NaN, "");
			case EVENT -> f.events.contains(t.key()) ? YES : new State(Answer.NO, 0, "");
			case MAYOR -> f.mayor.isEmpty() ? new State(Answer.UNKNOWN, Double.NaN, "") : f.mayor.equalsIgnoreCase(t.key()) ? YES : new State(Answer.NO, 0, "");
		};
	}

	/** All of them: a no counts before an unknown. The progress is the average, the words the only one's - of several, how many are met. */
	public static State all(List<Need> needs, CoachFacts f) {
		if (needs.isEmpty()) return YES;
		if (needs.size() == 1) return needs.get(0).test(f);
		boolean no = false, unknown = false;
		double sum = 0;
		int met = 0;
		for (Need n : needs) {
			State s = n.test(f);
			if (s.yes()) met++;
			no |= s.answer() == Answer.NO;
			unknown |= s.answer() == Answer.UNKNOWN;
			sum += s.yes() ? 1 : Double.isNaN(s.progress()) ? 0 : s.progress();
		}
		return new State(no ? Answer.NO : unknown ? Answer.UNKNOWN : Answer.YES, sum / needs.size(), met + " / " + needs.size());
	}

	/** The numbers this condition asks for that are not known yet ("skill.mining"). */
	List<String> unknown(CoachFacts f) {
		List<String> out = new ArrayList<>();
		for (Term t : terms) if ((t.kind() == Kind.AT_LEAST || t.kind() == Kind.BELOW) && !f.knows(t.key())) out.add(t.key());
		return out;
	}

	/** What it asks of one number ("hotm" of "hotm>=5": 5); NaN when it is not about it. */
	double asks(String key) {
		for (Term t : terms) if (t.kind() == Kind.AT_LEAST && t.key().equals(key)) return t.n();
		return Double.NaN;
	}

	/** The name of the first tick by hand in it, or null. */
	String tick() {
		for (Term t : terms) if (t.kind() == Kind.TICK) return t.key();
		return null;
	}

	/** Whether it is about an event or the mayor: it holds for a while only. */
	boolean season() {
		for (Term t : terms) if (t.kind() == Kind.EVENT || t.kind() == Kind.MAYOR) return true;
		return false;
	}

	/** Every number, item and pet it names, for the test of the files: "num skill.mining", "item HYPERION", "line DIVAN_", "pet SCATHA" ... */
	List<String> refs() {
		List<String> out = new ArrayList<>();
		for (Term t : terms) out.add((t.kind() == Kind.AT_LEAST || t.kind() == Kind.BELOW ? "num" : t.kind().name().toLowerCase(Locale.ROOT)) + " " + t.key());
		return out;
	}

	/**
	 * In words for the player: "Combat 22", "Heart of the Mountain 7 or Mining 30" - the first term that says something; ticks and
	 * visits are left out.
	 */
	String words() {
		StringBuilder b = new StringBuilder();
		for (Term t : terms) {
			String w = switch (t.kind()) {
				case AT_LEAST -> CoachKeys.name(t.key()) + " " + number(t.n());
				case BELOW -> CoachKeys.name(t.key()) + " below " + number(t.n());
				case ITEM -> (t.n() > 1 ? number(t.n()) + "x " : "") + CoachKeys.item(t.key());
				case PET -> CoachKeys.pet(t.key(), t.n() < 0 ? "" : RARITIES.get((int) t.n()));
				case EVENT -> t.key();
				case MAYOR -> "Mayor " + t.key();
				case BEEN -> CoachKeys.island(t.key());
				case LINE, TICK -> "";
			};
			if (w.isEmpty()) continue;
			if (b.length() > 0) b.append(" or ");
			b.append(w);
		}
		return b.toString();
	}

	/** 12,000 - 34.2 - 7. */
	static String number(double v) {
		return v == Math.rint(v) ? String.format(Locale.US, "%,d", (long) v) : String.format(Locale.US, "%,.1f", v);
	}

	@Override
	public String toString() {
		return text;
	}
}
