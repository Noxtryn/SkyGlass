package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.pace.Beat;
import dev.skyglass.world.Soft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Two marks for gemstone mining (1.1.2027), both soft cheats: the gemstone to break next - in reach, free to hit, the smallest turn from
 * where you look - and, while your Pickobulus is ready, the block in sight where a throw hits the most ores. They only show: nothing turns,
 * clicks or throws for you, and both mark only what you could see yourself.
 */
public final class GemAim {
	private GemAim() {
	}

	/** So long after the last gemstone the next one is still shown. */
	private static final long WHILE = 4_000;
	private static final int BLUE = 0x6CB8FF;
	/** The fan of looks a throw is tried for: a row of these a tick, so a whole look takes half a second. */
	private static final int ACROSS = 13, DOWN = 9;
	private static final float STEP = 7.5f;
	/** A throw has to hit this many to be worth a mark. */
	static final int WORTH = 12;
	private static BlockPos next, spot;
	private static int spotOres, row, bestOres;
	private static BlockPos best;
	private static final Map<BlockPos, Integer> TRIED = new HashMap<>();
	private static int ticks = Beat.phase();

	public static void init() {
		Beat.end("mining.GemAim", GemAim::tick);
	}

	private static void tick(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		boolean on = Soft.on() && mc.player != null && mc.level != null && mc.gui.screen() == null && PickaxeAbility.miningIsland();
		long now = System.currentTimeMillis();
		if (!on || !c.gemNext || now - GemFocus.gemAt() > WHILE) next = null;
		else if (++ticks % 2 == 0) next = next(mc);
		if (!on || !c.pickoSpot || !PickaxeAbility.pickobulusReady(now)) {
			spot = best = null;
			spotOres = bestOres = row = 0;
			TRIED.clear();
		} else spot(mc);
	}

	// ------------------------------------------------------------------------------------------------ the next block --

	private record Near(BlockPos pos, double cost) {
	}

	private static BlockPos next(Minecraft mc) {
		DyeColor dye = GemColors.dyeOf(GemFocus.gem());
		if (dye == null) return null;
		Vec3 eye = mc.player.getEyePosition(), look = mc.player.getViewVector(1f);
		double reach = mc.player.blockInteractionRange();
		BlockPos aimed = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getBlockPos() : null;
		int r = (int) Math.ceil(reach);
		BlockPos from = BlockPos.containing(eye);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		List<Near> all = new ArrayList<>();
		for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
			p.set(from.getX() + x, from.getY() + y, from.getZ() + z);
			if (GemColors.dyeOfState(mc.level.getBlockState(p)) != dye || p.equals(aimed)) continue;
			double cost = cost(eye, look, Vec3.atCenterOf(p), reach);
			if (cost >= 0) all.add(new Near(p.immutable(), cost));
		}
		all.sort((a, b) -> Double.compare(a.cost(), b.cost()));
		for (int i = 0; i < Math.min(8, all.size()); i++) { // the first one nothing stands in front of
			BlockPos b = all.get(i).pos();
			BlockHitResult hit = mc.level.clip(new ClipContext(eye, Vec3.atCenterOf(b), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(b) || hit.getBlockPos().equals(aimed)) return b; // behind the one you are breaking is fine
		}
		return null;
	}

	/** The turn to it in radians, and a little for the way; below 0 when it is out of reach. */
	static double cost(Vec3 eye, Vec3 look, Vec3 to, double reach) {
		Vec3 d = to.subtract(eye);
		double far = d.length();
		if (far > reach || far < 1e-3) return -1;
		return Math.acos(Math.max(-1, Math.min(1, d.dot(look) / far))) + far * 0.03;
	}

	// ------------------------------------------------------------------------------------------------ the best throw --

	private static void spot(Minecraft mc) {
		Vec3 eye = mc.player.getEyePosition();
		for (int i = 0; i < ACROSS; i++) {
			float yaw = mc.player.getYRot() + (i - ACROSS / 2) * STEP, pitch = Math.max(-89, Math.min(89, mc.player.getXRot() + (row - DOWN / 2) * STEP));
			Vec3 to = eye.add(Vec3.directionFromRotation(pitch, yaw).scale(Pickobulus.REACH));
			BlockHitResult hit = mc.level.clip(new ClipContext(eye, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() != HitResult.Type.BLOCK) continue;
			BlockPos at = hit.getBlockPos().immutable();
			int ores = TRIED.computeIfAbsent(at, b -> Pickobulus.ores(mc.level, b));
			if (ores > bestOres) {
				bestOres = ores;
				best = at;
			}
		}
		if (++row < DOWN) return;
		row = 0;
		// the mark stays where it is until another place is clearly better: it must not jump about
		int still = spot == null || !inSight(mc, eye) ? 0 : Pickobulus.ores(mc.level, spot);
		if (still >= WORTH && still >= bestOres - 4) spotOres = still;
		else {
			spot = bestOres >= WORTH ? best : null;
			spotOres = bestOres;
		}
		best = null;
		bestOres = 0;
		TRIED.clear();
	}

	private static boolean inSight(Minecraft mc, Vec3 eye) {
		Vec3 to = Vec3.atCenterOf(spot);
		if (eye.distanceTo(to) > Pickobulus.REACH) return false;
		BlockHitResult hit = mc.level.clip(new ClipContext(eye, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
		return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(spot);
	}

	/** Once per frame, with the other marks of the soft cheats. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (next != null) Gizmos.cuboid(new AABB(next).inflate(0.004), GizmoStyle.stroke(0xE0000000 | GemFocus.tint(), 2.5f));
		if (spot == null) return;
		Gizmos.cuboid(new AABB(spot).inflate(0.01), GizmoStyle.strokeAndFill(0xE0000000 | BLUE, 2.5f, 0x30000000 | BLUE));
		Vec3 eye = mc.player.getEyePosition(), at = Vec3.atCenterOf(spot);
		Vec3 label = at.add(eye.subtract(at).normalize().scale(1.1)).add(0, 0.4, 0);
		Gizmos.billboardText("Throw here \u00b7 " + spotOres, label, TextGizmo.Style.forColorAndCentered(0xFF000000 | BLUE).withScale((float) Math.max(0.25, Math.min(1.2, eye.distanceTo(at) * 0.06))));
	}
}
