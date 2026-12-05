package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Rx;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;

/**
 * A warp that waits instead of getting lost (5.2, phase 11): when the server answers your own warp command with its cooldown - "You may
 * only use this command after 4s on the server!" or "Command Failed: This command is on cooldown! Try again in about a second!" (both
 * from the owner's logs) - the same command is sent once more when the wait is over. Only your own warp commands (/warp ..., /is,
 * /hub, /visit ...), at most twice for one command; nothing is sent that you did not type.
 */
public final class WarpRetry {
	private WarpRetry() {
	}

	private static final Pattern AFTER = Pattern.compile("^You may only use this command after (\\d+)s on the server!$");
	private static final String COOLDOWN = "Command Failed: This command is on cooldown! Try again in about a second!";
	static final int MAX_TRIES = 2;

	private static String last;
	private static long lastAt, resendAt;
	private static int tries;

	/** Whether a command (without its "/") is a warp of yours. */
	static boolean warp(String cmd) {
		String c = cmd.strip().toLowerCase(Locale.ROOT);
		return c.equals("warp") || c.startsWith("warp ") || c.equals("is") || c.equals("hub") || c.startsWith("visit ");
	}

	/** How long to wait after an answer of the server, in ms; -1 when the line is no such answer. */
	static long wait(String plain) {
		Matcher m = AFTER.matcher(plain);
		if (m.matches()) return Integer.parseInt(m.group(1)) * 1000L + 300;
		return plain.equals(COOLDOWN) ? 1200 : -1;
	}

	public static void init() {
		ClientSendMessageEvents.COMMAND.register(cmd -> {
			if (!warp(cmd)) return;
			long now = System.currentTimeMillis();
			if (!cmd.equals(last) || now - lastAt > 15_000) tries = 0; // a new warp - not the one sent again
			last = cmd;
			lastAt = now;
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay || last == null || !GlassConfig.get().warpRetry) return;
			String text = message.getString();
			if (!text.contains("command")) return;
			long w = wait(Rx.noCodes(text).strip());
			long now = System.currentTimeMillis();
			if (w < 0 || now - lastAt > 3000 || tries >= MAX_TRIES) return;
			tries++;
			resendAt = now + w;
			dev.skyglass.gui.LuckShow.say("/" + last + " again in " + Math.max(1, Math.round(w / 1000.0)) + "s", 0x62C4FF);
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (resendAt == 0 || System.currentTimeMillis() < resendAt) return;
			resendAt = 0;
			if (mc.player != null && mc.getConnection() != null && last != null) mc.player.connection.sendCommand(last);
		});
	}
}
