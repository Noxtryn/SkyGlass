package dev.skyglass.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The metal detector in the Mines of Divan, solved. The treasure chest is always at one of 39 known spots (relative to the middle of the
 * mines, data from the SkyHanni repo, MIT). Each time you stand still with the detector, its "TREASURE: 12.3m" reading rules out the
 * spots that are not that far from you; the middle itself is found the same way, near the four Keepers. After three to six readings from
 * different places one column is left: x / z exact, the height within a few blocks (marked as a tall box with a beam).
 */
public final class MetalDetector {
	private MetalDetector() {
	}

	private static final Pattern TREASURE = Pattern.compile("TREASURE: ([\\d.]+)m");
	private static final List<int[]> SPOTS = new ArrayList<>();
	private static final double TOL = 0.25;

	/** Where the middle of the mines may be (translations that fit every reading so far), and the chest spots left. */
	private static List<BlockPos> centres;
	private static Set<BlockPos> chests = new HashSet<>();
	private static Vec3 lastPos;
	private static double lastDist = -1;
	private static long stillSince;
	private static Object level;
	private static boolean announced;

	static {
		try (InputStream in = MetalDetector.class.getResourceAsStream("/assets/skyglass/data/metal_detector.json")) {
			if (in != null) {
				for (JsonElement e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("locations")) {
					String[] p = e.getAsString().split(":");
					SPOTS.add(new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])});
				}
			}
		} catch (Exception ignored) {
		}
	}

	private static boolean here() {
		if (BoardReader.island() != Island.HOLLOWS) return false;
		BoardState st = BoardReader.state();
		return st != null && st.location != null && st.location.contains("Mines of Divan");
	}

	/** An action bar line came in. */
	public static void onActionBar(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().metalDetector || mc.player == null || SPOTS.isEmpty() || !here()) return;
		if (mc.level != level) {
			level = mc.level;
			centres = null;
			chests = new HashSet<>();
		}
		Matcher m = TREASURE.matcher(text.replaceAll("§.", ""));
		if (!m.find()) return;
		double dist = Double.parseDouble(m.group(1));
		Vec3 pos = mc.player.position();
		long now = System.currentTimeMillis();
		// only readings taken standing still count: the number lags behind while you walk
		if (lastPos == null || pos.distanceToSqr(lastPos) > 0.0001) {
			lastPos = pos;
			stillSince = now;
			return;
		}
		if (now - stillSince < 500 || Math.abs(dist - lastDist) < 1e-9 && !chests.isEmpty()) {
			lastDist = dist;
			return;
		}
		lastDist = dist;
		read(mc, pos, dist);
	}

	private static void read(Minecraft mc, Vec3 pos, double dist) {
		if (centres == null) centres = firstCentres(mc, pos);
		// keep the middles that explain this reading, and the chests they put at that distance
		List<BlockPos> keep = new ArrayList<>();
		Set<BlockPos> fits = new HashSet<>();
		for (BlockPos c : centres) {
			boolean any = false;
			for (int[] s : SPOTS) {
				BlockPos chest = c.offset(s[0], s[1], s[2]);
				if (Math.abs(Vec3.atLowerCornerOf(chest).distanceTo(pos) - dist) < TOL) {
					any = true;
					if (chests.isEmpty() || chests.contains(chest)) fits.add(chest);
				}
			}
			if (any) keep.add(c);
		}
		if (keep.isEmpty()) { // nothing fits: the treasure moved or the start was wrong - start over from here
			centres = firstCentres(mc, pos);
			chests = new HashSet<>();
			return;
		}
		centres = keep;
		chests = fits;
		if (columns().size() == 1 && !announced) {
			announced = true;
			Titles.show("TREASURE", "found the spot", 0x55FFFF);
		}
	}

	/** Every middle near the Keepers (or near you) that puts some spot at the distance of the first reading. */
	private static List<BlockPos> firstCentres(Minecraft mc, Vec3 pos) {
		double kx = 0, ky = 0, kz = 0;
		int n = 0;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(120), x -> x instanceof ArmorStand && x.hasCustomName())) {
			if (!dev.skyglass.world.NameCache.plain(e).contains("Keeper of")) continue;
			kx += e.getX();
			ky += e.getY();
			kz += e.getZ();
			n++;
		}
		int r = n >= 2 ? 10 : 60;
		BlockPos mid = n > 0 ? BlockPos.containing(kx / n, ky / n, kz / n) : BlockPos.containing(pos);
		List<BlockPos> out = new ArrayList<>();
		// the spots' heights are given relative to a middle about 37 below them: try every height that puts them near you
		int py = (int) Math.floor(pos.y);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				for (int cy = py - 80; cy <= py + 10; cy++) {
					BlockPos c = new BlockPos(mid.getX() + dx, cy, mid.getZ() + dz);
					for (int[] s : SPOTS) {
						double ddx = c.getX() + s[0] - pos.x, ddy = c.getY() + s[1] - pos.y, ddz = c.getZ() + s[2] - pos.z;
						double d = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz);
						if (Math.abs(d - lastDist) < TOL) {
							out.add(c);
							break;
						}
					}
				}
			}
		}
		return out;
	}

	/** A chest was opened ("You found ..."): the treasure moves, the middle stays. */
	public static void onChat(String t) {
		if (t.startsWith("You found") && here()) {
			chests = new HashSet<>();
			announced = false;
		}
	}

	/** The spots left, by column: x / z is pinned down by readings from different sides, the height less so (you read from about one height). */
	private static java.util.Map<Long, int[]> columns() {
		java.util.Map<Long, int[]> out = new java.util.HashMap<>();
		for (BlockPos p : chests) {
			long key = ((long) p.getX() << 32) ^ (p.getZ() & 0xFFFFFFFFL);
			int[] r = out.computeIfAbsent(key, k -> new int[] {p.getX(), p.getZ(), p.getY(), p.getY()});
			r[2] = Math.min(r[2], p.getY());
			r[3] = Math.max(r[3], p.getY());
		}
		return out;
	}

	public static void emit() {
		if (!GlassConfig.get().metalDetector || chests.isEmpty()) return;
		java.util.Map<Long, int[]> cols = columns();
		if (cols.size() > 8) return;
		int c = cols.size() == 1 ? 0x55FFFF : 0xFFC94A;
		for (int[] r : cols.values()) {
			AABB box = new AABB(r[0], r[2], r[1], r[0] + 1, r[3] + 1, r[1] + 1);
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xFF000000 | c, 3f, 0x40000000 | c)).setAlwaysOnTop();
			if (cols.size() == 1) Gizmos.line(new Vec3(r[0] + 0.5, r[3] + 1, r[1] + 0.5), new Vec3(r[0] + 0.5, r[3] + 40, r[1] + 0.5), 0xFF000000 | c, 4f).setAlwaysOnTop();
		}
	}
}
