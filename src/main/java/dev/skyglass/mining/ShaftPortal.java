package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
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
 * clicked, or the spot of the tag when it has no body of its own.
 */
public final class ShaftPortal {
	private ShaftPortal() {
	}

	private static final int GREEN = 0x6BFF8A;
	private static List<AABB> boxes = List.of();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ShaftPortal::tick);
	}

	private static void tick(Minecraft mc) {
		if (ticks++ % 5 != 0) return;
		if (mc.level == null || mc.player == null || !GlassConfig.get().shaftPortal || BoardReader.island() != Island.DWARVEN) {
			boxes = List.of();
			return;
		}
		List<AABB> out = new ArrayList<>();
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
			AABB box = body != null ? body.getBoundingBox() : new AABB(e.getX() - 0.5, e.getY() - 2, e.getZ() - 0.5, e.getX() + 0.5, e.getY(), e.getZ() + 0.5);
			if (box.getXsize() < 0.3) box = box.inflate(0.4, 0, 0.4);
			boolean dup = false;
			for (AABB b : out) dup |= b.getCenter().distanceTo(box.getCenter()) < 1.5;
			if (!dup) out.add(box);
		}
		boxes = out;
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (boxes.isEmpty() || mc.player == null) return;
		for (AABB b : boxes) {
			Gizmos.cuboid(b.inflate(0.03), GizmoStyle.stroke(0xFF000000 | GREEN, 4.0f)).setAlwaysOnTop();
			double d = mc.player.position().distanceTo(b.getCenter());
			float scale = (float) Math.max(0.8, Math.min(6.0, 0.6 + d * 0.03));
			Gizmos.billboardText("Mineshaft  " + Math.round(d) + "m", new Vec3(b.getCenter().x, b.maxY + 0.6, b.getCenter().z), TextGizmo.Style.forColorAndCentered(0xFF000000 | GREEN).withScale(scale)).setAlwaysOnTop();
		}
	}
}
