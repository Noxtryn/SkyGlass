package dev.skyglass.events;

import static dev.skyglass.events.DianaCard.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Titles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static dev.skyglass.events.Diana.*;

/** Diana: where the next burrow lies - from the spade, and from the arrow (4.28: out of {@link Diana}). */
public final class DianaSolver {
	private DianaSolver() {
	}

	// ------------------------------------------------------------------------------------------------ the spade: one use, one block

	/** The spade's particles come every tenth of a second; one much later belongs to another use. */
	static final long USE_MS = 1500, TRAIL_MS = 4500, POINT_GAP_MS = 300, GUESS_KEEP_MS = 900_000;
	static long trailAt, lastPointAt, lastUseAt;
	static final List<double[]> TRAIL = new ArrayList<>();
	record SpadeUse(long at, Vec3 eye, double[] look) {
	}
	static final java.util.ArrayDeque<SpadeUse> USES = new java.util.ArrayDeque<>();
	static SpadeCurve curve;
	record BurrowClick(BlockPos pos, long at) {
	}
	static final java.util.ArrayDeque<BurrowClick> BURROW_CLICKS = new java.util.ArrayDeque<>();

	/** A block the spade pointed at: the top centre of it, whether the trail fitted it exactly, and when. */
	static final class Guess {
		Vec3 pos;
		boolean exact;
		boolean exactTrail;
		long at;
		/** Since when you stand on it (0: you do not). */
		long nearSince;
		/** From an arrow: the other blocks on its line, farther along. */
		final List<Vec3> more = new ArrayList<>(0);
		/** Found while no chain was open: it is a start burrow. */
		boolean start;
		/** An arrow pointed at it: the next burrow of an open chain. */
		boolean arrow;
		/** Which burrow of its chain it is ("2/4"; 0: not known), and the block of the burrow whose arrow pointed here. */
		int step, of;
		long from;

		/** Whether one of the other blocks on the arrow's line is within {@code r} blocks of a place. */
		boolean has(Vec3 p, double r) {
			for (Vec3 m : more) if (m.distanceToSqr(p) < r * r) return true;
			return false;
		}
	}

	/**
	 * Every block the spade pointed at and that is not dug yet (3.2, asked for: several chains at once - start a few burrows and each
	 * use of the spade adds the burrow it points at). All are marked; the way leads to the nearest.
	 */
	static final List<Guess> GUESSES = new ArrayList<>();

	/** At most ten guesses are kept (asked for): before an eleventh comes, the oldest one that is not being worked out goes. */
	static void roomForGuess() {
		while (GUESSES.size() >= DianaPick.MAX_MARKERS) {
			Guess oldest = null;
			for (Guess g : GUESSES) if (g != current && (oldest == null || g.at < oldest.at)) oldest = g;
			if (oldest == null) return;
			GUESSES.remove(oldest);
		}
	}
	/** The guess of the spade use that is running: it moves while more particles come in. */
	static Guess current;
	static boolean guessSaid;
	static Object level;
	static final DianaHubTerrain HUB_TERRAIN = new DianaHubTerrain();
	static int terrainCursor, terrainColumn, terrainX, terrainZ;
	static boolean terrainScanning;
	static final int TERRAIN_RADIUS = 8;

	static void spadeUsed(Minecraft mc) {
		syncGuessLevel(mc);
		long now = System.currentTimeMillis();
		// UseBlock and UseItem can both fire for one click; a single queue entry is enough.
		if (now - lastUseAt < 25) return;
		lastUseAt = now;
		DianaScan.recordUse(mc);
		played(now);
		USES.addLast(new SpadeUse(now, mc.player.getEyePosition(), SpadeCurve.look(mc.player.getYRot(), mc.player.getXRot())));
		while (USES.size() > 12) USES.pollFirst();
	}

	static void syncGuessLevel(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			HUB_TERRAIN.clear();
			terrainCursor = terrainColumn = 0;
			terrainScanning = false;
			clearGuess();
			CHAINS.clear(); // another Hub: the burrows of the old one are gone, and so are its chains
		}
	}

	/** Which burrow of its chain a block is, as (step << 8 | of) - and the same of the burrows you closed: their arrows lead to the next. */
	private static final Map<Long, Integer> STEPS = new HashMap<>(), CLOSED = new HashMap<>();

	static void stepOf(long block, int step, int of) {
		if (of <= 0 || step <= 0 || step > of) return;
		if (STEPS.size() > 64) STEPS.clear();
		STEPS.put(block, step << 8 | of);
	}

	/** (step << 8 | of) of a block, 0 when it is not known. */
	static int stepOf(long block) {
		return STEPS.getOrDefault(block, 0);
	}

	/** The next burrow after the one on {@code closed}, as (step << 8 | of), or 0. */
	private static int stepAfter(long closed, long now) {
		Integer c = CLOSED.get(closed);
		if (c == null && now - chainAt < 3000 && chainNow > 0) c = chainNow << 8 | chainMax; // which block you clicked was not clear
		return c == null || c >> 8 >= (c & 255) ? 0 : c + (1 << 8);
	}

	static void clearGuess() {
		TRAIL.clear();
		USES.clear();
		lastUseAt = 0;
		GUESSES.clear();
		MARKS.clear();
		ARROW.clear();
		ARROWS.clear();
		STEPS.clear();
		CLOSED.clear();
		SPARKS.clear();
		curve = null;
		current = null;
		BURROW_CLICKS.clear();
		arrived = null;
		picked = 0;
		burrowTarget = null;
	}

	static BlockPos recentClick(Minecraft mc, int kind) {
		long now = System.currentTimeMillis();
		while (!BURROW_CLICKS.isEmpty() && now - BURROW_CLICKS.peekFirst().at() > DianaLines.CLICK_MS) BURROW_CLICKS.removeFirst();
		BlockPos best = null;
		int confidence = -1;
		for (BurrowClick click : BURROW_CLICKS) {
			if (mc.player.position().distanceToSqr(topOf(click.pos())) > 12 * 12) continue;
			boolean smoked = DianaScan.recentlyDug(click.pos());
			if (smoked && kind != 1) continue;
			int score = smoked ? 3 : DianaScan.clickConfidence(click.pos(), kind);
			// Prefer a known match. With no particle evidence, use the most recent click.
			if (score > confidence || score == confidence && score == 0) {
				best = click.pos();
				confidence = score;
			}
		}
		return best;
	}

	/**
	 * The guess a click on a burrow belongs to: the one you stand at - or, when none is that near, an arrow's guess that has another
	 * block of its line here (the arrow's burrow was this one, not the block marked first). It is taken out of the list.
	 */
	static Guess takeGuess(Vec3 me, BlockPos click) {
		Vec3 place = click == null ? me : topOf(click);
		Guess near = null;
		double bd = click == null ? 6 * 6 : 1.5 * 1.5;
		for (Guess g : GUESSES) {
			double d = g.pos.distanceToSqr(place);
			if (d < bd) {
				bd = d;
				near = g;
			}
		}
		if (near == null) for (Guess g : GUESSES) if (g.has(place, click == null ? 5 : 1.5)) near = g;
		if (near != null) {
			GUESSES.remove(near);
			if (near == current) current = null;
		}
		return near;
	}

	/** A burrow was dug, the {@code step}th of {@code of} (0: not said): the guess you stand at was for it (the others stay - they are other chains). */
	static void burrowDug(int step, int of) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			syncGuessLevel(mc);
			BlockPos click = recentClick(mc, 1);
			DianaScan.dug(click, mc.player.position());
			takeGuess(mc.player.position(), click);
			if (click != null) {
				BURROW_CLICKS.removeIf(candidate -> candidate.pos().equals(click));
				SPARKS.burst(topOf(click), step > 0 && step >= of ? DianaScan.TREASURE : DianaScan.START, System.currentTimeMillis());
				if (of > 0) {
					long block = click.asLong();
					STEPS.remove(block);
					if (CLOSED.size() > 64) CLOSED.clear();
					CLOSED.put(block, step << 8 | of);
					if (step < of) for (Guess g : GUESSES) if (g.arrow && g.from == block) { // its arrow came before the line
						g.step = step + 1;
						g.of = of;
					}
				}
			}
		}
		burrowTarget = null;
		picked = 0;
	}

	/**
	 * A mob or a treasure came out of the burrow you clicked: the burrow is still there - it has to be clicked again to close it (after
	 * a treasure too: in the recording of 1.12.2026 its particles went on, as a plain burrow's, until the second click). The guess you
	 * stand at becomes that burrow, marked "Close" in its own colour.
	 */
	static void opened(boolean mob) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		syncGuessLevel(mc);
		Vec3 me = mc.player.position();
		BlockPos click = recentClick(mc, mob ? 2 : 3);
		Guess near = takeGuess(me, click);
		DianaScan.closing(click, near == null ? null : blockUnder(near.pos), me, mob);
		picked = 0;
	}

	static BlockPos blockUnder(Vec3 top) {
		return BlockPos.containing(top.x, top.y - 0.5, top.z);
	}

	static Vec3 topOf(BlockPos pos) {
		return new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
	}

	/** Learn loaded Hub grass gradually, including grass beneath overhangs. Never force-load chunks. */
	static void cacheHubTerrain(Minecraft mc) {
		syncGuessLevel(mc);
		if (mc.level == null || mc.player == null || !GlassConfig.get().diana || !inHub()) return;
		if (terrainScanning && mc.level.getChunkSource().getChunk(terrainX, terrainZ, false) == null) terrainScanning = false;
		if (!terrainScanning) {
			int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
			int width = TERRAIN_RADIUS * 2 + 1, total = width * width;
			for (int i = 0; i < total; i++) {
				int index = terrainCursor++ % total;
				if (terrainCursor >= total) terrainCursor = 0;
				int x = cx + index % width - TERRAIN_RADIUS, z = cz + index / width - TERRAIN_RADIUS;
				if (!DianaHubTerrain.islandChunk(x,z) || HUB_TERRAIN.scanned(DianaHubTerrain.chunkKey(x,z))
						|| mc.level.getChunkSource().getChunk(x,z,false) == null) continue;
				terrainX = x; terrainZ = z; terrainColumn = 0; terrainScanning = true; break;
			}
		}
		if (!terrainScanning) return;
		// Amortize the complete vertical scan over eight ticks (32 columns each).
		int end = Math.min(256, terrainColumn + 32);
		for (; terrainColumn < end; terrainColumn++) {
			int x = terrainX * 16 + terrainColumn % 16, z = terrainZ * 16 + terrainColumn / 16;
			int high = Math.min(DianaHubTerrain.MAX_Y, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z) - 1);
			for (int y = Math.max(DianaHubTerrain.MIN_Y, mc.level.getMinY()); y <= high; y++) {
				if (!DianaHubTerrain.inside(x,y,z)) continue;
				BlockPos pos = new BlockPos(x,y,z);
				if (mc.level.getBlockState(pos).is(Blocks.GRASS_BLOCK)) diggable(pos, false);
			}
		}
		if (terrainColumn == 256) {
			HUB_TERRAIN.scannedChunk(DianaHubTerrain.chunkKey(terrainX,terrainZ));
			terrainScanning = false;
			picked = 0;
		}
	}

	/** The solver and ESP share the same island constraint, including unloaded chunks. */
	static boolean canHold(int x, int y, int z) {
		return diggable(new BlockPos(x,y,z), true);
	}

	/** Validate actual loaded grass. Unknown terrain inside the measured footprint may be estimated. */
	static boolean diggable(BlockPos pos, boolean allowUnloaded) {
		var world = Minecraft.getInstance().level;
		if (world == null || !DianaHubTerrain.inside(pos.getX(),pos.getY(),pos.getZ())
				|| pos.getY() < world.getMinY() || pos.getY() >= world.getMaxY()) return false;
		syncGuessLevel(Minecraft.getInstance());
		if (!world.isLoaded(pos)) return allowUnloaded && HUB_TERRAIN.allowsUnloaded(pos.getX(),pos.getY(),pos.getZ(),pos.asLong());
		boolean valid = grassWithRoom(world, pos);
		HUB_TERRAIN.observe(pos.asLong(), valid, valid && world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) == pos.getY() + 1);
		return valid;
	}

	/**
	 * Whether a burrow whose own particles came can be on this block: grass with room above, wherever it lies (11.12.2026: after
	 * Hypixel's Hub update burrows came in the new fairy forest, past the island SkyGlass knew, and were not shown - the particles
	 * are proof enough; the island's outline is for the guesses).
	 */
	static boolean seenBlock(BlockPos pos) {
		var world = Minecraft.getInstance().level;
		if (world == null || pos.getY() < world.getMinY() || pos.getY() >= world.getMaxY()) return false;
		return !world.isLoaded(pos) || grassWithRoom(world, pos);
	}

	private static boolean grassWithRoom(net.minecraft.client.multiplayer.ClientLevel world, BlockPos pos) {
		BlockPos above = pos.above();
		var state = world.getBlockState(above);
		return world.getBlockState(pos).is(Blocks.GRASS_BLOCK) && state.getFluidState().isEmpty() && state.getCollisionShape(world, above).isEmpty();
	}

	/**
	 * Whether a guess can stand: on the island's grass, as far as it is known. A trail that fits a block exactly needs no outline (23.12.2026):
	 * it names the block as surely as the burrow's own particles do, also where Hypixel built something new.
	 */
	static boolean validGuess(Vec3 top, boolean exactTrail) {
		BlockPos pos = blockUnder(top);
		return !DianaScan.recentlyDug(pos) && (diggable(pos, true) || exactTrail && seenBlock(pos));
	}

	static boolean visibleGuess(Guess guess) {
		return validGuess(guess.pos, guess.exactTrail);
	}

	/**
	 * The spade's trail (D2b): dripping lava, two per packet at speed -0.5, one every tenth of a second, on a curve that ends on the
	 * burrow ({@link SpadeCurve}). From the fourth particle on the block is worked out - and set right if a later particle says so.
	 */
	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (dev.skyglass.util.Pk.particle(packet).getType() == ParticleTypes.DUST) {
			arrowParticle(packet);
			return;
		}
		if (dev.skyglass.util.Pk.particle(packet).getType() != ParticleTypes.DRIPPING_LAVA || dev.skyglass.util.Pk.count(packet) != 2 || dev.skyglass.util.Pk.speed(packet) != -0.5f) return;
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || !cfg.diana || !cfg.dianaGuess || !inHub()) return;
		syncGuessLevel(mc);
		long now = System.currentTimeMillis();
		double[] p = {dev.skyglass.util.Pk.x(packet), dev.skyglass.util.Pk.y(packet), dev.skyglass.util.Pk.z(packet)};
		double[] last = TRAIL.isEmpty() ? null : TRAIL.get(TRAIL.size() - 1);
		double stepSquared = last == null ? Double.POSITIVE_INFINITY : new Vec3(p[0], p[1], p[2]).distanceToSqr(last[0], last[1], last[2]);
		boolean continuous = now - trailAt <= TRAIL_MS && now - lastPointAt <= POINT_GAP_MS && stepSquared <= 3 * 3;
		if (continuous && stepSquared == 0) return;
		if (!continuous) {
			if (!startTrail(p, now)) return;
		}
		TRAIL.add(p);
		lastPointAt = now;
		if (TRAIL.size() < 3 || current != null && current.exact && TRAIL.size() > 12) return;
		SpadeCurve.Result r = curve.solve(TRAIL, DianaSolver::canHold);
		if (r == null || r.error() > 0.05 || !r.exact() && TRAIL.size() < 4) return;
		Vec3 at = new Vec3(r.x() + 0.5, r.y() + 1, r.z() + 0.5);
		boolean exactTrail = r.exact() && TRAIL.size() >= 6;
		if (!validGuess(at, exactTrail) || DianaScan.seenNear(at, DianaPick.SAME_SPOT)) return; // its burrow shows itself already
		if (current == null) { // this use's guess: the one already standing there (or an arrow's whose line holds this block), or a new one
			for (Guess g : GUESSES) if (g.pos.distanceToSqr(at) < 2 * 2 || g.has(at, 2)) current = g;
			if (current == null) {
				roomForGuess();
				GUESSES.add(current = new Guess());
				current.start = openChains(now) == 0; // no chain open: what the spade finds is a start burrow
			}
		}
		current.pos = at;
		current.exact = r.exact();
		current.exactTrail = exactTrail;
		current.at = now;
		current.nearSince = 0;
		picked = 0;
		if (current.exact) current.more.clear(); // the spade names the block: the arrow's other blocks are off
		if (!guessSaid && (current.exact || TRAIL.size() >= 6)) { // said once per use, when it is sure (or as sure as it gets)
			guessSaid = true;
			picked = 0;
			DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f); // the spade found its burrow
			// no title for it (asked for: too much on the screen) - the tone, the box and the way say it
		}
	}

	/** Match a trail to its first particle, so clicks with no reply never reset a trail already in flight. */
	static boolean startTrail(double[] first, long now) {
		while (!USES.isEmpty() && now - USES.peekFirst().at() > USE_MS) USES.pollFirst();
		SpadeUse match = null;
		double[] look = null;
		double best = 0.35;
		Vec3 start = new Vec3(first[0], first[1], first[2]);
		for (SpadeUse use : USES) {
			Vec3 offset = start.subtract(use.eye());
			double distance = offset.length();
			if (distance < 0.5 || distance > 1.5) continue;
			double[] aim = use.look();
			double agreement = (offset.x * aim[0] + offset.y * aim[1] + offset.z * aim[2]) / distance;
			double score = Math.abs(distance - 1) + 0.25 * (1 - agreement);
			if (score <= best) {
				match = use;
				best = score;
				look = Math.abs(distance - 1) < 0.03 ? new double[] {offset.x / distance, offset.y / distance, offset.z / distance} : aim;
			}
		}
		if (match == null) return false;
		while (USES.peekFirst() != match) USES.removeFirst();
		USES.removeFirst();
		TRAIL.clear();
		trailAt = now;
		curve = new SpadeCurve(first, look);
		current = null;
		guessSaid = false;
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the arrow: no spade needed

	static final List<double[]> ARROW = new ArrayList<>();
	/** The arrows that are worked out (the block they stand above -> when): an arrow is drawn many times, and several at once. */
	static final Map<Long, Long> ARROWS = new HashMap<>();
	static long arrowAt, arrowKey;
	static int arrowMin;
	static boolean arrowSkip;

	/**
	 * The arrow above a burrow you closed (asked for: the next burrow at once, without using the spade again): its dust comes several
	 * times a second, all of one arrow in the same moment - the first particle one block above the burrow, the first twelve the shaft.
	 * Each arrow is worked out once ({@link DianaArrow}), also when several chains have theirs up at the same time; the block it points
	 * at is marked like one the spade found.
	 */
	static void arrowParticle(ClientboundLevelParticlesPacket packet) {
		if (dev.skyglass.util.Pk.count(packet) != 0 || dev.skyglass.util.Pk.speed(packet) != 1f) return;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana || !cfg.dianaGuess) return;
		syncGuessLevel(Minecraft.getInstance());
		long now = System.currentTimeMillis();
		double x = dev.skyglass.util.Pk.x(packet), y = dev.skyglass.util.Pk.y(packet), z = dev.skyglass.util.Pk.z(packet);
		if (DianaArrow.origin(x, y, z)) { // every arrow begins here
			ARROW.clear();
			arrowAt = now;
			arrowMin = DianaArrow.minBlocks(dev.skyglass.util.Pk.xDist(packet), dev.skyglass.util.Pk.yDist(packet));
			arrowKey = net.minecraft.core.BlockPos.asLong((int) Math.floor(x), (int) Math.round(y), (int) Math.floor(z));
			Long done = ARROWS.get(arrowKey);
			arrowSkip = done != null && now - done < 600_000;
		} else if (ARROW.isEmpty() || ARROW.size() >= DianaArrow.SHAFT || now - arrowAt > 100) return;
		if (arrowSkip) return;
		ARROW.add(new double[] {x, y, z});
		if (ARROW.size() < DianaArrow.SHAFT) return;
		if (!DianaArrow.shaft(ARROW) || !inHub()) return; // other dust
		if (ARROWS.size() > 64) ARROWS.clear();
		ARROWS.put(arrowKey, now);
		List<DianaArrow.Result> on = DianaArrow.solve(ARROW, arrowMin, DianaSolver::canHold);
		if (on.isEmpty()) return;
		// of the blocks on its line: the one that is marked already (the spade found it, or its own particles show it) - else the nearest
		Vec3 at = null;
		Guess guess = null;
		List<Vec3> all = new ArrayList<>(Math.min(8, on.size()));
		for (int i = 0; i < on.size() && i < 8; i++) all.add(new Vec3(on.get(i).x() + 0.5, on.get(i).y() + 1, on.get(i).z() + 0.5));
		long closed = BlockPos.asLong((int) Math.floor(ARROW.get(0)[0]), (int) Math.round(ARROW.get(0)[1]) - 2, (int) Math.floor(ARROW.get(0)[2]));
		int step = stepAfter(closed, now);
		for (Vec3 c : all) {
			long known = DianaScan.near(c, 2);
			if (known != DianaScan.NONE) { // the burrow itself is known: nothing to guess
				if (step != 0) stepOf(known, step >> 8, step & 255);
				return;
			}
			for (Guess o : GUESSES) if (guess == null && o.pos.distanceToSqr(c) < 2 * 2) {
				guess = o;
				at = o.exact ? o.pos : c;
			}
		}
		if (guess == null) {
			roomForGuess();
			GUESSES.add(guess = new Guess());
			at = all.get(0);
		}
		boolean known = guess.exact && !guess.arrow && guess.pos == at; // the spade named the block already
		guess.pos = at;
		guess.arrow = true;
		guess.from = closed;
		guess.step = step >> 8;
		guess.of = step & 255;
		guess.start = false;
		guess.at = now;
		guess.nearSince = 0;
		guess.more.clear(); // the other blocks on the arrow's line, farther along: tried when this one turns out to be empty
		if (!known) {
			guess.exact = all.size() == 1;
			for (Vec3 c : all) if (c.distanceToSqr(at) > 1) guess.more.add(c);
		}
		picked = 0;
		DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f);
	}
}
