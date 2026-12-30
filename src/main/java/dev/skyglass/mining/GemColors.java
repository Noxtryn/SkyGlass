package dev.skyglass.mining;

import java.util.Locale;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The colours of the gemstones as they look in the texture pack you play with: the average colour of each stained glass pane there (red
 * #BB2831 for Ruby, green #398423 for Peridot and so on). Outlines, sparkles and glows of gemstones use these, so a vein glows in exactly
 * the colour of its blocks.
 */
public final class GemColors {
	private GemColors() {
	}

	/** The colour of a stained glass of this dye. */
	public static int ofDye(DyeColor d) {
		return switch (d) {
			case RED -> 0xBB2831;
			case WHITE -> 0xC4C9D9;
			case YELLOW -> 0xDEC337;
			case BLACK -> 0x4E4E5C; // the pack's lighter tone of black: the average (#2B2B34) would not show as an outline
			case BLUE -> 0x2F55D2;
			case CYAN -> 0x008C9B;
			case GREEN -> 0x398423;
			case LIGHT_BLUE -> 0x489BD2;
			case LIME -> 0x3CAF3E;
			case MAGENTA -> 0xB120AF;
			case ORANGE -> 0xCF7D23;
			case PINK -> 0xE39BC0;
			case PURPLE -> 0x7F39CF;
			case BROWN -> 0x8E5B30;
			case GRAY -> 0x5A5F66;
			case LIGHT_GRAY -> 0x9CA3AB;
		};
	}

	private static final java.util.Map<net.minecraft.world.level.block.Block, DyeColor> GLASS = new java.util.IdentityHashMap<>();

	/** The dye of stained glass or a pane of it, by its name (8.12.2026: 26.4's block no longer says it), or null. */
	private static DyeColor dye(net.minecraft.world.level.block.Block b) {
		if (GLASS.isEmpty()) {
			for (DyeColor d : DyeColor.values()) {
				for (String kind : new String[] {"_stained_glass", "_stained_glass_pane"}) {
					GLASS.put(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(d.getSerializedName() + kind)), d);
				}
			}
		}
		return GLASS.get(b);
	}

	/** The dye of a block if it is a gemstone (stained glass or pane), else null. */
	static DyeColor dyeOfState(BlockState st) {
		return st.getBlock() instanceof StainedGlassBlock || st.getBlock() instanceof StainedGlassPaneBlock ? dye(st.getBlock()) : null;
	}

	/** Whether a block is stained glass, or a pane of it, of this dye: quick enough to ask every block of the world. */
	static java.util.function.Predicate<BlockState> glassOf(DyeColor d) {
		net.minecraft.world.level.block.Block[] b = new net.minecraft.world.level.block.Block[2];
		dye(null); // the names are read
		int n = 0;
		for (var e : GLASS.entrySet()) if (e.getValue() == d && n < 2) b[n++] = e.getKey();
		net.minecraft.world.level.block.Block one = b[0], two = b[1];
		return s -> s.getBlock() == one || s.getBlock() == two;
	}

	/** The colour of a block if it is a gemstone (stained glass or pane), else -1. */
	public static int ofState(BlockState st) {
		if (!(st.getBlock() instanceof StainedGlassBlock) && !(st.getBlock() instanceof StainedGlassPaneBlock)) return -1;
		DyeColor d = dye(st.getBlock());
		return d == null ? -1 : ofDye(d);
	}

	/** The dye of a gemstone by its name ("Peridot" -> green), or null. */
	public static DyeColor dyeOf(String gem) {
		return switch (gem.toLowerCase(Locale.ROOT)) {
			case "ruby" -> DyeColor.RED;
			case "amber" -> DyeColor.ORANGE;
			case "sapphire" -> DyeColor.LIGHT_BLUE;
			case "jade" -> DyeColor.LIME;
			case "amethyst" -> DyeColor.PURPLE;
			case "topaz" -> DyeColor.YELLOW;
			case "jasper" -> DyeColor.MAGENTA;
			case "opal" -> DyeColor.WHITE;
			case "aquamarine" -> DyeColor.BLUE;
			case "citrine" -> DyeColor.BROWN;
			case "onyx" -> DyeColor.BLACK;
			case "peridot" -> DyeColor.GREEN;
			default -> null;
		};
	}

	/** A bright colour for a gemstone's name in words ("RUBY"): the pack's glass colours are too dark to read. */
	public static int bright(String gem) {
		return switch (gem) {
			case "RUBY" -> 0xFF5A5A;
			case "AMBER" -> 0xFFAA2A;
			case "TOPAZ" -> 0xFFE35A;
			case "JADE" -> 0x6BE68A;
			case "SAPPHIRE" -> 0x5AB4FF;
			case "AMETHYST" -> 0xC07AFF;
			case "JASPER" -> 0xFF6AD5;
			case "OPAL" -> 0xF2F2FF;
			case "ONYX" -> 0x8A8A9A;
			case "AQUAMARINE" -> 0x5AF0F0;
			case "CITRINE" -> 0xFFC24A;
			case "PERIDOT" -> 0x9AE65A;
			default -> 0x9FE7FF;
		};
	}

	/** The colour of a gemstone by its name, or -1. */
	public static int ofGem(String gem) {
		DyeColor d = dyeOf(gem);
		return d == null ? -1 : ofDye(d);
	}
}
