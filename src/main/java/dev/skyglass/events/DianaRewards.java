package dev.skyglass.events;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Server reward messages and the item keys used by Diana's tracker. */
final class DianaRewards {
	static final String CHIMERA = "ENCHANTMENT_ULTIMATE_CHIMERA_1";
	static final String LOOTING = "ENCHANTMENT_LOOTING_NEW_7";
	static final String FEATHER = "GRIFFIN_FEATHER";
	static final String HILT = "HILT_OF_REVELATIONS";
	private static final Set<String> LOOT = Set.of("ANCIENT_CLAW", "ANTIQUE_REMEDIES", "CROCHET_TIGER_PLUSHIE",
			"CROWN_OF_GREED", "DAEDALUS_STICK", "DWARF_TURTLE_SHELMET", "ENCHANTED_ANCIENT_CLAW", "ENCHANTED_GOLD",
			"ENCHANTED_IRON", FEATHER, "MINOS_RELIC", "WASHED_UP_SOUVENIR", HILT, "CRETAN_URN", "MANTI_CORE",
			"SHIMMERING_WOOL", "BRAIN_FOOD", "FABLED_STINGER", "FATEFUL_STINGER", "DYE_MYTHOLOGICAL", "MYTHOS_FRAGMENT",
			"BRAIDED_GRIFFIN_FEATHER", "MYTH_THE_FISH", CHIMERA, LOOTING, "SHARD_MINOS_HUNTER", "SHARD_CRETAN_BULL",
			"SHARD_HARPY", "SHARD_MINOTAUR", "SHARD_SPHINX", "SHARD_KING_MINOS");

	private static final Pattern COINS = Pattern.compile("^Wow! You dug out (\\d[\\d,]*(?:\\.\\d+)?) coins?!$");
	private static final Pattern TREASURE = Pattern.compile("^(?:RARE DROP! )?(?:Wow! )?You dug out (.+)!$");
	private static final Pattern RARE = Pattern.compile("^(?:(?:VERY |CRAZY )?RARE|INSANE|RNGESUS INCARNATE|PRAY TO RNGESUS) DROP!\\s+(.+)$");
	private static final Pattern SHARE = Pattern.compile("^LOOT SHARE!? You received (.+?)(?: for assisting .+| from .+)?!$");
	private static final Pattern MAGIC_FIND = Pattern.compile("\\s+\\(\\+([\\d,]+)%?(?:[^\\p{L}\\p{N}()]*) Magic Find\\)$");
	private static final Pattern ARTICLE = Pattern.compile("^(?:an?|the) ", Pattern.CASE_INSENSITIVE);
	private static final Pattern PREFIX_AMOUNT = Pattern.compile("^(\\d[\\d,]*)(?:[x×])?\\s+(.+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern SUFFIX_AMOUNT = Pattern.compile("^(.+?)\\s+\\(?[x×](\\d[\\d,]*)\\)?$", Pattern.CASE_INSENSITIVE);

	record Item(String key, String name, long amount, long magicFind) {
	}

	private DianaRewards() {
	}

	static double coins(String text) {
		Matcher matcher = COINS.matcher(text);
		if (!matcher.matches()) return 0;
		try {
			double value = Double.parseDouble(matcher.group(1).replace(",", ""));
			return Double.isFinite(value) ? value : 0;
		} catch (NumberFormatException ignored) {
			return 0;
		}
	}

	static Item treasure(String text) {
		// A plain "You dug out" can also report the burrow itself or a mob. Only the prefixed drop is unambiguously a treasure.
		if (!text.startsWith("RARE DROP! You dug out ")) return null;
		Matcher matcher = TREASURE.matcher(text);
		return matcher.matches() ? item(matcher.group(1), -1) : null;
	}

	static Item mobDrop(String text) {
		Matcher rare = RARE.matcher(text);
		Matcher share = SHARE.matcher(text);
		String body;
		if (rare.matches()) body = rare.group(1);
		else if (share.matches()) body = share.group(1);
		else return null;
		if (body.startsWith("You ")) return null;
		Matcher find = MAGIC_FIND.matcher(body);
		long magicFind = -1;
		if (find.find()) {
			magicFind = amount(find.group(1));
			body = body.substring(0, find.start()).stripTrailing();
		}
		Item item = item(body, magicFind);
		return item != null && known(item.key()) ? item : null;
	}

	private static Item item(String body, long magicFind) {
		String name = ARTICLE.matcher(body.strip()).replaceFirst("");
		if (name.startsWith("(") && name.endsWith(")")) name = name.substring(1, name.length() - 1).strip();
		long count = 1;
		Matcher prefix = PREFIX_AMOUNT.matcher(name);
		Matcher suffix = SUFFIX_AMOUNT.matcher(name);
		if (prefix.matches()) {
			count = amount(prefix.group(1));
			name = prefix.group(2);
		} else if (suffix.matches()) {
			count = amount(suffix.group(2));
			name = suffix.group(1);
		}
		String key = keyForName(name);
		if (key.isEmpty() || count <= 0) return null;
		if (key.equals(CHIMERA)) name = "Chimera I";
		else if (key.equals(LOOTING)) name = "Looting VII";
		else if (count > 1 && key.equals(FEATHER)) name = "Griffin Feather";
		return new Item(key, name, count, magicFind);
	}

	private static long amount(String number) {
		try {
			return Long.parseLong(number.replace(",", ""));
		} catch (NumberFormatException ignored) {
			return -1;
		}
	}

	static String keyForName(String name) {
		if (name == null) return "";
		String key = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
		return switch (key) {
			case "CHIMERA", "CHIMERA_I", "ENCHANTED_BOOK_CHIMERA", "ENCHANTED_BOOK_CHIMERA_I" -> CHIMERA;
			case "LOOTING_VII", "ENCHANTED_BOOK_LOOTING_VII" -> LOOTING;
			case "ENCHANTED_GOLD_INGOT", "ENCHANTED_GOLD_INGOTS" -> "ENCHANTED_GOLD";
			case "ENCHANTED_IRON_INGOT", "ENCHANTED_IRON_INGOTS" -> "ENCHANTED_IRON";
			case "GRIFFIN_FEATHERS" -> FEATHER;
			case "BRAIDED_GRIFFIN_FEATHERS" -> "BRAIDED_GRIFFIN_FEATHER";
			case "MYTHOS_FRAGMENTS" -> "MYTHOS_FRAGMENT";
			case "ANCIENT_CLAWS" -> "ANCIENT_CLAW";
			case "ENCHANTED_ANCIENT_CLAWS" -> "ENCHANTED_ANCIENT_CLAW";
			case "MYTHOLOGICAL_DYE" -> "DYE_MYTHOLOGICAL";
			case "MINOS_HUNTER_SHARD" -> "SHARD_MINOS_HUNTER";
			case "CRETAN_BULL_SHARD" -> "SHARD_CRETAN_BULL";
			case "HARPY_SHARD" -> "SHARD_HARPY";
			case "MINOTAUR_SHARD" -> "SHARD_MINOTAUR";
			case "SPHINX_SHARD" -> "SHARD_SPHINX";
			case "KING_MINOS_SHARD" -> "SHARD_KING_MINOS";
			default -> key;
		};
	}

	static String canonicalKey(String id) {
		return switch (id) {
			case "ULTIMATE_CHIMERA;1" -> CHIMERA;
			case "LOOTING_NEW;7", "LOOTING;7", "ENCHANTMENT_LOOTING_7" -> LOOTING;
			case "ATTRIBUTE_SHARD_MYTHOLOGICAL_RULER;1" -> "SHARD_MINOS_HUNTER";
			case "ATTRIBUTE_SHARD_MYTHOLOGICAL_RESISTANCE;1" -> "SHARD_CRETAN_BULL";
			case "ATTRIBUTE_SHARD_TREE_LURKER;1" -> "SHARD_HARPY";
			case "ATTRIBUTE_SHARD_MYTHOLOGICAL_FORTUNE;1" -> "SHARD_MINOTAUR";
			case "ATTRIBUTE_SHARD_BIG_GAME_HUNTER;1", "ATTRIBUTE_SHARD_MYTHOLOGICAL_TRACKER;1" -> "SHARD_SPHINX";
			case "ATTRIBUTE_SHARD_KING_OF_GREED;1" -> "SHARD_KING_MINOS";
			default -> id;
		};
	}

	static boolean known(String id) {
		return LOOT.contains(id);
	}

	static boolean canRoll(String id) { return DianaRollLoot.eligible(id); }

	static boolean petItem(String id) {
		if (id == null) return false;
		String key = canonicalKey(id);
		return switch (key) {
			case "ANTIQUE_REMEDIES", "CROCHET_TIGER_PLUSHIE", "DWARF_TURTLE_SHELMET", "WASHED_UP_SOUVENIR",
				"PET_ITEM_ANTIQUE_REMEDIES", "PET_ITEM_CROCHET_TIGER_PLUSHIE", "PET_ITEM_DWARF_TURTLE_SHELMET", "PET_ITEM_WASHED_UP_SOUVENIR" -> true;
			default -> false;
		};
	}

	/** Match chat with its inventory or sack receipt once, regardless of which reaches the client first. */
	static final class Receipts {
		private static final long WINDOW_MS = 8_000;
		private final Map<String, ArrayDeque<Entry>> pending = new HashMap<>();

		private record Entry(boolean chat, long amount, long time) {
		}

		long newAmount(String key, long amount, boolean chat, long now) {
			ArrayDeque<Entry> queue = pending.computeIfAbsent(key, k -> new ArrayDeque<>());
			while (!queue.isEmpty() && now - queue.peekFirst().time() > WINDOW_MS) queue.removeFirst();
			while (!queue.isEmpty() && queue.peekFirst().chat() != chat && amount > 0) {
				Entry earlier = queue.removeFirst();
				long overlap = Math.min(amount, earlier.amount());
				amount -= overlap;
				if (earlier.amount() > overlap) queue.addFirst(new Entry(earlier.chat(), earlier.amount() - overlap, earlier.time()));
			}
			if (amount > 0) queue.addLast(new Entry(chat, amount, now));
			return amount;
		}

		void clear() {
			pending.clear();
		}
	}
}
