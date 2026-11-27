package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * {@code /sg remind 20m Compost} (1.52): after the time, a title with your words and a soft chime - like a timer on the phone. Times like
 * 90s, 20m, 1h, 1h30m. Kept only while the game runs; {@code /sg remind} alone lists what is waiting.
 */
public final class Reminders {
	private Reminders() {
	}

	private record Reminder(long at, String text) {
	}

	private static final Pattern TIME = Pattern.compile("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?");
	private static final List<Reminder> WAITING = new ArrayList<>();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Reminders::tick);
	}

	/** "1h30m" -> milliseconds; -1 when it is no time. */
	public static long parse(String s) {
		Matcher m = TIME.matcher(s.toLowerCase(Locale.ROOT));
		if (s.isEmpty() || !m.matches()) return -1;
		long h = m.group(1) == null ? 0 : Long.parseLong(m.group(1)), min = m.group(2) == null ? 0 : Long.parseLong(m.group(2)),
				sec = m.group(3) == null ? 0 : Long.parseLong(m.group(3));
		long ms = ((h * 60 + min) * 60 + sec) * 1000;
		return ms > 0 && ms <= 24 * 3_600_000L ? ms : -1;
	}

	public static void add(long inMs, String text) {
		WAITING.add(new Reminder(System.currentTimeMillis() + inMs, text));
	}

	/** What is waiting, as lines for the command's answer. */
	public static List<String> list() {
		long now = System.currentTimeMillis();
		List<String> out = new ArrayList<>();
		for (Reminder r : WAITING) out.add(left(r.at() - now) + " · " + r.text());
		return out;
	}

	/** "1h 5m", "12m", "40s". */
	public static String left(long ms) {
		long s = Math.max(0, ms / 1000);
		if (s >= 3600) return s / 3600 + "h " + s % 3600 / 60 + "m";
		return s >= 60 ? s / 60 + "m" : s + "s";
	}

	private static void tick(Minecraft mc) {
		if (WAITING.isEmpty() || ++ticks % 10 != 0) return;
		long now = System.currentTimeMillis();
		for (Iterator<Reminder> it = WAITING.iterator(); it.hasNext(); ) {
			Reminder r = it.next();
			if (now < r.at()) continue;
			it.remove();
			Titles.show("Reminder", r.text(), GlassConfig.get().accent);
			if (mc.player != null && GlassConfig.get().luckSounds) mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.5f, 1.2f);
		}
	}
}
