package dev.skyglass.foraging;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.Navigator;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The fixed spots of Galatea and Torrhus Canyon (1.55.2), from the SkyHanni-REPO's island graphs (MIT, {@code foraging_spots.json}):
 * <ul>
 * <li><b>Protected trees</b> (Tree Protection Order): a red label over each. Cutting one costs a 1,000-coin fine - coat it with a Pot of
 * Honeycomb instead and a critter comes an hour later. Hit a log next to one and a title says so (nothing is blocked).</li>
 * <li><b>Hideouts</b>: where Hideonleaf (Galatea) and Hideonsun (Torrhus) hide. {@code /sg hideonleaf} walks you from one spot to the
 * nearest next one; a spot you came close to counts as checked. The critter itself is shown by the Mob ESP.</li>
 * <li><b>Honeyhives</b>: every hive of Torrhus, so {@code /sg hives} knows the ones you have not looted yet too.</li>
 * </ul>
 * Only shown and routed - you walk, look and cut yourself.
 */
public final class ForagingSpots {
	private ForagingSpots() {
	}

	private static final String ROUTE = "Hideout";
	private static final int RED = 0xFF5555, LEAF = 0x7CE38B, SUN = 0xFFD35C;
	private static final long WARN_GAP = 20_000L;

	private static List<BlockPos> trees = List.of(), hideonleaf = List.of(), hideonsun = List.of(), hives = List.of();
	private static boolean loaded;
	/** The hideout route: on, on which island, and the spots already checked. */
	private static boolean route;
	private static Island routeIsland;
	private static BlockPos routeAt;
	private static final Set<BlockPos> CHECKED = new HashSet<>();
	private static long warnedAt;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ForagingSpots::tick);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player) warn(level.getBlockState(pos), pos);
			return InteractionResult.PASS;
		});
	}

	// ------------------------------------------------------------------------------------------------ the data

	private static void load() {
		if (loaded) return;
		loaded = true;
		try (InputStream in = ForagingSpots.class.getResourceAsStream("/assets/skyglass/data/foraging_spots.json")) {
			if (in == null) return;
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject g = o.getAsJsonObject("galatea"), t = o.getAsJsonObject("torrhus");
			List<BlockPos> all = new ArrayList<>(list(g, "protected"));
			all.addAll(list(t, "protected"));
			trees = List.copyOf(all);
			hideonleaf = list(g, "hideonleaf");
			hideonsun = list(t, "hideonsun");
			hives = list(t, "honeyhive");
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Foraging spots could not be read: {}", e.toString());
		}
	}

	private static List<BlockPos> list(JsonObject island, String key) {
		if (island == null || !island.has(key)) return List.of();
		List<BlockPos> out = new ArrayList<>();
		for (JsonElement e : island.getAsJsonArray(key)) {
			JsonArray a = e.getAsJsonArray();
			out.add(new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
		}
		return List.copyOf(out);
	}

	/** Every Honeyhive of Torrhus Canyon (a walkable spot beside it). */
	static List<BlockPos> hives() {
		load();
		return hives;
	}

	private static boolean here() {
		Island is = BoardReader.island();
		return is == Island.GALATEA || is == Island.TORRHUS;
	}

	private static List<BlockPos> hideouts(Island is) {
		load();
		return is == Island.GALATEA ? hideonleaf : is == Island.TORRHUS ? hideonsun : List.of();
	}

	// ------------------------------------------------------------------------------------------------ protected trees

	/** A log hit next to a protected tree: a title (at most every 20 s); the hit itself goes through. */
	private static void warn(BlockState s, BlockPos pos) {
		if (!GlassConfig.get().protectedTrees || !s.is(BlockTags.LOGS) || !here()) return;
		long now = System.currentTimeMillis();
		if (now - warnedAt < WARN_GAP) return;
		load();
		for (BlockPos t : trees) {
			int dx = pos.getX() - t.getX(), dz = pos.getZ() - t.getZ(), dy = pos.getY() - t.getY();
			if (dx * dx + dz * dz <= 7 * 7 && dy >= -3 && dy <= 25) {
				warnedAt = now;
				Titles.show("PROTECTED TREE", "Cutting it costs 1,000 coins - coat it with a Pot of Honeycomb", RED);
				return;
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the hideout route

	/** {@code /sg hideonleaf}: on or off; what to say back. */
	public static String toggleRoute() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "Not in a world.";
		if (route) {
			stopRoute(true);
			return "Hideout route off.";
		}
		Island is = BoardReader.island();
		List<BlockPos> spots = hideouts(is);
		if (spots.isEmpty()) return "Only on Galatea (Hideonleaf) and in Torrhus Canyon (Hideonsun).";
		route = true;
		routeIsland = is;
		away = 0;
		CHECKED.clear();
		next(mc);
		return (is == Island.GALATEA ? "Hideonleaf" : "Hideonsun") + " route: " + spots.size()
				+ " spots, always the nearest one next." + (dev.skyglass.world.Soft.on() ? " The Mob ESP shows the critter." : "") + " /sg hideonleaf again ends it.";
	}

	/** The same from a key or the settings: a short pop instead of a chat line. */
	public static void togglePop() {
		String msg = toggleRoute();
		dev.skyglass.gui.LuckShow.say(msg.contains(":") ? msg.substring(0, msg.indexOf(':')) : msg.replaceAll("\\.$", ""), LEAF);
	}

	private static void stopRoute(boolean stopNav) {
		route = false;
		routeAt = null;
		CHECKED.clear();
		Navigator.Target t = Navigator.target();
		if (stopNav && t != null && ROUTE.equals(t.name())) Navigator.stop();
	}

	/** The nearest spot not checked yet; all checked: a title and the round starts over. */
	private static void next(Minecraft mc) {
		List<BlockPos> spots = hideouts(routeIsland);
		if (CHECKED.size() >= spots.size()) {
			CHECKED.clear();
			Titles.show("ALL SPOTS CHECKED", spots.size() + " spots - the round starts over", routeIsland == Island.GALATEA ? LEAF : SUN);
		}
		BlockPos me = mc.player.blockPosition(), best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : spots) {
			if (CHECKED.contains(p)) continue;
			double d = p.distSqr(me);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		routeAt = best;
		if (best != null) Navigator.go(new Navigator.Target(ROUTE, Vec3.atBottomCenterOf(best), routeIsland == Island.GALATEA ? LEAF : SUN, 3, true));
	}

	/** Ticks the board has named another island (a short misread while it updates does not end the route). */
	private static int away;

	private static void tick(Minecraft mc) {
		if (!route) return;
		if (mc.player == null || mc.level == null) {
			stopRoute(true);
			return;
		}
		away = BoardReader.island() == routeIsland ? 0 : away + 1;
		if (away > 100) { // five seconds elsewhere: left the island
			stopRoute(true);
			return;
		}
		if (away > 0 || ++ticks % 5 != 0) return;
		Navigator.Target t = Navigator.target();
		if (t == null || !ROUTE.equals(t.name())) { // the way was ended (or another one started): the route too
			stopRoute(false);
			return;
		}
		BlockPos me = mc.player.blockPosition();
		for (BlockPos p : hideouts(routeIsland)) if (p.distSqr(me) <= 5 * 5) CHECKED.add(p); // walking past one counts
		if (routeAt == null || CHECKED.contains(routeAt)) next(mc);
	}

	// ------------------------------------------------------------------------------------------------ drawing (from GalateaInfo.emit)

	static void emit(Minecraft mc, Vec3 me) {
		GlassConfig cfg = GlassConfig.get();
		load();
		if (cfg.protectedTrees) {
			for (BlockPos p : trees) {
				Vec3 at = Vec3.atBottomCenterOf(p).add(0, 3.2, 0);
				if (at.distanceToSqr(me) > 64 * 64) continue;
				Gizmos.billboardText("Protected tree", at, TextGizmo.Style.forColorAndCentered(0xFF000000 | RED).withScale(0.5f)).setAlwaysOnTop();
				Gizmos.billboardText("1,000 coin fine", at.add(0, -0.4, 0), TextGizmo.Style.forColorAndCentered(0xFFC8C8C8).withScale(0.35f)).setAlwaysOnTop();
			}
		}
		if (route) { // the spots of the round still to check
			int c = 0xFF000000 | (routeIsland == Island.GALATEA ? LEAF : SUN);
			for (BlockPos p : hideouts(routeIsland)) {
				if (CHECKED.contains(p)) continue;
				Vec3 at = Vec3.atBottomCenterOf(p).add(0, 0.6, 0);
				if (at.distanceToSqr(me) > 64 * 64) continue;
				Gizmos.point(at, c, 6f).setAlwaysOnTop();
			}
		}
	}
}
