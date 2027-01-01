package dev.skyglass.mmm;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.combat.GhostMoney;
import dev.skyglass.combat.Ghosts;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.mining.CorpseProfit;
import dev.skyglass.mining.GemColors;
import dev.skyglass.mining.GemFocus;
import dev.skyglass.mining.PowderLoot;
import dev.skyglass.mining.ShaftHunt;
import dev.skyglass.mining.ShaftLog;
import dev.skyglass.track.Tracker;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Num;
import java.util.HashMap;
import java.util.Map;

/**
 * Gemstone Shafting (31.12.2026, asked for): gemstones have a card of their own, apart from the rest of mining. It comes with the first one you break and
 * stays while you take a few ores on the way ({@link GemFocus}); its colour is the stone's you are at. Beside the session it knows your
 * lifetime in gemstones and the milestones on the way to five trillion.
 */
final class GemGrind extends Grind {
	private static final long BADGE_MS = 60_000;
	private double milestone;
	private long milestoneAt;

	GemGrind(Spec spec) {
		super(spec);
	}

	@Override boolean fits(String id) {
		return gem(id, null) != null;
	}

	@Override boolean here() {
		return GemFocus.on();
	}

	/** Not while chests or ghosts are what you do: those have their own card. What is hidden is counted all the same. */
	@Override public boolean active(long now) {
		return GlassConfig.get().gemShaftCard && GemFocus.on() && lastGainAt != 0 && now - lastGainAt <= NEW_SESSION_MS && spec.place().test(BoardReader.island())
				&& !PowderLoot.active() && !Ghosts.inMist();
	}

	/** An ore on the way, or its later drop, does not take its place. */
	@Override public boolean dominant(long now) {
		return true;
	}

	@Override double swarmFrom() {
		return 50_000;
	}

	@Override int tint() {
		return GemFocus.tint();
	}

	@Override MoneySession total() {
		if (!begun) {
			begun = true;
			Tracker.AllTime t = Tracker.allTime(spec.activity(), spec.place());
			Map<String, Long> counts = new HashMap<>();
			Map<String, String> names = new HashMap<>();
			t.counts().forEach((id, n) -> {
				String g = gem(id, t.names().get(id));
				if (g == null) return;
				counts.merge(g, n, Long::sum); // a sack once told of the same stone by another name
				names.putIfAbsent(g, t.names().getOrDefault(id, g));
			});
			GemLedger.begin(counts);
			total.start(counts, names, 0);
			totalMs = GemLedger.get().ms;
		}
		return total;
	}

	@Override void worked(long ms) {
		super.worked(ms);
		GemLedger.time(ms);
	}

	@Override void resetAll() {
		super.resetAll();
		GemLedger.clear();
		ShaftLog.clear();
		milestoneAt = 0;
	}

	/** Its lifetime, worked out with the card: whether a milestone was passed. */
	@Override void look(long now, boolean all) {
		MoneySession life = total();
		double before = 0;
		Map<String, Long> old = GemLedger.get().before;
		if (old != null) for (Map.Entry<String, Long> e : old.entrySet()) before += Tracker.price(e.getKey()) * e.getValue();
		life.unmeasured(before);
		life.update(totalMs, true);
		boolean priced = life.profit() > 0 || !life.hasItems();
		double hit = GemLedger.reach(GemLedger.get(), life.profit(), priced, now - lastGainAt < ACTIVE_MS);
		if (hit <= 0 || !GlassConfig.get().mmmGoals) return;
		milestone = hit;
		milestoneAt = now;
		GhostMoney.earnedPulse(MoneyCards.GOLD, hit >= 100e6);
		MoneySession.sound(1.1f, true);
		MoneySession.sound(1.4f, false);
	}

	/** Fewer where the mineshafts have their rows, so the card stays on the screen; the others are in "+ 3 more". */
	@Override int most(int wanted) {
		Island is = BoardReader.island();
		return is == Island.DWARVEN || is == Island.MINESHAFT ? 3 : super.most(wanted);
	}

	@Override long flashAt() {
		return milestoneAt;
	}

	@Override void goals(Widget w, MoneySession m, long now, boolean all) {
		Island is = BoardReader.island();
		// one way at a time: where the mineshafts have their rows the lifetime is the goal
		if (!all && is != Island.DWARVEN && is != Island.MINESHAFT) MoneyCards.goal(w, m, tint());
		double life = total.profit(), next = GemLedger.next(life), last = GemLedger.passed(life);
		float frac = next <= last ? 1f : (float) Math.max(0, Math.min(1, (life - last) / (next - last)));
		boolean close = frac > 0.9f;
		w.bar(null, "Lifetime " + Prices.fmt(life), MoneyCards.QUIET, Prices.fmt(next), "", frac, MoneyCards.GOLD).sign(close ? Signs.STAR : Signs.TROPHY, MoneyCards.GOLD);
		if (milestoneAt > 0 && now - milestoneAt < BADGE_MS) MoneyCards.badge(w, Prices.fmt(milestone) + " in gemstones").lit(milestoneAt);
	}

	/** What a gemstone's round says besides the money: how fast you are, and in the tunnels the mineshafts. */
	static void rows(Widget w, MoneySession money, boolean all) {
		long now = System.currentTimeMillis();
		int pace = GemFocus.perMinute(now), best = GemFocus.bestMinute(), tint = GemFocus.tint();
		if (best >= 5) {
			w.band(Signs.GEM, GemFocus.gem(), tint);
			boolean hot = pace >= 10 && pace >= best * 0.9f;
			w.bar(null, hot ? "On fire" : "Pace", hot ? 0xFF000000 | MoneyCards.GOLD : MoneyCards.QUIET, pace + "/min", "best " + best, pace / (float) best, hot ? MoneyCards.GOLD : tint)
					.sign(hot ? Signs.FLAME : Signs.BOLT, hot ? MoneyCards.GOLD : tint);
		}
		Island is = BoardReader.island();
		if (is != Island.DWARVEN && is != Island.MINESHAFT) return;
		boolean way = is == Island.DWARVEN && (ShaftHunt.left() > 0 || ShaftHunt.paused() > 0 || GlassConfig.get().hideShaftPityHud);
		boolean told = !all && (is == Island.MINESHAFT || ShaftHunt.portals() > 0 || ShaftHunt.visits() > 0 || ShaftHunt.fastest() != null || ShaftLog.best() != null);
		if (!way && !told) return; // no heading over nothing
		w.band(Signs.PORTAL, "Mineshafts", Hues.MINING);
		if (is == Island.DWARVEN) search(w, all);
		if (all) return;
		if (is == Island.MINESHAFT && ShaftHunt.in()) w.row(null, ShaftHunt.name(), Ui.FIELD, coins(ShaftHunt.now()), ShaftHunt.time(), 0xFF000000 | MoneyCards.GOLD).sign(Signs.PICKAXE, MoneyCards.GOLD);
		if (ShaftHunt.visits() > 0) {
			boolean top = ShaftHunt.lastWasBest();
			w.row(null, "Visits ×" + ShaftHunt.visits(), Ui.FIELD, "≈ " + coins(ShaftHunt.average()), (top ? "best " : "last ") + coins(ShaftHunt.last())).sign(Signs.CHART, top ? MoneyCards.GOLD : Hues.MINING);
		}
		if (is == Island.MINESHAFT) CorpseProfit.sum(w);
	}

	private static String coins(double v) {
		return (v < 0 ? "-" : "") + Prices.fmt(Math.abs(v));
	}

	/** On the way to the next one: your portal while it is open, else the pity, and how the search goes. */
	private static void search(Widget w, boolean all) {
		int left = ShaftHunt.left(), still = ShaftHunt.paused();
		if (left > 0) {
			int rgb = left <= 10 ? Hues.BAD : Hues.GOOD;
			w.bar(null, "Portal open", 0xFF000000 | rgb, left + "s", "", left / 30f, rgb).sign(Signs.PORTAL, rgb).lit(ShaftHunt.foundAt());
		} else if (still > 0) w.row("Pity pauses", still + "s").sign(Signs.HOURGLASS);
		else if (GlassConfig.get().hideShaftPityHud) pity(w); // else its own bar says it
		if (all) return;
		if (ShaftHunt.portals() > 0) {
			long min = Math.round(ShaftHunt.each() / 60_000.0);
			w.row("Portals ×" + ShaftHunt.portals(), min < 1 ? "" : "≈ " + min + " min", ShaftHunt.missed() > 0 ? ShaftHunt.missed() + " missed" : "").sign(Signs.PORTAL);
		}
		ShaftLog.Way way = ShaftLog.best();
		if (way != null) w.row(null, "Pays best", Ui.FIELD, way.name(), coins(way.perHour()) + "/h", 0xFF000000 | MoneyCards.GOLD).sign(Signs.TROPHY, MoneyCards.GOLD);
		String fast = ShaftHunt.fastest();
		if (fast != null) w.row(null, "Fastest pity", Ui.FIELD, fast, ShaftHunt.perMinute(fast) + "/min", 0xFF000000 | GemColors.bright(fast.toUpperCase(java.util.Locale.ROOT))).sign(Signs.BOLT);
	}

	private static void pity(Widget w) {
		double[] p = BoardTracker.pity(BoardReader.tab(), false);
		if (p == null || p[1] <= 0) {
			w.row("Pity", "off", "turn on in /tab").sign(Signs.HOURGLASS);
			return;
		}
		double part = Math.max(0, Math.min(1, p[0] / p[1]));
		int min = ShaftHunt.minutes(p[0], p[1]);
		w.bar(null, "Pity", MoneyCards.QUIET, (int) (100 * part) + "%", part >= 1 ? "full" : min > 0 && min < 600 ? "≈ " + min + " min" : Num.grouped(p[1] - p[0]) + " left", (float) part,
				part >= 0.9 ? MoneyCards.GOLD : Hues.MINING).sign(Signs.HOURGLASS, part >= 0.9 ? MoneyCards.GOLD : Hues.MINING);
	}
}
