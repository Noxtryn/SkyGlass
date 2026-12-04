package dev.skyglass.mmm;

import dev.skyglass.data.Prices;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;

/** The parts every method's card shares (4.16): the money on top, and the bar to the next goal. */
public final class MoneyCards {
	private MoneyCards() {
	}

	public static final int GOLD = 0xFFD25A, GREEN = 0x6BE68A;
	private static final long MILESTONE_MS = 1500;

	/**
	 * The money first: a big number that counts up in the method's colour - gold for a moment on a goal, a breath of green when a drop
	 * has paid in - and under it your pace, with the last gain or your best hour. {@code flashAt}/{@code flashRgb}: another moment of
	 * the method that may light the card when no goal does (0: none).
	 */
	public static void money(Widget w, MoneySession money, long now, int tint, boolean goals, long flashAt, int flashRgb) {
		boolean fx = !Fx.none();
		float milestone = fx && goals && money.milestoneAt() > 0 ? 1f - Ui.clamp01((now - money.milestoneAt()) / (float) MILESTONE_MS) : 0f;
		float fresh = fx ? money.fresh(now) : 0f;
		int color = milestone > 0.01f ? Glass.lerp(0xFF000000 | tint, 0xFF000000 | GOLD, milestone)
				: Glass.lerp(0xFF000000 | tint, 0xFF000000 | GREEN, fresh * 0.8f);
		w.hero(fx ? money.shownText(now) : Prices.fmt(money.profit()), "coins").heroColor(color);
		w.caption(caption(money.paceText(), fresh > 0.05f ? money.delta() : 0, money.bestText()));
		if (milestone > 0.01f) w.flash(money.milestoneAt(), GOLD);
		else if (flashAt > 0 && now - flashAt < MILESTONE_MS) w.flash(flashAt, flashRgb);
	}

	/** The line under the money. */
	static String caption(String pace, double freshGain, String best) {
		if (pace.isEmpty()) return "per hour after the first minute";
		if (freshGain >= 1) return pace + "  ·  +" + Prices.fmt(freshGain);
		return best.isEmpty() ? pace : pace + "  ·  " + best;
	}

	/** The bar to the next goal, gold when it is close. */
	public static void goal(Widget w, MoneySession money, int tint) {
		double span = money.nextGoal() - money.lastGoal();
		float frac = span <= 0 ? 1f : Ui.clamp01((float) ((money.profit() - money.lastGoal()) / span));
		boolean close = frac > 0.9f;
		w.bar(null, (money.profit() >= money.nextGoal() ? "Reached " : "Next goal ") + Prices.fmt(money.nextGoal()),
				close ? 0xFF000000 | GOLD : 0xFFC9D3E3, Math.round(frac * 100) + "%", "", frac, close ? GOLD : tint);
	}
}
