package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.events.SbTime;
import dev.skyglass.util.Rx;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Jacob's next contests in your own time (6.12.2026, docs/PHASES-53.md phase 2): in "Jacob's Farming Contests" the item "Upcoming
 * Contests" names SkyBlock days ("Summer 4th", recorded on the server). Each of them gets the real time it starts and how long until
 * then - "Summer 4th · 17:35 (in 25m)" - or "now" while that day runs (a contest lasts the whole SkyBlock day, 20 minutes).
 */
public final class ContestTimes {
	private ContestTimes() {
	}

	/** "Summer 4th", "Early Spring 1st", "Late Winter 31st". */
	private static final Pattern DATE = Pattern.compile("^((?:Early |Late )?(?:Spring|Summer|Autumn|Winter)) (\\d{1,2})(?:st|nd|rd|th)$");
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	/** When the SkyBlock day {@code date} starts next - the running one while it is that day; -1 for text that names no day. */
	static long start(String date, long now) {
		Matcher m = DATE.matcher(date.strip());
		if (!m.matches()) return -1;
		int month = -1;
		for (int i = 0; i < SbTime.MONTHS.length; i++) if (SbTime.MONTHS[i].equals(m.group(1))) month = i + 1;
		int day = Integer.parseInt(m.group(2));
		if (month < 1 || day < 1 || day > 31) return -1;
		long at = SbTime.yearStart(now) + SbTime.dayOfYear(month, day);
		if (at + SbTime.DAY_MS <= now) at += SbTime.YEAR_MS; // over for this year: the next one
		return at;
	}

	/** What a date line gets: " · 17:35 (in 25m)", or " · now" while the day runs. */
	static String when(long at, long now, ZoneId zone) {
		if (at <= now) return " · now";
		return " · " + CLOCK.format(Instant.ofEpochMilli(at).atZone(zone)) + " (in " + dev.skyglass.events.Reminders.left(at - now) + ")";
	}

	private static Screen lastScreen;
	private static boolean jacobMenu;

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (!GlassConfig.get().contestTimes) return;
				Screen s = Minecraft.getInstance().gui.screen();
				if (s != lastScreen) { // asked once per screen
					lastScreen = s;
					jacobMenu = s != null && Rx.noCodes(s.getTitle().getString()).strip().equals("Jacob's Farming Contests");
				}
				if (!jacobMenu || lines.isEmpty() || !Rx.noCodes(lines.get(0).getString()).strip().equals("Upcoming Contests")) return;
				long now = System.currentTimeMillis();
				ZoneId zone = ZoneId.systemDefault();
				for (int i = 1; i < lines.size(); i++) {
					String t = lines.get(i).getString();
					if (t.length() > 30) continue; // a date is a short line
					long at = start(Rx.noCodes(t), now);
					if (at < 0) continue;
					lines.set(i, lines.get(i).copy().append(Component.literal(when(at, now, zone)).withStyle(ChatFormatting.GRAY)));
				}
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("garden.ContestTimes:tooltip", e);
				// an odd line never breaks the tooltip
			}
		});
	}
}
