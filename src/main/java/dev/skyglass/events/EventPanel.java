package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * SkyBlock's own calendar ("Calendar and Events" in the SkyBlock menu) in your own time: in the tooltips of its items "Starts in: 1d 2h 3m"
 * becomes the moment on your computer's clock. The event list card ({@link #render}) is kept for other uses but no longer drawn next to the menu.
 */
public final class EventPanel {
	private EventPanel() {
	}

	private static final int W = 212;
	private static final int ROW = 12;

	private record Line(SbEvents.Event event, List<SbEvents.Slot> slots) {
	}

	public static void init() {
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (GlassConfig.get().eventPanel && isCalendar(Minecraft.getInstance().gui.screen())) localTimes(lines);
			} catch (RuntimeException ignored) {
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

	public static void render(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (!isCalendar(screen) || !GlassConfig.get().eventPanel) return;
		int[] box = ((GlassContainers.Access) screen).skyglass$box();
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		long now = System.currentTimeMillis();
		List<Line> lines = new ArrayList<>();
		for (SbEvents.Event e : SbEvents.ALL) lines.add(new Line(e, e.rule().next(now, 3)));
		lines.removeIf(l -> l.slots().isEmpty());
		// running events first, then by how soon they start
		lines.sort(Comparator.comparingLong(l -> l.slots().get(0).running(now) ? Long.MIN_VALUE + l.slots().get(0).end() : l.slots().get(0).start()));

		int h = 8 + 11 + 12 + lines.size() * ROW + 6;
		int x = box[0] + box[2] + 6; // right of the menu, or left of it when the screen is too narrow
		if (x + W > screen.width - 2) x = box[0] - W - 6;
		if (x < 2) return;
		int y = Math.max(4, Math.min(box[1], screen.height - h - 4));
		GlassKit.pane(g, x, y, W, h, Math.max(4, GlassConfig.get().cornerRadius));

		SbTime.Date d = SbTime.at(now);
		Glass.text(g, font, "SkyBlock events", x + 7, y + 6, 0xFFFFFFFF);
		String yr = "Year " + d.year();
		Glass.text(g, font, yr, x + W - 7 - font.width(yr), y + 6, 0xFF9AA4B4);
		String today = d.text() + "  " + d.clock();
		Glass.text(g, font, today, x + 7, y + 18, 0xFFC9D3E3);
		g.fill(x + 7, y + 29, x + W - 7, y + 30, Glass.argb(0x55, GlassConfig.get().accent));

		ZoneId zone = ZoneId.systemDefault();
		DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault());
		DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault());
		LocalDate todayLocal = LocalDate.now(zone);
		int ry = y + 33;
		Line hovered = null;
		for (Line l : lines) {
			SbEvents.Slot s = l.slots().get(0);
			boolean running = s.running(now);
			boolean hover = mouseX >= x + 3 && mouseX < x + W - 3 && mouseY >= ry - 1 && mouseY < ry + ROW - 1;
			if (hover) {
				hovered = l;
				Glass.round(g, x + 3, ry - 2, W - 6, ROW, 3, 0x22FFFFFF);
			}
			if (running) Glass.round(g, x + 3, ry - 2, W - 6, ROW, 3, Glass.argb(0x30, 0x6CFF8A));
			g.pose().pushMatrix();
			g.pose().translate(x + 6, ry - 1);
			g.pose().scale(0.625f, 0.625f);
			g.item(new ItemStack(l.event().icon()), 0, 0);
			g.pose().popMatrix();
			String right;
			int rc;
			if (running) {
				right = "now, " + span(s.end() - now) + " left";
				rc = 0xFF7CFF9A;
			} else {
				ZonedDateTime at = Instant.ofEpochMilli(s.start()).atZone(zone);
				String when = at.toLocalDate().equals(todayLocal) ? at.format(timeFmt) : at.format(dayFmt);
				right = when + "  " + span(s.start() - now);
				rc = 0xFFDCE3EE;
			}
			int nameMax = W - 19 - 7 - font.width(right) - 6;
			String name = Glass.ellipsize(font, l.event().name(), nameMax);
			Glass.text(g, font, name, x + 19, ry, Glass.argb(0xFF, Glass.lighten(l.event().color(), 0.25f)));
			Glass.text(g, font, right, x + W - 7 - font.width(right), ry, rc);
			ry += ROW;
		}
		if (hovered != null) {
			List<Component> tip = new ArrayList<>();
			tip.add(Component.literal(hovered.event().name()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
			DateTimeFormatter full = DateTimeFormatter.ofPattern("EEE dd.MM. HH:mm", Locale.getDefault());
			for (SbEvents.Slot s : hovered.slots()) {
				ZonedDateTime a = Instant.ofEpochMilli(s.start()).atZone(zone);
				String line = a.format(full) + (s.end() > s.start() ? " - " + Instant.ofEpochMilli(s.end()).atZone(zone).format(timeFmt) : "");
				SbTime.Date sd = SbTime.at(s.start());
				tip.add(Component.literal(line).withStyle(s.running(now) ? ChatFormatting.GREEN : ChatFormatting.GRAY)
						.append(Component.literal("  (" + sd.text() + ")").withStyle(ChatFormatting.DARK_GRAY)));
			}
			tip.add(Component.literal("Times in your computer's time zone (" + zone.getId() + ")").withStyle(ChatFormatting.DARK_GRAY));
			g.setTooltipForNextFrame(font, tip, Optional.empty(), mouseX, mouseY);
		}
	}

	/** "2h 13m", "3d 4h", "45s". */
	static String span(long ms) {
		long s = Math.max(0, ms / 1000);
		long d = s / 86400;
		long h = s % 86400 / 3600;
		long m = s % 3600 / 60;
		if (d > 0) return d + "d " + h + "h";
		if (h > 0) return h + "h " + m + "m";
		if (m > 0) return m + "m";
		return s + "s";
	}
}
