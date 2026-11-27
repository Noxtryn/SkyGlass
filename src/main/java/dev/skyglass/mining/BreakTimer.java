package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
 * How long a block takes is measured, not looked up: each kind of block you break is timed (start of mining to the block changing), and the
 * average of the last ones is used - so Mining Speed, its boost and the buffs of the day are in it on their own.
 */
public final class BreakTimer {
	private BreakTimer() {
	}

	/** Measured break times by block: {average ms, how many}. */
	private static final Map<Block, double[]> TIMES = new HashMap<>();
	private static BlockPos target;
	private static Block targetBlock;
	private static long startAt;
	private static boolean readyCue;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BreakTimer::tick);
	}

	private static boolean miningIsland() {
		Island is = BoardReader.island();
		return is == Island.DWARVEN || is == Island.HOLLOWS || is == Island.MINESHAFT || is == Island.DEEP_CAVERNS || is == Island.GOLD_MINE;
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !GlassConfig.get().breakTimer || !miningIsland()) {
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
		}
	}

	/** A block changed on the client: the one being mined broke - its time is measured. */
	public static void changed(BlockPos pos, BlockState now) {
		if (target == null || !target.equals(pos) || now.getBlock() == targetBlock) return;
		long ms = System.currentTimeMillis() - startAt;
		if (ms > 40 && ms < 20_000) {
			double[] t = TIMES.computeIfAbsent(targetBlock, k -> new double[2]);
			// an average that follows changes (a speed boost, a new pickaxe) within a few blocks
			t[0] = t[1] == 0 ? ms : t[0] * 0.65 + ms * 0.35;
			t[1]++;
		}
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
		double[] t = TIMES.get(targetBlock);
		if (t == null || t[1] < 1 || t[0] < 120) return; // instant blocks need no bar
		long el = System.currentTimeMillis() - startAt;
		int ping = ping(mc) + GlassConfig.get().breakTimerLead;
		double due = t[0];
		float frac = (float) Math.min(1, el / due);
		boolean ready = el >= due - ping;
		if (ready && !readyCue) {
			readyCue = true;
			if (GlassConfig.get().breakTimerSound) mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), 0.4f, 1.8f);
		}
		Font font = mc.font;
		int w = 46, h = 5;
		int x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 + 9;
		HudLayout.begin(g, "breaktimer", x, y, w, h + 10);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, x - 1, y - 1, w + 2, h + 2, (h + 2) / 2);
			} finally {
				Glass.end(g);
			}
			int c = ready ? 0x6BE68A : GlassConfig.get().accent & 0xFFFFFF;
			if (ready && Fx.full()) c = Glass.lerp(c, 0xFFFFFF, 0.25f * (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 70.0)));
			int fw = Math.max(1, Math.round((w - 2) * frac));
			g.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, 0xE0000000 | c);
			if (ready) {
				String s = "NEXT";
				g.text(font, s, x + (w - font.width(s)) / 2, y + h + 2, 0xFF6BE68A, true);
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
