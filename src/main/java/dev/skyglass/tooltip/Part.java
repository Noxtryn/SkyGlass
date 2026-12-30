package dev.skyglass.tooltip;

import java.util.List;

/** What a tooltip is made of, once {@link TipReader} has read it. Every word of the original is in one of these. */
sealed interface Part {
	/** Name, stars (a colour each), a pet's level, the line of rarity and kind, and the quiet lines right under the name ("Combat Pet"). */
	record Head(TipLine name, int[] stars, String level, String kind, int rarity, boolean raised, List<TipLine> under) implements Part {
	}

	/** A stat: its name, its value and where that comes from ("+30" yellow, "+50" blue ...). */
	record Stat(String name, TipLine value, List<TipLine> from) implements Part {
	}

	/** One gemstone socket: {@code kind} and {@code quality} of the stone in it (null: none), or locked. */
	record Socket(String kind, String quality, boolean locked) {
	}

	record Sockets(List<Socket> all) implements Part {
	}

	/** {@code count}: what a stacking enchantment has collected (-1: unknown), {@code next} where its next level starts (0: it has none). */
	record Ench(String name, int level, boolean ultimate, boolean stacking, boolean max, long count, long from, long next, String unit, List<TipLine> about) {
	}

	/** In the order they show: the ultimate one, the stacking ones, then the others from the highest level down. */
	record Enchants(List<Ench> all) implements Part {
	}

	/** The name of an ability or a bonus: what it is ("Full Set Bonus", null: an ability), the key that casts it, how many pieces of how many are worn. */
	record Title(String what, TipLine name, String key, int worn, int of) implements Part {
	}

	/** Mana, cooldown and the like, side by side. */
	record Costs(List<Pair> all) implements Part {
	}

	record Pair(TipLine name, TipLine value) implements Part {
	}

	/** One part of an estimated value: "Recombobulator", "12.4M", "3.1%". */
	record Share(String name, String coins, String percent) implements Part {
	}

	/** How far something is, 0 to 1: what it is, "93.8%", and the numbers behind it ("2.2M / 2.4M"); each may be empty. */
	record Bar(TipLine name, String value, String numbers, double share) implements Part {
	}

	/** Text; {@code flow}: a paragraph that may be wrapped anew, else a line as Hypixel broke it. */
	record Text(TipLine line, boolean flow) implements Part {
	}

	/** What it needs (red) and other small print: soulbound, "can be reforged". */
	record Small(TipLine line, boolean need) implements Part {
	}

	/** "Click to view!" */
	record Action(TipLine line) implements Part {
	}

	/** An empty line; {@code rule}: a line Hypixel drew across. */
	record Gap(boolean rule) implements Part {
	}
}
