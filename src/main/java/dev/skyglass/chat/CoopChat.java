package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * The SkyBlock co-op chat (5.8.2, asked for): a message of a co-op member brings the small light blue title "New Coop Message" and a sound
 * of its own that nothing else plays; your own messages bring neither. While the chat's Co-op tab is chosen, what you type goes out with
 * Hypixel's own /cc.
 */
public final class CoopChat {
	private CoopChat() {
	}

	public static final int COLOR = 0x8CDCFF;
	static final String TITLE = "New Coop Message";
	/** "Co-op > [MVP+] Steve: text" - between the arrow and the colon other mods may add signs or write the name their way. */
	private static final Pattern LINE = Pattern.compile("^Co-?op\\s*> ([^:]{1,64}): (.*)$");
	private static final Pattern SEND = Pattern.compile("^(?:cc|coopchat) (.+)$", Pattern.CASE_INSENSITIVE);
	/** The line of your own message comes back within this time (ms). */
	private static final long ECHO = 8000;
	/** Several messages at once ring once. */
	private static final long QUIET = 700;
	private static final SoundEvent SOUND = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyglass", "coop_message"));

	private static String sent;
	private static long sentAt, rangAt;

	public static void init() {
		ClientSendMessageEvents.COMMAND.register(command -> {
			Matcher m = SEND.matcher(command);
			if (m.matches()) sent(m.group(1), System.currentTimeMillis());
		});
		ClientSendMessageEvents.CHAT.register(message -> sent(message, System.currentTimeMillis()));
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || message.isBlank() || !GlassChat.writesToCoop()) return true;
			mc.player.connection.sendCommand("cc " + message.strip());
			return false;
		});
	}

	static void sent(String text, long now) {
		sent = text.strip();
		sentAt = now;
	}

	/** Whether this is a message of a co-op member that is not you. {@code plain}: the line without colour codes, {@code me}: your name. */
	static boolean fromMember(String plain, String me, long now) {
		Matcher m = LINE.matcher(plain);
		if (!m.matches()) return false;
		if (me != null && !me.isEmpty() && Pattern.compile("(?<!\\w)" + Pattern.quote(me) + "(?!\\w)", Pattern.CASE_INSENSITIVE).matcher(m.group(1)).find()) return false;
		if (sent != null && now - sentAt < ECHO && sent.equals(m.group(2).strip())) { // your own line, the name written differently
			sent = null;
			return false;
		}
		return true;
	}

	/** From the chat pipeline: a line that is about to be shown. */
	static void onLine(String plain) {
		if (!plain.startsWith("Co")) return;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.coopTitle && !cfg.coopSound) return;
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.player == null || !fromMember(plain, mc.getUser().getName(), now)) return;
		if (cfg.coopTitle) Titles.coop(TITLE, COLOR);
		if (cfg.coopSound && now - rangAt >= QUIET) {
			rangAt = now;
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SOUND, 1f, 0.9f)); // #mc<26.4
			//#mc26.4 mc.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(SOUND), 1f, 0.9f));
		}
	}
}
