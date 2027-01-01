package dev.skyglass.mmm;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.combat.Alerts;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.track.ProfitRules;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;

/**
 * The money making methods that the profit tracker feeds (4.17): Zealots, Slayer, mining, farming, fishing - and since 7.12.2026, when the
 * older card of the tracker went, also foraging, fighting and the mob commissions, each on every island.
 */
public final class Grinds {
	private Grinds() {
	}

	private static final Predicate<Island> ANYWHERE = i -> i != Island.CATACOMBS && i != Island.KUUDRA;

	/** The rows the tracker knows besides the items (commissions, corpses, pests, powder chests): of a session only. */
	private static final Grind.Rows EXTRA = (w, m, all) -> {
		if (!all) dev.skyglass.track.TrackerCard.extraRows(w);
	};

	static final Grind ZEALOTS = new Grind(new Grind.Spec("zealots", "Zealots", Signs.ZEALOT, Hues.END, ProfitRules.Activity.COMBAT,
			i -> i == Island.END, c -> c.zealotMoneyCard, (w, m, all) -> {
				w.band(Signs.EYE, "The End", Hues.END);
				if (!all) w.row("Zealots", String.valueOf(Alerts.zealotKills)).sign(Signs.SWORD);
				w.bar(null, "Since special", MoneyCards.QUIET, String.valueOf(Alerts.sinceSpecial), "", Math.min(1f, Alerts.sinceSpecial / 420f), Alerts.sinceSpecial >= 420 ? Hues.BAD : Hues.END)
						.sign(Signs.HOURGLASS, Alerts.sinceSpecial >= 420 ? Hues.BAD : Hues.END);
				if (all) return;
				if (Alerts.specials > 0) w.row("Specials", String.valueOf(Alerts.specials)).sign(Signs.SUMMONING_EYE, MoneyCards.GOLD);
				dev.skyglass.combat.EndHud.rows(w);
				dev.skyglass.track.TrackerCard.extraRows(w);
			}));

	static final Grind SLAYER = new Grind(new Grind.Spec("slayer", "Slayer profit", Signs.SKULL, Hues.SLAYER, ProfitRules.Activity.SLAYER,
			ANYWHERE, c -> c.slayerMoneyCard, Grinds::slayerRows));

	/** Gemstones apart from the rest of mining: before MINING, which takes what this one leaves. */
	static final Grind GEMS = new GemGrind(new Grind.Spec("gemshaft", "Gemstone Shafting", Signs.GEM, Hues.POWDER, ProfitRules.Activity.MINING,
			ANYWHERE, c -> c.gemShaftCard && !dev.skyglass.combat.Ghosts.inMist(), GemGrind::rows));

	// every other mining drop
	static final Grind MINING = new Grind(new Grind.Spec("mining", "Mining", Signs.PICKAXE, Hues.MINING, ProfitRules.Activity.MINING,
			ANYWHERE, c -> c.gemstoneMoneyCard && !dev.skyglass.mining.PowderLoot.active() && !dev.skyglass.combat.Ghosts.inMist(), EXTRA));

	static final Grind FARMING = new Grind(new Grind.Spec("farming", "Farming", Signs.WHEAT, Hues.FARMING, ProfitRules.Activity.FARMING,
			ANYWHERE, c -> c.farmingMoneyCard, EXTRA));

	static final Grind FISHING = new Grind(new Grind.Spec("fishing", "Fishing", Signs.FISH, Hues.FISHING, ProfitRules.Activity.FISHING,
			ANYWHERE, c -> c.fishingMoneyCard, (w, m, all) -> {
			}));

	static final Grind FORAGING = new Grind(new Grind.Spec("foraging", "Foraging", Signs.TREE, Hues.FORAGING, ProfitRules.Activity.FORAGING,
			ANYWHERE, c -> c.profitTracker, EXTRA));

	/** Every fight that is no slayer quest and no Zealot. */
	static final Grind COMBAT = new Grind(new Grind.Spec("combat", "Combat", Signs.SWORD, Hues.COMBAT, ProfitRules.Activity.COMBAT,
			i -> ANYWHERE.test(i) && (i != Island.END || !GlassConfig.get().zealotMoneyCard), c -> c.profitTracker && !dev.skyglass.combat.Ghosts.inMist(), EXTRA));

	/** The mobs of the mines' commissions. */
	static final Grind COMMISSIONS = new Grind(new Grind.Spec("commissions", "Commission mobs", Signs.SWORD, Hues.COMMISSIONS, ProfitRules.Activity.COMMISSIONS,
			ANYWHERE, c -> c.profitTracker && !dev.skyglass.combat.Ghosts.inMist(), EXTRA));

	static final List<Grind> ALL = List.of(ZEALOTS, SLAYER, GEMS, MINING, FARMING, FISHING, FORAGING, COMBAT, COMMISSIONS);

	/** The method of what is done where you are (in the mines mining, on the Garden farming), or null. */
	static Grind here() {
		ProfitRules.Activity a = dev.skyglass.track.Tracker.activity();
		Island is = BoardReader.island();
		for (Grind g : ALL) if (a != null && g.takes(a, is) && g.here()) return g;
		return null;
	}

	/** What the bosses cost and what is left of the money, from the slayer tracker's own count; the quest itself only where the session card does not say it. */
	private static void slayerRows(Widget w, MoneySession money, boolean all) {
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in == null) return;
		boolean session = GlassConfig.get().slayerSessionCard; // 8.12.2026: it stands beside this one now - nothing twice
		long bosses = since(in.bosses(), bossesBefore), spent = since(in.coinsSpent(), spentBefore);
		boolean costs = !all && bosses > 0 && spent > 0; // what the quests cost is only known of a session
		if (session && !costs) return;
		w.band(Signs.SLAYER_QUEST, "Quest", Hues.SLAYER);
		if (!session) {
			if (in.max() > 0 && in.phase() == SlayerCalc.Phase.GRIND) w.bar(null, "Quest", Ui.FIELD, Math.round(100 * in.cur() / in.max()) + "%", "",
					(float) Math.min(1, in.cur() / in.max()), Hues.SLAYER).sign(Signs.SWORD);
			if (in.level() > 0 && !in.maxed() && in.bossesToNext() > 0) w.row("Level " + in.level(), in.bossesToNext() + " bosses", "to next").sign(Signs.SLAYER_XP, MoneyCards.GOLD);
			if (bosses > 0 && !all) w.row("Bosses", String.valueOf(bosses), in.bossesPerHour() > 0 ? String.format(java.util.Locale.ROOT, "%.0f/h", in.bossesPerHour()) : "").sign(Signs.SLAYER_SLAIN);
		}
		if (costs) {
			double net = money.profit() - spent;
			w.row(null, "Quest costs", Ui.FIELD, "-" + Prices.fmt(spent), "", 0xFF000000 | Hues.BAD).sign(Signs.SLAYER_COST);
			w.row(null, "After costs", Ui.FIELD, (net < 0 ? "-" : "") + Prices.fmt(Math.abs(net)), "", 0xFF000000 | (net < 0 ? Hues.BAD : Hues.GOOD)).sign(Signs.COIN);
		}
	}

	/** The slayer tracker's counts when this money session had not begun: what was spent before is not taken off its money. */
	private static long bossesBefore, spentBefore, lastSpent = -1;

	/** How much of a running count belongs to this session; a count that started over counts whole. */
	static long since(long now, long before) {
		return now >= before ? now - before : now;
	}

	/** Whether any of these cards is switched on: then the tracker has to count although the pickup log is off. */
	public static boolean wanted(GlassConfig c) {
		return c.zealotMoneyCard || c.slayerMoneyCard || c.gemstoneMoneyCard || c.gemShaftCard || c.farmingMoneyCard || c.fishingMoneyCard || c.profitTracker;
	}

	/** A drop the profit tracker books for an activity ({@code delta} below nothing: it went into a craft). Called before it is in the tracker's own numbers. */
	public static void onGain(ProfitRules.Activity activity, String id, String name, long delta) {
		if (activity == null) return;
		dev.skyglass.replay.Replay.gain(id, name, delta);
		Island island = BoardReader.island();
		long now = System.currentTimeMillis();
		String gem = activity == ProfitRules.Activity.MINING ? Grind.gem(id, name) : null;
		if (gem != null) id = gem;
		if (delta > 0 && gem != null) dev.skyglass.mining.GemFocus.booked();
		else if (delta > 0 && activity != ProfitRules.Activity.MINING) dev.skyglass.mining.GemFocus.elsewhere();
		if (activity == ProfitRules.Activity.MINING) dev.skyglass.mining.ShaftHunt.gain(id, dev.skyglass.track.Tracker.price(id) * delta);
		for (Grind g : ALL) {
			if (delta > 0 && activity != g.spec.activity()) g.elsewhere(now);
			if (g.spec.on().test(GlassConfig.get()) && g.takes(activity, island, id)) g.gain(id, name, delta, now);
		}
	}

	/** You broke a gemstone: its card is there at once, the sacks tell of the stones later. */
	public static void gemMined(long now) {
		if (GlassConfig.get().gemShaftCard) GEMS.busy(now);
	}

	/** The game is closing. */
	public static void flush() {
		GemLedger.flush();
		dev.skyglass.mining.ShaftLog.flush();
	}

	private static int zealots;

	public static void init() {
		Beat.end("mmm.Grinds", Grinds::tick);
	}

	private static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		// a Zealot that left nothing is still Zealot grinding
		if (Alerts.zealotKills > zealots && GlassConfig.get().zealotMoneyCard && BoardReader.island() == Island.END) ZEALOTS.busy(now);
		zealots = Alerts.zealotKills;
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in != null) {
			// Until the first drop: the session begins where the quest now running was paid - its boss and its cost belong to it, also
			// when the drop is only booked after the kill. Counts that started over begin anew.
			if (SLAYER.idle(now) && (lastSpent < 0 || in.coinsSpent() != lastSpent || in.bosses() < bossesBefore)) {
				bossesBefore = in.bosses();
				spentBefore = lastSpent < 0 || in.coinsSpent() < lastSpent ? in.coinsSpent() : lastSpent;
			}
			lastSpent = in.coinsSpent();
		}
		boolean gems = GEMS.active(now);
		for (Grind g : ALL) if (g != MINING || !gems) g.tick(now); // the same minute is not on two clocks
		else g.rest(now);
	}

	/** /skyglass profit reset. */
	public static void reset() {
		dev.skyglass.mining.GemFocus.reset();
		dev.skyglass.mining.ShaftHunt.reset();
		for (Grind g : ALL) g.reset();
	}

	/** /skyglass profit reset all. */
	public static void resetAll() {
		for (Grind g : ALL) g.resetAll();
	}
}
