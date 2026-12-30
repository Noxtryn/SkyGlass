package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where an ability reaches (3.2, phase A of docs/PHASES-3X.md): while you hold a <b>Gyrokinetic Wand</b>, a ring of 10 blocks around
 * the block you look at (up to 24 blocks away) - what Gravity Storm will pull in; while you hold a <b>Fire Veil Wand</b>, a ring of 5
 * blocks around you. Only a ring on the ground, only while the wand is in your hand; nothing is clicked or aimed for you.
 */
public final class WandRadius {
	private WandRadius() {
	}

	private static final int SEGMENTS = 40;
	private static ItemStack lastStack;
	private static int lastKind;

	/** 1 Gyrokinetic Wand, 2 Fire Veil Wand, 0 anything else - looked up once per held stack. */
	private static int kind(ItemStack held) {
		if (held == lastStack) return lastKind;
		lastStack = held;
		String id = held.isEmpty() ? null : SbKey.idOf(held);
		return lastKind = "GYROKINETIC_WAND".equals(id) ? 1 : "FIRE_VEIL_WAND".equals(id) ? 2 : 0;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !GlassConfig.get().wandRadius) return;
		int k = kind(mc.player.getMainHandItem());
		if (k == 0) return;
		if (k == 2) {
			ring(mc.player.position().add(0, 0.1, 0), 5, 0xFFFF8A3D);
			return;
		}
		HitResult hit = mc.player.pick(24, 1f, false);
		if (!(hit instanceof BlockHitResult b) || hit.getType() != HitResult.Type.BLOCK) return;
		ring(Vec3.atCenterOf(b.getBlockPos()).add(0, 0.6, 0), 10, 0xFFC77DFF);
	}

	/** A ring lying on the ground; walls hide it. */
	public static void ring(Vec3 c, double r, int argb) {
		Vec3 prev = new Vec3(c.x + r, c.y, c.z);
		for (int i = 1; i <= SEGMENTS; i++) {
			double a = Math.PI * 2 * i / SEGMENTS;
			Vec3 next = new Vec3(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
			Gizmos.line(prev, next, argb, 2f);
			prev = next;
		}
	}
}
