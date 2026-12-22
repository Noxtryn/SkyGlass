package dev.skyglass.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.Navigator;
import dev.skyglass.util.Rx;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The metal detector in the Mines of Divan, solved (rewritten 20.12.2026). The treasure chest is always at one of 39 known spots (SkyHanni
 * repo, MIT): each is given as an offset that is taken away from the "base" of the mines - the barrier block near the Jade crystal in the
 * middle with the highest x, y and z, found where a quartz stair has a barrier 13 blocks above it (as SkyHanni does). The detector's
 * "TREASURE: 12.3m" is the distance from your feet to the block above the chest. With the base known one reading mostly leaves one spot;
 * readings from other places (standing still) narrow the rest down. Without the base (it is out of sight) the middle is searched near the
 * Keepers, as before.
 *
 * <p>What it shows (soft cheats: through walls; nothing while they are locked): the chest as a box with a beam and "TREASURE · 23m",
 * the best of the spots still possible in gold (only that one), a title when it is found or more readings are needed, the way there, a title once you carry all four
 * Divan tools, how long the treasure took, and - when chosen - the detector's beeping muted. A real chest at a spot is taken at once.
 * Fixed 20.12.2026: the offsets were added instead of taken away and the distance was measured to the chest's corner, so a spot fitted
 * only by chance.
 */
public final class MetalDetector {
	private MetalDetector() {
	}

	private static final Pattern TREASURE = Pattern.compile("TREASURE: ([\\d.]+)m");
	private static final Pattern FOUND = Pattern.compile("^You found .+ with your Metal Detector!");
	static final List<int[]> SPOTS = new ArrayList<>();
	/** How far a spot's distance may lie from the reading: it is rounded to 0.1, and your position on the server lags a little. */
	static final double TOL = 0.2;
	static final String DETECTOR = "DWARVEN_METAL_DETECTOR";
	static final List<String> TOOLS = List.of("DWARVEN_LAPIS_SWORD", "DWARVEN_EMERALD_HAMMER", "DWARVEN_GOLD_HAMMER", "DWARVEN_DIAMOND_AXE");
	private static final int CYAN = 0x55FFFF, GOLD = 0xFFC94A;

	private static BlockPos base;
	/** Bases that may be right when it was worked out from the Keepers (the real one is out of sight). */
	private static List<BlockPos> bases;
	private static Set<BlockPos> chests = new HashSet<>();
	/** The chest once it is certain (one spot left, or a real chest stands at a spot). */
	private static BlockPos found;
	private static Vec3 lastPos;
	private static double lastDist = -1;
	private static long stillSince, lastScan, startedAt;
	private static Object level;
	private static boolean hinted, allTools;
	private static int foundCount, lastCount = -1, ticks;
	private static Navigator.Target way;
	/** Readings already used: the same place and number again tells nothing new. */
	private static final Set<String> USED = new HashSet<>();
	/** The readings of the treasure looked for now (feet x, y, z, distance): they rank the spots left (fix 20.12.2026). */
	private static final List<double[]> READINGS = new ArrayList<>();
	/** The one spot shown while more than one is left: the one that fits every reading best. */
	private static BlockPos best;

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

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MetalDetector::tick);
	}

	private static boolean here() {
		if (BoardReader.island() != Island.HOLLOWS) return false;
		BoardState st = BoardReader.state();
		return st != null && st.location != null && st.location.contains("Mines of Divan");
	}

	private static boolean on() {
		return GlassConfig.get().metalDetector && dev.skyglass.world.Soft.on();
	}

	/** Another level (island, lobby): what was found belongs to the old one - everything starts empty. */
	private static void reset(Object now) {
		level = now;
		base = null;
		bases = null;
		lastScan = 0;
		hinted = false;
		clearSpots();
	}

	/** The treasure moved (found, or nothing fits any more): the spots go, the base stays. */
	private static void clearSpots() {
		BlockGlow.clear("detector");
		chests = new HashSet<>();
		found = null;
		best = null;
		lastCount = -1;
		USED.clear();
		READINGS.clear();
		endWay();
	}

	// ------------------------------------------------------------------------------------------- the maths ---

	/** Where a spot's chest is for this base. */
	static BlockPos chest(BlockPos base, int[] s) {
		return base.offset(-s[0], -s[1], -s[2]);
	}

	/** How far the detector says a chest is: from your feet to the block above it. */
	static double reading(BlockPos chest, Vec3 feet) {
		double dx = chest.getX() - feet.x, dy = chest.getY() + 1 - feet.y, dz = chest.getZ() - feet.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** The chests of this base that fit a reading. */
	static Set<BlockPos> fit(BlockPos base, Vec3 feet, double dist) {
		Set<BlockPos> out = new HashSet<>();
		for (int[] s : SPOTS) {
			BlockPos c = chest(base, s);
			if (Math.abs(reading(c, feet) - dist) <= TOL) out.add(c);
		}
		return out;
	}

	/** What is left after a reading: the spots that fit it and all before; when none does, the treasure moved - only this reading counts. */
	static Set<BlockPos> narrow(Set<BlockPos> before, Set<BlockPos> now) {
		if (before.isEmpty()) return now;
		Set<BlockPos> both = new HashSet<>(before);
		both.retainAll(now);
		return both.isEmpty() ? now : both;
	}

	/** How badly a chest fits the readings: the squares of how far each reading is off. */
	static double misfit(BlockPos chest, List<double[]> readings) {
		double sum = 0;
		for (double[] r : readings) {
			double e = reading(chest, new Vec3(r[0], r[1], r[2])) - r[3];
			sum += e * e;
		}
		return sum;
	}

	/**
	 * The one spot to show among those left: the one that fits the readings best. Fix 20.12.2026: all spots left were drawn at once (two to
	 * five gold boxes when two readings were taken close together or one was off by the server's lag). On a tie the spot shown before stays,
	 * so the box does not jump about; then the one nearest to you.
	 */
	static BlockPos best(Collection<BlockPos> left, List<double[]> readings, BlockPos before, Vec3 me) {
		BlockPos out = null;
		double score = Double.MAX_VALUE;
		for (BlockPos c : left) {
			double m = misfit(c, readings);
			if (out == null || m < score - 1e-6 || m <= score + 1e-6 && prefer(c, out, before, me)) {
				out = c;
				score = Math.min(score, m);
			}
		}
		return out;
	}

	private static boolean prefer(BlockPos c, BlockPos than, BlockPos before, Vec3 me) {
		if (c.equals(before)) return true;
		if (than.equals(before)) return false;
		return me != null && Vec3.atCenterOf(c).distanceToSqr(me) < Vec3.atCenterOf(than).distanceToSqr(me);
	}

	// --------------------------------------------------------------------------------------------- readings ---

	/** An action bar line came in. */
	public static void onActionBar(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().metalDetector || mc.player == null || SPOTS.isEmpty() || !here()) return;
		if (mc.level != level) reset(mc.level);
		Matcher m = TREASURE.matcher(Rx.noCodes(text));
		if (!m.find()) return;
		double dist = Double.parseDouble(m.group(1));
		Vec3 pos = mc.player.position();
		long now = System.currentTimeMillis();
		if (startedAt == 0) startedAt = now;
		// only readings taken standing still count: the number lags behind while you walk
		if (lastPos == null || pos.distanceToSqr(lastPos) > 0.0001) {
			lastPos = pos;
			stillSince = now;
			lastDist = dist;
			return;
		}
		boolean steady = Math.abs(dist - lastDist) < 0.2;
		lastDist = dist;
		if (now - stillSince < 400 || !steady) return;
		String key = Math.round(pos.x * 10) + ":" + Math.round(pos.y * 10) + ":" + Math.round(pos.z * 10) + ":" + Math.round(dist * 10);
		if (!USED.add(key)) return;
		read(mc, pos, dist);
	}

	private static void read(Minecraft mc, Vec3 pos, double dist) {
		if (base == null) findBase(mc, true);
		Set<BlockPos> now;
		if (base != null) {
			now = fit(base, pos, dist);
		} else {
			if (bases == null) bases = keeperBases(mc, pos, dist);
			if (bases == null) {
				if (!hinted) {
					hinted = true;
					mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[SkyGlass] Metal detector: walk towards the middle of the Mines of Divan (the Jade crystal) "
							+ "so the mines can be placed - after that one reading mostly finds the chest."));
				}
				return;
			}
			now = new HashSet<>();
			List<BlockPos> keep = new ArrayList<>();
			for (BlockPos b : bases) {
				Set<BlockPos> f = fit(b, pos, dist);
				if (!f.isEmpty()) keep.add(b);
				now.addAll(f);
			}
			if (!keep.isEmpty()) bases = keep;
		}
		if (now.isEmpty()) return; // a stray number (a step on the server): wait for the next
		Set<BlockPos> left = narrow(chests, now);
		if (!chests.isEmpty() && left == now) READINGS.clear(); // nothing before fits any more: the treasure moved, the old readings go
		READINGS.add(new double[] {pos.x, pos.y, pos.z, dist});
		chests = left;
		settle(mc);
	}

	/** After the spots changed: certain now? titles. */
	private static void settle(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		int n = chests.size();
		best = n == 1 ? chests.iterator().next() : best(chests, READINGS, best, mc.player.position());
		if (n == 1 && found == null) {
			found = chests.iterator().next();
			if (cfg.metalDetectorTitles) Titles.show("TREASURE", "found it - " + Math.round(reading(found, mc.player.position())) + "m", CYAN);
			mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
		} else if (n > 1 && n != lastCount && cfg.metalDetectorTitles) {
			Titles.show("BEST GUESS", "move a few blocks, stand still and read again to be sure", GOLD);
		}
		lastCount = n;
	}

	/**
	 * The base of the mines: a quartz stair with a barrier 13 above it, within 50 blocks across and 30 up and down; from that barrier on along
	 * +x, +y and +z while the next block is a barrier still. Looked for at most every 15 seconds (it reads up to 600,000 blocks).
	 */
	private static void findBase(Minecraft mc, boolean now) {
		long t = System.currentTimeMillis();
		if (!now && t - lastScan < 15000 || now && t - lastScan < 3000) return;
		lastScan = t;
		Level lv = mc.level;
		BlockPos me = mc.player.blockPosition();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dy = 30; dy >= -30; dy--) {
			for (int dx = -50; dx <= 50; dx++) {
				for (int dz = -50; dz <= 50; dz++) {
					p.set(me.getX() + dx, me.getY() + dy, me.getZ() + dz);
					if (!lv.getBlockState(p).is(Blocks.QUARTZ_STAIRS)) continue;
					BlockPos b = p.above(13);
					if (!lv.getBlockState(b).is(Blocks.BARRIER)) continue;
					while (lv.getBlockState(b.east()).is(Blocks.BARRIER)) b = b.east();
					while (lv.getBlockState(b.above()).is(Blocks.BARRIER)) b = b.above();
					while (lv.getBlockState(b.south()).is(Blocks.BARRIER)) b = b.south();
					base = b.immutable();
					bases = null;
					return;
				}
			}
		}
	}

	/**
	 * Without the base: every base near the Keepers that puts some spot at the distance of this reading - or null while it cannot be worked
	 * out (fewer than two Keepers in sight). Up to 1.6 million distance checks, once.
	 */
	private static List<BlockPos> keeperBases(Minecraft mc, Vec3 pos, double dist) {
		double kx = 0, ky = 0, kz = 0;
		int n = 0;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(120), x -> x instanceof ArmorStand && x.hasCustomName())) {
			if (!dev.skyglass.world.NameCache.plain(e).contains("Keeper of")) continue;
			kx += e.getX();
			ky += e.getY();
			kz += e.getZ();
			n++;
		}
		if (n < 2) return null;
		BlockPos mid = BlockPos.containing(kx / n, ky / n, kz / n);
		List<BlockPos> out = new ArrayList<>();
		int py = (int) Math.floor(pos.y);
		for (int dx = -10; dx <= 10; dx++) {
			for (int dz = -10; dz <= 10; dz++) {
				for (int by = py - 10; by <= py + 80; by++) {
					BlockPos b = new BlockPos(mid.getX() + dx, by, mid.getZ() + dz);
					for (int[] s : SPOTS) {
						if (Math.abs(reading(chest(b, s), pos) - dist) <= TOL) {
							out.add(b);
							break;
						}
					}
				}
			}
		}
		return out.isEmpty() ? null : out;
	}

	/** A chest was opened ("You found ... with your Metal Detector!"): the treasure moves, the base stays. */
	public static void onChat(String t) {
		if (!FOUND.matcher(t).find() || !here()) return;
		foundCount++;
		if (GlassConfig.get().metalDetector && startedAt > 0) {
			long s = (System.currentTimeMillis() - startedAt) / 1000;
			Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal("[SkyGlass] Treasure in " + s + " s - " + foundCount + " this visit."));
		}
		startedAt = 0;
		clearSpots();
	}

	// -------------------------------------------------------------------------------------------- each tick ---

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !on()) {
			BlockGlow.clear("detector");
			return;
		}
		if (mc.level != level) reset(mc.level);
		if (ticks++ % 10 != 0 || !here()) {
			if (!here()) {
				endWay();
				BlockGlow.clear("detector");
			}
			return;
		}
		GlassConfig cfg = GlassConfig.get();
		boolean holding = DETECTOR.equals(dev.skyglass.data.SbKey.idOf(mc.player.getMainHandItem()));
		if (holding && base == null) findBase(mc, false); // placed already before the first reading
		// a real chest at one of the spots: that is it
		if (found == null && chests.size() > 1) {
			for (BlockPos c : chests) {
				if (mc.level.isLoaded(c) && mc.level.getBlockState(c).is(Blocks.CHEST)) {
					chests = new HashSet<>(Set.of(c));
					settle(mc);
					break;
				}
			}
		}
		// all four tools: the detector has nothing more to give
		if (cfg.metalDetectorAllTools) {
			boolean all = TOOLS.stream().allMatch(id -> dev.skyglass.planner.Stock.inInventory(id) > 0);
			if (all && !allTools && holding) Titles.show("ALL TOOLS", "you carry all four Divan tools", 0x55FF55);
			allTools = all;
		}
		BlockPos mark = found != null ? found : shownGuess();
		if (mark == null) BlockGlow.clear("detector");
		else BlockGlow.show("detector", java.util.Map.of(mark, found != null ? CYAN : GOLD)); // 6.0: a glowing contour, no box
		way(mc, cfg);
	}

	/** The way to the chest, once it is certain; a way you set yourself is left alone. */
	private static void way(Minecraft mc, GlassConfig cfg) {
		Navigator.Target cur = Navigator.target();
		if (way != null && cur != way) way = null; // ended or replaced by you
		if (found == null || !cfg.metalDetectorPath || !on() || dev.skyglass.world.Soft.sightOnly()) {
			endWay();
			return;
		}
		if (cur != null && cur != way) return;
		Vec3 to = Vec3.atCenterOf(found);
		if (way != null && way.pos().distanceToSqr(to) < 1) return;
		way = new Navigator.Target("Treasure", to, CYAN, 2.5, true);
		Navigator.plain(way); // marked already by the box and the beam
		Navigator.follow(way);
	}

	private static void endWay() {
		if (way != null && Navigator.target() == way) Navigator.stop();
		way = null;
	}

	/** The detector's beeping (a harp note), while you hold it in the Mines of Divan - when chosen. */
	public static boolean mutes(String sound) {
		if (!GlassConfig.get().metalDetectorMute || !"block.note_block.harp".equals(sound)) return false;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && DETECTOR.equals(dev.skyglass.data.SbKey.idOf(mc.player.getMainHandItem())) && here();
	}

	// ---------------------------------------------------------------------------------------------- drawing ---

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != level) { // another island or lobby: the spots were the old one's
			reset(mc.level);
			return;
		}
		if (!on() || mc.player == null || chests.isEmpty() || !here()) return;
		Vec3 me = mc.player.position();
		if (found != null) {
			draw(found, me, CYAN, true);
			return;
		}
		// only the best spot, never all that are left (fix 20.12.2026); with too many left it is a guess not worth a box
		if (shownGuess() != null) draw(best, me, GOLD, false);
	}

	private static BlockPos shownGuess() {
		return !GlassConfig.get().metalDetectorPossible || chests.size() > 12 || best == null || !chests.contains(best) ? null : best;
	}

	private static void draw(BlockPos c, Vec3 me, int rgb, boolean sure) {
		float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 300.0);
		AABB box = new AABB(c).inflate(0.02);
		int fill = ((sure ? 0x30 + (int) (0x28 * pulse) : 0x30) << 24) | rgb;
		// a chest that is there glows by itself (BlockGlow); only a spot without a block still needs a box
		var level = Minecraft.getInstance().level;
		if (level != null && level.getBlockState(c).isAir()) Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xF0000000 | rgb, sure ? 3.2f : 2.2f, fill)).setAlwaysOnTop();
		Vec3 top = new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5);
		Gizmos.line(top, top.add(0, sure ? 60 : 25, 0), (sure ? 0xF0000000 : 0x90000000) | rgb, sure ? 4f : 2f).setAlwaysOnTop();
		int d = (int) Math.round(Math.sqrt(top.distanceToSqr(me)));
		Gizmos.billboardText((sure ? "TREASURE · " : "? ") + d + "m", top.add(0, 1.2, 0),
				TextGizmo.Style.forColorAndCentered(0xFF000000 | rgb).withScale(sure ? 0.7f : 0.5f)).setAlwaysOnTop();
	}

	/** For the tests: the spots left as they are. */
	static Collection<BlockPos> spots() {
		return chests;
	}
}
