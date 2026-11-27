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

	/** The colour of a block if it is a gemstone (stained glass or pane), else -1. */
	public static int ofState(BlockState st) {
		if (st.getBlock() instanceof StainedGlassBlock g) return ofDye(g.getColor());
		if (st.getBlock() instanceof StainedGlassPaneBlock g) return ofDye(g.getColor());
		return -1;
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

	/** The colour of a gemstone by its name, or -1. */
	public static int ofGem(String gem) {
		DyeColor d = dyeOf(gem);
		return d == null ? -1 : ofDye(d);
	}
}
