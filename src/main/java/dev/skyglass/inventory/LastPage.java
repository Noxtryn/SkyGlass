package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

/**
 * "/bp -" and "/ec -" (5.2, phase 4): the backpack or Ender Chest page you had open last. SkyGlass notes the page from the menu's title
 * ("Large Backpack (Slot #3)", "Ender Chest (2/9)") and sends "/bp 3" or "/ec 2" instead. Before any page was seen it sends the command
 * without the dash.
 */
public final class LastPage {
	private LastPage() {
	}

	private static final Pattern BACKPACK = Pattern.compile("^.*Backpack.*?\\s*\\(Slot #(\\d+)\\)$"), ENDER = Pattern.compile("^Ender Chest[^()]*\\((\\d+)/\\d+\\)$");
	private static final Pattern DASH = Pattern.compile("^(bp|backpack|ec|enderchest)\\s+-$", Pattern.CASE_INSENSITIVE);

	/** {"bp" or "ec", page} for a storage page's title, or null. */
	static Object[] page(String title) {
		String t = title.strip();
		Matcher m = BACKPACK.matcher(t);
		if (m.find()) return new Object[] {"bp", Integer.parseInt(m.group(1))};
		m = ENDER.matcher(t);
		if (m.find()) return new Object[] {"ec", Integer.parseInt(m.group(1))};
		return null;
	}

	/** The command to send for a typed one: "bp -" with page 3 seen -> "bp 3"; any other command as it is. */
	static String expand(String command, int bp, int ec) {
		Matcher m = DASH.matcher(command.strip());
		if (!m.find()) return command;
		String word = m.group(1).toLowerCase(Locale.ROOT);
		int page = word.startsWith("b") ? bp : ec;
		return page > 0 ? word + " " + page : word;
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			Object[] p = page(dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()));
			if (p == null) return;
			GlassConfig c = GlassConfig.get();
			int n = (Integer) p[1];
			if (p[0].equals("bp")) c.lastBackpack = n;
			else c.lastEnderPage = n;
		});
		ClientSendMessageEvents.MODIFY_COMMAND.register(command -> {
			GlassConfig c = GlassConfig.get();
			return c.lastPageCommand && command != null ? expand(command, c.lastBackpack, c.lastEnderPage) : command;
		});
	}
}
