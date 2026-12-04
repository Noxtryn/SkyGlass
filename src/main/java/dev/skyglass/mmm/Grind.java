package dev.skyglass.mmm;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.combat.GhostMoney;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.track.ProfitRules;
import dev.skyglass.track.Tracker;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * A money making method fed by the profit tracker (4.17): what counts as profit of an activity counts here too, on a card of its own
 * with the money that counts up, the coins that fly in, the drops, a few rows of its own, goals and records.
 * <p>
 * A session starts with the first drop and ends half an hour after the last one; the records stay.
 */
public final class Grind implements Method {
	static final long SHOWN_MS = 180_000, ACTIVE_MS = 120_000, NEW_SESSION_MS = 30 * 60_000;
	/** A drop of another activity this long after our last one: you do something else now. */
	static final long ELSEWHERE_MS = 20_000;
	/** From this value on a drop sends coins flying into the card. */
	static final double SWARM_FROM = 100_000;
	private static final int ROWS = 6, WIDTH = 176;

	/** What one method is: where it runs, which drops it counts and what its card says besides the money. */
	public record Spec(String key, String title, Symbols.Glyph symbol, int tint, ProfitRules.Activity activity, Predicate<Island> place,
			Predicate<GlassConfig> on, Predicate<String> counts, BiConsumer<Widget, MoneySession> rows) {
	}

	final Spec spec;
	private final MoneySession money;
	private long activeMs, lastGainAt, tickAt, cardAt, elsewhereAt;
	private Widget card;

	Grind(Spec spec) {
		this.spec = spec;
		this.money = new MoneySession(spec.title(), spec.tint());
	}

	/** Whether a drop booked for {@code activity} on {@code island} belongs to this method. */
	boolean takes(ProfitRules.Activity activity, Island island, String id) {
		return activity == spec.activity() && spec.place().test(island) && spec.counts().test(id);
	}

	void gain(String id, String name, long delta, long now) {
		if (lastGainAt != 0 && now - lastGainAt > NEW_SESSION_MS) reset();
		money.gain(id, name, delta);
		if (delta <= 0) return;
		lastGainAt = now;
		cardAt = 0;
		double value = Tracker.price(id) * delta;
		if (value >= SWARM_FROM && MoneyHud.running(spec.key())) money.arriving(value, GhostMoney.earnedSwarm(value, "money", Icons.of(id), spec.tint(), 0));
	}

	/** Something the method counts happened without a drop (a Zealot died): the session goes on. */
	void busy(long now) {
		if (lastGainAt != 0 && now - lastGainAt > NEW_SESSION_MS) reset();
		lastGainAt = now;
	}

	void tick(long now) {
		if (tickAt != 0 && lastGainAt != 0 && now - lastGainAt < ACTIVE_MS && spec.place().test(BoardReader.island())) activeMs += Math.min(1000, now - tickAt);
		tickAt = now;
	}

	void reset() {
		money.reset();
		activeMs = lastGainAt = cardAt = elsewhereAt = 0;
		card = null;
		GhostMoney.clearEarnedCoins("money");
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
		return Minecraft.getInstance().gui.screen() == null && spec.place().test(BoardReader.island());
	}

	@Override public long activityAt() {
		return lastGainAt;
	}

	@Override public Widget card(long now, Font font) {
		if (card == null || cardAt == 0 || now - cardAt > (money.counting(now) ? 100 : 1000)) {
			cardAt = now;
			card = build(now, font);
		}
		return card;
	}

	private Widget build(long now, Font font) {
		GlassConfig cfg = GlassConfig.get();
		money.update(activeMs);
		long secs = activeMs / 1000;
		Widget w = Widget.of("money", spec.symbol(), spec.tint(), spec.title(), WIDTH)
				.trailing((secs >= 3600 ? secs / 3600 + "h " : "") + (secs / 60 % 60) + "m" + (now - lastGainAt < ACTIVE_MS ? "" : " · paused"));
		MoneyCards.money(w, money, now, spec.tint(), cfg.mmmGoals, 0, 0);
		int shown = 0, rest = 0;
		double restValue = 0;
		for (MoneySession.Line l : money.lines()) { // the most valuable first
			if (l.count() <= 0) continue;
			if (shown >= ROWS) {
				rest++;
				restValue += l.value();
				continue;
			}
			shown++;
			ItemStack icon = Icons.of(l.id());
			w.item(icon, l.name(), Ui.LABEL, l.value() >= 1 ? Prices.fmt(l.value()) : "-", l.count() + "×", Ui.LABEL).lit(l.changedAt());
		}
		if (rest > 0) w.row(null, "+ " + rest + " more", Ui.SECONDARY, restValue >= 1 ? Prices.fmt(restValue) : "", "", Ui.SECONDARY);
		w.rule();
		spec.rows().accept(w, money);
		if (cfg.mmmGoals) {
			MoneyCards.goal(w, money, spec.tint());
			String badge = money.badge(now);
			if (!badge.isEmpty()) w.row(null, "§l" + badge, 0xFF000000 | MoneyCards.GOLD, "", "");
		}
		return w.layout(font);
	}

	@Override public int[] spot(GuiGraphicsExtractor g) {
		int y = Math.round(g.guiHeight() * 0.42f);
		if (card != null && y + card.height() > g.guiHeight() - 4) y = Math.max(4, g.guiHeight() - 4 - card.height());
		return new int[] {6, y};
	}
}
