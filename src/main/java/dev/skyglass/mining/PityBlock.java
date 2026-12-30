package dev.skyglass.mining;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * What the block in front of you adds to the Glacite Mineshaft pity, and how many of it are left until it is full (15.12.2026, phase 4 of
 * docs/PHASES-MINING.md) - a row under the pity on the scoreboard. The numbers are the wiki's ("Glacite Mineshafts", Block Qualities): Mithril 2,
 * Umber, Tungsten and Glacite 4, Titanium and the old gemstones 8, the four of the tunnels 10; a block broken by Mining Spread or Pickobulus
 * counts half, so with those it takes fewer swings than it says.
 * <p>
 * The last block decides the mineshaft: its own type then has 750 of 2,350 parts of the draw (else 100 of 1,700).
 */
public final class PityBlock {
	private PityBlock() {
	}

	/** A block that counts: its name, what it adds, and whether there is a mineshaft of its kind. */
	record Ore(String name, int adds, boolean shaft) {
	}

	private static final String[] OLD = {"Ruby", "Amber", "Amethyst", "Jade", "Sapphire", "Topaz", "Jasper", "Opal"}, NEW = {"Aquamarine", "Peridot", "Citrine", "Onyx"};
	/** Near the end the row says which mineshaft becomes likelier. */
	private static final double NEAR = 0.9;
	static final int MATCH = Math.round(100f * (100 + 650) / (1700 + 650));

	private static Ore last;
	private static long lastAt;

	/** {"Umber here", "+4 · 90 left"} for the scoreboard; null while you are not at an ore that counts. */
	public static String[] row(double[] pity) {
		if (pity == null || !GlassConfig.get().pityBlock) return null;
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.level != null && mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
			Ore o = of(mc.level.getBlockState(b.getBlockPos()));
			if (o != null) {
				last = o;
				lastAt = now;
			}
		}
		return last == null || now - lastAt > 15_000 ? null : row(last, pity[0], pity[1]); // it stays while you walk to the next vein
	}

	static String[] row(Ore o, double have, double full) {
		int left = left(o, have, full);
		String value = o.shaft() && have >= full * NEAR ? left + " left · " + MATCH + "% " + o.name() : "+" + o.adds() + " · " + left + " left";
		return new String[] {o.name() + " here", value};
	}

	/** How many of this block fill the pity; the next block after that is the portal's. */
	static int left(Ore o, double have, double full) {
		return (int) Math.ceil(Math.max(0, full - have) / o.adds());
	}

	private static final java.util.Map<BlockState, Ore> KNOWN = new java.util.IdentityHashMap<>();
	private static final Ore NONE = new Ore("", 0, false);

	static Ore of(BlockState s) {
		Ore o = KNOWN.computeIfAbsent(s, PityBlock::look);
		return o == NONE ? null : o;
	}

	/** Only the glass that can be mined here, including panes. The Base Camp's windows are decoration. */
	public static boolean gemstone(BlockState state, Island island, int z) {
		boolean tunnels = island == Island.MINESHAFT || island == Island.DWARVEN && z >= CommissionGuide.TUNNELS_MIN_Z;
		if (!tunnels && island != Island.HOLLOWS) return false;
		DyeColor dye = GemColors.dyeOfState(state);
		if (dye == null) return false;
		Ore ore = of(state);
		return ore != null && (tunnels || ore.adds() == 8);
	}

	private static Ore look(BlockState s) {
		DyeColor d = GemColors.dyeOfState(s);
		if (d != null) {
			for (String g : OLD) if (GemColors.dyeOf(g) == d) return new Ore(g, 8, true);
			for (String g : NEW) if (GemColors.dyeOf(g) == d) return new Ore(g, 10, true);
			return NONE;
		}
		if (CommissionGuide.titanium(s)) return new Ore("Titanium", 8, true);
		if (CommissionGuide.umber(s)) return new Ore("Umber", 4, true);
		if (CommissionGuide.tungsten(s)) return new Ore("Tungsten", 4, true);
		if (s.is(Blocks.PACKED_ICE)) return new Ore("Glacite", 4, false);
		if (CommissionGuide.mithril(s)) return new Ore("Mithril", 2, false);
		return NONE;
	}
}
