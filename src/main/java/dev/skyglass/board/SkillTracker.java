package dev.skyglass.board;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the skill XP SkyBlock puts into the action bar ("+12.3 Mining (45.6%)" or "+12 Mining (123/1,000)") and turns it into
 * "XP per hour" and "time to the next level" for whatever skill is being trained right now.
 */
public final class SkillTracker {
	private static final Pattern PERCENT = Pattern.compile("\\+([\\d.,]+)\\s+([A-Z][a-z]+)\\s+\\(([\\d.,]+)%\\)");
	private static final Pattern ABSOLUTE = Pattern.compile("\\+([\\d.,]+)\\s+([A-Z][a-z]+)\\s+\\(([\\d.,]+)/([\\d.,]+[kKmMbB]?)\\)");
	/** How long after the last gain a skill still counts as "being trained". */
	public static final long ACTIVE_MS = 45_000;
	private static final long WINDOW_MS = 10 * 60_000L;

	public record Info(String skill, double pct, double pctPerHour, double xpPerHour, long etaMs, double lastGain, boolean active) {
	}

	private record Sample(long t, double gain, double pct, double cur, double need) {
	}

	/** When each skill last gained XP (wall clock), whatever this tracker shows (2.2). */
	public static final java.util.Map<String, Long> LAST_XP = new java.util.concurrent.ConcurrentHashMap<>();

	private String skill = "";
	private final ArrayList<Sample> samples = new ArrayList<>();
	private long lastAt;
	private double lastGain;
	private String lastKey = "";
	private long lastKeyAt;

	public void reset() {
		skill = "";
		samples.clear();
		lastAt = 0;
		lastKey = "";
	}

	/** Feed every action bar text. Repeats of the same message (the bar is re-sent for a few seconds) are ignored. */
	public void onActionBar(String text) {
		if (text == null) return;
		String s = BoardParser.clean(text);
		double gain;
		String name;
		double pct = Double.NaN;
		double cur = Double.NaN;
		double need = Double.NaN;
		Matcher m = PERCENT.matcher(s);
		if (m.find()) {
			gain = BoardParser.number(m.group(1));
			name = m.group(2);
			pct = BoardParser.number(m.group(3));
		} else if ((m = ABSOLUTE.matcher(s)).find()) {
			gain = BoardParser.number(m.group(1));
			name = m.group(2);
			cur = BoardParser.number(m.group(3));
			need = BoardParser.number(m.group(4));
			if (!Double.isNaN(cur) && !Double.isNaN(need) && need > 0) pct = cur / need * 100.0;
		} else return;
		if (Double.isNaN(gain) || Double.isNaN(pct)) return;
		LAST_XP.put(name, System.currentTimeMillis()); // 2.2: what you are doing right now, for the profit tracker
		long now = Rates.now();
		String key = name + "|" + gain + "|" + pct;
		if (key.equals(lastKey) && now - lastKeyAt < 4000) {
			lastKeyAt = now; // the same bar still showing
			return;
		}
		lastKey = key;
		lastKeyAt = now;
		SkillGoal.seen(name, pct, cur, need); // 6.12.2026: what you have of the skill, for your own skill goal
		if (name.equals("Combat")) BoardReader.slayerGain(gain); // 1.57.14: a slayer quest the sidebar hides is counted on
		if (!name.equals(skill) || (!samples.isEmpty() && pct < samples.get(samples.size() - 1).pct - 1.0) || now - lastAt > 5 * 60_000L) {
			samples.clear(); // other skill, a level-up, or a long break: start over
		}
		skill = name;
		samples.add(new Sample(now, gain, pct, cur, need));
		if (samples.size() > 400) samples.subList(0, 100).clear();
		lastAt = now;
		lastGain = gain;
	}

	public Info info() {
		if (skill.isEmpty() || samples.isEmpty()) return null;
		long now = Rates.now();
		boolean active = now - lastAt <= ACTIVE_MS;
		Sample last = samples.get(samples.size() - 1);
		// use samples of the last window only
		int from = 0;
		while (from < samples.size() - 1 && samples.get(from).t < now - WINDOW_MS) from++;
		Sample first = samples.get(from);
		double dt = last.t - first.t;
		double pctPerHour = Double.NaN;
		double xpPerHour = Double.NaN;
		if (samples.size() - from >= 2 && dt >= 8000) {
			pctPerHour = (last.pct - first.pct) / dt * 3_600_000.0;
			double sum = 0;
			for (int i = from + 1; i < samples.size(); i++) sum += samples.get(i).gain;
			xpPerHour = sum / dt * 3_600_000.0;
		}
		long eta = -1;
		if (!Double.isNaN(last.cur) && !Double.isNaN(last.need) && !Double.isNaN(xpPerHour) && xpPerHour > 0) {
			eta = (long) ((last.need - last.cur) / xpPerHour * 3_600_000.0);
		} else if (!Double.isNaN(pctPerHour) && pctPerHour > 0.0001) {
			eta = (long) ((100.0 - last.pct) / pctPerHour * 3_600_000.0);
		}
		return new Info(skill, last.pct, pctPerHour, xpPerHour, eta, lastGain, active);
	}
}
