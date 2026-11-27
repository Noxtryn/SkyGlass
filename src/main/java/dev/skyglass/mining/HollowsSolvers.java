package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.nav.Navigator;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Two Crystal Hollows solvers.
 * <p>
 * <b>Metal detector</b> (Mines of Divan): the action bar shows "TREASURE: 12.3m". Each distance read at a spot where you stand still is a
 * sphere the treasure lies on; from four or more spots the point that fits all of them best is worked out, boxed and guided to. It
 * starts over when the treasure is found.
 * <p>
 * <b>Wishing compass</b>: using it sends a trail of green particles towards its target. The trail is a line; use a second compass at least
 * eight blocks away and the place where the two lines meet is the target - marked and guided to.
 */
public final class HollowsSolvers {
	private HollowsSolvers() {
	}

	private static final Pattern TREASURE = Pattern.compile("TREASURE: ([\\d.]+)m");
	private static final int GOLD = 0xFFC94A, GREEN = 0x5BEA6A;

	// metal detector
	private static final List<double[]> SAMPLES = new ArrayList<>(); // x, y, z, distance
	private static Vec3 lastPos;
	private static int still;
	private static Vec3 treasure;
	private static Navigator.Target treasureTarget;

	// wishing compass
	private static long compassUsedAt;
	private static final List<Vec3> TRAIL = new ArrayList<>();
	private static final List<Vec3[]> LINES = new ArrayList<>(); // origin, direction
	private static Vec3 compassTarget;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			String t = msg.getString().replaceAll("§.", "");
			if (overlay) onActionBar(t);
			else if (t.contains("You found") && t.contains("Metal Detector")) resetDetector();
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (level.isClientSide() && player == mc.player && GlassConfig.get().wishingCompass && SbKey.idOf(player.getItemInHand(hand)).equals("WISHING_COMPASS")) {
				finishTrail();
				compassUsedAt = System.currentTimeMillis();
				TRAIL.clear();
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean inHollows() {
		return BoardReader.island() == Island.HOLLOWS || HollowsMap.forced;
	}

	// --------------------------------------------------------------------------------------- metal detector --

	private static void resetDetector() {
		SAMPLES.clear();
		treasure = null;
		if (treasureTarget != null && Navigator.target() == treasureTarget) Navigator.stop();
		treasureTarget = null;
	}

	private static void onActionBar(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (true) return; // replaced by MetalDetector (known chest spots: one or two readings instead of four)
		if (mc.player == null || !GlassConfig.get().metalDetector || !inHollows()) return;
		Matcher m = TREASURE.matcher(text);
		if (!m.find()) return;
		double dist = Double.parseDouble(m.group(1));
		Vec3 p = mc.player.position();
		still = lastPos != null && lastPos.distanceTo(p) < 0.05 ? still + 1 : 0; // the distance belongs to where you stand, not where you were
		lastPos = p;
		if (still < 2) return;
		for (double[] s : SAMPLES) {
			if (Math.abs(s[0] - p.x) + Math.abs(s[1] - p.y) + Math.abs(s[2] - p.z) < 2.0) {
				s[3] = dist;
				return;
			}
		}
		SAMPLES.add(new double[] {p.x, p.y + 1, p.z, dist}); // measured from about chest height
		if (SAMPLES.size() > 12) SAMPLES.remove(0);
		if (SAMPLES.size() >= 4) solve();
	}

	/** The point whose distances to the spots fit the read ones best (Gauss-Newton from the middle of the spots). */
	private static void solve() {
		double x = 0, y = 0, z = 0;
		for (double[] s : SAMPLES) {
			x += s[0];
			y += s[1];
			z += s[2];
		}
		int n = SAMPLES.size();
		x /= n;
		y = y / n - 3; // treasures lie below you more often than above
		z /= n;
		double err = Double.MAX_VALUE;
		for (int it = 0; it < 60; it++) {
			double[][] a = new double[3][3];
			double[] b = new double[3];
			err = 0;
			for (double[] s : SAMPLES) {
				double dx = x - s[0], dy = y - s[1], dz = z - s[2];
				double d = Math.max(1e-6, Math.sqrt(dx * dx + dy * dy + dz * dz));
				double r = d - s[3];
				err += r * r;
				double[] j = {dx / d, dy / d, dz / d};
				for (int i = 0; i < 3; i++) {
					b[i] += j[i] * r;
					for (int k = 0; k < 3; k++) a[i][k] += j[i] * j[k];
				}
			}
			for (int i = 0; i < 3; i++) a[i][i] += 1e-3; // keeps it solvable while the spots are nearly in a line
			double[] step = solve3(a, b);
			if (step == null) break;
			x -= step[0];
			y -= step[1];
			z -= step[2];
			if (Math.abs(step[0]) + Math.abs(step[1]) + Math.abs(step[2]) < 1e-4) break;
		}
		if (Math.sqrt(err / n) > 1.5) return; // does not fit yet: more spots needed
		treasure = new Vec3(Math.floor(x) + 0.5, Math.floor(y), Math.floor(z) + 0.5);
		if (treasureTarget == null || treasureTarget.pos().distanceTo(treasure) > 0.9) {
			Navigator.Target cur = Navigator.target();
			treasureTarget = new Navigator.Target("Treasure", treasure, GOLD, 2.2, true);
			if (cur == null || cur.name().equals("Treasure")) Navigator.go(treasureTarget);
		}
	}

	private static double[] solve3(double[][] a, double[] b) {
		double det = a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1]) - a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0]) + a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0]);
		if (Math.abs(det) < 1e-12) return null;
		double x = (b[0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1]) - a[0][1] * (b[1] * a[2][2] - a[1][2] * b[2]) + a[0][2] * (b[1] * a[2][1] - a[1][1] * b[2])) / det;
		double y = (a[0][0] * (b[1] * a[2][2] - a[1][2] * b[2]) - b[0] * (a[1][0] * a[2][2] - a[1][2] * a[2][0]) + a[0][2] * (a[1][0] * b[2] - b[1] * a[2][0])) / det;
		double z = (a[0][0] * (a[1][1] * b[2] - b[1] * a[2][1]) - a[0][1] * (a[1][0] * b[2] - b[1] * a[2][0]) + b[0] * (a[1][0] * a[2][1] - a[1][1] * a[2][0])) / det;
		return new double[] {x, y, z};
	}

	/** For tests: feed a distance read at a spot. */
	public static Vec3 debugSample(Vec3 at, double dist) {
		SAMPLES.add(new double[] {at.x, at.y, at.z, dist});
		if (SAMPLES.size() >= 4) solve();
		return treasure;
	}

	// -------------------------------------------------------------------------------------- wishing compass --

	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (compassUsedAt == 0 || packet.getParticle().getType() != ParticleTypes.HAPPY_VILLAGER) return;
		long age = System.currentTimeMillis() - compassUsedAt;
		if (age > 4000) return;
		Minecraft mc = Minecraft.getInstance();
		Vec3 p = new Vec3(packet.getX(), packet.getY(), packet.getZ());
		if (mc.player == null || (TRAIL.isEmpty() && p.distanceTo(mc.player.getEyePosition()) > 4)) return; // the trail starts at you
		TRAIL.add(p);
	}

	/** The trail of the last use becomes a line; two lines give the target. */
	private static void finishTrail() {
		if (TRAIL.size() < 6) return;
		Vec3 from = TRAIL.get(0), to = TRAIL.get(TRAIL.size() - 1);
		TRAIL.clear();
		if (from.distanceTo(to) < 3) return;
		Vec3 dir = to.subtract(from).normalize();
		for (Vec3[] l : LINES) if (l[0].distanceTo(from) < 8) return; // too close to an earlier use to tell anything new
		LINES.add(new Vec3[] {from, dir});
		if (LINES.size() > 2) LINES.remove(0);
		Minecraft mc = Minecraft.getInstance();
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
		Navigator.go(new Navigator.Target("Compass target", compassTarget, GREEN, 6, false));
		dev.skyglass.gui.Titles.show("COMPASS", Math.round(compassTarget.x) + " " + Math.round(compassTarget.y) + " " + Math.round(compassTarget.z) + " - the path leads there", GREEN);
	}

	// ------------------------------------------------------------------------------------------------ world --

	public static void emit() {
		if (compassUsedAt != 0 && System.currentTimeMillis() - compassUsedAt > 4000 && !TRAIL.isEmpty()) finishTrail();
		if (!inHollows()) return;
		if (treasure != null) Gizmos.cuboid(new AABB(treasure.x - 0.5, treasure.y, treasure.z - 0.5, treasure.x + 0.5, treasure.y + 1, treasure.z + 0.5), GizmoStyle.strokeAndFill(0xF0000000 | GOLD, 3.0f, 0x50000000 | GOLD)).setAlwaysOnTop();
		for (Vec3[] l : LINES) Gizmos.line(l[0], l[0].add(l[1].scale(120)), 0xC0000000 | GREEN, 2.5f).setAlwaysOnTop();
		if (compassTarget != null) Gizmos.cuboid(new AABB(compassTarget.x - 1, compassTarget.y - 1, compassTarget.z - 1, compassTarget.x + 1, compassTarget.y + 1, compassTarget.z + 1), GizmoStyle.strokeAndFill(0xF0000000 | GREEN, 3.0f, 0x40000000 | GREEN)).setAlwaysOnTop();
	}
}
