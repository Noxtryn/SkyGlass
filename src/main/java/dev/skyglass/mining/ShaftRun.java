package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.planner.Stock;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Num;
import dev.skyglass.util.Rx;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * One visit to a Glacite Mineshaft, from coming in to leaving (15.12.2026, phase 2 of docs/PHASES-MINING.md): the corpses and scraps you got in
 * it, what leaving pays right now (a row of the scoreboard), a title once every corpse is looted, your keys in the title of the mineshaft,
 * and the visits of this session on the mining card.
 * <p>
 * What leaving pays (wiki "Glacite Mineshafts", Leaving Bonus): 1,000 Glacite Powder, 500 for each Suspicious Scrap, 250 for each corpse and
 * 10 for each point of cold; the owner's log agrees (one scrap at -10: "BYE! You got a +1,600 Glacite Powder"). The session counts only
 * what that line really said.
 */
public final class ShaftRun {
	private ShaftRun() {
	}

	static final int BASE = 1000, PER_SCRAP = 500, PER_CORPSE = 250, PER_COLD = 10;
	private static final Pattern BYE = Rx.p("^BYE! You got an? \\+([\\d,]{1,12}) Glacite Powder\\b.*");
	private static final int GREEN = 0x6BE68A;

	private static boolean in;
	private static long since, lastSeen;
	private static int corpses, scraps;
	/** A corpse still closed was seen in this visit, and the title was shown. */
	private static boolean sawOpen, told;
	private static int ticks = dev.skyglass.pace.Beat.phase();

	/** This session: visits, their time, corpses, scraps, and the powder for leaving; the last visit's time and corpses. */
	private static int runs, allCorpses, allScraps, lastCorpses;
	private static long allMs, allBonus, lastMs;

	public static void init() {
		Beat.end("mining.ShaftRun", ShaftRun::tick);
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			String t = message.getString();
			// three cheap looks before anything is made of the line
			if (!t.contains("CORPSE LOOT") && !t.startsWith("EXCAVATOR!", at(t)) && !t.startsWith("BYE!", at(t))) return;
			onLine(Rx.noCodes(t).strip());
		});
	}

	/** Where a line's text starts behind a colour code. */
	private static int at(String t) {
		int i = 0;
		while (i < t.length() && (t.charAt(i) == ' ' || t.charAt(i) == '\u00a7')) i += t.charAt(i) == ' ' ? 1 : 2;
		return i;
	}

	private static void onLine(String plain) {
		long powder = bonusOf(plain);
		if (powder >= 0) { // comes as you leave, before or after the island changes
			allBonus += powder;
			return;
		}
		if (!in) return;
		String kind = CorpseProfit.kindOf(plain);
		if (kind != null) {
			corpses++;
			ShaftStats.corpse(kind);
			dev.skyglass.sound.Tones.mining(dev.skyglass.sound.Tones.Mining.CORPSE, 1f);
		}
		else if (plain.startsWith("EXCAVATOR! You found a Suspicious Scrap")) scraps++;
	}

	/** The Glacite Powder of the line you get for leaving; -1 for any other line. */
	static long bonusOf(String plain) {
		Matcher m = BYE.matcher(plain);
		return m.matches() ? Long.parseLong(m.group(1).replace(",", "")) : -1;
	}

	/** The Glacite Powder leaving pays. */
	static int bonus(int scraps, int corpses, int cold) {
		return BASE + PER_SCRAP * scraps + PER_CORPSE * corpses + PER_COLD * cold;
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 10 != 0) return;
		long now = System.currentTimeMillis();
		Island is = BoardReader.island();
		if (is == Island.MINESHAFT) {
			if (!in) {
				in = true;
				since = now;
				corpses = scraps = 0;
				sawOpen = told = false;
				ShaftHunt.began();
				GemRush.entered();
				ShaftBest.entered();
				dev.skyglass.sound.Tones.nextGem();
			}
			lastSeen = now;
			lookAtCorpses();
		} else if (in && is != null && is != Island.UNKNOWN) finish(); // not in the short gap while the board changes
	}

	private static void finish() {
		in = false;
		long ms = lastSeen - since;
		ShaftHunt.ended(ms >= 3000, corpses, ms);
		String own = ShaftBest.left();
		if (ms < 3000) return;
		runs++;
		allMs += ms;
		allCorpses += corpses;
		allScraps += scraps;
		lastMs = ms;
		lastCorpses = corpses;
		if (GlassConfig.get().shaftSummary) dev.skyglass.gui.LuckShow.say(summary(ShaftHunt.visited(), ms, corpses, GemRush.visit(), ShaftHunt.last(), ShaftHunt.lastWasBest()), ShaftHunt.lastWasBest() ? 0xFFC83D : GREEN);
		if (own != null) dev.skyglass.gui.LuckShow.say(own, 0xFFC83D);
	}

	/** "Jasper 2:41 · 3 corpses · 214 gems · +4.2M · best yet": what a visit brought, in one line as you leave. */
	static String summary(String name, long ms, int corpses, int gems, double coins, boolean best) {
		StringBuilder b = new StringBuilder(name).append(' ').append(time(ms));
		if (corpses > 0) b.append(" · ").append(corpses).append(corpses == 1 ? " corpse" : " corpses");
		if (gems > 0) b.append(" · ").append(gems).append(gems == 1 ? " gem block" : " gem blocks");
		if (Math.abs(coins) >= 1) b.append(" · ").append(coins < 0 ? "-" : "+").append(dev.skyglass.data.Prices.fmt(Math.abs(coins)));
		return best ? b.append(" · best yet").toString() : b.toString();
	}

	// ----------------------------------------------------------------------------------------------- the corpses

	private static TabInfo readTab;
	private static Set<String> open;

	/**
	 * The kinds with a corpse still closed ("UMBER"), from the tab list's "Frozen Corpses" widget; empty when all are looted, null when the
	 * widget is not there. Read again only when the tab list changed.
	 */
	static Set<String> open() {
		TabInfo tab = BoardReader.tab();
		if (tab != readTab) {
			readTab = tab;
			TabInfo.Widget w = tab == null ? null : tab.widgets.get("frozen corpses");
			open = w == null ? null : openIn(w.lines());
		}
		return open;
	}

	/** How many corpses you can open, as the tab list and your keys say; -1 while the widget is not there. */
	static int openable() {
		TabInfo tab = BoardReader.tab();
		TabInfo.Widget w = tab == null ? null : tab.widgets.get("frozen corpses");
		return w == null ? -1 : ShaftPlan.openable(w.lines(), id -> {
			long have = Stock.seen(id);
			return have > 0 || Stock.inSacks(id) != null ? have : -1;
		});
	}

	static Set<String> openIn(List<String> lines) {
		Set<String> out = new HashSet<>();
		boolean any = false;
		for (String line : lines) {
			String t = line.strip().toUpperCase(Locale.ROOT);
			int colon = t.indexOf(':');
			if (colon <= 0 || !t.contains("LOOTED")) continue;
			any = true;
			if (t.contains("NOT LOOTED")) out.add(t.substring(0, colon).strip());
		}
		return any ? out : null;
	}

	/** "ALL CORPSES LOOTED", once, when the last one of this visit is done (not in a mineshaft others had emptied before you came). */
	private static void lookAtCorpses() {
		if (told) return;
		Set<String> left = open();
		if (left == null) return;
		if (!left.isEmpty()) {
			sawOpen = true;
			return;
		}
		if (!sawOpen && corpses == 0 || Titles.busy()) return; // another title stands: right after it
		told = true;
		if (!GlassConfig.get().corpsesDone || GlassConfig.get().shaftPlan && ShaftType.money()) return; // the gems come next, with a title of their own
		Titles.show("ALL CORPSES LOOTED", (hasRope() ? "Ascension Rope" : "Leave") + " now: +" + Num.grouped((long) now()) + " Glacite Powder", GREEN);
	}

	/** What leaving pays at this moment. */
	private static int now() {
		return bonus(scraps, corpses, ColdMeter.cold());
	}

	/** "+1,850 Glacite" for the scoreboard; null outside a mineshaft or switched off. */
	public static String boardBonus() {
		return in && GlassConfig.get().shaftBonus ? "+" + Num.grouped((long) now()) + " Glacite" : null;
	}

	static boolean hasRope() {
		return Stock.inInventory("ASCENSION_ROPE") > 0;
	}

	// ----------------------------------------------------------------------------------------------- your keys

	/**
	 * Your keys for the corpses that can be in this mineshaft, for the title as you come in: "Tungsten Key 3 · Umber Key 0", and a word when
	 * you carry no Ascension Rope. "?": SkyGlass has not seen your sacks yet.
	 */
	static String keys(String type) {
		StringBuilder b = new StringBuilder();
		if (type.equals("FAIR")) key(b, "Skeleton Key", "SKELETON_KEY");
		else {
			key(b, "Tungsten Key", "TUNGSTEN_KEY");
			key(b, "Umber Key", "UMBER_KEY");
		}
		if (!hasRope()) {
			Long sack = Stock.inSacks("ASCENSION_ROPE");
			b.append(sack != null && sack > 0 ? " · rope only in your sacks" : " · no Ascension Rope");
		}
		return b.toString();
	}

	private static void key(StringBuilder b, String name, String id) {
		if (!b.isEmpty()) b.append(" · ");
		long have = Stock.seen(id);
		b.append(name).append(' ').append(have > 0 || Stock.inSacks(id) != null ? Num.grouped(have) : "?");
	}

	/** Where to go first so that visiting all of them and then going to {@code end} is the shortest; -1 when there are none. */
	static int first(Vec3 me, List<Vec3> at, Vec3 end) {
		int best = -1;
		double least = Double.MAX_VALUE;
		for (int i = 0; i < at.size(); i++) {
			double d = me.distanceTo(at.get(i)) + rest(at.get(i), at, 1 << i, end);
			if (d < least) {
				least = d;
				best = i;
			}
		}
		return best;
	}

	private static double rest(Vec3 from, List<Vec3> at, int done, Vec3 end) {
		double least = Double.MAX_VALUE;
		for (int i = 0; i < at.size(); i++) {
			if ((done & 1 << i) == 0) least = Math.min(least, from.distanceTo(at.get(i)) + rest(at.get(i), at, done | 1 << i, end));
		}
		return least < Double.MAX_VALUE ? least : end == null ? 0 : from.distanceTo(end);
	}

	// ----------------------------------------------------------------------------------------------- the session

	/** A new session (/skyglass profit reset). */
	public static void reset() {
		runs = allCorpses = allScraps = lastCorpses = 0;
		allMs = allBonus = lastMs = 0;
	}

	/** "1:16". */
	static String time(long ms) {
		long s = Math.max(0, ms) / 1000;
		return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
	}

	/** The rows of the mining card: the mineshafts of this session, the last one, scraps and the powder for leaving. */
	public static void rows(Widget w) {
		if (runs == 0) return;
		w.row("Mineshafts", String.valueOf(runs), "≈ " + time(allMs / runs) + " each").sign(Signs.PICKAXE);
		w.row("Last one", time(lastMs), lastCorpses == 1 ? "1 corpse" : lastCorpses + " corpses").sign(Signs.CLOCK);
		if (allScraps > 0) w.row("Suspicious Scrap", String.valueOf(allScraps), "in mineshafts").sign(Signs.CHEST);
		ShaftStats.rows(w);
		if (allBonus > 0) w.row("Leaving bonus", "+" + Num.grouped(allBonus), "Glacite").sign(Signs.POWDER, dev.skyglass.ui.Hues.POWDER);
	}
}
