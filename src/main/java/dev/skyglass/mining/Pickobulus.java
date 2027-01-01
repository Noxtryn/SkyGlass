package dev.skyglass.mining;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a Pickobulus thrown now would hit (15.12.2026): while it is ready, a thin box around the block you look at, with the ores in it
 * ("≈ Umber 23 · Citrine 9"). It throws nothing and aims at nothing, and walls hide the box.
 * <p>
 * "All ores in a 3 block radius" says the ability. The owner's log has throws of 143 blocks, more than a ball of that radius holds (123): so
 * a cube of seven is shown. Each throw is measured - which blocks really went - and noted in one line of the game's log, to make it exact.
 */
final class Pickobulus {
	private Pickobulus() {
	}

	static final int RADIUS = 3;
	private static final int COLOR = 0x6CB8FF;
	static final double REACH = 20;
	private static final Pattern DESTROYED = Pattern.compile("^Your Pickobulus destroyed (\\d{1,4}) blocks?!$");

	private static BlockPos center;
	private static AABB box;
	private static Vec3 labelAt;
	private static String label = "";
	private static int age;

	// ----------------------------------------------------------------------------------------------- the preview

	static void tick(Minecraft mc, boolean inHand) {
		long now = System.currentTimeMillis();
		if (finishAt > 0 && now >= finishAt) measured();
		else if (thrownAt > 0 && now - thrownAt > 6000) stopMeasuring(); // the line did not come
		if (!inHand || !GlassConfig.get().pickoPreview || mc.gui.screen() != null || !PickaxeAbility.CLOCK.ready(now)) {
			box = null;
			center = null;
			return;
		}
		if (++age % 2 != 0) return;
		HitResult hit = mc.player.pick(REACH, 1f, false);
		if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) {
			box = null;
			center = null;
			return;
		}
		BlockPos at = b.getBlockPos();
		if (at.equals(center) && age % 10 != 0) return; // the same block: counted again twice a second
		center = at.immutable();
		Map<String, Integer> ores = count(mc.level, at);
		if (ores.isEmpty()) { // nothing to mine there
			box = null;
			return;
		}
		label = label(ores);
		box = new AABB(at.getX() - RADIUS, at.getY() - RADIUS, at.getZ() - RADIUS, at.getX() + RADIUS + 1, at.getY() + RADIUS + 1, at.getZ() + RADIUS + 1);
		Vec3 eye = mc.player.getEyePosition(), p = b.getLocation();
		double d = eye.distanceTo(p);
		labelAt = (d < 1.5 ? p : p.add(eye.subtract(p).scale(0.8 / d))).add(0, 0.5, 0); // a little towards you, out of the wall
	}

	/** The ores around a block, by name. */
	private static Map<String, Integer> count(ClientLevel level, BlockPos at) {
		Map<String, Integer> out = new TreeMap<>();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = -RADIUS; x <= RADIUS; x++) {
			for (int y = -RADIUS; y <= RADIUS; y++) {
				for (int z = -RADIUS; z <= RADIUS; z++) {
					BlockState s = level.getBlockState(p.set(at.getX() + x, at.getY() + y, at.getZ() + z));
					if (s.isAir()) continue;
					String ore = ore(s);
					if (ore != null) out.merge(ore, 1, Integer::sum);
				}
			}
		}
		return out;
	}

	/** How many ores a throw at this block hits. */
	static int ores(ClientLevel level, BlockPos at) {
		int n = 0;
		for (int v : count(level, at).values()) n += v;
		return n;
	}

	/** The ore a block is, as the commissions know them; null for plain rock. Kept per state: it never changes. */
	private static final Map<BlockState, String> ORES = new java.util.IdentityHashMap<>();

	private static String ore(BlockState s) {
		String o = ORES.computeIfAbsent(s, k -> {
			for (CommissionGuide.Task t : CommissionGuide.TASKS) if (t.blocks() != null && t.blocks().test(k)) return t.what();
			return "";
		});
		return o.isEmpty() ? null : o;
	}

	/** "≈ Umber 23 · Citrine 9": the two most. */
	static String label(Map<String, Integer> ores) {
		List<Map.Entry<String, Integer>> l = new ArrayList<>(ores.entrySet());
		l.sort((a, b) -> b.getValue() - a.getValue());
		StringBuilder s = new StringBuilder("≈ ");
		for (int i = 0; i < Math.min(2, l.size()); i++) s.append(i > 0 ? " · " : "").append(l.get(i).getKey()).append(' ').append(l.get(i).getValue());
		return s.toString();
	}

	/** Once per frame, with the other things in the world. */
	static void emit() {
		AABB b = box;
		Minecraft mc = Minecraft.getInstance();
		if (b == null || mc.player == null) return;
		Gizmos.cuboid(b.inflate(0.02), GizmoStyle.stroke(0xB0000000 | COLOR, 2f));
		double d = mc.player.getEyePosition().distanceTo(labelAt);
		Gizmos.billboardText(label, labelAt, TextGizmo.Style.forColorAndCentered(0xFF000000 | COLOR).withScale((float) Math.max(0.25, Math.min(1.2, d * 0.06))));
	}

	// ----------------------------------------------------------------------------------------------- the measuring

	private static long thrownAt, finishAt;
	private static int said;
	private static BlockPos aimed;
	private static final Set<BlockPos> GONE = new HashSet<>();

	static void thrown(long now) {
		Minecraft mc = Minecraft.getInstance();
		GONE.clear();
		finishAt = 0;
		thrownAt = 0;
		aimed = center;
		if (aimed == null && mc.player != null && mc.player.pick(REACH, 1f, false) instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) aimed = b.getBlockPos().immutable();
		if (aimed != null) thrownAt = now;
	}

	static void line(String plain, long now) {
		if (thrownAt == 0) return;
		Matcher m = DESTROYED.matcher(plain);
		if (!m.matches()) return;
		said = Integer.parseInt(m.group(1));
		finishAt = now + 300; // the last blocks may come a moment after the line
	}

	/** A block changed on the client. */
	static void changed(BlockPos pos) {
		if (thrownAt > 0 && pos.distSqr(aimed) < 100 && GONE.size() < 600) GONE.add(pos.immutable());
	}

	private static void stopMeasuring() {
		thrownAt = finishAt = 0;
		GONE.clear();
	}

	private static void measured() {
		if (!GONE.isEmpty()) SkyGlass.LOGGER.info("Pickobulus measured: {}", measure(aimed, GONE, said));
		stopMeasuring();
	}

	/** What a throw did, seen from the block aimed at: how many blocks, how far on each axis, and how far in a straight line. */
	static String measure(BlockPos aim, Set<BlockPos> gone, int said) {
		int[] lo = {99, 99, 99}, hi = {-99, -99, -99};
		for (BlockPos p : gone) {
			int[] d = {p.getX() - aim.getX(), p.getY() - aim.getY(), p.getZ() - aim.getZ()};
			for (int i = 0; i < 3; i++) {
				lo[i] = Math.min(lo[i], d[i]);
				hi[i] = Math.max(hi[i], d[i]);
			}
		}
		double far = 0;
		for (BlockPos p : gone) {
			double x = p.getX() - aim.getX() - (lo[0] + hi[0]) / 2.0, y = p.getY() - aim.getY() - (lo[1] + hi[1]) / 2.0, z = p.getZ() - aim.getZ() - (lo[2] + hi[2]) / 2.0;
			far = Math.max(far, Math.sqrt(x * x + y * y + z * z));
		}
		return String.format(Locale.ROOT, "said %d, seen %d, x %d..%d, y %d..%d, z %d..%d, farthest %.1f from the middle", said, gone.size(), lo[0], hi[0], lo[1], hi[1], lo[2], hi[2], far);
	}
}
