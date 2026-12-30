package dev.skyglass.mining;

import dev.skyglass.pace.Beat;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The break timer with ping offset (1.56.0): a slim glass bar under the crosshair fills while you mine a block and turns green once it is
 * as good as broken - the time it takes minus your ping, because the server breaks it that much before you see it. Move on to the next
 * block then and no time is lost waiting for the news. Nothing is done for you: it only shows when.
 * <p>
 * How long a block takes is measured, not looked up: each kind of block you break is timed (start of mining to the block changing), per
 * tool and with or without Mining Speed Boost ({@link BreakTimes}) - so Mining Speed and the buffs of the day are in it on their own.
 */
public final class BreakTimer {
	private BreakTimer() {
	}

	private static final BreakTimes TIMES = new BreakTimes();
	/** For the block being mined: the tool, whether the boost runs, and the time it will take (0: not known). */
	private static String tool = "";
	private static boolean boost;
	private static double due;
	private static BlockPos target;
	private static Block targetBlock;
	private static long startAt;
	private static boolean readyCue;

	public static void init() {
		Beat.end("mining.GemstoneSound", dev.skyglass.sound.Tones::mining);
		Beat.end("mining.BreakTimer", BreakTimer::tick);
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.level == null || !cfg.breakTimer || !PickaxeAbility.miningIsland()) {
			target = null;
			return;
		}
		boolean mining = mc.options.keyAttack.isDown() && mc.gui.screen() == null && mc.hitResult instanceof BlockHitResult bh
				&& bh.getType() == HitResult.Type.BLOCK;
		if (!mining) {
			target = null;
			return;
		}
		BlockPos p = ((BlockHitResult) mc.hitResult).getBlockPos();
		if (target == null || !target.equals(p)) { // a new block: its clock starts
			BlockState s = mc.level.getBlockState(p);
			if (s.isAir()) {
				target = null;
				return;
			}
			target = p.immutable();
			targetBlock = s.getBlock();
			startAt = System.currentTimeMillis();
			readyCue = false;
			tool = dev.skyglass.data.SbKey.idOf(mc.player.getMainHandItem());
			boost = PickaxeAbility.CLOCK.boosting(startAt);
			due = TIMES.of(targetBlock, tool, boost);
		}
	}

	/** A block changed on the client: the one being mined broke - its time is measured. */
	public static void changed(BlockPos pos, BlockState now) {
		if (target == null || !target.equals(pos) || now.getBlock() == targetBlock) return;
		long ms = System.currentTimeMillis() - startAt;
		// not when the boost came or went in between: that time fits neither
		if (GlassConfig.get().breakTimer && ms > 40 && ms < 20_000 && PickaxeAbility.CLOCK.boosting(System.currentTimeMillis()) == boost) TIMES.add(targetBlock, tool, boost, ms);
		target = null;
	}

	/** Your ping in ms (the server's number for you), 0 when unknown. */
	private static int ping(Minecraft mc) {
		if (mc.getConnection() == null || mc.player == null) return 0;
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? 0 : Math.max(0, Math.min(400, info.getLatency()));
	}

	/** Under the crosshair: the bar (only for a kind of block that was timed at least once). */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (target == null || mc.player == null || !GlassConfig.get().breakTimer) return;
		if (due < 120) return; // not timed yet, or an instant block that needs no bar
		long el = System.currentTimeMillis() - startAt;
		int ping = ping(mc) + GlassConfig.get().breakTimerLead;
		float frac = (float) Math.min(1, el / due);
		boolean ready = el >= due - ping;
		if (ready && !readyCue) {
			readyCue = true;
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
