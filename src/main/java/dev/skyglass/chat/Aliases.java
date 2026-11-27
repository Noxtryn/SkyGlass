package dev.skyglass.chat;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

/**
 * Your own short commands and keys (1.53). {@code /sg alias d warp dungeon_hub}: typing {@code /d} sends {@code /warp dungeon_hub}
 * (anything after the short word is kept: {@code /d now} → {@code /warp dungeon_hub now}). {@code /sg bind j warp hub}: the J key sends
 * {@code /warp hub} when no menu is open (one key, one command, with the usual pause). Kept in the settings.
 */
public final class Aliases {
	private Aliases() {
	}

	public static void init() {
		ClientSendMessageEvents.MODIFY_COMMAND.register(Aliases::expand);
	}

	/** A command as typed (without the slash) → the command that is sent. */
	static String expand(String command) {
		Map<String, String> a = GlassConfig.get().aliases;
		if (a == null || a.isEmpty() || command == null) return command;
		int sp = command.indexOf(' ');
		String head = (sp < 0 ? command : command.substring(0, sp)).toLowerCase(Locale.ROOT);
		String full = a.get(head);
		if (full == null) return command;
		return sp < 0 ? full : full + command.substring(sp);
	}

	/** Sets an alias; null when it may be one, else why not. */
	public static String set(String shortWord, String command) {
		String s = shortWord.toLowerCase(Locale.ROOT).replace("/", "");
		String c = command.strip();
		if (c.startsWith("/")) c = c.substring(1);
		if (s.isEmpty() || s.equals("sg") || s.equals("skyglass") || s.contains(" ")) return "That short word cannot be used.";
		if (c.isEmpty()) return "Which command should it send?";
		GlassConfig.get().aliases.put(s, c);
		GlassConfig.save();
		return null;
	}

	public static boolean remove(String shortWord) {
		boolean had = GlassConfig.get().aliases.remove(shortWord.toLowerCase(Locale.ROOT).replace("/", "")) != null;
		if (had) GlassConfig.save();
		return had;
	}

	public static List<String> list() {
		List<String> out = new ArrayList<>();
		GlassConfig.get().aliases.forEach((k, v) -> out.add("/" + k + " → /" + v));
		out.sort(String::compareTo);
		return out;
	}

	/** Binds a key by its name ("j", "f6", "keypad.1") to a command; -1 when there is no such key. */
	public static int bind(String keyName, String command) {
		String c = command.strip();
		if (c.startsWith("/")) c = c.substring(1);
		int code;
		try {
			code = InputConstants.getKey("key.keyboard." + keyName.toLowerCase(Locale.ROOT)).getValue();
		} catch (RuntimeException e) {
			return -1;
		}
		if (code < 0 || c.isEmpty()) return -1;
		GlassConfig.get().keybinds.put(c, code);
		GlassConfig.save();
		return code;
	}

	public static boolean unbind(String command) {
		String c = command.strip();
		if (c.startsWith("/")) c = c.substring(1);
		boolean had = GlassConfig.get().keybinds.remove(c) != null;
		if (had) GlassConfig.save();
		return had;
	}

	/** Every key that sends a command (the own ones and the fixed ones), "J → /warp hub". */
	public static List<String> binds() {
		List<String> out = new ArrayList<>();
		GlassConfig.get().keybinds.forEach((cmd, key) -> {
			if (cmd.startsWith("@") || key == null || key < 0) return;
			out.add(InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString() + " → /" + cmd);
		});
		out.sort(String::compareTo);
		return out;
	}
}
