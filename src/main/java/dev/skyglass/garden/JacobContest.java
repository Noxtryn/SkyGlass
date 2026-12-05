package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/**
 * After Jacob's contest (5.2, phase 8): one title with the blocks you broke during it and your blocks per second while you farmed -
 * between Jacob's "My contest has started!" and "The Farming Contest is over!" (both lines from the owner's logs). Only when you farmed
 * in it; the count is {@link FarmingHud}'s (every block you hit on the Garden).
 */
public final class JacobContest {
	private JacobContest() {
	}

	static final String START = "[NPC] Jacob: My contest has started!", OVER = "[NPC] Jacob: The Farming Contest is over!";
	private static boolean running;
	private static long breaksAt, activeAt;

	/** "12,345 blocks · 19.6 BPS" - the BPS left out when no time was farmed. */
	static String text(long blocks, long activeMs) {
		String b = String.format(Locale.ROOT, "%,d blocks", blocks);
		return activeMs >= 1000 ? b + String.format(Locale.ROOT, " · %.1f BPS", blocks / (activeMs / 1000.0)) : b;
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
				}
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
	}
}
