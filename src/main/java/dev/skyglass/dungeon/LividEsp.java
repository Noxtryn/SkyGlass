package dev.skyglass.dungeon;

import dev.skyglass.combat.WandRadius;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.dungeon.BossFights.Sign;
import dev.skyglass.dungeon.LividFight.Trait;
import dev.skyglass.foraging.HuntingEsp;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.world.EspLive;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Livid's soft cheats (26.12.2026, asked for: what NoammAddons and Odin do not have; only the cheat edition has this class). {@link BossEsp} asks it.
 * <ul>
 * <li><b>Shadows that come at you:</b> an arc around the crosshair on the side where one is and a ring under its feet - also when another mod does not draw it.
 * <li><b>Dodge:</b> where a Wither Skull comes down, and which way out of its line.
 * <li><b>Where he will stand:</b> a figure of light in his colour, before he is there ({@link LividMemory} has to have learned it).
 * <li><b>Where to aim with a bow:</b> a point ahead of him while he runs - the arrow takes its time, and your ping does, too.
 * </ul>
 */
final class LividEsp {
	private LividEsp() {
	}

	private static final int RED = 0xFF5C5C, HIT = 0x6BE68A;
	private static final double CLOSE = 8, COMING = 16, FLIES = 64, BLAST = 3;
	/** The arcs go around the sign that stands under the crosshair, not through it. */
	private static final float AROUND = 47;

	private record Skull(Entity from, Vec3 at) {
	}

	private static List<Livid.Body> near = List.of();
	private static List<Skull> skulls = List.of();
	/** Where each skull was a tick ago. */
	private static Map<Integer, Vec3> before = new HashMap<>();
	private static Sign sign;

	static void stop() {
		near = List.of();
		skulls = List.of();
		before = new HashMap<>();
		sign = null;
	}

	static void tick(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		sign = null;
		near = c.lividNear ? near(mc) : List.of();
		skulls = c.lividSkulls ? skulls(mc) : List.of();
		Vec3 spot = c.lividSpot ? Livid.spot() : null;
		if (sign != null || spot == null) return;
		Vec3 to = spot.subtract(mc.player.position());
		if (Math.abs(LividAim.bearing(to, mc.player.getYRot())) > 35) sign = new Sign(LividAim.arrow(to, mc.player.getYRot()), "He comes there", -1, Livid.who().rgb);
	}

	/** The shadows close to you, and those farther off that run towards you. */
	private static List<Livid.Body> near(Minecraft mc) {
		Trait real = Livid.who();
		if (real == null) return List.of();
		List<Livid.Body> l = new ArrayList<>();
		for (Livid.Body b : Livid.all()) {
			if (b.who == real) continue;
			Vec3 to = mc.player.position().subtract(b.at);
			double d = to.length();
			if (d < CLOSE || d < COMING && b.step.dot(to) / d > 0.1) l.add(b);
		}
		return l;
	}

	private static List<Skull> skulls(Minecraft mc) {
		List<Skull> l = new ArrayList<>();
		Map<Integer, Vec3> now = new HashMap<>();
		Vec3 me = mc.player.position().add(0, 0.9, 0);
		double soon = Double.MAX_VALUE;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof WitherSkull) || EspLive.gone(e)) continue;
			Vec3 p = e.position(), v = e.getDeltaMovement(), old = before.get(e.getId());
			now.put(e.getId(), p);
			if (v.lengthSqr() < 0.0025 && old != null) v = p.subtract(old); // some are only moved, without a speed of their own
			if (v.lengthSqr() < 0.0025) continue;
			Vec3 at = mc.level.clip(new ClipContext(p, p.add(v.normalize().scale(FLIES)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getLocation();
			l.add(new Skull(e, at));
			String out = LividAim.dodge(me, mc.player.getYRot(), p, at);
			double d = p.distanceToSqr(me);
			if (out == null || d >= soon) continue;
			soon = d;
			sign = new Sign(LividAim.with("DODGE", out), "Wither Skull", -1, RED);
		}
		before = now;
		return l;
	}

	static Sign sign() {
		return sign;
	}

	static void emit(Minecraft mc) {
		for (Livid.Body b : near) if (!EspLive.gone(b.entity)) WandRadius.ring(b.entity.position().add(0, 0.08, 0), 0.6, 0xC0000000 | RED);
		for (Skull s : skulls) if (!EspLive.gone(s.from)) WandRadius.ring(s.at.add(0, 0.08, 0), BLAST, 0xFF000000 | RED);
		GlassConfig c = GlassConfig.get();
		Vec3 spot = c.lividSpot ? Livid.spot() : null;
		if (spot != null) {
			int rgb = Livid.who().rgb;
			Gizmos.cuboid(new AABB(spot.x - 0.35, spot.y, spot.z - 0.35, spot.x + 0.35, spot.y + 1.85, spot.z + 0.35), GizmoStyle.strokeAndFill(0xFF000000 | rgb, 3f, 0x40000000 | rgb)).setAlwaysOnTop();
		}
		if (c.lividLead) lead(mc);
	}

	/** The point your arrow has to go to so that it meets him: only with a bow in your hand, and only while he runs - where he stands still, he is the point. */
	private static void lead(Minecraft mc) {
		Livid.Body him = Livid.him();
		if (him == null || Livid.changing() || !Livid.bow(mc)) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 eye = mc.player.getEyePosition(pt), middle = him.at.add(0, him.entity.getBbHeight() * 0.6, 0);
		double far = eye.distanceTo(middle);
		if (far < 4 || far > 60) return;
		Vec3 dir = HuntingEsp.leadDirection(eye.add(0, -0.1, 0), middle.add(him.step.scale(Livid.delay(mc))), him.step, LividAim.ARROW, LividAim.GRAVITY);
		if (dir == null) return;
		Vec3 point = eye.add(dir.scale(far));
		if (point.distanceToSqr(middle) < 0.25) return;
		boolean on = mc.player.getViewVector(pt).dot(dir) > 1 - 0.08 / (far * far); // within a body's half width
		Gizmos.point(point, 0xFFFFFFFF, 14f).setAlwaysOnTop();
		Gizmos.point(point, 0xFF000000 | (on ? HIT : him.who.rgb), 9f).setAlwaysOnTop();
	}

	/** The arcs around the crosshair: ahead of you is up, behind you is down; the nearer, the longer and the brighter. */
	static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (near.isEmpty()) return;
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f, yaw = mc.player.getYRot();
		Glass.begin();
		try {
			for (Livid.Body b : near) {
				if (EspLive.gone(b.entity)) continue;
				Vec3 to = b.entity.position().subtract(mc.player.position());
				arc(g, cx, cy, LividAim.bearing(to, yaw), to.length());
			}
		} finally {
			Glass.end(g);
		}
	}

	static void arc(GuiGraphicsExtractor g, float cx, float cy, float bearing, double far) {
		float close = 1 - (float) Math.min(1, far / COMING), sweep = 16 + 34 * close;
		Fx.arc(g, cx, cy, AROUND, 2.5f, bearing - sweep / 2, sweep, Math.round(0x50 + 0xA0 * close) << 24 | RED);
	}
}
