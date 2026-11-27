package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * The Rift: a title when your time runs low (5 minutes, 2, 1 and 30 seconds left, from the sidebar's "Time Left"), and the motes you gather
 * - orbs picked up and the sidebar's motes going up - counted per hour for the Rift part of the scoreboard.
 */
public final class RiftTime {
	private RiftTime() {
	}

	private static final Pattern LEFT = Pattern.compile("^Time Left: (?:(\\d+)m)?\\s*(?:(\\d+)s)?");
	private static final int[] MARKS = {300, 120, 60, 30};

	private static int lastLeft = -1, warned = Integer.MAX_VALUE, ticks;
	private static long motesSeen = -1, gained, since;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(RiftTime::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 10 != 0) return;
		if (BoardReader.island() != Island.RIFT) {
			lastLeft = -1;
			warned = Integer.MAX_VALUE;
			motesSeen = -1;
			return;
		}
		BoardState st = BoardReader.state();
		if (st == null) return;
		Matcher m = st.find(LEFT);
		if (m != null && (m.group(1) != null || m.group(2) != null)) {
			int left = (m.group(1) == null ? 0 : Integer.parseInt(m.group(1))) * 60 + (m.group(2) == null ? 0 : Integer.parseInt(m.group(2)));
			if (lastLeft >= 0 && left > lastLeft + 5) warned = Integer.MAX_VALUE; // time was added (a timecharm, a new visit): warn again
			lastLeft = left;
			if (GlassConfig.get().riftTimeWarnings) {
				int due = Integer.MAX_VALUE; // the lowest mark passed and not yet said (one title, also when you come in with little time)
				for (int mark : MARKS) if (left <= mark && mark < warned) due = mark;
				if (due != Integer.MAX_VALUE) {
					warned = due;
					Titles.show("RIFT TIME", (left >= 60 ? left / 60 + ":" + String.format("%02d", left % 60) : left + "s") + " left", left <= 60 ? 0xFF5555 : 0xFFB454);
					mc.player.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f, left <= 60 ? 0.7f : 1f);
				}
			}
		}
		// motes: the sidebar's count going up (orbs, kills, sales) - a drop is spending, not counted
		BoardState.Entry e = st.stats.get(BoardState.Stat.MOTES);
		if (e != null) {
			long v = num(e.value());
			if (v >= 0) {
				if (motesSeen >= 0 && v > motesSeen) {
					if (since == 0) since = System.currentTimeMillis();
					gained += v - motesSeen;
				}
				motesSeen = v;
			}
		}
	}

	/** Motes gained this session and per hour (NaN before a quarter of a minute). */
	public static long gained() {
		return gained;
	}

	public static double perHour() {
		long ms = System.currentTimeMillis() - since;
		return since == 0 || ms < 15_000 ? Double.NaN : gained / (ms / 3_600_000.0);
	}

	private static long num(String s) {
		long v = 0;
		boolean any = false;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c >= '0' && c <= '9') {
				v = v * 10 + (c - '0');
				any = true;
			} else if (c != ',' && any) {
				break; // "2,340 (+40)": the number ends at the first other character
			}
		}
		return any ? v : -1;
	}
}
