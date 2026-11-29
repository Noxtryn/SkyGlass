package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * SkyBlock's own calendar ("Calendar and Events" in the SkyBlock menu) in your own time: in the tooltips of its items "Starts in: 1d 2h 3m"
 * becomes the moment on your computer's clock. (The event list card that once stood next to the menu is gone, 1.56.29: it was no longer
 * drawn anywhere.)
 */
public final class EventPanel {
	private EventPanel() {
	}

	public static void init() {
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (GlassConfig.get().eventPanel && isCalendar(Minecraft.getInstance().gui.screen())) {
					localTimes(lines);
					if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("tip.events.EventPanel");
				}
			} catch (RuntimeException dbgEx) {
				dev.skyglass.debug.DebugLog.error("events.EventPanel:27", dbgEx);
				// an odd tooltip stays as it is
			}
		});
	}

	static boolean isCalendar(Screen s) {
		return s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> && s.getTitle().getString().toLowerCase(Locale.ROOT).contains("calendar");
	}

	private static final java.util.regex.Pattern IN = java.util.regex.Pattern.compile("(Starts|Ends|Starting|Ending) in:? ?((?:\\d+[dhms] ?)+)", java.util.regex.Pattern.CASE_INSENSITIVE);

	/**
	 * In the tooltips of SkyBlock's calendar, "Starts in: 1d 2h 3m" becomes "Starts: Fri 27.11. 04:55" - the moment on your computer's
	 * clock (its time zone and language) - and "Ends in: ..." becomes "Ends: ...".
	 */
	public static void localTimes(List<Component> lines) {
		ZoneId zone = ZoneId.systemDefault();
		DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEE dd.MM. HH:mm", Locale.getDefault());
		long now = System.currentTimeMillis();
		for (int i = 0; i < lines.size(); i++) {
			String plain = lines.get(i).getString();
			java.util.regex.Matcher m = IN.matcher(plain);
			if (!m.find()) continue;
			long ms = 0;
			for (String part : m.group(2).trim().split(" +")) {
				long n = Long.parseLong(part.substring(0, part.length() - 1));
				ms += switch (part.charAt(part.length() - 1)) {
					case 'd' -> n * 86_400_000L;
					case 'h' -> n * 3_600_000L;
					case 'm' -> n * 60_000L;
					default -> n * 1000L;
				};
			}
			String word = m.group(1).toLowerCase(Locale.ROOT).startsWith("end") ? "Ends" : "Starts";
			String at = Instant.ofEpochMilli(now + ms).atZone(zone).format(fmt);
			String lead = plain.substring(0, m.start()); // keep any indent in front of it
			lines.set(i, Component.literal(lead + word + ": ").withStyle(ChatFormatting.GRAY).append(Component.literal(at).withStyle(ChatFormatting.YELLOW)));
		}
	}
}
