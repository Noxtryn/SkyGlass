package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Spider's Den's 28 hidden relics (6.12.2026, the owner: "Spider's Den features"; the idea is Skyblocker's relic helper, the code is
 * SkyGlass's own). Their places are the SkyHanni-REPO's (MIT, data/spider_graph.json.gz, nodes tagged SPIDER_RELIC). {@code /sg relics}
 * (or the button on the Spider's Den page) shows a box over every relic you have not found and the way along the Den's paths to the
 * nearest; the board counts what is left. A relic counts as found when you click its head - one found before SkyGlass knew is marked the
 * first time you click it again. Kept in config/skyglass/relics.json ({@code /sg relics reset} for another profile). Off until asked for,
 * nothing drawn outside the Den.
 */
public final class Relics {
	private Relics() {
	}

	private static final int VIOLET = 0xB57BFF;
	private static final String TARGET = "Relic";
	/** A click on a head this close to a relic's place finds it (the REPO's place can be a block off the head). */
	private static final double REACH = 3;
	private static List<Vec3> all;
	private static Set<Long> found = new HashSet<>();
	private static Path file;
	private static boolean guiding;
	/** The relic the way leads to (its packed block), so the way is only worked out again when that changes. */
	private static long guidedTo = Long.MIN_VALUE;
	private static int ticks;

	public static void init() {
		file = GlassConfig.dir().resolve("relics.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(Relics::tick);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) clickedBlock(level, hit.getBlockPos());
			return InteractionResult.PASS;
		});
		AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
			if (level.isClientSide()) clickedBlock(level, pos);
			return InteractionResult.PASS;
		});
		// in case a relic is a head on an armour stand rather than a block
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && entity instanceof ArmorStand) clicked(entity.position().add(0, 1.4, 0));
			return InteractionResult.PASS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && entity instanceof ArmorStand) clicked(entity.position().add(0, 1.4, 0));
			return InteractionResult.PASS;
		});
	}

	private static boolean inDen() {
		try {
			return BoardReader.island() == Island.SPIDER;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Every relic's place, the middle of its block. */
	static List<Vec3> relics() {
		if (all == null) {
			List<Vec3> out = new ArrayList<>();
			for (int[] p : IslandGraph.points(Island.SPIDER, "relic")) out.add(new Vec3(p[0] + 0.5, p[1] + 0.5, p[2] + 0.5));
			all = List.copyOf(out);
		}
		return all;
	}

	private static long key(Vec3 v) {
		return BlockPos.containing(v).asLong();
	}

	private static boolean isFound(Vec3 v) {
		return found.contains(key(v));
	}

	/** How many relics are not found yet. */
	static long left() {
		return relics().stream().filter(r -> !isFound(r)).count();
	}

	/** A block was clicked: a skull there, close to a relic's place, finds that relic. */
	private static void clickedBlock(Level level, BlockPos pos) {
		if (!inDen() || !(level.getBlockState(pos).getBlock() instanceof AbstractSkullBlock)) return;
		clicked(Vec3.atCenterOf(pos));
	}

	/** Something at {@code at} was clicked: the nearest relic within reach is found. */
	private static void clicked(Vec3 at) {
		if (!inDen()) return;
		Vec3 r = nearest(at, REACH);
		if (r != null && found.add(key(r))) save();
	}

	/** The relic nearest to {@code at} within {@code within} blocks, or null. */
	static Vec3 nearest(Vec3 at, double within) {
		Vec3 best = null;
		double bd = within * within;
		for (Vec3 r : relics()) {
			double d = r.distanceToSqr(at);
			if (d <= bd) {
				bd = d;
				best = r;
			}
		}
		return best;
	}

	private static Vec3 nearestUnfound(Vec3 me) {
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (Vec3 r : relics()) {
			if (isFound(r)) continue;
			double d = r.distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = r;
			}
		}
		return best;
	}

	private static void tick(Minecraft mc) {
		if (!guiding || mc.player == null || ticks++ % 20 != 0) return;
		Navigator.Target t = Navigator.target();
		boolean mine = t != null && t.name().equals(TARGET);
		if (!inDen()) {
			if (mine) Navigator.stop();
			guidedTo = Long.MIN_VALUE;
			return;
		}
		Vec3 next = nearestUnfound(mc.player.position());
		if (next == null) {
			if (mine) Navigator.stop();
			guidedTo = Long.MIN_VALUE;
			return;
		}
		// a new way only when the relic changed, or the way was stopped while you are not at the relic yet
		if (key(next) != guidedTo || t == null && next.distanceTo(mc.player.position()) > 6) {
			guidedTo = key(next);
			if (!IslandGraph.goPoint(TARGET, next, VIOLET)) Navigator.go(new Navigator.Target(TARGET, next, VIOLET, 2.0, true));
		}
	}

	/** Whether the guide runs. */
	public static boolean active() {
		return guiding;
	}

	/** /sg relics (and the button): show the relics and lead to the nearest you have not found - the second time, hide both again. */
	public static String toggle() {
		if (!guiding && !inDen()) return "The relics are in the Spider's Den - use this there.";
		guiding = !guiding;
		guidedTo = Long.MIN_VALUE;
		if (!guiding) {
			Navigator.Target t = Navigator.target();
			if (t != null && t.name().equals(TARGET)) Navigator.stop();
			return "Relic guide off.";
		}
		ticks = 0;
		long left = left();
		return left == 0 ? "You found all " + relics().size() + " relics SkyGlass knows."
				: "Leading you to the nearest of " + left + " relics you have not found (of " + relics().size() + "). Click a relic's head to mark it.";
	}

	/** /sg relics reset: forget what was found (another profile). */
	public static String reset() {
		found.clear();
		save();
		guidedTo = Long.MIN_VALUE;
		return "Relics: all marked as not found.";
	}

	/** The board's value while the guide runs: what is left; null otherwise. */
	public static String board() {
		if (!guiding || !inDen()) return null;
		long left = left();
		return left == 0 ? "all found" : left + " left";
	}

	public static void emit() {
		if (!guiding || !inDen()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 me = mc.player.position();
		for (Vec3 r : relics()) {
			double d = r.distanceToSqr(me);
			if (d > 128 * 128) continue; // far ones: the way shows where to go
			boolean f = isFound(r);
			if (f && d > 32 * 32) continue;
			int c = f ? 0x8A94A6 : VIOLET;
			Gizmos.cuboid(new AABB(r.x - 0.35, r.y - 0.35, r.z - 0.35, r.x + 0.35, r.y + 0.35, r.z + 0.35),
					GizmoStyle.strokeAndFill((f ? 0x90000000 : 0xF0000000) | c, 2.4f, (f ? 0x20000000 : 0x50000000) | c)).setAlwaysOnTop();
		}
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Set<Long> s = new Gson().fromJson(r, new TypeToken<Set<Long>>() { }.getType());
			if (s != null) found = new HashSet<>(s);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read relics.json: {}", e.toString());
		}
	}

	private static void save() {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(found, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save relics.json: {}", e.toString());
		}
	}
}
