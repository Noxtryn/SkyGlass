package dev.skyglass.nav;

import dev.skyglass.ai.RouteText;
import dev.skyglass.board.Island;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What a route's card shows on its banner (docs/ROUTES-DASHBOARD.md, R1): the material the route is for - its name, its colour and
 * the game's own block or item for it. Found from the words of the title ("Ruby under Amethyst Quadrant" is a ruby route), else
 * from the island. Nothing is drawn here that is not in the game: the banner is the material's real item on its own colour.
 * (R2 moves the banner; this class stays the one place that says which material a route has.)
 */
public final class RouteArt {
	private RouteArt() {
	}

	/** A banner: the word on it, its colour, and what {@link #icon} shows. */
	public record Art(String label, int rgb, String key) {
	}

	/** A material: its word as a whole word in a title ("fig", "figs" - not "config"), the banner's word, the colour. */
	private record Kind(String word, String label, int rgb, java.util.regex.Pattern in) {
		Kind(String word, String label, int rgb) {
			this(word, label, rgb, java.util.regex.Pattern.compile("(?<![a-z])" + word + "(?:s|es)?(?![a-z])"));
		}
	}

	/** The materials, in the order they are looked for: the first word found in the title wins. Colours are the game's own. */
	private static final Kind[] KINDS = {
			new Kind("ruby", "Ruby", 0xE8454F), new Kind("amber", "Amber", 0xF29A2E), new Kind("sapphire", "Sapphire", 0x4B9BEA),
			new Kind("jade", "Jade", 0x5FD35B), new Kind("amethyst", "Amethyst", 0xA85CE0), new Kind("topaz", "Topaz", 0xF2D43D),
			new Kind("jasper", "Jasper", 0xE35BC4), new Kind("opal", "Opal", 0xE6E9F2), new Kind("aquamarine", "Aquamarine", 0x3A6BE0),
			new Kind("citrine", "Citrine", 0xA8743A), new Kind("onyx", "Onyx", 0x4A4A55), new Kind("peridot", "Peridot", 0x3FA34D),
			new Kind("gemstone", "Gemstones", 0xC56BFF), new Kind("coal", "Coal", 0x5A5F6B), new Kind("diamond", "Diamond", 0x5FE3D9),
			new Kind("lapis", "Lapis", 0x3558C9), new Kind("emerald", "Emerald", 0x3BD46A), new Kind("redstone", "Redstone", 0xD93A2B),
			new Kind("gold", "Gold", 0xF4C430), new Kind("iron", "Iron", 0xC9B8A6), new Kind("tungsten", "Tungsten", 0x9AA3AD),
			new Kind("umber", "Umber", 0xA8623A), new Kind("glacite", "Glacite", 0x9AD8F2), new Kind("mithril", "Mithril", 0x4FB7B0),
			new Kind("titanium", "Titanium", 0xD8DCE2), new Kind("obsidian", "Obsidian", 0x5A3D8A), new Kind("fig", "Fig", 0x8E5BB8),
			new Kind("mangrove", "Mangrove", 0xB5503C), new Kind("hive", "Bee Hives", 0xF2B63D), new Kind("relic", "Relics", 0xB9A27A),
			new Kind("lantern", "Lanterns", 0xF2A03D), new Kind("stem", "Stems", 0x7BC96F), new Kind("fairy", "Fairy Souls", 0xF07BD0),
	};

	private static final Map<String, Art> BY_TEXT = new ConcurrentHashMap<>();
	/** Made when first drawn - never while the mod starts (item data is not bound then). */
	private static final Map<String, ItemStack> ICONS = new ConcurrentHashMap<>();

	/** The banner of a route with this title on this island (the island as a route stores it: a name or the catalog's zone id). */
	public static Art of(String title, String island) {
		String t = title == null ? "" : title.toLowerCase(Locale.ROOT);
		String key = t + '\u0000' + (island == null ? "" : island);
		Art known = BY_TEXT.get(key);
		if (known != null) return known;
		if (BY_TEXT.size() > 400) BY_TEXT.clear();
		Art art = null;
		for (Kind k : KINDS) {
			if (k.in().matcher(t).find()) {
				art = new Art(k.label(), k.rgb(), k.word());
				break;
			}
		}
		if (art == null) art = place(RouteText.island(island));
		BY_TEXT.put(key, art);
		return art;
	}

	/** A route with no material in its name: the banner of its island. */
	private static Art place(Island island) {
		if (island == null) return new Art("Route", 0x6C8CFF, "route");
		return switch (island) {
			case HOLLOWS -> new Art(island.display, 0xC56BFF, "gemstone");
			case DWARVEN -> new Art(island.display, 0x4FB7B0, "mithril");
			case MINESHAFT -> new Art(island.display, 0x9AD8F2, "glacite");
			case GOLD_MINE -> new Art(island.display, 0xF4C430, "gold");
			case DEEP_CAVERNS -> new Art(island.display, 0x5FE3D9, "diamond");
			case GALATEA, PARK -> new Art(island.display, 0x4FAE5B, "forest");
			case TORRHUS -> new Art(island.display, 0xF2B63D, "hive");
			case SPIDER -> new Art(island.display, 0xB9B9C4, "web");
			case END -> new Art(island.display, 0xD9D49A, "end");
			case CRIMSON -> new Art(island.display, 0xD9482B, "crimson");
			case RIFT -> new Art(island.display, 0x9A5BE0, "rift");
			case GARDEN, FARMING -> new Art(island.display, 0x8BC34A, "farm");
			case WINTER -> new Art(island.display, 0xCFE8F7, "glacite");
			case BAYOU, LOTUS -> new Art(island.display, 0x3FA3A0, "water");
			case HUB -> new Art(island.display, 0x6CBF5A, "hub");
			default -> new Art(island.display, 0x6C8CFF, "route");
		};
	}

	/** Whether a route on this island is a mining route: a block in the way is one you dig through. */
	static boolean digs(String island) {
		Island i = RouteText.island(island);
		return i != null && i.mining();
	}

	/** The game's own item for a banner (the gemstones are the stained glass they are mined as). */
	public static ItemStack icon(Art art) {
		return ICONS.computeIfAbsent(art.key(), k -> new ItemStack(item(k)));
	}

	private static Item glass(net.minecraft.world.item.DyeColor color) {
		return Items.STAINED_GLASS.pick(color);
	}

	private static Item item(String key) {
		return switch (key) {
			case "ruby" -> glass(net.minecraft.world.item.DyeColor.RED);
			case "amber" -> glass(net.minecraft.world.item.DyeColor.ORANGE);
			case "sapphire" -> glass(net.minecraft.world.item.DyeColor.LIGHT_BLUE);
			case "jade" -> glass(net.minecraft.world.item.DyeColor.LIME);
			case "amethyst" -> glass(net.minecraft.world.item.DyeColor.PURPLE);
			case "topaz" -> glass(net.minecraft.world.item.DyeColor.YELLOW);
			case "jasper" -> glass(net.minecraft.world.item.DyeColor.MAGENTA);
			case "opal" -> glass(net.minecraft.world.item.DyeColor.WHITE);
			case "aquamarine" -> glass(net.minecraft.world.item.DyeColor.BLUE);
			case "citrine" -> glass(net.minecraft.world.item.DyeColor.BROWN);
			case "onyx" -> glass(net.minecraft.world.item.DyeColor.BLACK);
			case "peridot" -> glass(net.minecraft.world.item.DyeColor.GREEN);
			case "gemstone" -> Items.AMETHYST_CLUSTER;
			case "coal" -> Items.COAL_ORE;
			case "diamond" -> Items.DIAMOND_ORE;
			case "lapis" -> Items.LAPIS_ORE;
			case "emerald" -> Items.EMERALD_ORE;
			case "redstone" -> Items.REDSTONE_ORE;
			case "gold" -> Items.GOLD_BLOCK;
			case "iron" -> Items.IRON_ORE;
			case "tungsten" -> Items.CLAY;
			case "umber" -> Items.TERRACOTTA;
			case "glacite" -> Items.PACKED_ICE;
			case "mithril" -> Items.PRISMARINE;
			case "titanium" -> Items.POLISHED_DIORITE;
			case "obsidian" -> Items.OBSIDIAN;
			case "fig" -> Items.STRIPPED_SPRUCE_LOG;
			case "mangrove" -> Items.MANGROVE_LOG;
			case "hive" -> Items.BEE_NEST;
			case "relic" -> Items.CHISELED_STONE_BRICKS;
			case "lantern" -> Items.LANTERN;
			case "stem" -> Items.FLOWERING_AZALEA;
			case "fairy" -> Items.PINK_TULIP;
			case "forest" -> Items.OAK_SAPLING;
			case "web" -> Items.COBWEB;
			case "end" -> Items.END_STONE;
			case "crimson" -> Items.NETHERRACK;
			case "rift" -> Items.AMETHYST_SHARD;
			case "farm" -> Items.WHEAT;
			case "water" -> Items.LILY_PAD;
			case "hub" -> Items.GRASS_BLOCK;
			default -> Items.COMPASS;
		};
	}
}
