package dev.skyglass.mmm;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.combat.GhostGems;
import dev.skyglass.combat.GhostMoney;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.track.ProfitRules;
import dev.skyglass.track.Tracker;
import dev.skyglass.ui.Widget;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A money making method fed by the profit tracker (4.17): what counts as profit of an activity counts here too, on a card of its own
 * with the money that counts up, the coins that fly in, the drops, a few rows of its own, goals and records.
 * <p>
 * A session starts with the first drop and ends half an hour after the last one; the records stay. With "Shows: All time" the card has
 * everything the tracker ever booked for it (tracker.json), from the first moment after a restart on.
 */
public class Grind implements Method {
	static final long SHOWN_MS = 180_000, ACTIVE_MS = 120_000, NEW_SESSION_MS = 30 * 60_000;
	/** A drop of another activity this long after our last one: you do something else now. */
	static final long ELSEWHERE_MS = 20_000;
	/** From this value on a drop sends coins flying into the card. */
	static final double SWARM_FROM = 100_000;
	private static final int WIDTH = 184;

	/** The rows of a method's card that are no items. {@code all}: the card shows all time - what only a session knows is left out. */
	@FunctionalInterface
	public interface Rows {
		void add(Widget w, MoneySession money, boolean all);
	}

	/** What one method is: its symbol ({@link dev.skyglass.ui.Signs}) and colour, where it runs, which drops it counts and what its card says besides the money. */
	public record Spec(String key, String title, int sign, int tint, ProfitRules.Activity activity, Predicate<Island> place,
			Predicate<GlassConfig> on, Rows rows) {
	}

	final Spec spec;
	final MoneySession money, total;
	long activeMs, totalMs, lastGainAt;
	private long tickAt, cardAt, elsewhereAt;
	/** The numbers of all time were taken over from the tracker. */
	boolean begun;
	private Widget card;
	private boolean cardAll;

	Grind(Spec spec) {
		this.spec = spec;
		this.money = new MoneySession(spec.title(), spec.tint());
		this.total = MoneySession.allTime(spec.title(), spec.tint());
	}

	/**
	 * The numbers of all time: what the tracker had booked when it is first asked for, and every drop since. Asked before a drop is booked
	 * there, so none counts twice.
	 */
	MoneySession total() {
		if (!begun) {
			begun = true;
			Tracker.AllTime t = Tracker.allTime(spec.activity(), spec.place());
			java.util.Map<String, Long> counts = new java.util.HashMap<>(t.counts());
			counts.keySet().removeIf(id -> !fits(id));
			total.start(counts, t.names(), 0);
			totalMs = spec.activity() == ProfitRules.Activity.MINING ? Math.max(0, t.activeMs() - GemLedger.get().ms) : t.activeMs();
		}
		return total;
	}

	/** Whether a drop booked for {@code activity} on {@code island} belongs to this method. */
	boolean takes(ProfitRules.Activity activity, Island island) {
		return activity == spec.activity() && spec.place().test(island);
	}

	/** (31.12.2026) The same for one item: gemstones are not on the mining card, they have {@link GemGrind}. */
	final boolean takes(ProfitRules.Activity activity, Island island, String id) {
		return takes(activity, island) && fits(id);
	}

	boolean fits(String id) {
		return spec.activity() != ProfitRules.Activity.MINING || gem(id, null) == null;
	}

	/** A gemstone's id ("FINE_JADE_GEM") from the tracker's key or its name, or null. The Glossy Gemstone is one: it drops from them. */
	static String gem(String id, String name) {
		return "GLOSSY_GEMSTONE".equals(id) ? id : GhostGems.id(id, name);
	}

	/** Whether it is the one for what is done here, when two fit the place. */
	boolean here() {
		return true;
	}

	double swarmFrom() {
		return SWARM_FROM;
	}

	int tint() {
		return spec.tint();
	}

	void gain(String id, String name, long delta, long now) {
		if (delta > 0 && lastGainAt != 0 && now - lastGainAt > NEW_SESSION_MS) reset();
		total().gain(id, name, delta);
		money.gain(id, name, delta);
		if (delta <= 0) return;
		lastGainAt = now;
		cardAt = 0;
		double value = Tracker.price(id) * delta;
		if (value < swarmFrom() || Minecraft.getInstance().gui.screen() != null || !MoneyHud.running(spec.key())) return;
		(GlassConfig.get().trackerAllTime ? total : money).arriving(value, GhostMoney.earnedSwarm(value, "money", Icons.of(id), tint(), 0));
	}

	/** Something the method counts happened without a drop (a Zealot died): the session goes on. */
	void busy(long now) {
		if (lastGainAt != 0 && now - lastGainAt > NEW_SESSION_MS) reset();
		lastGainAt = now;
	}

	void tick(long now) {
		if (tickAt != 0 && lastGainAt != 0 && now - lastGainAt < ACTIVE_MS && spec.place().test(BoardReader.island())) {
			worked(Math.min(1000, now - tickAt));
		}
		tickAt = now;
	}

	/** This tick is another card's. */
	void rest(long now) {
		tickAt = now;
	}

	void worked(long ms) {
		activeMs += ms;
		totalMs += ms;
	}

	void reset() {
		money.reset();
		activeMs = lastGainAt = cardAt = elsewhereAt = 0;
		card = null;
		GhostMoney.clearEarnedCoins("money");
	}

	/** The numbers of all time too. */
	void resetAll() {
		reset();
		total.reset();
		totalMs = 0;
		begun = true;
	}

	/** A drop was booked for another activity. */
	void elsewhere(long now) {
		elsewhereAt = now;
	}

	long activeMs() {
		return activeMs;
	}

	/** No session runs: the next drop begins one. */
	boolean idle(long now) {
		return lastGainAt == 0 || now - lastGainAt > NEW_SESSION_MS;
	}

	@Override public String key() {
		return spec.key();
	}

	@Override public boolean active(long now) {
		if (lastGainAt == 0 || now - lastGainAt > SHOWN_MS || elsewhereAt - lastGainAt > ELSEWHERE_MS || !spec.on().test(GlassConfig.get())) return false;
		return spec.place().test(BoardReader.island());
	}

	@Override public boolean any() {
		GlassConfig cfg = GlassConfig.get();
		return spec.on().test(cfg) && (cfg.trackerAllTime ? total().hasItems() : money.hasItems());
	}

	@Override public long activityAt() {
		return lastGainAt;
	}

	@Override public Widget card(long now, Font font) {
		boolean all = GlassConfig.get().trackerAllTime;
		if (card == null || cardAt == 0 || all != cardAll || now - cardAt > ((all ? total : money).counting(now) ? 100 : 1000)) {
			cardAt = now;
			cardAll = all;
			card = build(now, font, all);
		}
		return card;
	}

	private Widget build(long now, Font font, boolean all) {
		GlassConfig cfg = GlassConfig.get();
		money.update(activeMs, all); // for its records it counts on, whatever is shown
		look(now, all);
		MoneySession m = all ? total() : money;
		if (all && !(this instanceof GemGrind)) m.update(totalMs);
		Widget w = Widget.of("money", spec.sign(), tint(), spec.title(), WIDTH)
				.trailing(all ? (this instanceof GemGrind ? "all time" : "all time · " + time(totalMs)) : time(activeMs) + (now - lastGainAt < ACTIVE_MS ? "" : " · paused"));
		MoneyCards.money(w, m, now, cfg.mmmGoals, flashAt(), MoneyCards.GOLD);
		MoneyCards.items(w, m, most(cfg.profitItems));
		spec.rows().add(w, m, all);
		if (cfg.mmmGoals) {
			w.rule();
			goals(w, m, now, all);
			String badge = m.badge(now);
			if (!badge.isEmpty()) MoneyCards.badge(w, badge);
		}
		return w.layout(font);
	}

	/** Once with every build, before anything is written. */
	void look(long now, boolean all) {
	}

	/** How many items its card lists. */
	int most(int wanted) {
		return Math.max(3, wanted);
	}

	/** Another moment that may light the card (0: none). */
	long flashAt() {
		return 0;
	}

	void goals(Widget w, MoneySession m, long now, boolean all) {
		MoneyCards.goal(w, m, tint());
	}

	/** "2h 5m", "12m". */
	public static String time(long ms) {
		long m = ms / 60_000;
		return m >= 60 ? m / 60 + "h " + m % 60 + "m" : m + "m";
	}

	/** An item's name as it fits the card: of a gemstone its quality and kind are enough ("Fine Topaz Gemstone" → "Fine Topaz"). */
	static String shortName(String name) {
		return name.endsWith(" Gemstone") && name.indexOf(' ') != name.lastIndexOf(' ') ? name.substring(0, name.length() - 9) : name;
	}

	/** Where a method's card begins unless you put it somewhere else. */
	public static int top(int guiHeight) {
		return Math.round(guiHeight * 0.42f);
	}

	@Override public int[] spot(GuiGraphicsExtractor g) {
		int y = top(g.guiHeight());
		if (card != null && y + card.height() > g.guiHeight() - 4) y = Math.max(4, g.guiHeight() - 4 - card.height());
		return new int[] {6, y};
	}
}
