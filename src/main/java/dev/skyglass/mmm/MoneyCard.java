package dev.skyglass.mmm;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * The card of a money making method (1.56.15): the money first - a big number that counts up, the last gain beside it in green, your
 * pace per hour (gold above your best, green near it), a bar to the next goal - then the method's own rows (its drops with what they
 * are worth; a row lights up in its colour when one comes in) and its foot. Reaching a goal lights the whole card gold for a moment;
 * a record stands as a gold line at its bottom for a minute. Everything happens on the card: nothing pops up over the game.
 * <p>
 * One glass batch, the item pictures, the text - like every card. The rows are made once a second by the method; per frame only the
 * running number and the fading lights are worked out. With Effects: Off (or the goals switched off) it is a still, plain card.
 */
public final class MoneyCard {
	private MoneyCard() {
	}

	/** A row under the money: a picture or none, the label in its colour, the value on the right, a grey extra left of it. */
	public record Row(ItemStack icon, String label, int labelColor, String value, String extra, float frac, int barRgb, long litAt) {
		public static Row of(ItemStack icon, String label, int labelColor, String value, String extra, long litAt) {
			return new Row(icon, label, labelColor, value, extra, -1f, 0, litAt);
		}

		/** A row with a thin bar under it, filled to {@code frac}. */
		public static Row bar(String label, int labelColor, String value, String extra, float frac, int barRgb) {
			return new Row(null, label, labelColor, value, extra, Math.max(0f, Math.min(1f, frac)), barRgb, 0);
		}
	}

	public static final int WIDTH = 176;
	private static final int PAD = 8, ROW = 11, BAR_ROW = 15, GOLD = 0xFFD25A, GREEN = 0x6BE68A;
	private static final long LIT_MS = 4000, MILESTONE_MS = 1500, DELTA_MS = 2200, BADGE_MS = 60_000;

	/** As many of the parts as fit on a line, then the next line ("a · b · c"); at most two lines. Call once a second, not per frame. */
	public static List<String> foot(Font font, List<String> parts) {
		List<String> lines = new ArrayList<>();
		String cur = "";
		for (String p : parts) {
			String next = cur.isEmpty() ? p : cur + " · " + p;
			if (!cur.isEmpty() && font.width(next) > WIDTH - 2 * PAD) {
				lines.add(cur);
				cur = p;
			} else cur = next;
		}
		if (!cur.isEmpty()) lines.add(cur);
		return lines.size() > 2 ? List.copyOf(lines.subList(0, 2)) : lines;
	}

	public static void show(GuiGraphicsExtractor g, Font font, String hudId, int x, int y, MoneySession s, Symbols.Glyph symbol, String trailing, List<Row> rows,
			List<String> foot) {
		long now = System.currentTimeMillis();
		boolean goals = GlassConfig.get().mmmGoals, fx = goals && !Fx.none();
		boolean badge = goals && !s.badge.isEmpty() && now - s.badgeAt < BADGE_MS;
		int rowsH = 0;
		for (Row r : rows) rowsH += r.frac() >= 0 ? BAR_ROW : ROW;
		int heroY = y + 20, paceY = heroY + 19, goalY = paceY + 13, rowsY = goalY + (goals ? BAR_ROW + 2 : 0);
		int footY = rowsY + rowsH, h = footY - y + (foot.isEmpty() ? 0 : 5 + foot.size() * 10) + (badge ? 15 : 0) + 3;
		int w = WIDTH, right = x + w - PAD, radius = Math.max(6, Math.min(12, GlassConfig.get().cornerRadius + 4));
		float mile = fx ? 1f - Ui.clamp01((now - s.milestoneAt) / (float) MILESTONE_MS) : 0f; // 1 right after a goal, then fading
		float fresh = fx && now >= s.deltaAt ? 1f - Ui.clamp01((now - s.deltaAt) / (float) DELTA_MS) : 0f; // 1 right after a gain (not while its coins fly)
		double span = s.nextGoal() - s.lastGoal();
		float goalFrac = span <= 0 ? 1f : Ui.clamp01((float) ((s.profit() - s.lastGoal()) / span));
		int head = 0xFF000000 | Theme.titleColor(s.tint);
		HudLayout.begin(g, hudId, x, y, w, h);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, w, h, radius);
				if (mile > 0.01f) Glass.outline(g, x, y, w, h, radius, Glass.argb(Math.round(235 * mile), GOLD)); // a goal: the card lights up
				Symbols.draw(g, symbol, x + PAD, y + 6, head);
				if (goals) { // the way to the next goal
					Glass.round(g, x + PAD, goalY + 10, w - 2 * PAD, 3, 1, 0x26FFFFFF);
					int fw = Math.round((w - 2 * PAD) * goalFrac);
					if (fw > 0) Glass.round(g, x + PAD, goalY + 10, Math.max(3, fw), 3, 1, Glass.argb(0xF0, goalFrac > 0.9f || mile > 0.01f ? GOLD : s.tint));
				}
				int ry = rowsY;
				for (Row r : rows) {
					float lit = fx && r.litAt() > 0 ? 1f - Ui.clamp01((now - r.litAt()) / (float) LIT_MS) : 0f;
					if (lit > 0.01f) Glass.round(g, x + 3, ry - 2, w - 6, ROW + 1, 3, Glass.argb(Math.round(0x40 * lit), r.labelColor() & 0xFFFFFF)); // it just came in
					if (r.frac() >= 0) {
						Glass.round(g, x + PAD, ry + 10, w - 2 * PAD, 2, 1, 0x26FFFFFF);
						int fw = Math.round((w - 2 * PAD) * r.frac());
						if (fw > 0) Glass.round(g, x + PAD, ry + 10, Math.max(2, fw), 2, 1, Glass.argb(0xE6, r.barRgb()));
					}
					ry += r.frac() >= 0 ? BAR_ROW : ROW;
				}
				if (badge) Glass.round(g, x + PAD - 2, h + y - 17, w - 2 * PAD + 4, 13, 4, Glass.argb(0x30, GOLD));
			} finally {
				Glass.end(g);
			}
			int ry = rowsY;
			for (Row r : rows) { // the item pictures after the glass, before the text
				if (r.icon() != null) {
					g.pose().pushMatrix();
					g.pose().translate(x + PAD - 1, ry - 1);
					g.pose().scale(0.5f, 0.5f);
					g.item(r.icon(), 0, 0);
					g.pose().popMatrix();
				}
				ry += r.frac() >= 0 ? BAR_ROW : ROW;
			}
			// header
			g.text(font, s.name, x + PAD + 13, y + 7, head, false);
			if (!trailing.isEmpty()) g.text(font, trailing, right - font.width(trailing), y + 7, Ui.SECONDARY, false);
			// the money: counting up, gold on a goal, a little green right after a gain
			String money = goals ? s.shownText(now) : Prices.fmt(s.profit());
			int moneyColor = mile > 0.01f ? Glass.lerp(Ui.LABEL, 0xFF000000 | GOLD, mile) : Glass.lerp(Ui.LABEL, 0xFF000000 | GREEN, fresh * 0.55f);
			g.pose().pushMatrix();
			g.pose().translate(x + PAD, heroY);
			g.pose().scale(2f, 2f);
			g.text(font, money, 0, 0, moneyColor, false);
			g.pose().popMatrix();
			int moneyW = font.width(money) * 2;
			if (moneyW + 3 + font.width("coins") <= w - 2 * PAD) g.text(font, "coins", x + PAD + moneyW + 3, heroY + 8, Ui.SECONDARY, false);
			if (fresh > 0.02f && s.delta >= 1) { // the last gain, rising a little while it fades
				String d = "+" + Prices.fmt(s.delta);
				g.text(font, d, right - font.width(d), heroY - 1 - Math.round((1f - fresh) * 5), Ui.fade(0xFF000000 | GREEN, Math.min(1f, fresh * 1.6f)), false);
			}
			// the pace: gold above your best hour, green near it
			if (s.paceText().isEmpty()) g.text(font, "per hour after the first minute", x + PAD, paceY, Ui.TERTIARY, false);
			else {
				int pace = s.paceKind() == 2 ? 0xFF000000 | GOLD : s.paceKind() == 1 ? 0xFF000000 | GREEN : Ui.SECONDARY;
				g.text(font, s.paceText(), x + PAD, paceY, pace, false);
				if (!s.bestText().isEmpty()) g.text(font, s.bestText(), right - font.width(s.bestText()), paceY, Ui.TERTIARY, false);
			}
			if (goals) {
				String next = (s.profit() >= s.nextGoal() ? "Reached " : "Next goal ") + Prices.fmt(s.nextGoal()), pct = Math.round(goalFrac * 100) + "%";
				g.text(font, next, x + PAD, goalY, mile > 0.01f ? 0xFF000000 | GOLD : Ui.SECONDARY, false);
				g.text(font, pct, right - font.width(pct), goalY, goalFrac > 0.9f ? 0xFF000000 | GOLD : Ui.SECONDARY, false);
			}
			ry = rowsY;
			for (Row r : rows) {
				int lx = x + PAD + (r.icon() != null ? 11 : 0), vw = r.value().isEmpty() ? 0 : font.width(r.value()), ew = r.extra().isEmpty() ? 0 : font.width(r.extra());
				int room = right - lx - (vw > 0 ? vw + 6 : 0) - (ew > 0 ? ew + 6 : 0);
				g.text(font, font.width(r.label()) <= room ? r.label() : Texts.fit(font, r.label(), Math.max(12, room)), lx, ry, r.labelColor(), false);
				if (vw > 0) g.text(font, r.value(), right - vw, ry, Ui.LABEL, false);
				if (ew > 0) g.text(font, r.extra(), right - vw - (vw > 0 ? 6 : 0) - ew, ry, Ui.SECONDARY, false);
				ry += r.frac() >= 0 ? BAR_ROW : ROW;
			}
			for (int i = 0; i < foot.size(); i++) g.text(font, foot.get(i), x + PAD, footY + 5 + i * 10, Ui.SECONDARY, false);
			if (badge) { // a record: a gold line for a minute
				String t = Texts.fit(font, s.badge, w - 2 * PAD - 4);
				g.text(font, t, x + (w - font.width(t)) / 2, y + h - 14, 0xFF000000 | GOLD, false);
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
