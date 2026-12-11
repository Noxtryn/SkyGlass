package dev.skyglass.mmm;

import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.mining.GemColors;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Num;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The parts every method's card shares (4.16): the money and what it makes an hour on top, the items it brought, the way to the next goal - since
 * 7.12.2026 in the look of the scoreboard (asked for).
 */
public final class MoneyCards {
	private MoneyCards() {
	}

	public static final int GOLD = 0xFFD25A, GREEN = Hues.GOOD;
	/** The name of a line that says how the grind goes. */
	public static final int QUIET = 0xFFC9D3E3;
	private static final long MILESTONE_MS = 1500;
	private static final Pattern GEM = Pattern.compile("^(?:ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_([A-Z]+)_GEM$");

	/**
	 * The money first: a big number that counts up, gold as money is everywhere - white for a moment on a goal, a breath of green when a drop
	 * has paid in - and under it what it makes an hour. {@code flashAt}/{@code flashRgb}: another moment of the method that may light the card
	 * when no goal does (0: none).
	 */
	public static void money(Widget w, MoneySession money, long now, boolean goals, long flashAt, int flashRgb) {
		boolean fx = !Fx.none();
		float milestone = fx && goals && money.milestoneAt() > 0 ? 1f - Ui.clamp01((now - money.milestoneAt()) / (float) MILESTONE_MS) : 0f;
		float fresh = fx ? money.fresh(now) : 0f;
		w.hero(fx ? money.shownText(now) : Prices.fmt(money.profit()), "coins").heroSign(Signs.COIN)
				.heroColor(milestone > 0.01f ? Glass.lerp(0xFF000000 | GOLD, 0xFFFFFFFF, milestone) : Glass.lerp(0xFF000000 | GOLD, 0xFF000000 | GREEN, fresh * 0.8f));
		pace(w, money.perHour(), money.best(), fresh > 0.05f ? money.delta() : 0);
		if (milestone > 0.01f) w.flash(money.milestoneAt(), GOLD);
		else if (flashAt > 0 && now - flashAt < MILESTONE_MS) w.flash(flashAt, flashRgb);
	}

	/** What it makes an hour, gold from your best one on; before it the last gain for a moment, else your best hour. */
	public static void pace(Widget w, double perHour, double best, double gain) {
		String note = perHour <= 0 ? "after the first minute" : gain >= 1 ? "+" + Prices.fmt(gain) : best > 0 ? "best " + Prices.fmt(best) : "";
		w.row(null, "Per hour", Ui.FIELD, perHour <= 0 ? "" : Prices.fmt(perHour), note, 0xFF000000 | (best > 0 && perHour >= best ? GOLD : GREEN)).sign(Signs.UP, GREEN);
		if (perHour > 0 && gain >= 1) w.extraColor(0xFF000000 | GREEN);
	}

	/** The colour an item's name is written in: a gemstone's own, else its rarity's, a common one's white. */
	public static int color(String id) {
		Matcher m = id == null ? null : GEM.matcher(id);
		return 0xFF000000 | Bands.readable(m != null && m.matches() ? GemColors.bright(m.group(1)) : Rarity.rgbOf(Icons.tier(id), 0xFFFFFF));
	}

	/** What it brought, the most valuable first: each item in its own colour, tinted as far as it is of all the money; what does not fit is one line. */
	public static void items(Widget w, MoneySession m, int most) {
		w.band(Signs.BAG, "Items", Hues.MONEY);
		int shown = 0, rest = 0;
		double restValue = 0;
		for (MoneySession.Line l : m.lines()) {
			if (l.count() <= 0) continue;
			if (shown >= most) {
				rest++;
				restValue += l.value();
				continue;
			}
			shown++;
			item(w, l.id(), l.name(), l.count(), l.value(), m.profit()).lit(l.changedAt());
		}
		if (rest > 0) rest(w, rest, restValue);
	}

	/** An item: its picture, its name, how many and what they are worth of {@code all}. */
	public static Widget item(Widget w, String id, String name, long count, double value, double all) {
		return w.item(Icons.of(id), Grind.shortName(name), color(id), value >= 1 ? Prices.fmt(value) : "-", Num.grouped(count) + "×", 0xFF000000 | Hues.COINS).share(all > 0 ? value / all : 0);
	}

	public static Widget rest(Widget w, int kinds, double value) {
		return w.row(null, "+ " + kinds + " more", Ui.SECONDARY, value >= 1 ? Prices.fmt(value) : "", "", Ui.SECONDARY);
	}

	/** The bar to the next goal, gold when it is close. */
	public static void goal(Widget w, MoneySession money, int tint) {
		double span = money.nextGoal() - money.lastGoal();
		float frac = span <= 0 ? 1f : Ui.clamp01((float) ((money.profit() - money.lastGoal()) / span));
		boolean close = frac > 0.9f;
		w.bar(null, (money.profit() >= money.nextGoal() ? "Reached " : "Next goal ") + Prices.fmt(money.nextGoal()),
				close ? 0xFF000000 | GOLD : QUIET, Math.round(frac * 100) + "%", "", frac, close ? GOLD : tint).sign(Signs.FLAG, close ? GOLD : tint);
	}

	/** A record, or another moment of luck, for as long as it is fresh. */
	public static Widget badge(Widget w, String text) {
		return w.row(null, "§l" + text, 0xFF000000 | GOLD, "", "").sign(Signs.TROPHY);
	}
}
