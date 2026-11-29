package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.world.EspLive;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The entrance of a Glacite Mineshaft that spawned in the Glacite Tunnels: the hitbox you click to get in is outlined (no fill), seen
 * through walls, with its distance. It is found by its name tag ("... Mineshaft ..."): the box is the thing under the tag that can be
 * clicked, or the spot of the tag when it has no body of its own. The outline goes in the frame the portal goes.
 * <p>
 * 1.57.1: after "WOW! You found a Glacite Mineshaft portal!" the portal stays for 30 seconds (wiki): the label counts them down
 * ("Mineshaft  14m · 22s"), in red for the last ten.
 */
public final class ShaftPortal {
	private ShaftPortal() {
	}

	private static final int GREEN = 0x6BFF8A, RED = 0xFF6A5C;
	/** How long a portal you found stays open (wiki), and when you found the last one (0: none this session). */
	private static final long OPEN_MS = 30_000;
	private static long foundAt;

	/** "WOW! You found a Glacite Mineshaft portal!" came (from MiningFx, which reads that line): its 30 seconds start now. */
	public static void found() {
		foundAt = System.currentTimeMillis();
	}

	/** A portal found by the last look around: its name tag and the body under it (null when it has none). */
	private record Portal(Entity tag, Entity body) {
	}

	private static List<Portal> portals = List.of();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ShaftPortal::tick);
	}

	private static void tick(Minecraft mc) {
		if (ticks++ % 5 != 0) return;
		if (mc.level == null || mc.player == null || !GlassConfig.get().shaftPortal || BoardReader.island() != Island.DWARVEN) {
			portals = List.of();
			return;
		}
		List<Portal> out = new ArrayList<>();
		List<AABB> seen = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String n = dev.skyglass.world.NameCache.plain(e).toLowerCase(Locale.ROOT);
			if (!n.contains("mineshaft")) continue;
			// what you click: the entity under the name (not another name tag), else the place of the tag itself
			AABB around = new AABB(e.getX() - 1.5, e.getY() - 4, e.getZ() - 1.5, e.getX() + 1.5, e.getY() + 1, e.getZ() + 1.5);
			Entity body = null;
			for (Entity o : mc.level.getEntities(e, around)) {
				if (o == mc.player || (o instanceof ArmorStand a && a.hasCustomName())) continue;
				if (body == null || o.distanceToSqr(e) < body.distanceToSqr(e)) body = o;
			}
			Portal p = new Portal(e, body);
			AABB box = box(p);
			boolean dup = false;
			for (AABB b : seen) dup |= b.getCenter().distanceTo(box.getCenter()) < 1.5;
			if (!dup) {
				out.add(p);
				seen.add(box);
			}
		}
		portals = out;
	}

	/** What you click: the body under the name, else the spot of the tag itself; a thin one a little wider. Made from the entity each frame. */
	private static AABB box(Portal p) {
		Entity e = p.tag(), body = p.body();
		AABB box = body != null && !EspLive.gone(body) ? body.getBoundingBox() : new AABB(e.getX() - 0.5, e.getY() - 2, e.getZ() - 0.5, e.getX() + 0.5, e.getY(), e.getZ() + 0.5);
		return box.getXsize() < 0.3 ? box.inflate(0.4, 0, 0.4) : box;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		List<Portal> ps = portals;
		if (ps.isEmpty() || mc.player == null) return;
		// the seconds the portal you found has left (1.57.1); none when it was not found by you just now (someone else's, or older)
		long left = foundAt == 0 ? -1 : OPEN_MS - (System.currentTimeMillis() - foundAt);
		int color = left > 0 && left < 10_000 ? RED : GREEN; // red for the last ten seconds: hurry
		for (Portal p : ps) {
			// the portal is gone (its tag with it): so is its outline, this frame (1.56.29: it stayed until the next look a quarter second later)
			if (p.tag().level() != mc.level || EspLive.gone(p.tag())) continue;
			AABB b = box(p);
			Gizmos.cuboid(b.inflate(0.03), GizmoStyle.stroke(0xFF000000 | color, 4.0f)).setAlwaysOnTop();
			double d = mc.player.position().distanceTo(b.getCenter());
			float scale = (float) Math.max(0.8, Math.min(6.0, 0.6 + d * 0.03));
			String text = "Mineshaft  " + Math.round(d) + "m" + (left > 0 ? " · " + (left + 999) / 1000 + "s" : "");
			Gizmos.billboardText(text, new Vec3(b.getCenter().x, b.maxY + 0.6, b.getCenter().z), TextGizmo.Style.forColorAndCentered(0xFF000000 | color).withScale(scale)).setAlwaysOnTop();
		}
	}
}
