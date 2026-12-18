package dev.skyglass.board;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.util.Rx;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

/**
 * Your potion effects (1.56.20, the open "potion timer"): SkyBlock writes them into the footer under the tab list ("Active Effects",
 * how many, and how long your God Potion lasts). SkyGlass reads the footer whenever the server sends it - the tab list does not need to
 * be open - and puts one row on the board: "God Potion 11h 32m" or "Effects 12", orange in the last ten minutes. The time counts down
 * between two footers. Read leniently, since the footer's wording was not dumped: any "God Potion ... <time>" and any "<n> active
 * effects" count.
 */
public final class Effects {
	private Effects() {
	}

	private static final Pattern GOD = Pattern.compile("(?i)god potion\\D*?((?:\\d+[dhms]\\s*)+|\\d+(?::\\d{1,2}){1,3})");
	private static final Pattern COUNT = Pattern.compile("(?i)(\\d+)\\s+active effects?");
	private static final Pattern NONE = Pattern.compile("(?i)no (?:active )?effects");
	private static final Pattern PART = Pattern.compile("(\\d+)([dhms])");

	private static long godUntil, seenAt;
	private static int count = -1;

	/** The footer the server sent (PlayerTabOverlay.setFooter). */
	public static void onFooter(Component footer) {
		if (footer == null) return;
		String t = dev.skyglass.util.Rx.noCodes(footer.getString()).replace('\n', ' ');
		long now = System.currentTimeMillis();
		Matcher g = GOD.matcher(t);
		long secs = g.find() ? seconds(g.group(1)) : -1;
		godUntil = secs > 0 ? now + secs * 1000 : 0;
		Matcher c = COUNT.matcher(t);
		if (c.find()) count = Integer.parseInt(c.group(1));
		else if (NONE.matcher(t).find()) count = 0;
		else if (!t.toLowerCase(Locale.ROOT).contains("effect")) count = -1; // a footer without the effects block
		seenAt = now;
	}

	/** "11h 32m 5s" or "11:32:05" in seconds. */
	static long seconds(String s) {
		long total = 0L;
		if (!s.contains(":")) {
			Matcher m = PART.matcher(s);

			while (m.find()) {
				long v = Long.parseLong(m.group(1));
				String var10 = m.group(2);

				total += switch (var10) {
					case "d" -> v * 86400L;
					case "h" -> v * 3600L;
					case "m" -> v * 60L;
					default -> v;
				};
			}

			return total;
		} else {
			for (String p : s.trim().split(":")) {
				total = total * 60L + Long.parseLong(p.trim());
			}

			return total;
		}
	}

	private static boolean warned;
	private static int ticks;

	public static void init() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++ticks % 20 == 0) warn(mc);
		});
	}

	/**
	 * (1.58) Once, when your God Potion has the chosen minutes left: a title - you have to drink the next one. Looked at once a second,
	 * only while the switch is on; a potion with more time left arms it again.
	 */
	private static void warn(net.minecraft.client.Minecraft mc) {
		dev.skyglass.config.GlassConfig cfg = dev.skyglass.config.GlassConfig.get();
		if (!cfg.effectAlert || mc.player == null) return;
		BoardState st = BoardReader.state();
		if (st == null || !st.skyblock) return;
		long now = System.currentTimeMillis();
		readTab(now);
		if (seenAt == 0 || now - seenAt > 60_000L || godUntil <= now) return; // nothing fresh, or no potion running
		long left = godUntil - now;
		if (left > cfg.effectAlertMinutes * 60_000L) {
			warned = false;
			return;
		}
		if (warned) return;
		warned = true;
		long s = left / 1000;
		dev.skyglass.gui.LuckShow.alert("God Potion", (s >= 60 ? s / 60 + " min" : s + " s") + " left", 0xFFB454);
	}

	private static long tabAt;

	/**
	 * The tab list's own widget "Active Effects: (36)" with its lines (1.57.0: on Hypixel the effects stand there - the board dump of 28.11.
	 * - and the footer may not carry them). Read at most every two seconds; a God Potion line in it sets the time.
	 */
	private static void readTab(long now) {
		if (now - tabAt < 2000) return;
		tabAt = now;
		TabInfo tab = BoardReader.tab();
		if (tab == null) return;
		int n = tab.count("active effects");
		if (n < 0) return;
		count = n;
		seenAt = now;
		for (String l : tab.lines("active effects")) {
			Matcher g = GOD.matcher(l);
			if (!g.find()) continue;
			long secs = seconds(g.group(1));
			if (secs > 0) godUntil = now + secs * 1000;
			break;
		}
	}

	/** The row's value ("11h 32m", "12"), or null when nothing is known (nothing read for ten minutes, or no effects at all). */
	public static String value() {
		long now = System.currentTimeMillis();
		readTab(now);
		if (seenAt == 0 || now - seenAt > 10 * 60_000L) return null;
		if (godUntil > now) {
			long s = (godUntil - now) / 1000;
			return s >= 3600 ? s / 3600 + "h " + s % 3600 / 60 + "m" : s / 60 + "m " + s % 60 + "s";
		}
		return count > 0 ? String.valueOf(count) : null;
	}

	/** The row's label: "God Potion" while one runs, else "Effects". */
	public static String label() {
		return godUntil > System.currentTimeMillis() ? "God Potion" : "Effects";
	}

	/** Whether the God Potion runs out within ten minutes (the row turns orange). */
	public static boolean low() {
		long left = godUntil - System.currentTimeMillis();
		return left > 0 && left < 10 * 60_000L;
	}
}
