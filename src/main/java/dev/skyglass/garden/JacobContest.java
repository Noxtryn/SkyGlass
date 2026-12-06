package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/**
 * After Jacob's contest (5.2, phase 8): one title with the blocks you broke during it and your blocks per second while you farmed -
 * between Jacob's "My contest has started!" and "The Farming Contest is over!" (both lines from the owner's logs). Only when you farmed
 * in it; the count is {@link FarmingHud}'s (every block you hit on the Garden).
 * <p>
 * 6.12.2026: and a title for a personal best - what you collected, how much more than before and the fortune it gives you now. Jacob's
 * lines are the SkyHanni-REPO's (constants/regexesModern.json, MIT).
 */
public final class JacobContest {
	private JacobContest() {
	}

	static final String START = "[NPC] Jacob: My contest has started!", OVER = "[NPC] Jacob: The Farming Contest is over!";
	private static final Pattern BEST = Pattern.compile("^\\[NPC] Jacob: You collected ([\\d,]+) items! PERSONAL BEST!$"),
			BEFORE = Pattern.compile("^\\[NPC] Jacob: Your previous Personal Best was ([\\d,]+)\\.$"),
			PERK = Pattern.compile("^\\[NPC] Jacob: Your Personal Bests perk is now granting you \\+([\\d.,]+)\\D* ([A-Z][A-Za-z ]+) Fortune!$");
	private static boolean running;
	private static long breaksAt, activeAt, best, bestAt;
	private static String bestText = "";

	/** "12,345 blocks · 19.6 BPS" - the BPS left out when no time was farmed. */
	static String text(long blocks, long activeMs) {
		String b = String.format(Locale.ROOT, "%,d blocks", blocks);
		return activeMs >= 1000 ? b + String.format(Locale.ROOT, " · %.1f BPS", blocks / (activeMs / 1000.0)) : b;
	}

	/**
	 * The line under "PERSONAL BEST" as Jacob's lines come in, one after the other; null for a line that is none of them. {@code had}: the line
	 * so far ("" at the first), {@code best}: what was collected (from the first line).
	 */
	static String best(String plain, String had, long best) {
		Matcher m = BEST.matcher(plain);
		if (m.matches()) return m.group(1) + " collected";
		if ((m = BEFORE.matcher(plain)).matches()) {
			long before = Long.parseLong(m.group(1).replace(",", ""));
			return had + (before > 0 && best > before ? String.format(Locale.ROOT, "  ·  +%.1f%%", (best - before) * 100.0 / before) : "");
		}
		return (m = PERK.matcher(plain)).matches() ? had + (had.isEmpty() ? "" : "  ·  ") + "+" + m.group(1) + " " + m.group(2) + " Fortune" : null;
	}

	private static void bestLine(String plain) {
		if (!GlassConfig.get().contestSummary) return;
		long now = System.currentTimeMillis();
		if (now - bestAt > 10_000) {
			bestText = "";
			best = 0;
		}
		Matcher m = BEST.matcher(plain);
		if (m.matches()) best = Long.parseLong(m.group(1).replace(",", ""));
		String t = best(plain, bestText, best);
		if (t == null) return;
		bestAt = now;
		bestText = t;
		Titles.show("PERSONAL BEST", t, 0xFFD76B);
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String text = message.getString();
				if (!text.contains("Jacob")) return;
				String plain = Rx.noCodes(text).strip();
				if (plain.equals(START)) {
					running = true;
					breaksAt = FarmingHud.breaks();
					activeAt = FarmingHud.activeMs();
				} else if (plain.equals(OVER) && running) {
					running = false;
					long blocks = FarmingHud.breaks() - breaksAt;
					if (blocks > 0 && GlassConfig.get().contestSummary) Titles.show("CONTEST OVER", text(blocks, FarmingHud.activeMs() - activeAt), 0xFFD76B);
				} else bestLine(plain);
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
	}
}
