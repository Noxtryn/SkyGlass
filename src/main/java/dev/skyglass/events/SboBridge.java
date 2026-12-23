package dev.skyglass.events;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Speaks SBO's language. When someone in the party or co-op types an SBO command ({@code !profit}, {@code !chim},
 * {@code !since} ...), SkyGlass answers in the exact words and the exact calculation SBO would use, worked out from
 * SkyGlass's own event numbers, so a player on SBO sees the line they expect. The wording and the maths were measured
 * from SBO's open source (SkyblockOverhaul, Apache-2.0); the numbers are SkyGlass's own. Thanks in
 * {@code data/diana.NOTICE.txt}. Pure and unit-tested ({@code SboBridgeTest}) - no game needed.
 *
 * <p>What SkyGlass does not track it does not pretend to know: lootshare counts, kill-time personal bests and the
 * cryptic {@code !stats} line are left to a real SBO client in the party (this answerer stays silent on those).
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

	/** SBO's {@code TimeUtil.formatTime(ms)}: {@code 1d 2h 3m} while a minute or more, bare {@code 45s} under a minute, {@code 0s} at or below zero. */
	static String time(long ms) {
		if (ms <= 0) return "0s";
		long s = ms / 1000;
		long d = s / 86400;
		s %= 86400;
		long h = s / 3600;
		s %= 3600;
		long m = s / 60;
		s %= 60;
		if (d == 0 && h == 0 && m == 0) return s + "s";
		StringBuilder b = new StringBuilder();
		if (d > 0) b.append(d).append("d ");
		if (h > 0) b.append(h).append("h ");
		if (m > 0) b.append(m).append("m ");
		return b.toString().strip();
	}

	// ------------------------------------------------------------------------------------------------ the numbers

	/** Everything a command answer draws on, filled from Diana's event tracker (see {@link Diana#sboData()}). */
	static final class Data {
		long burrows, mobs, coins, playtimeMs;
		double hours, profit;
		String priceLabel = "Market";
		final Map<String, Long> mob = new HashMap<>(); // mob display name -> dug out
		final Map<String, Long> drop = new HashMap<>(); // SkyGlass loot id -> count
		final Map<String, Long> since = new HashMap<>(); // SBO's since-keys -> value
		final Map<String, Long> bestMf = new HashMap<>(); // SkyGlass loot id -> best Magic Find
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

	private static final Map<String, Ans> COMMANDS = new HashMap<>();

	private static void cmd(Ans a, String... aliases) {
		for (String alias : aliases) COMMANDS.put(alias, a);
	}

	static {
		cmd(d -> fmt("Chimera", g(d.drop, DianaRewards.CHIMERA), g(d.mob, INQ)) + " +0 LS", "!chim", "!chimera", "!chims", "!chimeras", "!book", "!books");
		cmd(d -> fmt("Inquisitor", g(d.mob, INQ), d.mobs), "!inq", "!inqs", "!inquisitor", "!inquis");
		cmd(d -> fmt("King", g(d.mob, KING), d.mobs), "!king", "!kings");
		cmd(d -> fmt("Sphinx", g(d.mob, SPHINX), d.mobs), "!sphinx", "!sphinxs");
		cmd(d -> fmt("Manticore", g(d.mob, MANTI), d.mobs), "!manti", "!mantis");
		cmd(d -> fmt("Dye", g(d.drop, DYE), d.mobs), "!dye", "!dyes");
		cmd(d -> "Burrows: " + commas(d.burrows) + " (" + perHour(d.burrows, d.hours) + "/h)", "!burrows", "!burrow");
		cmd(d -> fmt("Relics", g(d.drop, RELIC), g(d.mob, CHAMPION)), "!relic", "!relics");
		cmd(d -> fmt("Cores", g(d.drop, CORE), g(d.mob, MANTI)), "!core", "!manticore");
		cmd(d -> fmt("Stingers", g(d.drop, STINGER), g(d.mob, MANTI)), "!stinger", "!fatefulstinger");
		cmd(d -> fmt("Wool", g(d.drop, WOOL), g(d.mob, KING)), "!wool", "!shimmering", "!shimmeringwool");
		cmd(d -> fmt("Brain Food", g(d.drop, FOOD), g(d.mob, SPHINX)), "!food", "!brainfood", "!brain");
		cmd(d -> fmt("Looting 7", g(d.drop, DianaRewards.LOOTING), g(d.mob, SPHINX)), "!looting", "!looting7", "!loot7");
		cmd(d -> fmt("Braided feathers", g(d.drop, BRAIDED), d.mobs), "!braided", "!braideds");
		cmd(d -> fmt("King Shards", g(d.drop, SH_KING), g(d.mob, KING)), "!kingshard", "!kingshards");
		cmd(d -> fmt("Sphinx Shards", g(d.drop, SH_SPHINX), g(d.mob, SPHINX)), "!sphinxshard", "!sphinxshards");
		cmd(d -> fmt("Minotaur Shards", g(d.drop, SH_MINO), g(d.mob, MINOTAUR)), "!minotaurshard", "!minotaurshards", "!mtshard", "!mtshards");
		cmd(d -> fmt("Cretan Shards", g(d.drop, SH_BULL), g(d.mob, BULL)), "!cretanshard", "!cretanshards", "!certanshard", "!certanshards", "!bullshard", "!bullshards");
		cmd(d -> fmt("Harpy Shards", g(d.drop, SH_HARPY), g(d.mob, HARPY)), "!harpyshard", "!harpyshards");
		cmd(d -> "Shelmets: " + g(d.drop, SHELMET), "!shelmet", "!shelmets", "!dwarf", "!turtle", "!dwarfturtleshelmet");
		cmd(d -> "Antique Remedies: " + g(d.drop, REMEDY), "!remedies", "!remedy", "!antiqueremedies");
		cmd(d -> "Tiger Plushies: " + g(d.drop, PLUSHIE), "!plushie", "!plushies", "!tiger", "!crochettigerplushie");
		cmd(d -> "Ancient Claws: " + g(d.drop, CLAW) + " | Enchanted: " + g(d.drop, ECLAW), "!claws", "!claw", "!ancientclaw", "!ancientclaws");
		cmd(d -> "Enchanted Gold: " + g(d.drop, EGOLD), "!egold", "!enchantedgold");
		cmd(d -> "Crowns of Greed: " + g(d.drop, CROWN), "!crown", "!crowns", "!crownofgreed");
		cmd(d -> "Washed-up Souvenirs: " + g(d.drop, SOUVENIR), "!souvenir", "!souvenirs", "!washedupsouvenir");
		cmd(d -> fmt("Myth the Fish", g(d.drop, MYTH), g(d.mob, SPHINX)), "!myth", "!mythfish", "!myththefish");
		cmd(d -> "Mytho Frags: " + g(d.drop, FRAG), "!mythofrag", "!frags");
		cmd(d -> fmt("Urns", g(d.drop, URN), g(d.mob, BULL)), "!urns", "!urn", "!cretanurn");
		cmd(d -> fmt("Hilts", g(d.drop, DianaRewards.HILT), g(d.mob, HUNTER)), "!hilt", "!hiltofrevelations");
		cmd(d -> fmt("Sticks", g(d.drop, STICK), g(d.mob, MINOTAUR)), "!sticks", "!stick");
		cmd(d -> "Feathers: " + g(d.drop, DianaRewards.FEATHER), "!feathers", "!feather");
		cmd(d -> "Coins: " + commas(d.coins), "!coins", "!coin");
		cmd(d -> "Mobs: " + d.mobs + " (" + perHour(d.mobs, d.hours) + "/h)", "!mobs", "!mob");
		cmd(d -> "Wool (" + g(d.bestMf, WOOL) + "% ✯) Manticore (" + g(d.bestMf, CORE) + "% ✯) Stinger (" + g(d.bestMf, STINGER)
				+ "% ✯) Chim (" + g(d.bestMf, DianaRewards.CHIMERA) + "% ✯) Relic (" + g(d.bestMf, RELIC) + "% ✯) Food ("
				+ g(d.bestMf, FOOD) + "% ✯) Stick (" + g(d.bestMf, STICK) + "% ✯)", "!mf", "!magicfind");
		cmd(d -> "Playtime: " + time(d.playtimeMs), "!playtime");
		cmd(d -> {
			double hour = d.hours <= 0 ? 0 : d.profit / d.hours;
			return "Profit: " + num(d.profit) + " (" + d.priceLabel + ") " + num(hour) + "/h";
		}, "!profit", "!profits");
	}

	/** The answer SBO would give, or {@code null} when this answerer stays out of it (unknown or lootshare/PB command). */
	static String answer(String command, String arg, Data d) {
		if (command == null) return null;
		String c = command.toLowerCase(Locale.ROOT).strip();
		if (!c.startsWith("!")) c = "!" + c;
		if (c.equals("!since")) return since(arg, d);
		Ans a = COMMANDS.get(c);
		return a == null ? null : a.of(d);
	}

	/** SBO's {@code sinceResponse}. The lootshare variants are left out - SkyGlass does not track lootshares. */
	static String since(String arg, Data d) {
		if (arg == null) return null;
		String a = arg.toLowerCase(Locale.ROOT).replaceFirst("^!", "").strip();
		return switch (a) {
			case "chimera", "chim", "chims", "chimeras", "book", "books" -> "Inqs since chim: " + g(d.since, "inqsSinceChim");
			case "stick", "sticks" -> "Minos since stick: " + g(d.since, "minotaursSinceStick");
			case "relic", "relics" -> "Champs since relic: " + g(d.since, "champsSinceRelic");
			case "inq", "inqs", "inquisitor", "inquisitors", "inquis" -> "Mobs since inq: " + g(d.since, "mobsSinceInq");
			case "kings", "king" -> "Mobs since king: " + g(d.since, "mobsSinceKing");
			case "manti" -> "Mobs since manti: " + g(d.since, "mobsSinceManti");
			case "core", "cores" -> "Mantis since core: " + g(d.since, "mantiSinceCore");
			case "wool", "wools" -> "Kings since wool: " + g(d.since, "kingSinceWool");
			case "looting", "looting7", "loot7" -> "Sphinx since looting 7: " + g(d.since, "sphinxSinceLooting");
			case "sphinx", "sphinxs" -> "Mobs since sphinx: " + g(d.since, "mobsSinceSphinx");
			case "food", "brainfood", "brain" -> "Sphinx since brain food: " + g(d.since, "sphinxSinceFood");
			case "stinger", "stingers", "fatefulstinger" -> "Mantis since stinger: " + g(d.since, "mantiSinceStinger");
			default -> null;
		};
	}
}
