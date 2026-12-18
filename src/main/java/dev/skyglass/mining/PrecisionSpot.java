package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.inventory.ClickGuards;
import dev.skyglass.util.Pk;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class PrecisionSpot {
	private static PrecisionSpot.Spot spot;

	private PrecisionSpot() {
	}

	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (GlassConfig.get().precisionSpot) {
			ParticleType<?> type = Pk.particle(packet).getType();
			if (type == ParticleTypes.CRIT || type == ParticleTypes.HAPPY_VILLAGER) {
				Minecraft mc = Minecraft.getInstance();
				BlockPos target = target(mc);
				if (target != null && PickaxeAbility.miningIsland()) {
					Vec3 point = new Vec3(Pk.x(packet), Pk.y(packet), Pk.z(packet));
					if (nearSurface(target, point)) {
						spot = new PrecisionSpot.Spot(
							mc.level, target, mc.level.getBlockState(target), point, type == ParticleTypes.HAPPY_VILLAGER, System.currentTimeMillis() + 250L
						);
					}
				}
			}
		}
	}

	static boolean nearSurface(BlockPos block, Vec3 point) {
		double x = point.x - block.getX();
		double y = point.y - block.getY();
		double z = point.z - block.getZ();
		double margin = 0.16;
		return x >= -margin
			&& x <= 1.0 + margin
			&& y >= -margin
			&& y <= 1.0 + margin
			&& z >= -margin
			&& z <= 1.0 + margin
			&& (edge(x, margin) || edge(y, margin) || edge(z, margin));
	}

	private static boolean edge(double axis, double margin) {
		return axis <= margin || axis >= 1.0 - margin;
	}

	private static BlockPos target(Minecraft mc) {
		return mc.level != null
				&& mc.player != null
				&& mc.gui.screen() == null
				&& mc.options.keyAttack.isDown()
				&& ClickGuards.miningTool(mc.player.getMainHandItem())
				&& mc.hitResult instanceof BlockHitResult hit
				&& hit.getType() == Type.BLOCK
			? hit.getBlockPos()
			: null;
	}

	public static void emit() {
		if (spot != null) {
			Minecraft mc = Minecraft.getInstance();
			if (GlassConfig.get().precisionSpot
				&& spot.level == mc.level
				&& spot.until >= System.currentTimeMillis()
				&& spot.block.equals(target(mc))
				&& spot.state == mc.level.getBlockState(spot.block)) {
				Vec3 p = spot.point;
				double d = 0.12;
				int rgb = spot.aligned ? 7071370 : 7988479;
				Gizmos.cuboid(new AABB(p.x - d, p.y - d, p.z - d, p.x + d, p.y + d, p.z + d), GizmoStyle.strokeAndFill(0xFF000000 | rgb, 2.0F, 939524096 | rgb));
			} else {
				spot = null;
			}
		}
	}

	private record Spot(Object level, BlockPos block, BlockState state, Vec3 point, boolean aligned, long until) {
	}
}
