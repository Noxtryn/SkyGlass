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
 * Shows where a teleport would put you before you use it. Instant Transmission (Aspect of the End / Void): the player-sized box at the
 * last spot in front of you with room for your feet and head, as far as the item reaches. Ether Transmission: the block you are looking at
 * (you land on top of it), in the accent colour when there is room above it and red when there is not.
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
		if (mode.kind() == TeleportItems.Kind.NONE) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 eye = mc.player.getEyePosition(pt);
		Vec3 look = mc.player.getViewVector(pt);
		int accent = 0xFF000000 | cfg.accent;
		int red = 0xFFFF5A5A;
		if (mode.kind() == TeleportItems.Kind.INSTANT) {
			Vec3 land = null;
			for (int d = 1; d <= mode.range(); d++) {
				Vec3 e = eye.add(look.scale(d));
				BlockPos feet = BlockPos.containing(e.x, e.y - EYE, e.z);
				if (!free(level, feet) || !free(level, feet.above())) break;
				land = new Vec3(e.x, e.y - EYE, e.z);
			}
			if (land == null) return;
			AABB box = new AABB(land.x - 0.3, land.y, land.z - 0.3, land.x + 0.3, land.y + 1.8, land.z + 0.3);
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(accent, 2.6f, 0x40000000 | (cfg.accent & 0xFFFFFF)));
			return;
		}
		Vec3 end = eye.add(look.scale(mode.range()));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		if (hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos target = hit.getBlockPos();
		boolean room = free(level, target.above()) && free(level, target.above(2));
		int c = room ? accent : red;
		int fill = (room ? 0x40000000 | (cfg.accent & 0xFFFFFF) : 0x40FF5A5A);
		AABB box = new AABB(target).inflate(0.004);
		Gizmos.cuboid(box, GizmoStyle.strokeAndFill(c, 2.8f, fill));
	}
}
