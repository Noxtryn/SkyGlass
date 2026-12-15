package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Endermite nests of The End outlined through walls (15.12.2026, asked for): the Ender Nodes, the blocks Nest Endermites come out of
 * when they are mined. A node is a plain End Stone or Obsidian block - only the purple particles the server sends at its open sides tell it
 * from the others (wiki). So a block counts once such particles came at it at three different moments over half a second, stays while they
 * keep coming, and is gone the moment it is mined ({@link BlockGlow}). An Enderman's own particles are made by the game itself, not sent.
 * It only shows - nothing is mined for you.
 */
public final class EnderNodes {
	private EnderNodes() {
	}

	private static final int END_STONE = 0xE07BFF, OBSIDIAN = 0x9A5CFF;
	private static final long KEEP_MS = 12_000, APART_MS = 100, SPAN_MS = 500;
	private static final int MOMENTS = 3;
	/** So far from a block's side a particle still belongs to it. */
	private static final double NEAR = 0.35;

	/** A block with particles: the first and the last of them, and at how many different moments they came. */
	private static final class Seen {
		long first, last;
		int moments;
	}

	private static final Map<BlockPos, Seen> SEEN = new HashMap<>();
	private static Map<BlockPos, Integer> glowing = Map.of();
	private static ClientLevel level;
	/** In The End with the switch on (worked out twice a second, so a particle packet costs one check elsewhere). */
	private static boolean here;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(EnderNodes::tick);
	}

	private static boolean node(BlockState s) {
		return s.is(Blocks.END_STONE) || s.is(Blocks.OBSIDIAN);
	}

	private static boolean purple(ParticleType<?> t) {
		return t == ParticleTypes.PORTAL || t == ParticleTypes.REVERSE_PORTAL || t == ParticleTypes.WITCH;
	}

	/** How far a point is from a block (0: in it). */
	static double distance(double x, double y, double z, int bx, int by, int bz) {
		double dx = Math.max(0, Math.max(bx - x, x - bx - 1)), dy = Math.max(0, Math.max(by - y, y - by - 1)), dz = Math.max(0, Math.max(bz - z, z - bz - 1));
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Every particle packet (on the game's thread): a purple one marks the End Stone or Obsidian block whose side it is at. */
	public static void onParticle(ClientboundLevelParticlesPacket p) {
		if (!here || !purple(dev.skyglass.util.Pk.particle(p).getType())) return;
		ClientLevel lv = Minecraft.getInstance().level;
		if (lv == null) return;
		double x = dev.skyglass.util.Pk.x(p), y = dev.skyglass.util.Pk.y(p), z = dev.skyglass.util.Pk.z(p);
		int cx = (int) Math.floor(x), cy = (int) Math.floor(y), cz = (int) Math.floor(z);
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		BlockPos best = null;
		double near = NEAR;
		for (int i = -1; i < 6; i++) { // the block it is in, then the six beside it
			int bx = cx + (i == 0 ? -1 : i == 1 ? 1 : 0), by = cy + (i == 2 ? -1 : i == 3 ? 1 : 0), bz = cz + (i == 4 ? -1 : i == 5 ? 1 : 0);
			double d = distance(x, y, z, bx, by, bz);
			if (d > near || !node(lv.getBlockState(at.set(bx, by, bz)))) continue;
			best = at.immutable();
			if (d == 0) break;
			near = d;
		}
		if (best == null) return;
		long now = System.currentTimeMillis();
		Seen s = SEEN.get(best);
		if (s == null || now - s.last > KEEP_MS) {
			s = new Seen();
			s.first = now;
			s.moments = 1;
			SEEN.put(best, s);
		} else if (now - s.last >= APART_MS) s.moments++;
		else return; // the same burst
		s.last = now;
	}

	/** A block changed: a mined node is forgotten at once. */
	public static void changed(BlockPos pos, BlockState now) {
		if (SEEN.isEmpty() || node(now)) return;
		SEEN.remove(pos);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 10 != 0) return;
		here = GlassConfig.get().endNestEsp && dev.skyglass.world.Soft.on() && mc.level != null && mc.player != null && BoardReader.island() == Island.END;
		if (mc.level != level) { // another world: what was seen is gone with it
			SEEN.clear();
			level = mc.level;
		}
		if (!here) {
			SEEN.clear();
			show(Map.of());
			return;
		}
		long now = System.currentTimeMillis();
		double range = GlassConfig.get().espRange;
		Map<BlockPos, Integer> want = new HashMap<>();
		for (Iterator<Map.Entry<BlockPos, Seen>> it = SEEN.entrySet().iterator(); it.hasNext();) {
			Map.Entry<BlockPos, Seen> e = it.next();
			Seen s = e.getValue();
			BlockState state = mc.level.getBlockState(e.getKey());
			if (now - s.last > KEEP_MS || !node(state)) {
				it.remove();
				continue;
			}
			if (s.moments >= MOMENTS && s.last - s.first >= SPAN_MS && e.getKey().closerToCenterThan(mc.player.position(), range)) {
				want.put(e.getKey(), state.is(Blocks.OBSIDIAN) ? OBSIDIAN : END_STONE);
			}
		}
		show(want);
	}

	private static void show(Map<BlockPos, Integer> want) {
		if (want.equals(glowing)) return;
		glowing = want;
		BlockGlow.show("endernodes", want);
		if (!want.isEmpty() && dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("esp.mining.EnderNodes");
	}

	/** How many nests are outlined right now (for /sg status). */
	public static int count() {
		return glowing.size();
	}
}
