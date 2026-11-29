package dev.skyglass.teleport;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Etherwarp (Ether Transmission): the block you are looking at gets an outline - green when you can warp onto it (in reach, with room for
 * you above it), red when you cannot. Nothing else: the box that showed where Instant Transmission would put you is gone (1.56.10, asked
 * for), and the outline has no fill.
 */
public final class TeleportPreview {
	private TeleportPreview() {
	}

	private static final double EYE = 1.62;

	private static boolean free(ClientLevel level, BlockPos p) {
		return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
	}

	/** Called once per frame while the gizmos are collected. */
	public static void emit() {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (!cfg.tpPreview || level == null || mc.player == null || mc.gui.screen() != null) return;
		TeleportItems.Mode mode = TeleportItems.modeOf(mc.player.getMainHandItem(), mc.player.isShiftKeyDown());
		if (mode.kind() != TeleportItems.Kind.ETHER) return; // only the Etherwarp: no preview for Instant Transmission
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 eye = mc.player.getEyePosition(pt);
		Vec3 look = mc.player.getViewVector(pt);
		Vec3 end = eye.add(look.scale(mode.range()));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		if (hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos target = hit.getBlockPos();
		boolean room = free(level, target.above()) && free(level, target.above(2));
		Gizmos.cuboid(new AABB(target).inflate(0.004), GizmoStyle.stroke(room ? 0xFF55FF55 : 0xFFFF5555, 3f)); // green: possible, red: not
	}
}
