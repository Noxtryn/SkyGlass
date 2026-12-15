package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.Areas;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Sight;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import static dev.skyglass.mining.CommissionGuide.*;

/** The commission guide: what to dig or fight next, and finding it in the world (4.28: out of {@link CommissionGuide}). */
final class CommissionSearch {
	private CommissionSearch() {
	}

	// ------------------------------------------------------------------------ mob commissions (2.5) --

	/** The mob the path leads to; when it dies the next one is chosen. */
	static Entity prey;
	/**
	 * (2.6) A mob of the commission was killed (its progress went up, or the mob the path led to died near you): no path until the
	 * Commissions menu opens again (Royal Pigeon) or another commission is followed. The progress it had when it was taken up.
	 */
	static boolean hunted;
	static float mobFrac = -1;

	/** A mob commission's progress went up since it was taken up: the first kill is done. */
	static void watchKills(CommissionHud.Entry e, Task t) {
		if (!MOBS.containsKey(t) || task != t) return;
		if (mobFrac < 0) mobFrac = e.frac();
		else if (e.frac() > mobFrac + 1e-4f) hunted = true;
	}

	/**
	 * A mob commission (Goblin Slayer, Glacite Walker Slayer): the path leads to the nearest mob it counts and follows it as it walks;
	 * once it is killed (or gone) to the next one. With none in sight, into the commission's area along the island's paths. Straight to
	 * a mob only while the soft cheats are unlocked (like Trevor's animal, 2.0) - locked, the path leads into the area.
	 */
	static void mobAim(Minecraft mc, String label, String[] mobs) {
		// 2.6 (asked for): once the first mob is killed you are at the mobs - no path until the Commissions menu opens again (Royal Pigeon)
		if (prey != null && prey.distanceToSqr(mc.player) < 16 * 16 && (!prey.isAlive() || dev.skyglass.world.EspLive.gone(prey))) hunted = true;
		if (hunted) {
			prey = null;
			release();
			return;
		}
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || dev.skyglass.world.EspLive.gone(prey) || prey.distanceToSqr(mc.player) > 96 * 96)) prey = null;
		if (prey == null && dev.skyglass.world.Soft.on() && ticks % 5 == 0) prey = nearestMob(mc, mobs);
		if (prey == null) {
			if (task.area() != null && !inArea(task, mc)) toArea(label);
			else release();
			return;
		}
		stopAreaRoute();
		go(label, prey.position(), task.color(), 3);
		Navigator.plain(mine); // the mob glows already (CommissionMobs): no box around it
	}

	/** The nearest living mob whose tag (with health: not an NPC) names one of {@code mobs}, within 64 blocks; null for none. */
	static Entity nearestMob(Minecraft mc, String[] mobs) {
		Entity best = null;
		double bd = Double.MAX_VALUE;
		Vec3 me = mc.player.position();
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(64), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(e);
			if (tag.indexOf('❤') < 0) continue;
			boolean hit = false;
			for (String m : mobs) if (tag.contains(m)) {
				hit = true;
				break;
			}
			if (!hit) continue;
			Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
			if (body == null || !body.isAlive() || dev.skyglass.world.EspLive.gone(body)) continue;
			double d = cost(me, body.blockPosition());
			if (d < bd) {
				bd = d;
				best = body;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------------ Dwarven Mines: the best vein (2.1, path 2.5) --

	static final Predicate<BlockState> MITHRIL_P = CommissionGuide::mithril;
	static final OreScan MITHRIL_SCAN = new OreScan();
	/** The block of the best vein the line leads to, what that vein is worth, and the scan pass it was chosen in. */
	static BlockPos lineTo;
	static double lineValue;
	static int linePass = -1;

	/**
	 * How much a block counts for a vein: Titanium most (that is what a Titanium commission wants), then the Mithril that breaks fast -
	 * grey wool and cyan terracotta - then prismarine, and light blue wool (the hardest) least.
	 */
	static double weight(BlockState s) {
		if (s.is(Blocks.POLISHED_DIORITE)) return 20;
		if (s.is(Blocks.WOOL.gray()) || s.is(Blocks.DYED_TERRACOTTA.cyan())) return 3;
		if (s.is(Blocks.PRISMARINE) || s.is(Blocks.PRISMARINE_BRICKS) || s.is(Blocks.DARK_PRISMARINE)) return 1.2;
		if (s.is(Blocks.WOOL.lightBlue())) return 0.6;
		return 0;
	}

	/**
	 * The Dwarven Mines: the path (2.5: a real one again, through the air) to the best vein in the commission's area. Mithril: the vein with the most fast blocks (grey wool) near you. Titanium: where Titanium is; without any loaded,
	 * the best fast Mithril. Only blocks of the area count (mining/DwarvenAreas), so the path never leads out of it. At the vein the path goes
	 * away until it is mined out; then the next best one.
	 */
	static void dwarvenAim(Minecraft mc, String label) {
		ClientLevel level = mc.level;
		if (arrived) {
			if (anchorBlock(mc) != null || anchor != null && weight(level.getBlockState(anchor)) > 0) {
				release();
				return; // still mining this vein: no path
			}
			arrived = false;
			anchor = null;
			lineTo = null;
		}
		boolean titan = task.what().equals("Titanium");
		List<BlockPos> own = SCAN.current();
		boolean useMithril = titan && own.isEmpty() && SCAN.passes > 0;
		List<BlockPos> pool = useMithril ? MITHRIL_SCAN.current() : own;
		int pass = useMithril ? -1000 - MITHRIL_SCAN.passes : SCAN.passes;
		boolean gone = lineTo != null && weight(level.getBlockState(lineTo)) <= 0;
		if (lineTo == null || gone || pass != linePass) {
			linePass = pass;
			BlockPos[] best = new BlockPos[1];
			double v = bestVein(mc, pool, best);
			// a new best only replaces the old one when it is clearly better (no flicker between two veins)
			if (best[0] != null && (lineTo == null || gone || v > lineValue * 1.4 || lineTo.distSqr(best[0]) < 9)) {
				lineTo = best[0];
				lineValue = v;
			} else if (best[0] == null) {
				lineTo = null;
				lineValue = 0;
			}
		}
		if (lineTo == null) { // nothing of the area loaded yet: into the area along the island's paths, else rest
			if (task.area() != null && !inArea(task, mc)) toArea(label);
			else release();
			return;
		}
		Vec3 me = mc.player.position();
		if (me.distanceTo(Vec3.atCenterOf(lineTo)) <= 6.5 && (weightAimed(mc)
				|| Sight.sees(Sight.of(level), mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), lineTo))) {
			arrived = true;
			anchor = lineTo;
			release();
			return;
		}
		stopAreaRoute(); // the vein is known: straight to it, not along the island's paths
		go(label, new Vec3(lineTo.getX() + 0.5, lineTo.getY(), lineTo.getZ() + 0.5), task.color(), 4.5);
		Navigator.plain(mine); // the vein has its own outline: no box around the block the path ends at
		Navigator.sight(mine, lineTo); // the path ends where the block lies open, not behind a wall
		Navigator.fly(mine); // through the air: Aspect of the End and flying count
	}

	/** The crosshair is on a block that counts for the vein (for Titanium: on its Mithril too). */
	static boolean weightAimed(Minecraft mc) {
		return mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
				&& weight(mc.level.getBlockState(bh.getBlockPos())) > 0;
	}

	/**
	 * The best vein of the found blocks: they are summed up in 4-block cells by {@link #weight}, a cell counts with its neighbours (a
	 * 12-block cube: one vein and what is right beside it), a little less the farther it is. Returns its value; {@code out[0]} the block to
	 * lead to - the best block of that cell, of those the nearest.
	 */
	static double bestVein(Minecraft mc, List<BlockPos> pool, BlockPos[] out) {
		out[0] = null;
		if (pool.isEmpty()) return 0;
		ClientLevel level = mc.level;
		it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap cells = new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
		it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<BlockPos> pick = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
		it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap pickW = new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
		Vec3 me = mc.player.position();
		int n = 0;
		for (BlockPos p : pool) {
			if (++n > 6000) break;
			double w = weight(level.getBlockState(p));
			if (w <= 0) continue;
			long key = BlockPos.asLong(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2);
			cells.addTo(key, w);
			BlockPos bp = pick.get(key);
			double bw = pickW.get(key);
			if (bp == null || w > bw || w == bw && cost(me, p) < cost(me, bp)) {
				pick.put(key, p);
				pickW.put(key, w);
			}
		}
		double best = 0;
		BlockPos at = null;
		for (it.unimi.dsi.fastutil.longs.Long2DoubleMap.Entry e : cells.long2DoubleEntrySet()) {
			long k = e.getLongKey();
			int cx = BlockPos.getX(k), cy = BlockPos.getY(k), cz = BlockPos.getZ(k);
			double sum = 0;
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				sum += cells.get(BlockPos.asLong(cx + dx, cy + dy, cz + dz));
			}
			BlockPos p = pick.get(k);
			double d = Math.sqrt(cost(me, p));
			double v = sum / (1 + d / 40.0); // twice as far is worth it for a vein a good deal bigger
			if (v > best) {
				best = v;
				at = p;
			}
		}
		out[0] = at;
		return best;
	}

	// --------------------------------------------------------------------------------------------- world --

	/**
	 * The vein as one glowing contour (see {@link BlockGlow}): around what you see of the blocks, in the accent colour - or, if chosen, in
	 * the colour of the block itself. Blocks of the material that do not hang together with the vein get the same contour, darker. Blocks
	 * that are closed in by others on all six sides add nothing to a contour and are left out.
	 */
	static void outline(Minecraft mc, List<BlockPos> vein, List<BlockPos> others) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.commHighlight) {
			BlockGlow.clear("commissions");
			return;
		}
		Set<BlockPos> all = new HashSet<>(vein);
		all.addAll(others);
		Map<BlockPos, Integer> want = new HashMap<>();
		int accent = cfg.accent & 0xFFFFFF;
		for (int pass = 0; pass < 2; pass++) {
			for (BlockPos p : pass == 0 ? vein : others) {
				boolean inside = true;
				for (Direction d : Direction.values()) {
					if (!all.contains(p.relative(d))) {
						inside = false;
						break;
					}
				}
				if (inside) continue;
				// gemstones are outlined in their own colour, everything else in the accent colour (or its own, if chosen); all equally bright
				BlockState st = mc.level.getBlockState(p);
				int c = accent;
				int gem = GemColors.ofState(st);
				if (gem >= 0) { // a gemstone: exactly the colour of its glass in the texture pack (the others darker)
					want.put(p, pass == 0 ? gem : dev.skyglass.gui.Glass.lerp(gem, 0x000000, 0.35f));
					continue;
				}
				if (cfg.commGlowBlockColor) {
					int own = st.getMapColor(mc.level, p).col & 0xFFFFFF;
					if (own != 0) c = own;
				}
				want.put(p, dev.skyglass.gui.Glass.lighten(c, 0.25f));
			}
		}
		BlockGlow.show("commissions", want);
	}

	// ------------------------------------------------------------------------------------------- ore search --

	/**
	 * Exposed blocks of one kind (at least one side open to air) in the loaded chunks around you, found a few chunks per tick: a whole pass over
	 * the area, then the results replace the old ones and the next pass starts.
	 */
	static final class OreScan {
		private Predicate<BlockState> want;
		private final ArrayDeque<int[]> queue = new ArrayDeque<>();
		private List<BlockPos> found = List.of();
		private final List<BlockPos> next = new ArrayList<>();
		private boolean scanning;
		private int wait;
		int passes;
		/** Where the last full pass was made (null: none yet). */
		BlockPos centre;
		/** Passes started so far; the one whose area count is known; where that pass was centred. */
		int started;
		private int areaPass = -1;
		private int area;
		private BlockPos areaAt;
		/** The pass now running: its centre, its count so far and how many chunks within AREA_R are still to look at. */
		private int cx, cy, cz, nextArea, areaChunksLeft;

		void reset(Predicate<BlockState> p) {
			if (p == want) return;
			want = p;
			queue.clear();
			next.clear();
			found = List.of();
			scanning = false;
			passes = 0;
			centre = null;
			wait = 0;
			areaPass = -1;
			areaAt = null;
		}

		/** Every block of the material (inside ones too) within AREA_R of where the last pass started, or -1 when not known yet. */
		int area() {
			return areaPass < 0 ? -1 : area;
		}

		/** The area count belongs to a pass that started after pass {@code after} and around {@code near} (within 16 blocks). */
		boolean areaFresh(int after, BlockPos near) {
			return areaPass > after && areaAt != null && (near == null || areaAt.distSqr(near) <= 16 * 16);
		}

		void step(Minecraft mc) {
			if (want == null) return;
			if (queue.isEmpty()) {
				if (scanning) { // a pass is complete: its blocks replace the old ones
					found = new ArrayList<>(next);
					next.clear();
					scanning = false;
					passes++;
					centre = new BlockPos(cx, cy, cz);
					wait = 6; // the next pass a moment later
				}
				if (wait > 0) {
					wait--;
					return;
				}
				int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
				cx = mc.player.getBlockX();
				cy = mc.player.getBlockY();
				cz = mc.player.getBlockZ();
				nextArea = 0;
				areaChunksLeft = 0;
				started++;
				int r = Math.min(6, mc.options.getEffectiveRenderDistance());
				int ar = (AREA_R + 15) / 16; // the rings that hold everything within AREA_R
				for (int d = 0; d <= r; d++) { // nearest chunks first
					for (int dx = -d; dx <= d; dx++) {
						for (int dz = -d; dz <= d; dz++) {
							if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
							queue.add(new int[] {pcx + dx, pcz + dz, d <= ar ? 1 : 0});
							if (d <= ar) areaChunksLeft++;
						}
					}
				}
				scanning = true;
			}
			ClientLevel level = mc.level;
			// three chunks a tick: the scan never makes a frame wait; the first pass takes up to 1.5 ms, so that a new commission is found at once
			long t0 = System.nanoTime();
			for (int n = 0; (n < 3 || passes == 0 && System.nanoTime() - t0 < 1_500_000L) && !queue.isEmpty(); n++) {
				int[] c = queue.poll();
				ChunkAccess ch = level.getChunk(c[0], c[1], ChunkStatus.FULL, false);
				if (ch != null) scanChunk(level, ch, c[0], c[1], c[2] == 1);
				if (c[2] == 1 && --areaChunksLeft == 0) { // everything within AREA_R seen: the count is known
					area = nextArea;
					areaPass = started;
					areaAt = new BlockPos(cx, cy, cz);
				}
			}
		}

		private void scanChunk(ClientLevel level, ChunkAccess ch, int chx, int chz, boolean areaChunk) {
			LevelChunkSection[] secs = ch.getSections();
			int r2 = AREA_R * AREA_R;
			for (int si = 0; si < secs.length; si++) {
				int y0 = (level.getMinSectionY() + si) << 4;
				if (y0 + 16 < cy - 28 || y0 > cy + 28) continue;
				LevelChunkSection sec = secs[si];
				if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(want)) continue;
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						for (int x = 0; x < 16; x++) {
							if (!want.test(sec.getBlockState(x, y, z))) continue;
							BlockPos p = new BlockPos((chx << 4) + x, y0 + y, (chz << 4) + z);
							if (!mineable(p)) continue;
							if (areaChunk) { // every block counts for the area, the ones inside a vein too
								int dx = p.getX() - cx, dy = p.getY() - cy, dz = p.getZ() - cz;
								if (dx * dx + dy * dy + dz * dz <= r2) nextArea++;
							}
							if (next.size() < 6000 && exposed(level, p)) next.add(p);
						}
					}
				}
			}
		}

		/** Before the first pass is through, what it found so far. */
		List<BlockPos> current() {
			return passes == 0 ? next : found;
		}

		private static boolean exposed(ClientLevel level, BlockPos p) {
			for (Direction d : Direction.values()) if (level.getBlockState(p.relative(d)).isAir()) return true;
			return false;
		}

		/** The nearest found block that still is what we look for. */
		private BlockPos nearCache;
		private long nearAt;

		BlockPos nearest(Vec3 me, ClientLevel level) {
			// asked for every tick; going through all found blocks five times a second is enough, unless the last answer was mined
			long now = System.currentTimeMillis();
			if (nearCache != null && now - nearAt < 200 && want != null && want.test(level.getBlockState(nearCache))) return nearCache;
			nearAt = now;
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos p : current()) {
				double d = cost(me, p);
				if (d < bd && want.test(level.getBlockState(p))) {
					bd = d;
					best = p;
				}
			}
			nearCache = best;
			return best;
		}
	}
}
