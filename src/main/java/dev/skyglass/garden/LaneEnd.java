package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * A title shortly before the end of a farm's lane (6.12.2026, asked for with SkyHanni's farming; own way of doing it). SkyGlass learns your
 * lanes from your own walking: where you stop or turn around after a run of at least {@link #RUN} blocks with the tool in use is a lane's
 * end. Every lane of a farm ends at the same line, so from the second lane on it knows how far it still is. A line you walk past was no
 * end (another farm, another plot) and is forgotten.
 */
public final class LaneEnd {
	private LaneEnd() {
	}

	/** A run shorter than this teaches nothing; walking this far past a known end forgets it; two ends closer than this are the same one. */
	static final double RUN = 20, PAST = 3, SAME = 1.5;
	private static final int MOST = 24;

	/** A lane's end: on which axis (0: x, 1: z), walking in which direction (1 or -1), at which coordinate. */
	record End(int axis, int sign, double at) {
	}

	/** The learning itself, without the game (tested): fed with where you are, tick by tick. */
	static final class Lanes {
		final List<End> ends = new ArrayList<>();
		private int axis = -1, sign;
		private double from, last, speed;
		private int still;
		/** The end learned last, until the next run starts. */
		private End fresh;

		/**
		 * One tick further: you are at x, z and {@code farming} (blocks were broken just now). Returns the blocks to the end of the lane you
		 * walk, or -1 when none is known ahead.
		 */
		double step(double x, double z, double dx, double dz, boolean farming) {
			boolean onX = Math.abs(dx) >= Math.abs(dz);
			double d = onX ? dx : dz, pos = onX ? x : z;
			int a = onX ? 0 : 1, s = d > 0 ? 1 : -1;
			if (Math.abs(d) < 0.03) { // standing (or nearly): after a moment the run is over
				if (axis >= 0 && ++still >= 4) stop(farming);
				return axis < 0 ? -1 : ahead(last);
			}
			still = 0;
			if (a != axis || s != sign) { // another way: the run before it has ended here
				stop(farming);
				if (fresh != null && fresh.axis() == a && fresh.sign() == s && Math.abs(pos - fresh.at()) < PAST) ends.remove(fresh); // on the same way: that was a halt, no end
				fresh = null;
				axis = a;
				sign = s;
				from = pos;
				speed = Math.abs(d);
			}
			last = pos;
			speed += (Math.abs(d) - speed) * 0.2;
			forget(pos);
			return ahead(pos);
		}

		/** You do something else (pests, a visitor, a menu): the run is over, and where it stopped says nothing. */
		void pause() {
			axis = -1;
			still = 0;
			fresh = null;
		}

		/** Seconds for that many blocks at your pace. */
		double seconds(double blocks) {
			return blocks < 0 || speed < 0.03 ? -1 : blocks / (speed * 20);
		}

		/** The run ends where you were last: a lane's end when it was long enough and you farmed. */
		private void stop(boolean farming) {
			if (axis >= 0 && farming && Math.abs(last - from) >= RUN) {
				boolean known = false;
				for (End e : ends) known |= e.axis() == axis && e.sign() == sign && Math.abs(e.at() - last) < SAME;
				if (!known) {
					ends.add(fresh = new End(axis, sign, last));
					if (ends.size() > MOST) ends.remove(0);
				}
			}
			axis = -1;
			still = 0;
		}

		private void forget(double pos) {
			for (Iterator<End> it = ends.iterator(); it.hasNext(); ) {
				End e = it.next();
				double past = (pos - e.at()) * sign;
				// only an end this very run went over: one that lies behind its start belongs to another farm
				if (e.axis() == axis && e.sign() == sign && past > PAST && past < PAST + 2 && (e.at() - from) * sign > 0) it.remove();
			}
		}

		private double ahead(double pos) {
			double best = -1;
			for (End e : ends) {
				if (e.axis() != axis || e.sign() != sign) continue;
				double d = (e.at() - pos) * sign;
				if (d >= 0 && (best < 0 || d < best)) best = d;
			}
			return best;
		}
	}

	private static final Lanes LANES = new Lanes();
	private static Object level;
	private static boolean told;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(LaneEnd::tick);
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.laneEndTitle || mc.player == null || mc.level == null || BoardReader.island() != Island.GARDEN || !FarmingHud.farming(3000)) {
			told = false;
			LANES.pause();
			return;
		}
		if (mc.level != level) { // another world: its farm is not this one
			level = mc.level;
			LANES.ends.clear();
		}
		var p = mc.player;
		double left = LANES.step(p.getX(), p.getZ(), p.getX() - p.xo, p.getZ() - p.zo, true);
		double secs = LANES.seconds(left);
		if (secs < 0 || secs > cfg.laneEndSecs + 1.5) {
			told = false;
			return;
		}
		if (told || secs > cfg.laneEndSecs || Titles.busy()) return; // another title stands: after it, while there is still lane left
		told = true; // once per lane
		Titles.show("LANE END", "in " + Math.max(1, Math.round(secs)) + "s", 0xFF8A78);
		if (cfg.luckSounds) p.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.5f, 1.2f);
	}
}
