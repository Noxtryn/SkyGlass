package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.rift.RiftLogic;
import dev.skyglass.rift.RiftRun;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

public final class RiftTime {
	private RiftTime() {}
	private static final int[] MARKS = {300, 120, 60, 30};
	private static int warned = Integer.MAX_VALUE, ticks;
	private static Object world;
	private static RiftLogic.Visit visit = new RiftLogic.Visit();

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(RiftTime::tick);
	}

	public static void reset() {
		visit = new RiftLogic.Visit();
		warned = Integer.MAX_VALUE;
		RiftRun.reset();
	}

	private static void tick(Minecraft mc) {
		Object next = mc.player != null && !BoardReader.isDemo() && BoardReader.island() == Island.RIFT ? mc.level : null;
		if (world != next) {
			world = next;
			reset();
		}
		if (world == null || ++ticks % 4 != 0) return;
		BoardState st = BoardReader.state();
		if (st == null) return;
		long now = System.currentTimeMillis();
		int left = -1;
		for (String line : st.lines) {
			left = RiftLogic.seconds(line);
			if (left >= 0) break;
		}
		var e = st.stats.get(BoardState.Stat.MOTES);
		long balance = -1;
		if (e != null) {
			double amount = dev.skyglass.board.BoardParser.number(e.value().split(" ", 2)[0]);
			if (Double.isFinite(amount) && amount >= 0) balance = Math.round(amount);
		}
		if (left > visit.left + 5) warned = Integer.MAX_VALUE;
		visit.sample(left, balance, now);
		if (left >= 0 && GlassConfig.get().riftTimeWarnings) {
			int due = Integer.MAX_VALUE;
			for (int mark : MARKS) if (left <= mark && mark < warned) due = mark;
			if (due != Integer.MAX_VALUE) {
				warned = due;
				Titles.show("RIFT TIME", RiftLogic.clock(left) + " left", left <= 60 ? 0xFF5555 : 0xFFB454);
				mc.player.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f, left <= 60 ? 0.7f : 1f);
			}
		}
		RiftRun.tick(mc, st, now);
	}

	public static RiftLogic.Visit visit() { return visit; }
	public static long gained() { return visit.earned; }
	public static double perHour() { return visit.rate(System.currentTimeMillis()); }
}
