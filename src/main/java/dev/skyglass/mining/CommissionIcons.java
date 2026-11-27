package dev.skyglass.mining;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The icon of a commission: the same motifs MiningQOL puts in front of its mineshaft commissions (a pickaxe for the explorer, a wolf
 * for the maniac, a gemstone block per gemstone, packed ice for glacite, ...), drawn by Minecraft itself from vanilla items, so no
 * picture is copied. Commissions MiningQOL has no icon for get one of the same kind.
 */
public final class CommissionIcons {
	private CommissionIcons() {
	}

	private static final Map<String, ItemStack> CACHE = new HashMap<>();

	/** First match wins: lower-case part of the commission's name, then the item. */
	private static Item pick(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		// glacite mineshafts (the eleven icons of MiningQOL)
		if (n.contains("mineshaft explorer")) return Items.DIAMOND_PICKAXE;
		if (n.contains("maniac")) return Items.BONE;
		if (n.contains("corpse")) return Items.LAPIS_BLOCK;
		if (n.contains("scrap")) return Items.NETHERITE_SCRAP;
		if (n.contains("glacite collector")) return Items.PACKED_ICE;
		if (n.contains("tungsten")) return Items.SMOOTH_BASALT;
		if (n.contains("umber")) return Items.TERRACOTTA;
		if (n.contains("onyx")) return Items.STAINED_GLASS.black();
		if (n.contains("aquamarine")) return Items.STAINED_GLASS.cyan();
		if (n.contains("citrine")) return Items.STAINED_GLASS.orange();
		if (n.contains("peridot")) return Items.STAINED_GLASS.lime();
		// the gemstones of the Crystal Hollows and Dwarven Mines
		if (n.contains("jade")) return Items.STAINED_GLASS.lime();
		if (n.contains("amber")) return Items.STAINED_GLASS.orange();
		if (n.contains("topaz")) return Items.STAINED_GLASS.yellow();
		if (n.contains("sapphire")) return Items.STAINED_GLASS.lightBlue();
		if (n.contains("amethyst")) return Items.STAINED_GLASS.purple();
		if (n.contains("ruby")) return Items.STAINED_GLASS.red();
		// the Dwarven Mines
		if (n.contains("mithril powder")) return Items.PRISMARINE_SHARD;
		if (n.contains("mithril")) return Items.PRISMARINE_CRYSTALS;
		if (n.contains("titanium")) return Items.POLISHED_DIORITE;
		if (n.contains("glacite walker")) return Items.SNOWBALL;
		if (n.contains("star sentry")) return Items.IRON_BLOCK;
		if (n.contains("treasure") || n.contains("chest")) return Items.CHEST;
		if (n.contains("goblin")) return Items.EMERALD;
		if (n.contains("raffle")) return Items.GOLD_NUGGET;
		if (n.contains("hard stone")) return Items.STONE;
		if (n.contains("crystal hunter")) return Items.AMETHYST_SHARD;
		if (n.contains("slayer")) return Items.IRON_SWORD;
		return Items.DIAMOND_PICKAXE;
	}

	public static ItemStack of(String commission) {
		return CACHE.computeIfAbsent(commission, k -> new ItemStack(pick(k)));
	}
}
