package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.nav.Navigator;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wishing compass solver (Crystal Hollows): using it sends a trail of green particles towards its target. The trail is a line; use
 * a second compass at least eight blocks away and the place where the two lines meet is the target - marked and guided to. (The metal
 * detector has its own class, {@link MetalDetector}.)
 * <p>
 * Cleaned up in 1.56.29: the old metal-detector half that was switched off is gone (with the chat listener it kept running on every
 * line), a stray green particle far from the trail no longer bends it, and everything is forgotten in a new lobby.
 */
public final class HollowsSolvers {
	private HollowsSolvers() {
	}

	private static final int GREEN = 0x5BEA6A;
	private static final long TRAIL_MS = 4000;

	private static long compassUsedAt;
	private static final List<Vec3> TRAIL = new ArrayList<>();
	private static final List<Vec3[]> LINES = new ArrayList<>(); // origin, direction
	private static Vec3 compassTarget;
	private static Navigator.Target compassNav;
	private static Object level;

	public static void init() {
		UseItemCallback.EVENT.register((player, lvl, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (lvl.isClientSide() && player == mc.player && GlassConfig.get().wishingCompass && SbKey.idOf(player.getItemInHand(hand)).equals("WISHING_COMPASS")) {
				newLevel(mc);
				finishTrail();
				compassUsedAt = System.currentTimeMillis();
				TRAIL.clear();
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean inHollows() {
		return BoardReader.island() == Island.HOLLOWS;
	}

	/** A new lobby (another level): its compass lines and target are not this one's. */
	private static void newLevel(Minecraft mc) {
		if (mc.level == level) return;
		level = mc.level;
		TRAIL.clear();
		LINES.clear();
		compassTarget = null;
		compassNav = null;
		compassUsedAt = 0;
	}

	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (compassUsedAt == 0 || dev.skyglass.util.Pk.particle(packet).getType() != ParticleTypes.HAPPY_VILLAGER) return;
		if (System.currentTimeMillis() - compassUsedAt > TRAIL_MS) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 p = new Vec3(dev.skyglass.util.Pk.x(packet), dev.skyglass.util.Pk.y(packet), dev.skyglass.util.Pk.z(packet));
		// the trail starts at you and runs on in small steps: a particle far from its last point is someone else's
		Vec3 from = TRAIL.isEmpty() ? mc.player.getEyePosition() : TRAIL.get(TRAIL.size() - 1);
		if (p.distanceTo(from) > (TRAIL.isEmpty() ? 4 : 2.5)) return;
		TRAIL.add(p);
	}

	/** The trail of the last use becomes a line; two lines give the target. */
	private static void finishTrail() {
		if (TRAIL.size() < 6) {
			TRAIL.clear();
			return;
		}
		Vec3 from = TRAIL.get(0), to = TRAIL.get(TRAIL.size() - 1);
		TRAIL.clear();
		if (from.distanceTo(to) < 3) return;
		Vec3 dir = to.subtract(from).normalize();
		for (Vec3[] l : LINES) if (l[0].distanceTo(from) < 8) return; // too close to an earlier use to tell anything new
		LINES.add(new Vec3[] {from, dir});
		if (LINES.size() > 2) LINES.remove(0);
		if (LINES.size() < 2) {
			dev.skyglass.gui.Titles.show("COMPASS 1/2", "use a second one 8+ blocks away", GREEN);
			return;
		}
		Vec3 p1 = LINES.get(0)[0], d1 = LINES.get(0)[1], p2 = LINES.get(1)[0], d2 = LINES.get(1)[1];
		Vec3 w = p1.subtract(p2);
		double b = d1.dot(d2), d = d1.dot(w), e = d2.dot(w), den = 1 - b * b;
		if (den < 1e-4) return; // parallel
		double t1 = (b * e - d) / den, t2 = (e - b * d) / den;
		if (t1 < 0 || t2 < 0) return; // they meet behind you: not the same target
		Vec3 a = p1.add(d1.scale(t1)), c = p2.add(d2.scale(t2));
		compassTarget = a.add(c).scale(0.5);
		LINES.clear();
		compassNav = new Navigator.Target("Compass target", compassTarget, GREEN, 6, false);
		Navigator.go(compassNav);
		dev.skyglass.gui.Titles.show("COMPASS", Math.round(compassTarget.x) + " " + Math.round(compassTarget.y) + " " + Math.round(compassTarget.z) + " - the path leads there", GREEN);
	}

	// ------------------------------------------------------------------------------------------------ world --

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		newLevel(mc);
		if (compassUsedAt != 0 && System.currentTimeMillis() - compassUsedAt > TRAIL_MS && !TRAIL.isEmpty()) finishTrail();
		if (!inHollows()) return;
		for (Vec3[] l : LINES) Gizmos.line(l[0], l[0].add(l[1].scale(120)), 0xC0000000 | GREEN, 2.5f).setAlwaysOnTop();
		if (compassTarget == null) return;
		if (Navigator.target() != compassNav) { // reached, stopped or replaced: the mark goes with the path
			compassTarget = null;
			compassNav = null;
			return;
		}
		Gizmos.cuboid(new AABB(compassTarget.x - 1, compassTarget.y - 1, compassTarget.z - 1, compassTarget.x + 1, compassTarget.y + 1, compassTarget.z + 1),
				GizmoStyle.strokeAndFill(0xF0000000 | GREEN, 3.0f, 0x40000000 | GREEN)).setAlwaysOnTop();
	}
}
