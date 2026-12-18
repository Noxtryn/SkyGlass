package dev.skyglass.garden;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.events.Reminders;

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
		long day = dayOffset(date);
		if (day < 0L) {
			return -1L;
		} else {
			long at = SbTime.yearStart(now) + day;
			return at + 1200000L <= now ? at + 446400000L : at;
		}
	}

	/** What a date line gets: " · 17:35 (in 25m)", or " · now" while the day runs. */
	static String when(long at, long now, ZoneId zone) {
		if (at <= now) return " · now";
		return " · " + CLOCK.format(Instant.ofEpochMilli(at).atZone(zone)) + " (in " + dev.skyglass.events.Reminders.left(at - now) + ")";
	}

	private static Screen lastScreen;
	private static boolean jacobMenu;

	public static void init() {
		ItemTooltipCallback.EVENT.register((ItemTooltipCallback)(stack, ctx, flag, lines) -> {
			try {
				if (!GlassConfig.get().contestTimes) {
					return;
				}

				Screen s = Minecraft.getInstance().gui.screen();
				if (s != lastScreen) {
					lastScreen = s;
					String title = s == null ? "" : Rx.noCodes(s.getTitle().getString()).strip();
					jacobMenu = title.equals("Jacob's Farming Contests");
					historyMenu = HISTORY_MENU.matcher(title).matches();
				}

				if (!jacobMenu && !historyMenu || lines.isEmpty()) {
					return;
				}

				String name = Rx.noCodes(((Component)lines.getFirst()).getString()).strip();
				ZoneId zone = ZoneId.systemDefault();
				if (historyMenu) {
					long at = historicalStart(name);
					if (at >= 0L) {
						String from = HISTORY_TIME.format(Instant.ofEpochMilli(at).atZone(zone));
						String until = HISTORY_TIME.format(Instant.ofEpochMilli(at + 1200000L).atZone(zone));
						lines.add(Component.literal(from + " – " + until).withStyle(ChatFormatting.GRAY));
					}

					return;
				}

				if (!name.equals("Upcoming Contests")) {
					return;
				}

				long now = System.currentTimeMillis();

				for (int i = 1; i < lines.size(); i++) {
					String t = ((Component)lines.get(i)).getString();
					if (t.length() <= 30) {
						long at = start(Rx.noCodes(t), now);
						if (at >= 0L) {
							lines.set(i, ((Component)lines.get(i)).copy().append(Component.literal(when(at, now, zone)).withStyle(ChatFormatting.GRAY)));
						}
					}
				}
			} catch (RuntimeException var13) {
				DebugLog.error("garden.ContestTimes:tooltip", var13);
			}
		});
	}

	private static final Pattern HISTORY = Pattern.compile("^(.+), Year ([1-9]\\d{0,6})$");

	private static final Pattern HISTORY_MENU = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Your Contests$");

	private static final DateTimeFormatter HISTORY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private static boolean historyMenu;

	static long historicalStart(String title) {
		Matcher match = HISTORY.matcher(title.strip());
		if (!match.matches()) {
			return -1L;
		} else {
			long day = dayOffset(match.group(1));
			return day < 0L ? -1L : 1560275700000L + (Integer.parseInt(match.group(2)) - 1L) * 446400000L + day;
		}
	}

	private static long dayOffset(String date) {
		Matcher m = DATE.matcher(date.strip());
		if (!m.matches()) {
			return -1L;
		} else {
			int month = -1;

			for (int i = 0; i < SbTime.MONTHS.length; i++) {
				if (SbTime.MONTHS[i].equals(m.group(1))) {
					month = i + 1;
				}
			}

			int day = Integer.parseInt(m.group(2));
			return month >= 1 && day >= 1 && day <= 31 ? SbTime.dayOfYear(month, day) : -1L;
		}
	}
}
