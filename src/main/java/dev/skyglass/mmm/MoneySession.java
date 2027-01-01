package dev.skyglass.mmm;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.track.Tracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * One session of a money making method (1.56.15) - what every method under Money Making Methods shares, so each one feels the same:
 * <ul>
 * <li><b>the money</b>: every item it brought at its price plus plain coins, and coins per hour of active time;</li>
 * <li><b>goals</b>: a ladder (250k, 500k, 1M, 2.5M ... 1B) - there is always a next one close by, and reaching it is a small event
 * on the card itself (it lights up gold, a rising tone), not a pop-up in the middle of the screen;</li>
 * <li><b>records</b>: your best hour and best session of this method ({@link MoneyRecords}); beating one puts a gold line on the card;</li>
 * <li><b>the count</b>: the number on the card counts up to what you made, with the last gain beside it.</li>
 * </ul>
 * A method feeds it ({@link #gain}, {@link #coins}), calls {@link #update} once a second and puts it on its card
 * ({@link MoneyCards}), which {@link MoneyHud} shows.
 * <p>
 * 7.12.2026 (asked for): beside its session a method keeps one {@link #allTime of all time}, fed with the same gains and started with what
 * was there before - "Shows: All time" puts that one on the card, after a restart too.
 */
public final class MoneySession {
	/** One thing the method brought: how many, what they are worth now, when the last one came. */
	public record Line(String id, String name, long count, double value, long changedAt) {
	}

	static final double[] GOALS = {250e3, 500e3, 1e6, 2.5e6, 5e6, 10e6, 25e6, 50e6, 100e6, 250e6, 500e6, 1e9, 2.5e9, 5e9, 10e9, 25e9, 50e9, 100e9, 250e9, 500e9, 1e12, 2.5e12, 5e12};

	public final String name;
	public final int tint;
	/** Of all time: it beats no records, and the goals it starts beyond are no event. */
	private final boolean allTime;
	private boolean begun;
	private final Map<String, long[]> items = new LinkedHashMap<>(); // id -> {count, when the last one came}
	private final Map<String, String> names = new HashMap<>();
	private double plainCoins;

	// worked out once a second by update()
	private double profit, perHour;
	/** What of the profit was made in a time nobody measured: in no hourly rate. */
	private double unmeasured;
	/** What each of the last minutes at work brought, the newest last (27.12.2026: the curve on the card). */
	private final java.util.ArrayDeque<Double> minutes = new java.util.ArrayDeque<>();
	private static final int CURVE = 30, CURVE_FROM = 4;
	private long minute = -1;
	private double minuteFrom;
	private long activeMs;
	private List<Line> lines = List.of();

	// the events on the card
	int goal;
	long milestoneAt;
	double delta;
	long deltaAt;
	String badge = "";
	long badgeAt;
	private boolean sessionRecordSaid;
	private long paceRecordAt;
	/** Your records as they were when this session began: what it is measured against. */
	private double bestHourBefore = -1, bestSessionBefore;

	// the number that counts up, per frame
	private double shown;
	private long shownFrame;
	/** Until then the number stands still: the coins of a drop are still on their way to it (GhostMoney). */
	private long holdUntil;
	/** Only methods using arrival-timed swarms populate this list. Real profit is never deferred. */
	private record Incoming(double value, MoneyFlight flight) {}
	private final List<Incoming> incoming = new ArrayList<>();
	private long shownRounded = -1;
	private String shownText = "0";

	public MoneySession(String name, int tint) {
		this(name, tint, false);
	}

	private MoneySession(String name, int tint, boolean allTime) {
		this.name = name;
		this.tint = tint & 0xFFFFFF;
		this.allTime = allTime;
	}

	/** The numbers of all time of the method of this name. */
	public static MoneySession allTime(String name, int tint) {
		return new MoneySession(name, tint, true);
	}

	/** (all time) What was there before: how many of each item, their names, plain coins. The number stands there at once. */
	public void start(Map<String, Long> counts, Map<String, String> itemNames, double coins) {
		reset();
		for (Map.Entry<String, Long> e : counts.entrySet()) {
			if (e.getValue() <= 0) continue;
			items.put(e.getKey(), new long[] {e.getValue(), 0});
			names.put(e.getKey(), itemNames.getOrDefault(e.getKey(), e.getKey()));
		}
		plainCoins = Math.max(0, coins);
	}

	/**
	 * {@code n} of an item came in - or went out, when negative: gemstones a sack compacts (Flawed out, Fine in) count as what they
	 * became, not twice. Never below nothing.
	 */
	public void gain(String id, String itemName, long n) {
		if (n == 0) return;
		long now = System.currentTimeMillis();
		long[] it = items.get(id);
		if (n < 0) {
			if (it != null) it[0] = Math.max(0, it[0] + n);
			return;
		}
		if (it == null) items.put(id, it = new long[2]);
		it[0] += n;
		it[1] = now;
		names.putIfAbsent(id, itemName);
		bump(Tracker.price(id) * n, now);
	}

	/** Plain coins came in (a Bag of Cash). */
	public void coins(double c) {
		if (c <= 0) return;
		plainCoins += c;
		bump(c, System.currentTimeMillis());
	}

	/** The last gain, shown beside the number for a moment (gains shortly after each other add up). */
	private void bump(double value, long now) {
		if (value < 1) return;
		delta = now - deltaAt < 2500 ? delta + value : value;
		deltaAt = now;
	}

	/** The number waits {@code ms} before it counts up - and the green gain shows when it does - so it meets the flying coins. */
	public void hold(long ms) {
		long now = System.currentTimeMillis();
		holdUntil = now + ms;
		deltaAt = now + ms;
	}

	/** Keep each visual gain independent, including overlapping swarms. */
	public void arriving(double value, MoneyFlight flight) {
		if (flight == null || !Double.isFinite(value) || value <= 0) return;
		incoming.add(new Incoming(value, flight));
		deltaAt = Math.max(deltaAt, flight.firstLanding());
	}

	/** A new session: the goals start again, the records stay. */
	public void reset() {
		items.clear();
		names.clear();
		plainCoins = profit = perHour = shown = delta = 0;
		lines = List.of();
		goal = 0;
		milestoneAt = deltaAt = badgeAt = paceRecordAt = 0;
		badge = "";
		sessionRecordSaid = false;
		bestHourBefore = -1;
		holdUntil = shownFrame = 0;
		begun = false;
		minutes.clear();
		minute = -1;
		incoming.clear();
		shownRounded = -1;
		shownText = "0";
	}

	/** Minutes nobody looked at share what came in the meantime. */
	private void minute(long m) {
		if (minute < 0 || m < minute) {
			minute = m;
			minuteFrom = profit;
			return;
		}
		if (m == minute) return;
		double each = Math.max(0, profit - minuteFrom) / (m - minute);
		for (long i = Math.max(minute, m - CURVE); i < m; i++) {
			minutes.addLast(each);
			if (minutes.size() > CURVE) minutes.removeFirst();
		}
		minute = m;
		minuteFrom = profit;
	}

	/** How it went, 0..1 of the best of these minutes, smoothed over its neighbours; empty before there is something to see. */
	public float[] curve() {
		if (minutes.size() < CURVE_FROM) return new float[0];
		double[] in = minutes.stream().mapToDouble(d -> d).toArray();
		double[] soft = new double[in.length];
		double most = 0;
		for (int i = 0; i < in.length; i++) {
			double a = in[Math.max(0, i - 1)], b = in[Math.min(in.length - 1, i + 1)];
			most = Math.max(most, soft[i] = (a + 2 * in[i] + b) / 4);
		}
		if (most <= 0) return new float[0];
		float[] out = new float[in.length];
		for (int i = 0; i < in.length; i++) out[i] = (float) (soft[i] / most);
		return out;
	}

	void unmeasured(double value) {
		unmeasured = value;
	}

	/** Once a second: prices, the total, the pace - and whether a goal or a record was reached. */
	public void update(long active) {
		update(active, false);
	}

	/** The same; {@code quiet}: the card shows something else (all time), so nothing is said about a goal or a record of this one. */
	public void update(long active, boolean quiet) {
		long now = System.currentTimeMillis();
		MoneyRecords.Rec rec = MoneyRecords.of(name);
		if (bestHourBefore < 0) {
			bestHourBefore = rec.bestHour;
			bestSessionBefore = rec.bestSession;
		}
		double total = plainCoins;
		List<Line> out = new ArrayList<>(items.size());
		for (Map.Entry<String, long[]> e : items.entrySet()) {
			double v = Tracker.price(e.getKey()) * e.getValue()[0];
			total += v;
			out.add(new Line(e.getKey(), names.getOrDefault(e.getKey(), e.getKey()), e.getValue()[0], v, e.getValue()[1]));
		}
		out.sort((a, b) -> Double.compare(b.value(), a.value()));
		lines = out;
		profit = total;
		activeMs = active;
		minute(active / 60_000);
		perHour = active >= 60_000 ? Math.max(0, profit - unmeasured) / (active / 3_600_000.0) : 0;
		if (allTime && !begun) { // the first look: it stands where it stood
			begun = true;
			shown = profit;
			while (goal < GOALS.length && profit >= GOALS[goal]) goal++;
		}
		if (!GlassConfig.get().mmmGoals) return;
		boolean reached = false;
		while (goal < GOALS.length && profit >= GOALS[goal]) {
			goal++;
			reached = true;
		}
		if (reached && !quiet) {
			milestoneAt = now;
			sound(0.9f + 0.09f * goal, true);
		}
		if (allTime) return;
		if (profit > rec.bestSession) {
			if (bestSessionBefore > 0 && profit > bestSessionBefore && !sessionRecordSaid) {
				sessionRecordSaid = true;
				if (!quiet) badge("Best " + name.toLowerCase(Locale.ROOT) + " session ever", now);
			}
			rec.bestSession = profit;
			MoneyRecords.changed();
		}
		if (active >= 10 * 60_000 && perHour > rec.bestHour) { // ten minutes at least, or a lucky first drop would be the record
			if (bestHourBefore > 0 && perHour > bestHourBefore && now - paceRecordAt > 5 * 60_000) {
				paceRecordAt = now;
				if (!quiet) badge("Record pace: " + Prices.fmt(perHour) + "/h", now);
			}
			rec.bestHour = perHour;
			MoneyRecords.changed();
		}
	}

	private void badge(String text, long now) {
		badge = text;
		badgeAt = now;
		sound(1.25f, false);
	}

	static void sound(float pitch, boolean chime) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !GlassConfig.get().luckSounds) return;
		if (chime) dev.skyglass.sound.Tones.play(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, Math.min(2f, pitch));
		dev.skyglass.sound.Tones.play(chime ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.PLAYER_LEVELUP, chime ? 0.45f : 0.3f, Math.min(2f, pitch));
	}

	// ------------------------------------------------------------------------------------------------ read by the card

	/** Whether it brought anything yet (known before the first {@link #update}). */
	public boolean hasItems() {
		return !items.isEmpty() || plainCoins > 0;
	}

	public double profit() {
		return profit;
	}

	public double perHour() {
		return perHour;
	}

	public long activeMs() {
		return activeMs;
	}

	/** What the method brought, the most valuable first. */
	public List<Line> lines() {
		return lines;
	}

	/** Your best hour before this session began (0: none yet). */
	public double best() {
		return Math.max(0, bestHourBefore);
	}

	/** The number the card shows this frame, as a number (after {@link #shownText}): for a card that adds its own base to it. */
	public double shownValue() {
		return shown;
	}

	/** When the last goal was reached (0: none yet). */
	public long milestoneAt() {
		return milestoneAt;
	}

	/** The record line while it is fresh (a minute), else "". */
	public String badge(long now) {
		return !badge.isEmpty() && now - badgeAt < 60_000 ? badge : "";
	}

	/** 1 right after a gain (once its coins have arrived), fading to 0 over two seconds. */
	public float fresh(long now) {
		return now >= deltaAt && deltaAt > 0 ? Math.max(0f, 1f - (now - deltaAt) / 2200f) : 0f;
	}

	/** The last gain in coins (gains shortly after each other added up). */
	public double delta() {
		return delta;
	}

	/** Whether the shown number is still on its way to the profit (or waits for flying coins): the card is drawn anew more often then. */
	public boolean counting(long now) {
		return !incoming.isEmpty() || (now < holdUntil + 2500 && holdUntil > 0) || Math.abs(profit - shown) >= 1;
	}

	/** The goal you are working towards (the last one once all are reached) and the one before it. */
	public double nextGoal() {
		return GOALS[Math.min(goal, GOALS.length - 1)];
	}

	public double lastGoal() {
		return goal == 0 ? 0 : GOALS[Math.min(goal, GOALS.length) - 1];
	}

	/** The goal displayed by the animated amount, not the already booked profit. */
	public double shownGoal(boolean effects) {
		double value = effects ? shown : profit;
		for (double threshold : GOALS) if (value < threshold) return threshold;
		return GOALS[GOALS.length - 1];
	}

	public float shownGoalProgress(boolean effects) {
		double value = effects ? shown : profit, next = shownGoal(effects), previous = 0;
		for (double threshold : GOALS) {
			if (threshold >= next) break;
			previous = threshold;
		}
		return (float) Math.max(0, Math.min(1, (value - previous) / (next - previous)));
	}

	/**
	 * The number as it stands this frame: it runs towards the profit instead of jumping there, so a drop is seen to pay in. The text
	 * is made anew only when the number changed.
	 */
	public String shownText(long now) {
		float dt = shownFrame == 0 ? 0f : Math.min(0.1f, (now - shownFrame) / 1000f);
		shownFrame = now;
		if (now < holdUntil) return shownText;
		// Only the visual number waits for the particles; stats and saved rewards remain exact.
		if (dev.skyglass.gui.Fx.none()) incoming.clear();
		boolean inFlight = !incoming.isEmpty();
		incoming.removeIf(gain -> now >= gain.flight().lastLanding());
		double pending = 0;
		for (Incoming gain : incoming) pending += gain.flight().remaining(gain.value(), now);
		double target = Math.max(0, profit - pending);
		double gap = target - shown;
		shown = Math.abs(gap) < 1 ? target : shown + gap * Math.min(1f, dt * (inFlight ? 16f : 5f));
		long r = Math.round(shown);
		if (r != shownRounded) {
			shownRounded = r;
			shownText = r >= 100_000_000L ? Prices.fmt(shown) : String.format(Locale.ROOT, "%,d", r);
		}
		return shownText;
	}
}
