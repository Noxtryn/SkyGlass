package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.StatsHud;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * When you may go on to the next block (tick gliding, 1.1.2027). The server breaks a block a whole round trip before you see it gone, and your
 * turning away reaches it half a round trip late: turn away one round trip before the block vanishes and it still breaks. At that moment the
 * gemstone itself turns green - decided in every frame, with nothing added. A bar under the crosshair says the same, if you want it (1.56.0).
 * Nothing is done for you: it only shows when.
 * <p>
 * How long a block takes is measured, not looked up: from the start of mining to the block changing, minus the round trip ({@link BreakTimes},
 * per kind of block, tool and with or without Mining Speed Boost) - so Mining Speed and the buffs of the day are in it on their own. A block
 * you left while green is still measured when it goes. Until a kind was measured, its cracks tell how fast it goes. The round trip is
 * SkyGlass's own measurement: the number in the tab list, used before, is none on Hypixel, and the green came too late.
 */
public final class BreakTimer {
	private BreakTimer() {
	}

	/** A block you began to mine; times in ms. */
	static final class Run {
		final BlockPos pos;
		final Block block;
		final String tool;
		final boolean boost;
		final double start;
		/** How long the server needs for it, 0: not known. */
		double takes;
		final boolean measured;
		/** When you turned away, 0: you are still on it. */
		double left;
		boolean cue;

		Run(BlockPos pos, Block block, String tool, boolean boost, double start, double takes) {
			this.pos = pos;
			this.block = block;
			this.tool = tool;
			this.boost = boost;
			this.start = start;
			this.takes = takes;
			measured = takes > 0;
		}

		/** From now on you can turn away. One you left too early is not green, one you left in time stays green until it is gone. */
		boolean green(double now, double trip) {
			if (takes <= 0) return false;
			if (left == 0) return now - start >= takes;
			return left - start >= takes && now - left <= trip + 250;
		}

		/** A crack of the server: {@code stage} tenths are done, and that was half a round trip ago, as your start reached it half a one late. */
		void crack(int stage, double now, double trip) {
			if (measured || stage < 3 || stage > 9 || trip < 0) return;
			double since = now - start - trip;
			if (since > 0) takes = since * 10 / stage;
		}
	}

	private static final BreakTimes TIMES = new BreakTimes();
	/** The last blocks you began, the newest at the end; {@code target} is the one you are on. */
	private static final List<Run> RUNS = new ArrayList<>();
	private static Run target;
	private static Object world;

	public static void init() {
		Beat.end("mining.GemstoneSound", dev.skyglass.sound.Tones::mining);
		Beat.end("mining.BreakTimer", BreakTimer::tick);
	}

	private static double now() {
		return System.nanoTime() / 1e6;
	}

	private static void leave(double now) {
		if (target != null) target.left = now;
		target = null;
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		double now = now();
		if (mc.level != world) {
			world = mc.level;
			RUNS.clear();
			target = null;
		}
		if (mc.player == null || mc.level == null || !cfg.breakTimer && !cfg.tickGlide || !PickaxeAbility.miningIsland()) {
			RUNS.clear();
			target = null;
			return;
		}
		RUNS.removeIf(r -> r.left != 0 && now - r.left > 1500);
		if (!mc.options.keyAttack.isDown() || mc.gui.screen() != null || !(mc.hitResult instanceof BlockHitResult bh) || bh.getType() != HitResult.Type.BLOCK) {
			leave(now);
			return;
		}
		StatsHud.measure(mc); // once a second, also with its card off
		BlockPos p = bh.getBlockPos();
		if (target != null && target.pos.equals(p)) return;
		leave(now);
		BlockState s = mc.level.getBlockState(p);
		if (s.isAir()) return;
		String tool = dev.skyglass.data.SbKey.idOf(mc.player.getMainHandItem());
		boolean boost = PickaxeAbility.CLOCK.boosting(System.currentTimeMillis());
		RUNS.removeIf(r -> r.pos.equals(p)); // begun again: the server begins again as well
		target = new Run(p.immutable(), s.getBlock(), tool, boost, now, TIMES.of(s.getBlock(), tool, boost));
		RUNS.add(target);
		if (RUNS.size() > 8) RUNS.removeFirst();
	}

	/** A block changed on the client: one you mined broke - its time is measured, also when you have gone on already. */
	public static void changed(BlockPos pos, BlockState state) {
		for (int i = RUNS.size() - 1; i >= 0; i--) {
			Run r = RUNS.get(i);
			if (!r.pos.equals(pos) || state.getBlock() == r.block) continue;
			RUNS.remove(i);
			if (r == target) target = null;
			double ms = now() - r.start;
			long trip = StatsHud.roundTrip();
			// not when the boost came or went in between: that time fits neither
			if (trip >= 0 && ms > 40 && ms < 20_000 && PickaxeAbility.CLOCK.boosting(System.currentTimeMillis()) == r.boost) TIMES.add(r.block, r.tool, r.boost, Math.max(1, ms - trip));
			return;
		}
	}

	/** A block's crack as the server sends it. */
	public static void crack(BlockPos pos, int stage) {
		if (target != null && target.pos.equals(pos)) target.crack(stage, now(), StatsHud.roundTrip());
	}

	private static final int GREEN = 0x35FF6B;

	/** Every frame, in the world: the gemstone itself is green from the moment you can go on. */
	public static void emit() {
		if (RUNS.isEmpty() || !GlassConfig.get().tickGlide) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		double now = now();
		long trip = Math.max(0, StatsHud.roundTrip());
		for (Run r : RUNS) {
			if (!r.green(now, trip)) continue;
			BlockState s = mc.level.getBlockState(r.pos);
			if (s.getBlock() != r.block || GemColors.ofState(s) < 0) continue;
			for (AABB box : s.getShape(mc.level, r.pos).toAabbs()) // its own shape: a pane stays a pane
				Gizmos.cuboid(box.move(r.pos).inflate(0.004), GizmoStyle.strokeAndFill(0xFFE8FFEE, 1.5f, 0xD0000000 | GREEN)); // the light edge: Jade and Peridot are green already
		}
	}

	/** Under the crosshair: the bar (only for a kind of block that was timed at least once). */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		Run r = target;
		if (r == null || mc.player == null || !GlassConfig.get().breakTimer) return;
		double due = r.takes + Math.max(0, StatsHud.roundTrip()), el = now() - r.start;
		if (r.takes <= 0 || due < 120) return; // not timed yet, or an instant block that needs no bar
		float frac = (float) Math.min(1, el / due);
		boolean ready = el >= r.takes - GlassConfig.get().breakTimerLead;
		if (ready && !r.cue) {
			r.cue = true;
			if (GlassConfig.get().breakTimerSound) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), 0.4f, 1.8f);
		}
		Font font = mc.font;
		int w = 46, h = 5;
		int x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 + (GlassConfig.get().abilityRing ? 15 : 9); // under the ring of the pickaxe ability
		HudLayout.begin(g, "breaktimer", x, y, w, h + 10);
		try {
			int c = ready ? 0x6BE68A : GlassConfig.get().accent & 0xFFFFFF;
			if (ready && Fx.full()) c = Glass.lerp(c, 0xFFFFFF, 0.25f * (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 70.0)));
			GlassKit.bar(g, x - 1, y - 1, w + 2, h + 2, frac, c); // the bar health and mana have
			if (ready) {
				String s = "NEXT";
				g.text(font, s, x + (w - font.width(s)) / 2, y + h + 2, 0xFF6BE68A, true);
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
