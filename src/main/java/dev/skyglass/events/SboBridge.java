package dev.skyglass.events;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Speaks SBO's language. When someone in the party or co-op types an SBO command ({@code !profit}, {@code !chim}, {@code !since},
 * {@code !stats} ...), SkyGlass answers in the exact words and with the exact calculation SBO would use, worked out from SkyGlass's own
 * numbers, so a player on SBO sees the line they expect. The wording and the maths were read from SBO's open source (SkyblockOverhaul,
 * Apache-2.0); the numbers are SkyGlass's own. Thanks in {@code data/diana.NOTICE.txt}. Pure and tested ({@code SboBridgeTest}).
 *
 * <p>Like SBO the answers count this event (the mayor's term); {@code !totalstats} all time, {@code !sessionstats} the session. Commands
 * that do something in SBO (warp, invite, promote ...) stay unanswered.
 */
final class SboBridge {
	private SboBridge() {
	}

	private static final DecimalFormatSymbols ROOT = DecimalFormatSymbols.getInstance(Locale.ROOT);
	private static final DecimalFormat COMMAS = new DecimalFormat("#,###", ROOT);
	private static final DecimalFormat BILLION = new DecimalFormat("0.00b", ROOT);
	private static final DecimalFormat MILLION = new DecimalFormat("0.0m", ROOT);
	private static final DecimalFormat THOUSAND = new DecimalFormat("0.0k", ROOT);
	private static final DecimalFormat INTEGER = new DecimalFormat("0", ROOT);
	private static final DecimalFormat PERCENT = percent(2);

	private static DecimalFormat percent(int decimals) {
		DecimalFormat f = new DecimalFormat("0." + "0".repeat(decimals), ROOT);
		f.setRoundingMode(RoundingMode.HALF_UP);
		return f;
	}

	/** SBO's {@code NumberUtil.formatNumber(n, false)}: k/m/b, otherwise a whole number. */
	static String num(double n) {
		double a = Math.abs(n);
		if (a >= 1_000_000_000) return BILLION.format(n / 1_000_000_000);
		if (a >= 1_000_000) return MILLION.format(n / 1_000_000);
		if (a >= 1_000) return THOUSAND.format(n / 1_000);
		return INTEGER.format(n);
	}

	/** SBO's {@code NumberUtil.formatNumber(n, true)}: grouped with commas. */
	static String commas(long n) {
		return COMMAS.format(n);
	}

	/** SBO's {@code DianaRates.calcPercentOne}: item/mob*100 to two places, {@code 0.00} when there is no mob. */
	static String pct(long item, long mob) {
		double r = mob <= 0 ? 0.0 : (double) item / mob * 100;
		return PERCENT.format(r);
	}

	/** SBO's {@code PartyCommands.fmt}: {@code "Label: count (pct%)"}, widening the decimals when a real count would read 0.00. */
	static String fmt(String label, long count, long denom) {
		String p = pct(count, denom);
		if (count > 0 && denom > 0 && isZero(p)) {
			double value = (double) count / denom * 100;
			int decimals = 3;
			do {
				p = percent(decimals).format(value);
				decimals++;
			} while (isZero(p));
		}
		return label + ": " + count + " (" + p + "%)";
	}

	private static boolean isZero(String p) {
		try {
			return Double.parseDouble(p) == 0.0;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/** SBO's per-hour: a two-place value, printed the way Kotlin prints a Double (a trailing {@code .0} stays). */
	static String perHour(long count, double hours) {
		double v = hours <= 0 ? 0.0 : BigDecimal.valueOf(count / hours).setScale(2, RoundingMode.HALF_UP).doubleValue();
		return kotlinDouble(v);
	}

	static String kotlinDouble(double v) {
		if (v == Math.rint(v) && !Double.isInfinite(v)) return (long) v + ".0";
		String s = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
		return s.contains(".") ? s : s + ".0";
	}

	/** SBO's {@code TimeUtil.formatTime(ms)}: {@code 1d 2h 3m}, {@code 2h 0m} (once an hour is there the minutes stay), {@code 45s} under a minute. */
	static String time(long ms) {
		return time(ms, false);
	}

	/** The time a kill took: like {@link #time}, under a minute with a tenth ({@code 12.3s}). */
	static String killTime(long ms) {
		return time(ms, true);
	}

	private static String time(long ms, boolean tenths) {
		if (ms <= 0) return "0s";
		long minutes = ms / 60_000, days = minutes / 1440, hours = minutes / 60 % 24;
		if (minutes == 0) {
			long t = (ms + 50) / 100;
			return tenths ? t / 10 + "." + t % 10 + "s" : ms / 1000 + "s";
		}
		StringBuilder b = new StringBuilder();
		if (days > 0) b.append(days).append("d ");
		if (hours > 0 || days > 0) b.append(hours).append("h ");
		return b.append(minutes % 60).append('m').toString();
	}

	/** Which numbers an answer is about. */
	enum Span {
		EVENT, TOTAL, SESSION
	}

	// ------------------------------------------------------------------------------------------------ the numbers

	/** Everything a command answer draws on, filled from Diana's tracker (see {@link Diana#sboData}). */
	static final class Data {
		long burrows, mobs, coins, playtimeMs;
		double hours, profit;
		/** The price SBO takes unless you change it there: what a sell offer brings. */
		String priceLabel = "Selloffer";
		final Map<String, Long> mob = new HashMap<>(); // mob display name -> dug out by you
		final Map<String, Long> mobLs = new HashMap<>(); // rare mob -> somebody else's you got a loot share for
		final Map<String, Long> drop = new HashMap<>(); // SkyGlass loot id -> count, loot shares left out
		final Map<String, Long> dropLs = new HashMap<>(); // SkyGlass loot id -> count from loot shares
		final Map<String, Long> since = new HashMap<>(); // rare mob -> mobs since the last one
		final Map<String, Long> sinceDrop = new HashMap<>(), sinceLs = new HashMap<>(); // loot id -> its mob since the last one (from a loot share)
		final Map<String, Long> bestMf = new HashMap<>(); // SkyGlass loot id -> best Magic Find
		final Map<String, Long> killBest = new HashMap<>(), killAverage = new HashMap<>(); // rare mob -> ms
	}

	private static long g(Map<String, Long> m, String k) {
		Long v = m.get(k);
		return v == null ? 0L : v;
	}

	// mob display names, as the dig messages read them
	private static final String INQ = "Minos Inquisitor", SPHINX = "Sphinx", KING = "King Minos", MANTI = "Manticore";
	private static final String CHAMPION = "Minos Champion", MINOTAUR = "Minotaur", BULL = "Cretan Bull", HARPY = "Harpy", HUNTER = "Minos Hunter";
	// loot ids (match DianaRewards)
	private static final String RELIC = "MINOS_RELIC", CORE = "MANTI_CORE", STINGER = "FATEFUL_STINGER", WOOL = "SHIMMERING_WOOL";
	private static final String FOOD = "BRAIN_FOOD", STICK = "DAEDALUS_STICK", DYE = "DYE_MYTHOLOGICAL", URN = "CRETAN_URN";
	private static final String BRAIDED = "BRAIDED_GRIFFIN_FEATHER", FRAG = "MYTHOS_FRAGMENT", MYTH = "MYTH_THE_FISH";
	private static final String CROWN = "CROWN_OF_GREED", SOUVENIR = "WASHED_UP_SOUVENIR", SHELMET = "DWARF_TURTLE_SHELMET";
	private static final String REMEDY = "ANTIQUE_REMEDIES", PLUSHIE = "CROCHET_TIGER_PLUSHIE", CLAW = "ANCIENT_CLAW", ECLAW = "ENCHANTED_ANCIENT_CLAW", EGOLD = "ENCHANTED_GOLD";
	private static final String SH_KING = "SHARD_KING_MINOS", SH_SPHINX = "SHARD_SPHINX", SH_MINO = "SHARD_MINOTAUR", SH_BULL = "SHARD_CRETAN_BULL", SH_HARPY = "SHARD_HARPY";

	private interface Ans {
		String of(Data d);
	}

	/** The drops SBO counts apart when they come from a loot share; every other one goes into one count. */
	private static final Set<String> LS_APART = Set.of(DianaRewards.CHIMERA, CORE, STINGER, WOOL, FOOD, DianaRewards.LOOTING);

	/** Whether a drop is counted apart when it came from a loot share. */
	static boolean sharedApart(String id) {
		return LS_APART.contains(id);
	}

	/** A drop's count as SBO shows it: the six rare ones without loot shares, the others with them. */
	private static long own(Data d, String id) {
		return g(d.drop, id) + (LS_APART.contains(id) ? 0 : g(d.dropLs, id));
	}

	private static final Map<String, Ans> COMMANDS = new HashMap<>();

	private static void cmd(Ans a, String... aliases) {
		for (String alias : aliases) COMMANDS.put(alias, a);
	}

	static {
		cmd(d -> fmt("Chimera", own(d, DianaRewards.CHIMERA), g(d.mob, INQ)) + " +" + g(d.dropLs, DianaRewards.CHIMERA) + " LS", "!chim", "!chimera", "!chims", "!chimeras", "!book", "!books");
		cmd(d -> fmt("Inquisitor", g(d.mob, INQ), d.mobs), "!inq", "!inqs", "!inquisitor", "!inquis");
		cmd(d -> fmt("King", g(d.mob, KING), d.mobs), "!king", "!kings");
		cmd(d -> fmt("Sphinx", g(d.mob, SPHINX), d.mobs), "!sphinx", "!sphinxs");
		cmd(d -> fmt("Manticore", g(d.mob, MANTI), d.mobs), "!manti", "!mantis");
		cmd(d -> fmt("Dye", own(d, DYE), d.mobs), "!dye", "!dyes");
		cmd(d -> "Burrows: " + commas(d.burrows) + " (" + perHour(d.burrows, d.hours) + "/h)", "!burrows", "!burrow");
		cmd(d -> fmt("Relics", own(d, RELIC), g(d.mob, CHAMPION)), "!relic", "!relics");
		cmd(d -> fmt("Cores", own(d, CORE), g(d.mob, MANTI)), "!core", "!manticore");
		cmd(d -> fmt("Stingers", own(d, STINGER), g(d.mob, MANTI)), "!stinger", "!fatefulstinger");
		cmd(d -> fmt("Wool", own(d, WOOL), g(d.mob, KING)), "!wool", "!shimmering", "!shimmeringwool");
		cmd(d -> fmt("Brain Food", own(d, FOOD), g(d.mob, SPHINX)), "!food", "!brainfood", "!brain");
		cmd(d -> fmt("Looting 7", own(d, DianaRewards.LOOTING), g(d.mob, SPHINX)), "!looting", "!looting7", "!loot7");
		cmd(d -> fmt("Braided feathers", own(d, BRAIDED), d.mobs), "!braided", "!braideds");
		cmd(d -> fmt("King Shards", own(d, SH_KING), g(d.mob, KING)), "!kingshard", "!kingshards");
		cmd(d -> fmt("Sphinx Shards", own(d, SH_SPHINX), g(d.mob, SPHINX)), "!sphinxshard", "!sphinxshards");
		cmd(d -> fmt("Minotaur Shards", own(d, SH_MINO), g(d.mob, MINOTAUR)), "!minotaurshard", "!minotaurshards", "!mtshard", "!mtshards");
		cmd(d -> fmt("Cretan Shards", own(d, SH_BULL), g(d.mob, BULL)), "!cretanshard", "!cretanshards", "!certanshard", "!certanshards", "!bullshard", "!bullshards");
		cmd(d -> fmt("Harpy Shards", own(d, SH_HARPY), g(d.mob, HARPY)), "!harpyshard", "!harpyshards");
		cmd(d -> "Shelmets: " + own(d, SHELMET), "!shelmet", "!shelmets", "!dwarf", "!turtle", "!dwarfturtleshelmet");
		cmd(d -> "Antique Remedies: " + own(d, REMEDY), "!remedies", "!remedy", "!antiqueremedies");
		cmd(d -> "Tiger Plushies: " + own(d, PLUSHIE), "!plushie", "!plushies", "!tiger", "!crochettigerplushie");
		cmd(d -> "Ancient Claws: " + own(d, CLAW) + " | Enchanted: " + own(d, ECLAW), "!claws", "!claw", "!ancientclaw", "!ancientclaws");
		cmd(d -> "Enchanted Gold: " + own(d, EGOLD), "!egold", "!enchantedgold");
		cmd(d -> "Crowns of Greed: " + own(d, CROWN), "!crown", "!crowns", "!crownofgreed");
		cmd(d -> "Washed-up Souvenirs: " + own(d, SOUVENIR), "!souvenir", "!souvenirs", "!washedupsouvenir");
		cmd(d -> fmt("Myth the Fish", own(d, MYTH), g(d.mob, SPHINX)), "!myth", "!mythfish", "!myththefish");
		cmd(d -> "Mytho Frags: " + own(d, FRAG), "!mythofrag", "!frags");
		cmd(d -> fmt("Urns", own(d, URN), g(d.mob, BULL)), "!urns", "!urn", "!cretanurn");
		cmd(d -> fmt("Hilts", own(d, DianaRewards.HILT), g(d.mob, HUNTER)), "!hilt", "!hiltofrevelations");
		cmd(d -> fmt("Sticks", own(d, STICK), g(d.mob, MINOTAUR)), "!sticks", "!stick");
		cmd(d -> "Feathers: " + own(d, DianaRewards.FEATHER), "!feathers", "!feather");
		cmd(d -> "Coins: " + commas(d.coins), "!coins", "!coin");
		cmd(d -> "Mobs: " + d.mobs + " (" + perHour(d.mobs, d.hours) + "/h)", "!mobs", "!mob");
		cmd(d -> "Wool (" + g(d.bestMf, WOOL) + "% ✯) Manticore (" + g(d.bestMf, CORE) + "% ✯) Stinger (" + g(d.bestMf, STINGER)
				+ "% ✯) Chim (" + g(d.bestMf, DianaRewards.CHIMERA) + "% ✯) Relic (" + g(d.bestMf, RELIC) + "% ✯) Food ("
				+ g(d.bestMf, FOOD) + "% ✯) Stick (" + g(d.bestMf, STICK) + "% ✯)", "!mf", "!magicfind");
		cmd(d -> "Playtime: " + time(d.playtimeMs), "!playtime");
		cmd(d -> "Profit: " + num(d.profit) + " (" + d.priceLabel + ") " + num(profitHour(d)) + "/h", "!profit", "!profits");
		// loot shares: the mobs of others you helped with, and what they gave you
		cmd(d -> "Inquisitor LS: " + g(d.mobLs, INQ), "!inqsls", "!inquisitorls", "!inquisls", "!lsinq", "!lsinqs", "!lsinquisitor", "!lsinquis");
		cmd(d -> "King LS: " + g(d.mobLs, KING), "!kingls", "!kingsls");
		cmd(d -> "Sphinx LS: " + g(d.mobLs, SPHINX), "!sphinxls", "!sphinxsls");
		cmd(d -> "Manticore LS: " + g(d.mobLs, MANTI), "!mantils", "!mantisls");
		cmd(d -> fmt("Chimera LS", g(d.dropLs, DianaRewards.CHIMERA), g(d.mobLs, INQ)), "!chimls", "!chimerals", "!bookls", "!lschim", "!lsbook", "!lootsharechim", "!lschimera");
		cmd(d -> fmt("Core LS", g(d.dropLs, CORE), g(d.mobLs, MANTI)), "!corels", "!manticorels", "!lscore", "!lsmanticore");
		cmd(d -> fmt("Stinger LS", g(d.dropLs, STINGER), g(d.mobLs, MANTI)), "!stingerls", "!fatefulstingerls", "!lsstinger", "!lsfatefulstinger");
		cmd(d -> fmt("Wool LS", g(d.dropLs, WOOL), g(d.mobLs, KING)), "!woolls", "!shimmeringwoolls", "!lsshimmering", "!lsshimmeringwool");
		cmd(d -> fmt("Brain Food LS", g(d.dropLs, FOOD), g(d.mobLs, SPHINX)), "!foodls", "!brainfoodls", "!lsbrainfood", "!lsbrain");
		cmd(d -> fmt("Looting 7 LS", g(d.dropLs, DianaRewards.LOOTING), g(d.mobLs, SPHINX)), "!lootingls", "!looting7ls", "!lslooting", "!lsloot7");
		cmd(d -> {
			StringBuilder b = new StringBuilder("Personal bests");
			for (String m : new String[] {INQ, MANTI, KING, SPHINX}) {
				Long best = d.killBest.get(m), average = d.killAverage.get(m);
				b.append(m.equals(INQ) ? ": " : " · ").append(m).append(": ").append(best == null ? "0.0s" : killTime(best)).append(" (avg ").append(average == null ? "-" : killTime(average)).append(')');
			}
			return b.toString();
		}, "!pb", "!pbs", "!personalbest", "!personalbests");
	}

	private static double profitHour(Data d) {
		return d.hours <= 0 ? 0 : d.profit / d.hours;
	}

	/** SBO's short line behind {@code !stats}: what is zero is left out, a Chimera's place stays when there are cores (both begin with C). */
	static String stats(Data d) {
		StringBuilder b = new StringBuilder();
		b.append("Pt:").append(time(d.playtimeMs)).append("-Pr:").append(num(d.profit)).append('/').append(num(profitHour(d))).append("/h-B:")
				.append(num(d.burrows)).append('/').append(rate(d.burrows, d.hours)).append("-M:").append(d.mobs).append('/').append(rate(d.mobs, d.hours)).append('-');
		part(b, "I:", g(d.mob, INQ), d.mobs);
		if (g(d.mobLs, INQ) > 0) b.append("LSI:").append(g(d.mobLs, INQ)).append('-');
		part(b, "S:", g(d.mob, SPHINX), d.mobs);
		part(b, "K:", g(d.mob, KING), d.mobs);
		part(b, "M:", g(d.mob, MANTI), d.mobs);
		long chims = g(d.drop, DianaRewards.CHIMERA), cores = g(d.drop, CORE), chimsLs = g(d.dropLs, DianaRewards.CHIMERA);
		if (chims > 0 || cores > 0) b.append('C').append(chims).append('/').append(pct(chims, g(d.mob, INQ))).append("%-");
		if (chimsLs > 0) b.append("LS: ").append(chimsLs).append("/(").append(pct(chimsLs, g(d.mobLs, INQ))).append("%)-");
		part(b, "S", own(d, STICK), g(d.mob, MINOTAUR));
		part(b, "R", own(d, RELIC), g(d.mob, CHAMPION));
		part(b, "C", cores, g(d.mob, MANTI));
		part(b, "W", g(d.drop, WOOL), g(d.mob, KING));
		if (own(d, DYE) > 0) b.append('D').append(own(d, DYE)).append('/').append(pct(own(d, DYE), d.mobs)).append('%');
		return b.toString();
	}

	private static void part(StringBuilder b, String label, long n, long of) {
		if (n > 0) b.append(label).append(n).append('/').append(pct(n, of)).append("%-");
	}

	/** Per hour with two places ({@code 412.50}). */
	private static String rate(long n, double hours) {
		return PERCENT.format(hours <= 0 ? 0 : n / hours);
	}

	private static final Pattern STATS = Pattern.compile("^Pt:([\\w ]+)-Pr:(-?[\\d.,]+[kmb]?)/(-?[\\d.,]+[kmb]?)/h-B:([\\d.,]+[kmb]?)/([\\d.,]+)-M:(\\d+)/([\\d.,]+)-(.*)$");
	private static final Pattern PART = Pattern.compile("(LSI|LS|[ISKMCRWD]):? ?(\\d+)(?:/\\(?([\\d.,]+)%\\)?)?");

	/** Such a line in words ("2h 5m · 12.3m profit (4.9m/h) · 5.0k burrows (412.50/h) · ..."), or null for every other text. */
	static String readStats(String text) {
		Matcher m = STATS.matcher(text);
		if (!m.matches()) return null;
		StringBuilder b = new StringBuilder(m.group(1)).append("  ·  ").append(m.group(2)).append(" profit (").append(m.group(3)).append("/h)  ·  ").append(m.group(4)).append(" burrows (")
				.append(m.group(5)).append("/h)  ·  ").append(m.group(6)).append(" mobs");
		int chims = 0; // the first C counts Chimeras, the second one cores
		Matcher p = PART.matcher(m.group(8));
		while (p.find()) {
			boolean mob = m.group(8).startsWith(":", p.end(1));
			String name = switch (p.group(1)) {
				case "I" -> "Inq";
				case "LSI" -> "Inq LS";
				case "LS" -> "Chim LS";
				case "K" -> "King";
				case "M" -> "Manti";
				case "S" -> mob ? "Sphinx" : "Stick";
				case "R" -> "Relic";
				case "C" -> chims++ == 0 ? "Chim" : "Core";
				case "W" -> "Wool";
				default -> "Dye";
			};
			if (!p.group(2).equals("0")) b.append("  ·  ").append(p.group(2)).append(' ').append(name);
		}
		return b.toString();
	}

	/** {@code !stats}, {@code !totalstats} and {@code !sessionstats} are about one player: the one named, or the one who asks. */
	static boolean forOnePlayer(String command) {
		return span(command) != null;
	}

	private static Span span(String command) {
		return switch (command.toLowerCase(Locale.ROOT).replaceFirst("^!", "")) {
			case "stats", "stat" -> Span.EVENT;
			case "totalstats", "totalstat" -> Span.TOTAL;
			case "sessionstats", "sessionstat" -> Span.SESSION;
			default -> null;
		};
	}

	/** The whole line SBO would answer with, or {@code null} for a word that is no such command. */
	static String answer(String command, String arg, Function<Span, Data> numbers) {
		if (command == null) return null;
		String c = command.toLowerCase(Locale.ROOT).replaceFirst("^!", "").strip();
		Span span = span(c);
		if (span != null) return stats(numbers.apply(span)); // the one answer SBO writes without its name in front
		String said;
		if (c.equals("since")) said = since(arg, numbers.apply(Span.EVENT));
		else {
			Ans a = arg == null ? COMMANDS.get("!" + c) : null; // "!chim please" is talk, no command
			said = a == null ? null : a.of(numbers.apply(Span.EVENT));
		}
		return said == null ? null : "[SBO] " + said;
	}

	/** SBO's {@code sinceResponse}. */
	static String since(String arg, Data d) {
		if (arg == null) return null;
		String a = arg.toLowerCase(Locale.ROOT).replaceFirst("^!", "").strip();
		return switch (a) {
			case "chimera", "chim", "chims", "chimeras", "book", "books" -> "Inqs since chim: " + g(d.sinceDrop, DianaRewards.CHIMERA);
			case "stick", "sticks" -> "Minos since stick: " + g(d.sinceDrop, STICK);
			case "relic", "relics" -> "Champs since relic: " + g(d.sinceDrop, RELIC);
			case "inq", "inqs", "inquisitor", "inquisitors", "inquis" -> "Mobs since inq: " + g(d.since, INQ);
			case "lschim", "chimls", "lschimera", "chimerals", "lsbook", "bookls", "lootsharechim" -> "Inqs since lootshare chim: " + g(d.sinceLs, DianaRewards.CHIMERA);
			case "kings", "king" -> "Mobs since king: " + g(d.since, KING);
			case "manti" -> "Mobs since manti: " + g(d.since, MANTI);
			case "core", "cores" -> "Mantis since core: " + g(d.sinceDrop, CORE);
			case "wool", "wools" -> "Kings since wool: " + g(d.sinceDrop, WOOL);
			case "corels", "lscore" -> "Mantis since lootshare core: " + g(d.sinceLs, CORE);
			case "woolls", "lswool" -> "Kings since lootshare wool: " + g(d.sinceLs, WOOL);
			case "looting", "looting7", "loot7" -> "Sphinx since looting 7: " + g(d.sinceDrop, DianaRewards.LOOTING);
			case "lootingls", "lslooting", "looting7ls" -> "Sphinx since lootshare looting 7: " + g(d.sinceLs, DianaRewards.LOOTING);
			case "sphinx", "sphinxs" -> "Mobs since sphinx: " + g(d.since, SPHINX);
			case "food", "brainfood", "brain" -> "Sphinx since brain food: " + g(d.sinceDrop, FOOD);
			case "foodls", "brainfoodls", "lsfood", "lsbrainfood", "lsbrain" -> "Sphinx since lootshare brain food: " + g(d.sinceLs, FOOD);
			case "stinger", "stingers", "fatefulstinger" -> "Mantis since stinger: " + g(d.sinceDrop, STINGER);
			case "stingerls", "lsstinger", "fatefulstingerls", "lsfatefulstinger" -> "Mantis since lootshare stinger: " + g(d.sinceLs, STINGER);
			default -> null;
		};
	}
}
