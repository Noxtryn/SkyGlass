package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.sound.Tones;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;

/**
 * The chain of gemstones you break yourself (1.1.2027, asked for): a small number beside the crosshair that climbs with every block. The
 * break sound climbs with it towards the next mark (10, 25, 50, 100, 150 ...), and the mark itself answers with a bell and a ring in the
 * stone's colour. The last block of a vein gets its own short sound. Minimal: the number and one thin ring; Full: splinters as well; Off: the
 * number stands still. It only counts what {@link GemFocus} saw you break.
 */
public final class GemRush {
	private GemRush() {
	}

	/** The numbers alone, without the game (GemRushTest). */
	static final class Chain {
		/** So long the chain waits for the next block: the walk to the next vein is in it. */
		static final long KEEP = 7_000;
		/** A vein of fewer blocks says nothing when it is empty. */
		static final int VEIN = 6;
		int n, best, vein;
		long at;
		private BlockPos last;

		/** One more; the mark it reached (1, 2, 3 ...), 0 for none. */
		int mined(BlockPos pos, long now) {
			if (!runs(now)) n = 0;
			if (last == null || last.distSqr(pos) > 8 * 8) vein = 0;
			last = pos.immutable();
			at = now;
			n++;
			vein++;
			best = Math.max(best, n);
			return mark(n);
		}

		boolean runs(long now) {
			return n > 0 && now - at < KEEP;
		}

		/** The vein has nothing left: whether that is worth a word. */
		boolean emptied() {
			boolean big = vein >= VEIN;
			vein = 0;
			return big;
		}
	}

	private static final int[] MARKS = {10, 25, 50};

	/** Which mark a chain of {@code n} is exactly on; 0 when it is on none. */
	static int mark(int n) {
		for (int i = 0; i < MARKS.length; i++) if (MARKS[i] == n) return i + 1;
		return n >= 100 && n % 50 == 0 ? MARKS.length + n / 50 - 1 : 0;
	}

	/** How far a chain is from its last mark to the next, 0 to 1. */
	static float toNext(int n) {
		int from = 0, to = 0;
		for (int m : MARKS) {
			if (n < m) {
				to = m;
				break;
			}
			from = m;
		}
		if (to == 0) {
			from = n / 50 * 50;
			to = from + 50;
		}
		return (n - from) / (float) (to - from);
	}

	/** Minor pentatonic, as everything of SkyGlass is in C minor. */
	private static final int[] SCALE = {0, 3, 5, 7, 10, 12};

	static float pitch(int step) {
		return (float) Math.pow(2, SCALE[Math.max(0, Math.min(SCALE.length - 1, step))] / 12.0);
	}

	/** The pitch of the next break: it climbs towards the next mark and starts again after it. 1 with the chain off. */
	public static float climb() {
		if (!GlassConfig.get().gemChain || !CHAIN.runs(System.currentTimeMillis())) return 1f;
		return pitch((int) (toNext(CHAIN.n) * 5));
	}

	private static final Chain CHAIN = new Chain();
	private static long markAt, emptyAt;
	private static int marked;
	/** Blocks broken since you came into this mineshaft. */
	private static int visit;

	/** From {@link GemFocus}: you broke this gemstone. */
	static void mined(BlockPos pos, String gem, long now) {
		visit++;
		if (!GlassConfig.get().gemChain) return;
		int mark = CHAIN.mined(pos, now);
		if (mark > 0) {
			markAt = now;
			marked = CHAIN.n;
			Tones.mining(Tones.Mining.MARK, pitch(mark - 1));
			shards(now, 10);
		}
		DyeColor dye = GemColors.dyeOf(gem);
		ClientLevel level = Minecraft.getInstance().level;
		if (dye == null || level == null || !empty(level, pos, dye) || !CHAIN.emptied()) return;
		emptyAt = now;
		if (mark == 0) Tones.mining(Tones.Mining.VEIN, 1f); // never two at once
		shards(now, 6);
	}

	/** No block of this stone is left within two blocks of the one you broke. */
	private static boolean empty(ClientLevel level, BlockPos at, DyeColor dye) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
			if ((x | y | z) != 0 && GemColors.dyeOfState(level.getBlockState(p.set(at.getX() + x, at.getY() + y, at.getZ() + z))) == dye) return false;
		}
		return true;
	}

	static void entered() {
		visit = 0;
	}

	static int visit() {
		return visit;
	}

	// ------------------------------------------------------------------------------------------------ what you see --

	private record Shard(float angle, float speed, float size, int rgb, long born) {
	}

	private static final List<Shard> SHARDS = new ArrayList<>();
	private static final Random RND = new Random();
	private static final long SHARD = 620, RING = 420, WORD = 1_100;

	private static void shards(long now, int count) {
		if (!Fx.full()) return;
		for (int i = 0; i < count && SHARDS.size() < 24; i++) {
			float angle = (float) ((i + RND.nextFloat() * 0.6) / count * Math.PI * 2);
			SHARDS.add(new Shard(angle, 22 + RND.nextFloat() * 18, 5 + RND.nextFloat() * 4, i % 3 == 0 ? 0xFFFFFF : GemFocus.tint(), now));
		}
	}

	public static void render(GuiGraphicsExtractor g, Font font) {
		long now = System.currentTimeMillis();
		if (!GlassConfig.get().gemChain || !CHAIN.runs(now) || CHAIN.n < 3) {
			SHARDS.clear();
			return;
		}
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		int tint = GemFocus.tint();
		float left = 1 - (now - CHAIN.at) / (float) Chain.KEEP, a = Math.min(1f, left * 4);
		boolean moves = Fx.light();
		float since = (now - markAt) / (float) RING;
		if (moves && since < 1) {
			float out = 1 - (1 - since) * (1 - since);
			Fx.arc(g, cx, cy, 12 + 9 * out, 1.6f * (1 - since) + 0.4f, 0, 360, Glass.argb(Math.round(0xD0 * (1 - since)), tint));
		}
		SHARDS.removeIf(s -> now - s.born() >= SHARD);
		for (Shard s : SHARDS) {
			float t = (now - s.born()) / (float) SHARD, d = 14 + s.speed() * (1 - (1 - t) * (1 - t));
			Fx.sprite(g, Fx.STAR, cx + (float) Math.cos(s.angle()) * d, cy + (float) Math.sin(s.angle()) * d + 10 * t * t, s.size() * (1 - 0.4f * t), s.rgb(), 0.9f * (1 - t));
		}
		// the number, right of the crosshair: it lifts a little with every block and more on a mark
		float bump = moves ? Math.max(0, 1 - (now - CHAIN.at) / 160f) * 0.10f + Math.max(0, 1 - since) * 0.35f : 0;
		boolean mark = marked == CHAIN.n && now - markAt < WORD;
		String n = "\u00d7" + CHAIN.n;
		float w = font.width(n), x = cx + 25 + w / 2f;
		Fx.textCentered(g, font, n, x, cy + 1, 1f + bump, Glass.mulAlpha(mark ? 0xFFFFFFFF : 0xFF000000 | tint, a));
		// how close the next mark is: a fine line under it
		int from = Math.round(cx + 25), width = Math.max(14, Math.round(w)), y = Math.round(cy + 7);
		g.fill(from, y, from + width, y + 1, Glass.mulAlpha(0x38FFFFFF, a));
		int done = Math.round(width * (mark ? 1f : toNext(CHAIN.n)));
		if (done > 0) g.fill(from, y, from + done, y + 1, Glass.mulAlpha(0xFF000000 | tint, a));
		long e = now - emptyAt;
		if (e < WORD) Fx.textCentered(g, font, "Vein clear", from + font.width("Vein clear") * 0.35f, cy + 13, 0.7f, Glass.mulAlpha(0xFFE4EAF4, Math.min(1f, (WORD - e) / 300f)));
	}
}
