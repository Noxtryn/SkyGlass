package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.pace.Beat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Whether you are out for gemstones (31.12.2026): the first one you break says yes, and it stays so while you take a few ores on the way - only
 * several of them without a gemstone in between say no. It decides which of the two mining cards stands there ({@link dev.skyglass.mmm.Grinds}),
 * never what is counted. Only blocks you aimed at yourself count: what Mining Spread takes along is one step, a neighbour's vein none.
 */
public final class GemFocus {
	private GemFocus() {
	}

	/** The rule alone, without the game (GemFocusTest). */
	static final class Rule {
		private boolean on;
		private int others;

		void gem() {
			on = true;
			others = 0;
		}

		/** An ore, or a drop of something else you do. */
		void other(int leaveAfter) {
			if (++others >= leaveAfter) on = false;
		}

		/** A gemstone came in without a block seen breaking (an ability took it): enough to begin, not enough to come back after ores - the sacks tell late. */
		void booked() {
			if (others == 0) on = true;
		}

		boolean on() {
			return on;
		}

		void clear() {
			on = false;
			others = 0;
		}
	}

	/** Gemstones broken in each of the last sixty seconds. */
	static final class Pace {
		private final int[] n = new int[60];
		private final long[] second = new long[60];
		private int best;

		void add(long now) {
			long s = now / 1000;
			int i = (int) (s % 60);
			if (second[i] != s) {
				second[i] = s;
				n[i] = 0;
			}
			n[i]++;
			best = Math.max(best, now(now));
		}

		int now(long now) {
			long s = now / 1000;
			int sum = 0;
			for (int i = 0; i < 60; i++) if (s - second[i] < 60) sum += n[i];
			return sum;
		}

		int best() {
			return best;
		}

		void clear() {
			java.util.Arrays.fill(n, 0);
			best = 0;
		}
	}

	private static final Rule RULE = new Rule();
	private static final Pace PACE = new Pace();
	/** What a block you aim at is. */
	private static final String ORE = "";
	private static final int AIMED = 4;
	/** The server's answer may come after you moved on to the next block. */
	private static final long LATE_MS = 1500;
	private static final BlockPos[] POS = new BlockPos[AIMED];
	private static final String[] KIND = new String[AIMED];
	private static final long[] AT = new long[AIMED];
	/** Whether it is what this mineshaft is mined for. */
	private static final boolean[] SHAFT = new boolean[AIMED];
	private static int next;
	private static Object world;

	private static String gem = "";
	private static long gemAt;

	public static void init() {
		Beat.end("mining.GemFocus", GemFocus::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level != world) {
			world = mc.level;
			java.util.Arrays.fill(POS, null);
		}
		if (mc.player == null || mc.level == null || mc.gui.screen() != null || !mc.options.keyAttack.isDown() || !PickaxeAbility.miningIsland()) return;
		if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos pos = hit.getBlockPos();
		long now = System.currentTimeMillis();
		int last = (next + AIMED - 1) % AIMED;
		if (pos.equals(POS[last])) {
			AT[last] = now;
			return;
		}
		BlockState state = mc.level.getBlockState(pos);
		String kind = kind(state, BoardReader.island(), pos.getZ());
		if (kind == null) return;
		POS[next] = pos.immutable();
		KIND[next] = kind;
		String shaft = ShaftType.current();
		SHAFT[next] = !shaft.isEmpty() && ShaftVeins.wanted(ShaftRoutes.layout(shaft)).test(state);
		AT[next] = now;
		next = (next + 1) % AIMED;
	}

	/** The gemstone's name, {@link #ORE} for another ore, null for what is only in the way (Hard Stone, a wall). */
	private static String kind(BlockState s, Island is, int z) {
		if (PityBlock.gemstone(s, is, z)) return PityBlock.of(s).name();
		if (GemColors.dyeOfState(s) != null) return null;
		for (OreEsp.Kind k : OreEsp.KINDS) if (k.blocks().test(s) && OreEsp.belongs(k, is, z)) return ORE;
		return null;
	}

	/** A block changed on the client: one you aimed at is gone. */
	public static void changed(BlockPos pos, BlockState now) {
		for (int i = 0; i < AIMED; i++) {
			if (POS[i] == null || !POS[i].equals(pos)) continue;
			if (!now.isAir() && !now.is(Blocks.BEDROCK)) return; // titanium that comes up in mithril is still there
			POS[i] = null;
			long t = System.currentTimeMillis();
			if (t - AT[i] > LATE_MS) return;
			if (SHAFT[i]) ShaftBest.mined(pos, t);
			if (KIND[i].isEmpty()) RULE.other(GlassConfig.get().gemShaftLeave);
			else mined(pos, KIND[i], t);
			return;
		}
	}

	private static void mined(BlockPos pos, String name, long now) {
		gem = name;
		gemAt = now;
		RULE.gem();
		PACE.add(now);
		dev.skyglass.mmm.Grinds.gemMined(now);
		sparks(now);
		GemRush.mined(pos, name, now);
	}

	/** A gemstone was booked. */
	public static void booked() {
		RULE.booked();
	}

	/** Something of another activity was booked (a fight, a catch). */
	public static void elsewhere() {
		RULE.other(GlassConfig.get().gemShaftLeave);
	}

	public static boolean on() {
		return RULE.on();
	}

	/** The gemstone you broke last ("Ruby"), "" before the first. */
	public static String gem() {
		return gem;
	}

	public static long gemAt() {
		return gemAt;
	}

	/** Its colour; before the first an opal's. */
	public static int tint() {
		return gem.isEmpty() ? 0xDCD6FF : GemColors.bright(gem.toUpperCase(Locale.ROOT));
	}

	public static int perMinute(long now) {
		return PACE.now(now);
	}

	public static int bestMinute() {
		return PACE.best();
	}

	public static void reset() {
		RULE.clear();
		PACE.clear();
		gem = "";
		gemAt = 0;
	}

	// ------------------------------------------------------------------------------------------------ splinters --

	/** A splinter flies from the crosshair outwards and falls. */
	private record Spark(float angle, float speed, float size, int rgb, long born) {
	}

	private static final int EACH = 3, MOST = 24;
	private static final long LIFE = 460, BETWEEN = 110;
	private static final List<Spark> SPARKS = new ArrayList<>();
	private static final Random RND = new Random();
	private static long sparkAt;

	/** A few splinters in the stone's colour, with Effects on Full only and never more than {@link #MOST}. */
	private static void sparks(long now) {
		if (!Fx.full() || !GlassConfig.get().gemSparks || now - sparkAt < BETWEEN || SPARKS.size() + EACH > MOST) return;
		sparkAt = now;
		for (int i = 0; i < EACH; i++) {
			int rgb = i == 0 ? 0xFFFFFF : tint();
			SPARKS.add(new Spark((float) (RND.nextFloat() * Math.PI * 2), 16 + RND.nextFloat() * 20, 4 + RND.nextFloat() * 4, rgb, now));
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		if (SPARKS.isEmpty()) return;
		if (!Fx.full()) {
			SPARKS.clear();
			return;
		}
		long now = System.currentTimeMillis();
		SPARKS.removeIf(s -> now - s.born() >= LIFE);
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		for (Spark s : SPARKS) {
			float t = (now - s.born()) / (float) LIFE, out = 1 - (1 - t) * (1 - t);
			float d = 7 + s.speed() * out; // the crosshair itself stays free
			Fx.sprite(g, Fx.STAR, cx + (float) Math.cos(s.angle()) * d, cy + (float) Math.sin(s.angle()) * d + 14 * t * t, s.size() * (1 - 0.5f * t), s.rgb(), 0.85f * (1 - t));
		}
	}
}
