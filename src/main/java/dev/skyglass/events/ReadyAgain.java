package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class ReadyAgain {
	private static final Pattern WARPED = Pattern.compile("^TIME WARP! You have successfully warped time for your (.+)!$");
	private static final Pattern SPLIT = Pattern.compile("^SPLIT! You need to wait (.+) before you can play again\\.$");
	private static final long CLOCK_MS = 172800000L;
	static final String CLOCK = "clock:";
	static final String UBIK = "ubik";
	private static int ticks;

	private ReadyAgain() {
	}

	static String warped(String plain) {
		Matcher m = WARPED.matcher(plain.strip());
		if (!m.matches()) {
			return null;
		} else {
			String what = m.group(1);
			return what.endsWith("by Kat") ? "Kat" : what.substring(0, 1).toUpperCase(Locale.ROOT) + what.substring(1);
		}
	}

	static long split(String plain) {
		Matcher m = SPLIT.matcher(plain.strip());
		return m.matches() ? Reminders.parse(m.group(1).replace(" ", "")) : -1L;
	}

	public static void onChat(String plain) {
		GlassConfig c = GlassConfig.get();
		if (c.clockReady && plain.startsWith("TIME WARP! ")) {
			String what = warped(plain);
			if (what != null) {
				put("clock:" + what, 172800000L);
			}
		} else if (c.ubikReady && plain.startsWith("SPLIT! ")) {
			long ms = split(plain);
			if (ms > 0L) {
				put("ubik", ms);
			}
		}
	}

	private static void put(String key, long ms) {
		GlassConfig.get().readyAgain.put(key, System.currentTimeMillis() + ms);
		GlassConfig.save();
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ReadyAgain::tick);
	}

	private static void tick(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		if (++ticks % 20 == 0 && !c.readyAgain.isEmpty() && mc.player != null && mc.gui.screen() == null && BoardReader.onHypixel() && !Titles.busy()) {
			long now = System.currentTimeMillis();
			Iterator<Entry<String, Long>> it = c.readyAgain.entrySet().iterator();

			while (it.hasNext()) {
				Entry<String, Long> e = it.next();
				if (now >= e.getValue()) {
					String key = e.getKey();
					it.remove();
					GlassConfig.save();
					boolean clock = key.startsWith("clock:");
					if (clock ? c.clockReady : c.ubikReady) {
						if (clock) {
							Titles.show("TIME CLOCK", key.substring("clock:".length()) + " can be warped again", 16766827);
						} else {
							Titles.show("SPLIT OR STEAL", "Ubik's Cube is ready", 11833087);
						}

						mc.player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value(), 0.6F, 1.2F);
						return;
					}

					return;
				}
			}
		}
	}
}
