package dev.skyglass.mining;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Pk;
import dev.skyglass.util.Rx;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;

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
		UseItemCallback.EVENT
			.register(
				(UseItemCallback)(player, lvl, hand) -> {
					Minecraft mc = Minecraft.getInstance();
					if (lvl.isClientSide()
						&& player == mc.player
						&& GlassConfig.get().wishingCompass
						&& inHollows()
						&& SbKey.idOf(player.getItemInHand(hand)).equals("WISHING_COMPASS")) {
						newLevel(mc);
						finishTrail();
						compassUsedAt = System.currentTimeMillis();
						compassOrigin = player.getEyePosition();
						TRAIL.clear();
					}

					return InteractionResult.PASS;
				}
			);
		ClientReceiveMessageEvents.GAME.register((Game)(message, overlay) -> {
			if (!overlay && compassUsedAt != 0L && Rx.noCodes(message.getString()).strip().equals("The Wishing Compass can't seem to locate anything!")) {
				compassUsedAt = 0L;
				compassOrigin = null;
				TRAIL.clear();
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
			newLevel(mc);
			if (!GlassConfig.get().wishingCompass) {
				if (compassNav != null && Navigator.target() == compassNav) {
					Navigator.stop();
				}

				clear();
			} else if (compassUsedAt != 0L && System.currentTimeMillis() - compassUsedAt > 4000L) {
				finishTrail();
			}
		});
	}

	private static boolean inHollows() {
		return BoardReader.island() == Island.HOLLOWS;
	}

	/** A new lobby (another level): its compass lines and target are not this one's. */
	private static void newLevel(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			clear();
		}
	}

	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (compassUsedAt != 0L && Pk.particle(packet).getType() == ParticleTypes.HAPPY_VILLAGER) {
			if (System.currentTimeMillis() - compassUsedAt <= 4000L) {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null && mc.level == level && compassOrigin != null) {
					Vec3 p = new Vec3(Pk.x(packet), Pk.y(packet), Pk.z(packet));
					Vec3 from = TRAIL.isEmpty() ? compassOrigin : TRAIL.get(TRAIL.size() - 1);
					if (!(p.distanceTo(from) > (TRAIL.isEmpty() ? 4.0 : 2.5))) {
						TRAIL.add(p);
					}
				}
			}
		}
	}

	/** The trail of the last use becomes a line; two lines give the target. */
	private static void finishTrail() {
		compassUsedAt = 0L;
		compassOrigin = null;
		if (TRAIL.size() < 6) {
			TRAIL.clear();
		} else {
			Vec3 from = TRAIL.get(0);
			Vec3 to = TRAIL.get(TRAIL.size() - 1);
			TRAIL.clear();
			if (!(from.distanceTo(to) < 3.0)) {
				Vec3 dir = to.subtract(from).normalize();

				for (Vec3[] l : LINES) {
					if (!(l[0].distanceTo(from) >= 8.0)) {
						Titles.show("COMPASS 1/2", "use a second one 8+ blocks away", 6023786);
						return;
					}
				}

				LINES.add(new Vec3[]{from, dir});
				if (LINES.size() > 2) {
					LINES.remove(0);
				}

				if (LINES.size() < 2) {
					Titles.show("COMPASS 1/2", "use a second one 8+ blocks away", 6023786);
				} else {
					Vec3[] first = LINES.get(0);
					Vec3[] second = LINES.get(1);
					Vec3 solution = intersection(first[0], first[1], second[0], second[1]);
					LINES.clear();
					if (solution == null) {
						LINES.add(second);
						Titles.show("COMPASS 1/2", "take another reading towards the same structure", 6023786);
					} else {
						compassTarget = solution;
						compassNav = new Navigator.Target("Compass target", compassTarget, 6023786, 6.0, false);
						Navigator.go(compassNav);
						Titles.show(
							"COMPASS", Math.round(compassTarget.x) + " " + Math.round(compassTarget.y) + " " + Math.round(compassTarget.z) + " - the path leads there", 6023786
						);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ world --

	public static void emit() {
		if (GlassConfig.get().wishingCompass && inHollows()) {
			for (Vec3[] l : LINES) {
				Gizmos.line(l[0], l[0].add(l[1].scale(120.0)), -1067718038, 2.5F).setAlwaysOnTop();
			}

			if (compassTarget != null) {
				if (Navigator.target() != compassNav) {
					compassTarget = null;
					compassNav = null;
				} else {
					Gizmos.cuboid(
							new AABB(compassTarget.x - 1.0, compassTarget.y - 1.0, compassTarget.z - 1.0, compassTarget.x + 1.0, compassTarget.y + 1.0, compassTarget.z + 1.0),
							GizmoStyle.strokeAndFill(-262411670, 3.0F, 1079765610)
						)
						.setAlwaysOnTop();
				}
			}
		}
	}

	private static Vec3 compassOrigin;

	private static void clear() {
		TRAIL.clear();
		LINES.clear();
		compassTarget = null;
		compassNav = null;
		compassUsedAt = 0L;
		compassOrigin = null;
	}

	static Vec3 intersection(Vec3 p1, Vec3 d1, Vec3 p2, Vec3 d2) {
		Vec3 w = p1.subtract(p2);
		double b = d1.dot(d2);
		double d = d1.dot(w);
		double e = d2.dot(w);
		double den = 1.0 - b * b;
		if (den < 1.0E-4) {
			return null;
		} else {
			double t1 = (b * e - d) / den;
			double t2 = (e - b * d) / den;
			if (!(t1 < 0.0) && !(t2 < 0.0)) {
				Vec3 a = p1.add(d1.scale(t1));
				Vec3 c = p2.add(d2.scale(t2));
				return a.distanceToSqr(c) <= 36.0 ? a.add(c).scale(0.5) : null;
			} else {
				return null;
			}
		}
	}
}
