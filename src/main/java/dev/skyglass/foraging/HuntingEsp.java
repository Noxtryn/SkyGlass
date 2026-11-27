package dev.skyglass.foraging;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hunting in the Torrhus Canyon and the Critter Safari: the mobs glow (hiding shulkers gold, blue jays and other parrots blue, bats red, every
 * other mob with a level tag green), and while you hold a Critter Capsule its flight is drawn from your hand: the arc it takes and where it
 * lands. A mob is outlined only when the arc goes well inside its hitbox, where it will be when the capsule arrives - a sure hit.
 */
public final class HuntingEsp {
	private HuntingEsp() {
	}

	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static int ticks;
	private static Entity target;
	/** How far inside a mob's hitbox the arc has to pass to count as a sure hit, in blocks. */
	private static final double MARGIN = 0.2;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HuntingEsp::tick);
	}

	/** The Torrhus Canyon and the Safari are parts of Galatea: the board's location line says where you are. */
	private static boolean here() {
		Island is = BoardReader.island();
		if (is == Island.TORRHUS || is == Island.SAFARI) return true;
		dev.skyglass.board.BoardState st = BoardReader.state();
		String loc = st == null || st.location == null ? "" : st.location.toLowerCase(java.util.Locale.ROOT);
		return loc.contains("torrhus") || loc.contains("safari");
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !GlassConfig.get().huntingEsp || !here()) {
			glow = new Int2IntOpenHashMap();
			return;
		}
		if (++ticks % 10 != 0) return;
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player || e.distanceToSqr(mc.player) > 80 * 80) continue;
			if (e instanceof Shulker) next.put(e.getId(), 0xFFAA00);
			else if (e instanceof Parrot) next.put(e.getId(), 0x55AAFF);
			else if (e instanceof Bat) next.put(e.getId(), 0xFF5555);
			else if (e instanceof ArmorStand && e.hasCustomName() && dev.skyglass.world.NameCache.plain(e).contains("❤")) {
				Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
				if (body != null && !(body instanceof Player)) next.putIfAbsent(body.getId(), 0x55FF55);
			}
		}
		glow = next;
	}

	public static int glowColor(Entity e) {
		Entity t = target;
		if (t != null && t == e) return 0xFFFFFF;
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	private static boolean capsule(Minecraft mc) {
		String id = SbKey.idOf(mc.player.getMainHandItem());
		return id.contains("CRITTER_CAPSULE");
	}

	/** The arc of the capsule, simulated tick by tick like a thrown item: speed, then drag and gravity each tick, slower in water. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		target = null;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.huntingTrajectory || mc.player == null || mc.level == null || !capsule(mc)) return; // wherever you hold a capsule
		Vec3 pos = mc.player.getEyePosition(1f);
		Vec3 vel = mc.player.getViewVector(1f).scale(cfg.capsuleSpeed / 100.0);
		double gravity = cfg.capsuleGravity / 1000.0, drag = 0.99;
		List<Vec3> points = new ArrayList<>();
		points.add(pos.add(mc.player.getViewVector(1f).scale(0.4)).add(0, -0.1, 0));
		Vec3 end = null;
		for (int i = 0; i < 200; i++) {
			Vec3 nextPos = pos.add(vel);
			// a mob in the way. It counts as a sure hit only when the arc goes through the middle of its hitbox - the box shrunk by a
			// margin on every side - where it will be when the capsule gets there (it keeps moving the way it moves now)
			AABB sweep = new AABB(pos, nextPos).inflate(3);
			Entity hit = null;
			double hd = Double.MAX_VALUE;
			for (Entity e : mc.level.getEntities(mc.player, sweep, x -> x instanceof LivingEntity && !(x instanceof ArmorStand) && !(x instanceof Player))) {
				AABB at = e.getBoundingBox().move(e.getDeltaMovement().scale(i + 1));
				double mx = Math.min(MARGIN, at.getXsize() * 0.3), my = Math.min(MARGIN, at.getYsize() * 0.3), mz = Math.min(MARGIN, at.getZsize() * 0.3);
				var c = at.deflate(mx, my, mz).clip(pos, nextPos);
				if (c.isPresent() && c.get().distanceToSqr(pos) < hd) {
					hd = c.get().distanceToSqr(pos);
					hit = e;
				}
			}
			BlockHitResult bh = mc.level.clip(new ClipContext(pos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
			if (hit != null && (bh.getType() == HitResult.Type.MISS || hd < bh.getLocation().distanceToSqr(pos))) {
				target = hit;
				end = hit.getBoundingBox().getCenter();
				points.add(end);
				break;
			}
			if (bh.getType() != HitResult.Type.MISS) {
				end = bh.getLocation();
				points.add(end);
				break;
			}
			points.add(nextPos);
			boolean water = mc.level.getFluidState(net.minecraft.core.BlockPos.containing(nextPos)).is(net.minecraft.tags.FluidTags.WATER);
			vel = vel.scale(water ? 0.8 : drag).add(0, -gravity, 0);
			pos = nextPos;
		}
		int col = target != null ? 0xFF6BE68A : 0xFFFFFFFF;
		for (int i = 1; i < points.size(); i++) Gizmos.line(points.get(i - 1), points.get(i), col, 2.5f).setAlwaysOnTop();
		if (target != null && dev.skyglass.world.EspLive.gone(target)) target = null;
		if (target != null) Gizmos.cuboid(target.getBoundingBox().inflate(0.05), GizmoStyle.strokeAndFill(0xFF6BE68A, 2.5f, 0x306BE68A)).setAlwaysOnTop();
		else if (end != null) Gizmos.cuboid(new AABB(end, end).inflate(0.25), GizmoStyle.strokeAndFill(0xFFFFFFFF, 2f, 0x40FFFFFF)).setAlwaysOnTop();
	}
}
