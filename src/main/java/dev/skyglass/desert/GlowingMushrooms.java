package dev.skyglass.desert;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.mining.BlockGlow;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The glowing mushrooms of the Glowing Mushroom Cave (1.59.39, asked for): only the mushrooms "with particles above them" give Glowing
 * Mushrooms (wiki) - those get the game's own outline, seen through walls, red ones red and brown ones tan; the plain ones stay as they
 * are. A mushroom counts once the server sent particles at it (or right over it) at two different moments, stays while they keep coming
 * (20 seconds after the last), and is gone the moment it is picked ({@link BlockGlow} drops a changed block in the same frame). Only in
 * the cave; it only shows - nothing is picked for you.
 */
public final class GlowingMushrooms {
	private GlowingMushrooms() {
	}

	private static final int RED = 0xFF5C5C, BROWN = 0xE8B36B;
	private static final long KEEP_MS = 20_000, APART_MS = 150;

	/** A mushroom with particles: when the first of them came, when the last. */
	private static final class Seen {
		long first, last;
	}

	private static final Map<BlockPos, Seen> SEEN = new HashMap<>();
	private static Map<BlockPos, Integer> glowing = Map.of();
	private static ClientLevel level;
	/** In the cave with the switch on (worked out twice a second, so a particle packet costs one check elsewhere). */
	private static boolean here;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(GlowingMushrooms::tick);
	}

	private static boolean mushroom(BlockState s) {
		return s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM);
	}

	/** Every particle packet (on the game's thread): one at a mushroom, or in the block right over it, marks that mushroom. */
	public static void onParticle(ClientboundLevelParticlesPacket p) {
		if (!here) return;
		ClientLevel lv = Minecraft.getInstance().level;
		if (lv == null) return;
		BlockPos at = BlockPos.containing(dev.skyglass.util.Pk.x(p), dev.skyglass.util.Pk.y(p), dev.skyglass.util.Pk.z(p));
		if (!mushroom(lv.getBlockState(at))) {
			at = at.below();
			if (!mushroom(lv.getBlockState(at))) return;
		}
		long now = System.currentTimeMillis();
		Seen s = SEEN.get(at);
		if (s == null || now - s.last > KEEP_MS) {
			s = new Seen();
			s.first = now;
			SEEN.put(at, s);
		}
		s.last = now;
	}

	/** A block changed: a mushroom that was picked is forgotten at once (one that grows back there has to show its particles again). */
	public static void changed(BlockPos pos, BlockState now) {
		if (SEEN.isEmpty() || mushroom(now)) return;
		SEEN.remove(pos);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 10 != 0) return;
		BoardState st = BoardReader.state();
		here = GlassConfig.get().glowingMushrooms && dev.skyglass.world.Soft.on() && mc.level != null && mc.player != null && BoardReader.island() == Island.FARMING && st != null
				&& st.location.toLowerCase(Locale.ROOT).contains("glowing mushroom");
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
		Map<BlockPos, Integer> want = new HashMap<>();
		for (Iterator<Map.Entry<BlockPos, Seen>> it = SEEN.entrySet().iterator(); it.hasNext();) {
			Map.Entry<BlockPos, Seen> e = it.next();
			BlockState state = mc.level.getBlockState(e.getKey());
			if (now - e.getValue().last > KEEP_MS || !mushroom(state)) {
				it.remove();
				continue;
			}
			// particles at two different moments: a single burst that only passed through (an ability, a pet) is not a glowing mushroom
			if (e.getValue().last - e.getValue().first >= APART_MS) want.put(e.getKey(), state.is(Blocks.RED_MUSHROOM) ? RED : BROWN);
		}
		show(want);
	}

	private static void show(Map<BlockPos, Integer> want) {
		if (want.equals(glowing)) return;
		glowing = want;
		BlockGlow.show("mushrooms", want);
		if (!want.isEmpty() && dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("esp.desert.GlowingMushrooms");
	}

	/** How many glowing mushrooms are outlined right now (for /sg status). */
	public static int count() {
		return glowing.size();
	}
}
