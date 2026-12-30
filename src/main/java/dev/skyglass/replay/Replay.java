package dev.skyglass.replay;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.pace.Beat;
import dev.skyglass.track.Tracker;
import net.minecraft.client.Minecraft;

/** Replay (SkyGlass 7, phase 5): remembers this session for {@link ReplayScreen}. In memory only: nothing of it is written or sent. */
public final class Replay {
	private Replay() {
	}

	static final Session SESSION = new Session();
	private static int ticks;

	public static void init() {
		Beat.end("replay.Replay", Replay::tick);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 20 != 0 || mc.player == null || !GlassConfig.get().replay) return;
		Island i = BoardReader.island();
		if (i == null) return;
		SESSION.step(System.currentTimeMillis(), i.display, mc.player.getX(), mc.player.getZ());
	}

	/** A drop one of the counters booked ({@code n} below nothing: it went into something better). */
	public static void gain(String id, String name, long n) {
		if (GlassConfig.get().replay) SESSION.gain(System.currentTimeMillis(), id, name, n, Tracker.price(id) * n);
	}
}
