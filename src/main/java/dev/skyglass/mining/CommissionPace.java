package dev.skyglass.mining;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * (2.6, asked for: "the commission card much faster") The tab list gives a commission's progress only every few seconds. So the card counts
 * on its own in between: a block of the commission's material you broke, a mob it counts that died next to you - each moves the bar on by
 * what one of them was worth the last time the tab list moved (learned per commission: its change divided by what was counted since). The
 * next tab list sets it right again. Only the card shows this; the commission guide keeps to the tab list.
 */
public final class CommissionPace {
	private CommissionPace() {
	}

	/**
	 * What is known of a commission. 15.12.2026 (asked for: more exact): what one block counts for is all progress since it was first seen
	 * divided by all that was counted - not the mean of the last steps, which a late tab list threw off.
	 */
	private static final class Pace {
		/** The progress the tab list showed last, and how much was counted that it does not show yet. */
		float frac, ahead;
		/** Counted since the tab list last moved; all progress and all counts it is learned from. */
		float fresh, progress, counted;
		/** When the last ones were counted: the tab list is a moment behind, these may still be missing in it. */
		final java.util.ArrayDeque<Long> times = new java.util.ArrayDeque<>();

		float one() {
			return counted > 0 ? progress / counted : 0;
		}
	}

	private static final long LATE_MS = 1200;
	private static final Map<String, Pace> PACE = new HashMap<>();
	/** Changes on every count and every new tab list: the card's list is made anew only then. */
	private static int version;
	private static int builtFor = -1;
	private static List<CommissionHud.Entry> builtFrom, built = List.of();

	/** The block under your crosshair while you mine it, and what it was. */
	private static BlockPos aimed;
	private static BlockState aimedState;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(CommissionPace::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || !mc.options.keyAttack.isDown() || mc.gui.screen() != null
				|| !(mc.hitResult instanceof BlockHitResult bh) || bh.getType() != HitResult.Type.BLOCK) {
			return; // the last aimed block stays: it may break a tick after you let go
		}
		BlockPos p = bh.getBlockPos();
		if (!p.equals(aimed)) {
			aimed = p.immutable();
			aimedState = mc.level.getBlockState(p);
		}
	}

	/** The tab list was read anew: what changed teaches what one block / mob is worth, and the counting starts over. */
	static void tabRead(List<CommissionHud.Entry> list) {
		tabRead(list, System.currentTimeMillis());
	}

	static void tabRead(List<CommissionHud.Entry> list, long now) {
		for (CommissionHud.Entry e : list) {
			Pace p = PACE.get(e.name());
			if (p == null) {
				p = new Pace();
				p.frac = e.frac();
				PACE.put(e.name(), p);
				continue;
			}
			if (e.frac() == p.frac) continue;
			float gain = e.frac() - p.frac;
			if (gain < 0 || e.done()) { // a new one of the same name, or done: nothing to learn from the jump
				p.ahead = 0;
				p.times.clear();
			} else {
				if (p.counted + p.fresh > 0) {
					p.progress += gain;
					p.counted += p.fresh;
					if (p.counted > 400) { // the latest count most: another tool, another spread
						p.progress /= 2;
						p.counted /= 2;
					}
				}
				while (!p.times.isEmpty() && now - p.times.peekFirst() > LATE_MS) p.times.pollFirst();
				// what was counted just now is not in this tab list yet: it stays on top, so the bar does not jump back
				float one = p.one();
				p.ahead = one <= 0 ? 0 : Math.max(0, Math.min(p.times.size(), p.ahead - gain / one));
			}
			p.fresh = 0;
			p.frac = e.frac();
		}
		version++;
	}

	/** One more of what this commission counts. */
	static void count(String commission) {
		count(commission, System.currentTimeMillis());
	}

	static void count(String commission, long now) {
		Pace p = PACE.get(commission);
		if (p == null) return;
		p.ahead++;
		p.fresh++;
		p.times.addLast(now);
		if (p.times.size() > 64) p.times.pollFirst();
		version++;
	}

	/** A block changed (ClientLevelMixin): the block you were mining broke - it counts for the commissions of its material. */
	public static void changed(BlockPos pos, BlockState now) {
		if (aimed == null || !aimed.equals(pos) || now == aimedState) return;
		BlockState was = aimedState;
		aimed = null;
		if (was == null || was.getBlock() == now.getBlock()) return;
		Set<CommissionGuide.Place> here = CommissionGuide.placesHere();
		if (here.isEmpty()) return;
		for (CommissionHud.Entry e : CommissionHud.current()) {
			if (e.done()) continue;
			CommissionGuide.Task t = CommissionGuide.taskFor(e.name(), here);
			if (t == null || t.blocks() == null || !t.blocks().test(was) || !inArea(t, pos)) continue;
			count(e.name());
		}
	}

	private static boolean inArea(CommissionGuide.Task t, BlockPos p) {
		if (t.area() == null) return true;
		if (t.place() == CommissionGuide.Place.HOLLOWS) return t.area().equals(CommissionGuide.hollowsArea(p.getX() + 0.5, p.getY(), p.getZ() + 0.5));
		return DwarvenAreas.in(t.area(), p.getX(), p.getY(), p.getZ());
	}

	/** The card's commissions: the tab list's, moved on by what was counted since (made anew only when something changed). */
	static List<CommissionHud.Entry> shown(List<CommissionHud.Entry> list) {
		if (builtFor == version && builtFrom == list) return built;
		List<CommissionHud.Entry> out = new ArrayList<>(list.size());
		for (CommissionHud.Entry e : list) {
			Pace p = PACE.get(e.name());
			if (e.done() || p == null || p.ahead <= 0 || p.one() <= 0) {
				out.add(e);
				continue;
			}
			float f = Math.min(0.999f, e.frac() + p.ahead * p.one());
			String v = e.value().contains("%") ? String.format(Locale.ROOT, e.value().contains(".") ? "%.1f%%" : "%.0f%%", f * 100) : e.value();
			out.add(new CommissionHud.Entry(e.name(), v, f, false));
		}
		builtFor = version;
		builtFrom = list;
		built = out;
		return out;
	}
}
