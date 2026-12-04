package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The whip as a beam (1.56.28, asked for; rebuilt in 1.56.31 after the owner looked at it). When you use a Soul Whip or a Flaming Flay,
 * the particles Hypixel throws along the lash are left out and a band of light in your colour takes their place, one to one:
 * <ul>
 *   <li>It lies exactly where the particles came and stays there: turning or walking does not bend it. (1.56.28 drew its first piece
 *       from your hand as it moved, so the beam swung round with the camera.)</li>
 *   <li>It is a band as thick as the particles' cloud - the spread Hypixel sends with them, or how far they lie apart - not a thin line
 *       of a few pixels.</li>
 *   <li>It grows as they come, in their small arc up and down onto the target, smoothed between their points; each piece fades after
 *       about a particle's life, so the lash flows out and its tail goes first.</li>
 * </ul>
 * A mob the band reaches flashes in the colour. Minimal: the band with a brighter core. Full: a soft glow around it as well, and a few
 * sparks fly off a mob that is hit. Only your own lash, only for a moment after your click, only particles along the way you looked.
 */
public final class WhipBeam {
	private WhipBeam() {
	}

	private static final Set<String> WHIPS = Set.of("SOUL_WHIP", "FLAMING_FLAY");
	/** How long after the click the lash's particles are looked for, and how long after the last one the lash is over. */
	private static final long WINDOW_MS = 1500, END_MS = 250, FLASH_MS = 350, SPARK_MS = 260;
	/** How long a piece of the band stays (about the life of a particle) and how much of that it fades. */
	private static final long LIFE_MS = 700, FADE_MS = 300;
	/** How far from the line you looked along a particle may be (a little more the farther out it is), and how far the lash reaches. */
	private static final double NEAR = 1.4, NEAR_PER_BLOCK = 0.06, REACH = 24;
	/** The particles are gathered in slices this long along the lash: each slice is one point of the band, at their middle. */
	private static final double SLICE = 0.3;
	/** Half the band's thickness, in blocks: never thinner or thicker than this. */
	private static final double HALF_MIN = 0.12, HALF_MAX = 0.32;
	/** Between two slices the band is smoothed in steps of about this length, at most {@link #MAX_STEPS} per gap. */
	private static final double STEP = 0.22;
	private static final int MAX_SLICES = 96, MAX_STEPS = 6;

	/** One slice of the lash: the particles that came there - their middle and how far they scatter - and when the first one came. */
	private static final class Slice {
		final int key;
		final long born;
		double sx, sy, sz, sq;
		int n;
		float spread;

		Slice(int key, long born) {
			this.key = key;
			this.born = born;
		}

		void add(double x, double y, double z, float s) {
			sx += x;
			sy += y;
			sz += z;
			sq += x * x + y * y + z * z;
			n++;
			spread = Math.max(spread, s);
		}

		double x() {
			return sx / n;
		}

		double y() {
			return sy / n;
		}

		double z() {
			return sz / n;
		}

		/** Half the band's thickness here: the cloud the particles make (the spread sent with them, or how far apart they lie). */
		double half() {
			double mx = x(), my = y(), mz = z();
			double scatter = n > 1 ? Math.sqrt(Math.max(0, sq / n - (mx * mx + my * my + mz * mz))) : 0;
			return Math.clamp(0.08 + Math.max(spread * 1.6, scatter * 1.2), HALF_MIN, HALF_MAX);
		}

		/** 1 while it is fresh, then fading to 0 at the end of its life. */
		float alpha(long now) {
			long age = now - born;
			return age < LIFE_MS - FADE_MS ? 1f : Math.max(0f, (LIFE_MS - age) / (float) FADE_MS);
		}
	}

	private static long usedAt, lastAt;
	private static Vec3 origin, dir;
	/** The lash's slices, ordered from you outwards. */
	private static final List<Slice> SLICES = new ArrayList<>();
	/** Mobs the band reached: entity id -> when (they flash, and each only once per lash). */
	private static final Int2LongOpenHashMap HIT = new Int2LongOpenHashMap();
	/** Where sparks fly: {x, y, z, when}. */
	private static final List<double[]> SPARKS = new ArrayList<>();
	private static final Vec3[] RAYS = {new Vec3(1, 0.4, 0), new Vec3(-1, 0.4, 0), new Vec3(0, 0.4, 1), new Vec3(0, 0.4, -1), new Vec3(0.7, -0.5, 0.7),
			new Vec3(-0.7, -0.5, -0.7), new Vec3(0, 1, 0), new Vec3(-0.6, 0.2, 0.7)};
	/** The band's points of this frame, five numbers each: x, y, z, half thickness, alpha (kept, not made anew every frame). */
	private static final double[] PTS = new double[(MAX_SLICES * MAX_STEPS + 1) * 5];

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) used(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide()) used(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
	}

	private static void used(Player player, net.minecraft.world.item.ItemStack stack) {
		Minecraft mc = Minecraft.getInstance();
		if (player != mc.player || !GlassConfig.get().whipBeam || !WHIPS.contains(SbKey.idOf(stack))) return;
		long now = System.currentTimeMillis();
		if (now - usedAt < 120) return; // one click can reach here twice (an entity, then the item)
		usedAt = now;
		lastAt = 0;
		origin = player.getEyePosition();
		dir = player.getViewVector(1f).normalize();
		SLICES.clear();
		HIT.clear();
		SPARKS.clear();
	}

	/** A particle packet, on the game's thread: true when it belongs to your lash (it is then not shown - the band is). */
	public static boolean onParticle(ClientboundLevelParticlesPacket p) {
		long now = System.currentTimeMillis();
		if (origin == null || now - usedAt > WINDOW_MS || !GlassConfig.get().whipBeam) return false;
		if (lastAt > 0 && now - lastAt > END_MS) return false; // the lash is over: later particles along the way are something else
		double x = dev.skyglass.util.Pk.x(p), y = dev.skyglass.util.Pk.y(p), z = dev.skyglass.util.Pk.z(p);
		double vx = x - origin.x, vy = y - origin.y, vz = z - origin.z;
		double along = vx * dir.x + vy * dir.y + vz * dir.z;
		if (along < 0.3 || along > REACH) return false;
		double ox = vx - dir.x * along, oy = vy - dir.y * along, oz = vz - dir.z * along;
		double near = NEAR + NEAR_PER_BLOCK * along;
		if (ox * ox + oy * oy + oz * oz > near * near) return false;
		// with a count, the offsets are the size of the cloud the particles are spread over; without one they are a single one's speed
		float spread = dev.skyglass.util.Pk.count(p) > 0 ? (Math.abs(dev.skyglass.util.Pk.xDist(p)) + Math.abs(dev.skyglass.util.Pk.yDist(p)) + Math.abs(dev.skyglass.util.Pk.zDist(p))) / 3f : 0f;
		add(along, x, y, z, spread, now);
		lastAt = now;
		return true;
	}

	private static void add(double along, double x, double y, double z, float spread, long now) {
		int key = (int) Math.floor(along / SLICE);
		int i = 0;
		while (i < SLICES.size() && SLICES.get(i).key < key) i++;
		Slice s;
		if (i < SLICES.size() && SLICES.get(i).key == key) s = SLICES.get(i);
		else {
			if (SLICES.size() >= MAX_SLICES) return;
			s = new Slice(key, now);
			SLICES.add(i, s);
		}
		boolean first = s.n == 0;
		s.add(x, y, z, spread);
		if (first) hits(i == 0 ? origin.add(dir.scale(0.4)) : mid(SLICES.get(i - 1)), mid(s));
	}

	private static Vec3 mid(Slice s) {
		return new Vec3(s.x(), s.y(), s.z());
	}

	/** The mobs the new piece of the band passes through flash (each once per lash). */
	private static void hits(Vec3 a, Vec3 b) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || !GlassConfig.get().whipHitFlash) return;
		long now = System.currentTimeMillis();
		for (Entity e : mc.level.getEntities(mc.player, new AABB(a, b).inflate(1.0),
				x -> x instanceof LivingEntity && !(x instanceof ArmorStand) && !(x instanceof Player) && x.isAlive())) {
			if (HIT.containsKey(e.getId()) || e.getBoundingBox().inflate(0.3).clip(a, b).isEmpty()) continue;
			HIT.put(e.getId(), now);
			if (Fx.full()) SPARKS.add(new double[] {e.getX(), e.getY() + e.getBbHeight() * 0.55, e.getZ(), now});
		}
	}

	/** The flash of a mob the band reached: its outline in the band's colour for a moment (-1: none). */
	public static int glowColor(Entity e) {
		if (HIT.isEmpty()) return -1;
		long t = HIT.getOrDefault(e.getId(), 0L);
		return t > 0 && System.currentTimeMillis() - t < FLASH_MS ? GlassConfig.get().whipColor & 0xFFFFFF : -1;
	}

	/** The band (and the sparks), every frame while there is one. */
	public static void emit() {
		if (SLICES.isEmpty() && SPARKS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.player == null) {
			SLICES.clear();
			SPARKS.clear();
			HIT.clear();
			return;
		}
		int rgb = GlassConfig.get().whipColor & 0xFFFFFF;
		if (!SLICES.isEmpty()) {
			boolean alive = false;
			for (Slice s : SLICES) {
				if (now - s.born < LIFE_MS) {
					alive = true;
					break;
				}
			}
			if (alive) band(mc, rgb, now);
			else {
				SLICES.clear();
				HIT.clear();
			}
		}
		for (int i = SPARKS.size() - 1; i >= 0; i--) { // Full only: a few short lines fly off a mob that was hit
			double[] s = SPARKS.get(i);
			float t = (now - (long) s[3]) / (float) SPARK_MS;
			if (t >= 1f) {
				SPARKS.remove(i);
				continue;
			}
			Vec3 c = new Vec3(s[0], s[1], s[2]);
			int col = Glass.argb(Math.round(255 * (1 - t)), Glass.lighten(rgb, 0.35f));
			for (Vec3 r : RAYS) Gizmos.line(c.add(r.scale(0.25 + 0.6 * t)), c.add(r.scale(0.45 + 1.1 * t)), col, 2f);
		}
	}

	/** Catmull-Rom between {@code b} and {@code c} ({@code a} and {@code d} the points around them): a smooth curve through all four. */
	private static double curve(double a, double b, double c, double d, double t) {
		double t2 = t * t, t3 = t2 * t;
		return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t2 + (3 * b - a - 3 * c + d) * t3);
	}

	/**
	 * The band through the slices, facing you wherever you stand: smoothed between their middles, as thick as their cloud (thinner and
	 * fainter as a piece fades), a little narrower at both ends. Its pieces are flat shapes in the world, so they keep their place when
	 * you turn, and walls hide them as they hid the particles.
	 */
	private static void band(Minecraft mc, int rgb, long now) {
		int n = SLICES.size(), m = 0;
		for (int i = 0; i < n; i++) {
			Slice b = SLICES.get(i);
			float ab = b.alpha(now);
			double hb = b.half() * (0.55 + 0.45 * ab);
			if (i == n - 1) {
				m = put(m, b.x(), b.y(), b.z(), hb, ab);
				break;
			}
			Slice a = SLICES.get(Math.max(0, i - 1)), c = SLICES.get(i + 1), d = SLICES.get(Math.min(n - 1, i + 2));
			float ac = c.alpha(now);
			double hc = c.half() * (0.55 + 0.45 * ac);
			double gx = c.x() - b.x(), gy = c.y() - b.y(), gz = c.z() - b.z();
			int steps = (int) Math.min(MAX_STEPS, Math.max(1, Math.ceil(Math.sqrt(gx * gx + gy * gy + gz * gz) / STEP)));
			for (int k = 0; k < steps; k++) {
				double t = k / (double) steps;
				m = put(m, curve(a.x(), b.x(), c.x(), d.x(), t), curve(a.y(), b.y(), c.y(), d.y(), t), curve(a.z(), b.z(), c.z(), d.z(), t),
						hb + (hc - hb) * t, (float) (ab + (ac - ab) * t));
			}
		}
		if (m < 2) return;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		boolean full = Fx.full();
		int core = Glass.lighten(rgb, 0.55f);
		double prevSx = 0, prevSy = 0, prevSz = 0;
		double[] sides = SIDES.length >= m * 3 ? SIDES : (SIDES = new double[m * 3]);
		for (int j = 0; j < m; j++) { // which way is "across" at each point: square to the band and to the line to your eye
			int p = Math.max(0, j - 1) * 5, q = Math.min(m - 1, j + 1) * 5, o = j * 5;
			double tx = PTS[q] - PTS[p], ty = PTS[q + 1] - PTS[p + 1], tz = PTS[q + 2] - PTS[p + 2];
			double ex = cam.x - PTS[o], ey = cam.y - PTS[o + 1], ez = cam.z - PTS[o + 2];
			double sx = ty * ez - tz * ey, sy = tz * ex - tx * ez, sz = tx * ey - ty * ex;
			double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
			if (len < 1e-6) { // looking straight along the band here: keep the last direction
				sx = prevSx;
				sy = prevSy;
				sz = prevSz;
			} else {
				sx /= len;
				sy /= len;
				sz /= len;
			}
			prevSx = sx;
			prevSy = sy;
			prevSz = sz;
			double taper = Math.min(1.0, Math.min((j + 1) / 3.0, (m - j) / 3.0)) * 0.6 + 0.4; // narrower at both ends
			double h = PTS[o + 3] * taper;
			sides[j * 3] = sx * h;
			sides[j * 3 + 1] = sy * h;
			sides[j * 3 + 2] = sz * h;
		}
		for (int j = 0; j + 1 < m; j++) {
			float a = (float) ((PTS[j * 5 + 4] + PTS[(j + 1) * 5 + 4]) / 2);
			if (a <= 0.01f) continue;
			if (full) piece(j, sides, 2.4, Glass.argb(Math.round(0x3A * a), rgb)); // a soft glow around it
			piece(j, sides, 1.0, Glass.argb(Math.round(0xB8 * a), rgb)); // the band
			piece(j, sides, 0.4, Glass.argb(Math.round(0xF2 * a), core)); // its bright core
		}
	}

	/** Room for the band's directions across, three numbers per point (grows when a lash has more points). */
	private static double[] SIDES = new double[64 * 3];

	private static int put(int m, double x, double y, double z, double half, float alpha) {
		if ((m + 1) * 5 > PTS.length) return m;
		int o = m * 5;
		PTS[o] = x;
		PTS[o + 1] = y;
		PTS[o + 2] = z;
		PTS[o + 3] = half;
		PTS[o + 4] = alpha;
		return m + 1;
	}

	/** One piece of the band between point {@code j} and the next, {@code widen} times as wide, in one colour. */
	private static void piece(int j, double[] sides, double widen, int argb) {
		int o = j * 5, q = (j + 1) * 5, s = j * 3, t = (j + 1) * 3;
		double ax = PTS[o], ay = PTS[o + 1], az = PTS[o + 2], bx = PTS[q], by = PTS[q + 1], bz = PTS[q + 2];
		double asx = sides[s] * widen, asy = sides[s + 1] * widen, asz = sides[s + 2] * widen;
		double bsx = sides[t] * widen, bsy = sides[t + 1] * widen, bsz = sides[t + 2] * widen;
		Gizmos.rect(new Vec3(ax + asx, ay + asy, az + asz), new Vec3(bx + bsx, by + bsy, bz + bsz), new Vec3(bx - bsx, by - bsy, bz - bsz),
				new Vec3(ax - asx, ay - asy, az - asz), GizmoStyle.fill(argb));
	}
}
