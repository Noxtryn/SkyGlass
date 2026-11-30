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

	/** Per commission: {progress the tab list showed, counted since, what one counts for (0: not learned yet)}. */
	private static final Map<String, float[]> PACE = new HashMap<>();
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
		for (CommissionHud.Entry e : list) {
			float[] p = PACE.get(e.name());
			if (p == null) {
				PACE.put(e.name(), new float[] {e.frac(), 0, 0});
				continue;
			}
			if (e.frac() == p[0]) continue;
			if (p[1] > 0 && e.frac() > p[0] && !e.done()) {
				float step = (e.frac() - p[0]) / p[1];
				p[2] = p[2] == 0 ? step : (p[2] + step) / 2;
			}
			p[0] = e.frac();
			p[1] = 0;
		}
		version++;
	}

	/** One more of what this commission counts. */
	static void count(String commission) {
		float[] p = PACE.get(commission);
		if (p == null) return;
		p[1]++;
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
			float[] p = PACE.get(e.name());
			if (e.done() || p == null || p[1] == 0 || p[2] <= 0) {
				out.add(e);
				continue;
			}
			float f = Math.min(0.999f, e.frac() + p[1] * p[2]);
			String v = e.value().contains("%") ? String.format(Locale.ROOT, e.value().contains(".") ? "%.1f%%" : "%.0f%%", f * 100) : e.value();
			out.add(new CommissionHud.Entry(e.name(), v, f, false));
		}
		builtFor = version;
		builtFrom = list;
		built = out;
		return out;
	}
}
