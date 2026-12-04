package dev.skyglass.mmm;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.combat.Alerts;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.track.ProfitRules;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** The money making methods that the profit tracker feeds (4.17): Zealots, Slayer, gemstones, farming and fishing. */
public final class Grinds {
	private Grinds() {
	}

	private static final Predicate<String> ANY = id -> true;

	private static boolean mines(Island i) {
		return i == Island.DWARVEN || i == Island.HOLLOWS || i == Island.MINESHAFT;
	}

	static final Grind ZEALOTS = new Grind(new Grind.Spec("zealots", "Zealots", Symbols.EYE, Ui.PURPLE, ProfitRules.Activity.COMBAT,
			i -> i == Island.END, c -> c.zealotMoneyCard, ANY, (w, m) -> {
				w.row("Zealots", String.valueOf(Alerts.zealotKills));
				w.bar(null, "Since special", 0xFF000000 | (Alerts.sinceSpecial >= 420 ? 0xFF6A5C : 0xFFC94A), String.valueOf(Alerts.sinceSpecial), "",
						Math.min(1f, Alerts.sinceSpecial / 420f), 0);
				if (Alerts.specials > 0) w.row("Specials", String.valueOf(Alerts.specials));
				dev.skyglass.combat.EndHud.rows(w);
				dev.skyglass.track.TrackerCard.extraRows(w);
			}));

	static final Grind SLAYER = new Grind(new Grind.Spec("slayer", "Slayer profit", Symbols.SWORD, Ui.RED, ProfitRules.Activity.SLAYER,
			i -> i != Island.CATACOMBS && i != Island.KUUDRA, c -> c.slayerMoneyCard, ANY, Grinds::slayerRows));

	// every mining drop, not gemstones alone: the profit card steps back for it, so it has to say all of it
	static final Grind MINING = new Grind(new Grind.Spec("mining", "Mining", Symbols.PICKAXE, Ui.PINK, ProfitRules.Activity.MINING,
			Grinds::mines, c -> c.gemstoneMoneyCard && !dev.skyglass.mining.PowderLoot.active() && !dev.skyglass.combat.Ghosts.inMist(), ANY,
			(w, m) -> dev.skyglass.track.TrackerCard.extraRows(w)));

	static final Grind FARMING = new Grind(new Grind.Spec("farming", "Farming", Symbols.LEAF, Ui.GREEN, ProfitRules.Activity.FARMING,
			i -> i == Island.GARDEN, c -> c.farmingMoneyCard, ANY, (w, m) -> dev.skyglass.track.TrackerCard.extraRows(w)));

	static final Grind FISHING = new Grind(new Grind.Spec("fishing", "Fishing", Symbols.FISH, Ui.BLUE, ProfitRules.Activity.FISHING,
			i -> i != Island.CATACOMBS && i != Island.KUUDRA, c -> c.fishingMoneyCard, ANY, (w, m) -> {
			}));

	static final List<Grind> ALL = List.of(ZEALOTS, SLAYER, MINING, FARMING, FISHING);

	/** What the bosses cost and what is left of the money, from the slayer tracker's own count. */
	private static void slayerRows(Widget w, MoneySession money) {
		SlayerCalc.Info in = BoardTracker.slayer.info();
		if (in == null) return;
		// what the session card showed, since this card stands in its place
		if (in.max() > 0 && in.phase() == SlayerCalc.Phase.GRIND) w.bar(null, "Quest", Ui.LABEL, Math.round(100 * in.cur() / in.max()) + "%", "",
				(float) Math.min(1, in.cur() / in.max()), Ui.RED);
		if (in.level() > 0 && !in.maxed() && in.bossesToNext() > 0) w.row("Level " + in.level(), in.bossesToNext() + " bosses to next");
		long bosses = since(in.bosses(), bossesBefore), spent = since(in.coinsSpent(), spentBefore);
		if (bosses <= 0) return;
		w.row("Bosses", String.valueOf(bosses), in.bossesPerHour() > 0 ? String.format(java.util.Locale.ROOT, "%.0f/h", in.bossesPerHour()) : "");
		if (spent > 0) {
			double net = money.profit() - spent;
			w.row("Quest costs", "-" + Prices.fmt(spent));
			w.row("After costs", (net < 0 ? "-" : "") + Prices.fmt(Math.abs(net)));
		}
	}

	/** The slayer tracker's counts when this money session had not begun: what was spent before is not taken off its money. */
	private static long bossesBefore, spentBefore, lastSpent = -1;

	/** How much of a running count belongs to this session; a count that started over counts whole. */
	static long since(long now, long before) {
		return now >= before ? now - before : now;
	}

	/** Whether any of these cards is switched on: then the tracker has to count although the profit card and the pickup log are off. */
	public static boolean wanted(GlassConfig c) {
		return c.zealotMoneyCard || c.slayerMoneyCard || c.gemstoneMoneyCard || c.farmingMoneyCard || c.fishingMoneyCard;
	}

	/** A drop the profit tracker booked for an activity. */
	public static void onGain(ProfitRules.Activity activity, String id, String name, long delta) {
		if (activity == null) return;
		Island island = BoardReader.island();
		long now = System.currentTimeMillis();
		for (Grind g : ALL) {
			if (delta > 0 && activity != g.spec.activity()) g.elsewhere(now);
			if (g.spec.on().test(GlassConfig.get()) && g.takes(activity, island, id)) g.gain(id, name, delta, now);
		}
	}

	private static int zealots;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Grinds::tick);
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
		for (Grind g : ALL) g.tick(now);
	}

	/** /skyglass profit reset. */
	public static void reset() {
		for (Grind g : ALL) g.reset();
	}
}
