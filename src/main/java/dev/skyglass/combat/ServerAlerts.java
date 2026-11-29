package dev.skyglass.combat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/**
 * Server things: a title when the server you are on is about to close (the board counts it down), a note when you are sent to a server you
 * were on a short while ago, and after being kicked while joining, a title the moment you may try again (Hypixel makes you wait a minute).
 */
public final class ServerAlerts {
	private ServerAlerts() {
	}

	private static final Pattern SENDING = Pattern.compile("^Sending to server (\\S+)\\.\\.\\.$");
	private static final Pattern CLOSING = Pattern.compile("Server closing: (\\d+):(\\d+)");
	/** Hypixel's chat line about a restart ("You have 60 seconds to warp out! CLICK to warp now!"): hidden (ChatFilter), our title says it. */
	private static final Pattern WARP_OUT = Pattern.compile("^You have (\\d+) (seconds?|minutes?) to warp out!");
	private static final Map<String, Long> VISITED = new HashMap<>();
	private static long kickedAt;
	private static int lastWarn = -1;
	private static long warpOutAt;
	private static boolean broodAlive;
	private static int cookieWarned;
	private static String lastCookie = "";
	private static final Pattern COOKIE_DAYS = Pattern.compile("^\\d+d\\b"), COOKIE_SHORT = Pattern.compile("^(?=\\d)(?:\\d+h ?)?(?:\\d+m ?)?(?:\\d+s)?$");

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		Matcher m = SENDING.matcher(t);
		if (m.matches() && cfg.lastServers) {
			long now = System.currentTimeMillis();
			Long at = VISITED.put(m.group(1), now);
			if (at != null && now - at < 10 * 60_000) {
				long min = (now - at) / 60_000, sec = (now - at) / 1000 % 60;
				dev.skyglass.gui.LuckShow.say("Server " + m.group(1) + ": you were here " + (min > 0 ? min + "m " : "") + sec + "s ago", 0x9CA8BC);
			}
		}
		// a restart is announced: our title at once, also where the board does not count it down (Hypixel's chat lines are hidden)
		if (cfg.serverCloseTitle && t.startsWith("You have ")) {
			Matcher w = WARP_OUT.matcher(t);
			if (w.find()) {
				int left = Integer.parseInt(w.group(1)) * (w.group(2).startsWith("minute") ? 60 : 1);
				warpOutAt = System.currentTimeMillis();
				if (lastWarn < 0 || lastWarn > left) {
					lastWarn = left;
					Titles.show("SERVER CLOSING", "in " + (left >= 60 ? left / 60 + ":" + String.format("%02d", left % 60) : left + "s"), 0xFF6A5C);
				}
			}
		}
		if (cfg.kickTimer && (t.equals("You were kicked while joining that server!") || t.startsWith("There was a problem joining SkyBlock"))) kickedAt = System.currentTimeMillis();
	}

	public static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (kickedAt > 0 && System.currentTimeMillis() - kickedAt > 60_000) {
			kickedAt = 0;
			Titles.show("REJOIN", "you can join SkyBlock again", 0x6BE68A);
		}
		// the Broodmother in the Spider's Den: a title the moment the tab list says she is alive
		dev.skyglass.board.TabInfo tab = BoardReader.tab();
		if (cfg.broodmotherAlert && tab != null) {
			String b = tab.kv.get("broodmother");
			boolean alive = b != null && b.toLowerCase(java.util.Locale.ROOT).startsWith("alive");
			if (alive && !broodAlive) Titles.show("BROODMOTHER", "has spawned", 0xFF5555);
			broodAlive = alive;
		}
		// the booster cookie running out: once when it has less than a day left, once when it is gone
		if (cfg.cookieReminder && tab != null) {
			String ck = tab.kv.get("cookie buff");
			if (ck == null || ck.isBlank()) {
				java.util.List<String> sec = tab.sections.get("cookie buff");
				ck = sec == null || sec.isEmpty() ? null : sec.get(0);
			}
			if (ck != null && !ck.equals(lastCookie)) { // only when the line changed, not every tick
				lastCookie = ck;
				String v = ck.toLowerCase(java.util.Locale.ROOT).strip();
				// only a real cookie line counts: "not active", a time with days, or a time without ("5h 12m"). On some islands another
				// line stands in that place of the tab list - it made the title come at every travel (1.56.10)
				int state = v.contains("not active") ? 2 : COOKIE_DAYS.matcher(v).find() ? 0 : COOKIE_SHORT.matcher(v).matches() ? 1 : -1;
				if (state > cookieWarned) {
					Titles.show("BOOSTER COOKIE", state == 2 ? "not active" : "runs out in " + ck.strip(), 0xFFAA00);
					cookieWarned = state;
				}
				if (state == 0) cookieWarned = 0;
			}
		}
		if (!cfg.serverCloseTitle || mc.player == null) return;
		int left = -1;
		dev.skyglass.board.BoardState st = BoardReader.state();
		if (st == null) return;
		for (String line : st.lines) {
			Matcher m = CLOSING.matcher(line);
			if (m.find()) left = Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
		}
		if (left < 0) {
			if (System.currentTimeMillis() - warpOutAt > 5000) lastWarn = -1; // not right after the chat line said it: the board follows a moment later
			return;
		}
		int[] marks = {120, 60, 30, 10, 5};
		for (int w : marks) {
			if (left <= w && (lastWarn < 0 || lastWarn > w)) {
				lastWarn = w;
				Titles.show("SERVER CLOSING", "in " + (left >= 60 ? left / 60 + ":" + String.format("%02d", left % 60) : left + "s"), 0xFF6A5C);
				break;
			}
		}
	}

}
