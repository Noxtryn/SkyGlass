package dev.skyglass.events;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;

/**
 * A title a minute before a SkyBlock event starts (1.52), while you play SkyBlock. Which events is chosen one by one (Events ›
 * Reminders): Jacob's contest and the Dark Auction come every hour, so they start off; the yearly ones start on. No chat line.
 * 5.2 (phase 16): a second title some minutes before as well, when chosen, and a short sound with each.
 */
public final class EventReminders {
	private EventReminders() {
	}

	private static final Set<String> DEFAULT_ON = Set.of("Spooky Festival", "Season of Jerry", "New Year Celebration", "Traveling Zoo",
			"Hoppity's Hunt", "Jerry's Workshop", "Election opens", "Fishing Festival", "Year of the Seal");
	/** The occurrences already announced ("name@start"). */
	private static final Set<String> SAID = new HashSet<>();
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		Beat.end("events.EventReminders", EventReminders::tick);
	}

	/** 5.2: a short sound with a reminder, when chosen. */
	private static void ping(Minecraft mc, GlassConfig cfg) {
		if (cfg.eventSound && mc.player != null) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f, 1.2f);
	}

	/** Whether this event is reminded of (its own choice, else its default). */
	public static boolean on(GlassConfig c, String name) {
		return c.eventRemind.getOrDefault(name, DEFAULT_ON.contains(name));
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 20 != 0 || mc.player == null || !GlassConfig.get().eventReminders) return;
		BoardState st = BoardReader.state();
		if (st == null || !st.skyblock) return;
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		for (SbEvents.Event e : SbEvents.ALL) {
			if (!on(cfg, e.name())) continue;
			List<SbEvents.Slot> next = e.rule().next(now, 1);
			if (next.isEmpty()) continue;
			long until = next.get(0).start() - now;
			// 5.2: the chosen earlier time too (its own once), then the minute before as always
			int early = Math.max(0, cfg.eventLead2);
			if (early > 1 && until <= early * 60_000L && until > early * 60_000L - 30_000 && SAID.add(e.name() + "@" + next.get(0).start() + "@" + early)) {
				Titles.show(e.name(), "in " + early + " minutes", e.color());
				ping(mc, cfg);
			}
			if (until <= 0 || until > 60_000 || !SAID.add(e.name() + "@" + next.get(0).start())) continue;
			Titles.show(e.name(), "in 1 minute", e.color());
			ping(mc, cfg);
		}
		if (SAID.size() > 200) SAID.clear();
	}
}
