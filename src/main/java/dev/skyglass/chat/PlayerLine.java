package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Players' chat lines, tidied (1.58, Chat > "Players' lines without brackets and rank"):
 * <pre>
 * [312] ⚔ [MVP+] Steve: hi      ->  312 ⚔ Steve: hi
 * Party > [VIP] Steve: hi        ->  Party > Steve: hi
 * From [MVP++] Steve: hi         ->  From Steve: hi
 * </pre>
 * The level keeps its colour, the name the colour of its rank; only the brackets around the level and the bought rank (VIP, MVP) go -
 * staff and YouTube ranks stay. With its switch, the game mode sign the tab list shows behind the name (Ironman ♲, Bingo Ⓑ, Stranded ☀)
 * is put behind the level. Nothing is written by SkyGlass: Hypixel's own line is shown with fewer characters, its colours, clicks and
 * hover texts as they came. A line that does not look exactly like one of the three stays as it is.
 */
public final class PlayerLine {
	private PlayerLine() {
	}

	private static final String RANK = "(\\[(?:VIP\\+?|MVP\\+{0,2})\\] )?";
	/** 1 = level, 2 = rank, 3 = name. An emblem may stand between the level and the rank, a sign behind the name. */
	private static final Pattern PUBLIC = Pattern.compile("^\\s*\\[(\\d{1,4})\\] (?:[^\\s\\w\\[]{1,2} )?" + RANK + "(\\w{1,16})(?: [^\\s\\w]{1,2})?: ");
	/** 1 = rank, 2 = name. A guild rank or tag may stand behind the name. */
	private static final Pattern CHANNEL = Pattern.compile("^\\s*(?:Party|Guild|Officer|Co-op) > " + RANK + "(\\w{1,16})(?: \\[[^\\]]{1,16}\\])?: ");
	private static final Pattern PRIVATE = Pattern.compile("^\\s*(?:From|To) " + RANK + "(\\w{1,16}): ");

	/** The line in its tidy form, or null when it stays as it is. {@code plain}: its text without colour codes, trimmed. */
	public static Component clean(String plain, Component c) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.chatCleanNames || plain.length() < 4) return null;
		char first = plain.charAt(0);
		if (first != '[' && first != 'P' && first != 'G' && first != 'O' && first != 'C' && first != 'F' && first != 'T') return null;
		// the line as characters, each with its style; the old § codes Hypixel writes into the text and a player's head in it (Chat Heads)
		// stay in the line but are not matched
		StringBuilder raw = new StringBuilder();
		List<Style> styles = new ArrayList<>();
		c.visit((style, text) -> {
			raw.append(text);
			for (int i = 0; i < text.length(); i++) styles.add(style);
			return Optional.empty();
		}, Style.EMPTY);
		int n = raw.length();
		StringBuilder vis = new StringBuilder(n);
		int[] at = new int[n];
		for (int i = 0; i < n; i++) {
			char ch = raw.charAt(i);
			if (ch == '§' && i + 1 < n) {
				i++;
				continue;
			}
			if (ch == LinePictures.SIGN) continue;
			at[vis.length()] = i;
			vis.append(ch);
		}
		boolean[] drop = new boolean[n];
		int iconAt = -1;
		String name;
		Matcher m = PUBLIC.matcher(vis);
		if (first == '[' && m.find()) {
			drop[at[m.start(1) - 1]] = true; // [
			drop[at[m.end(1)]] = true; // ]
			iconAt = at[m.end(1)];
			if (m.group(2) != null) for (int i = m.start(2); i < m.end(2); i++) drop[at[i]] = true;
			name = m.group(3);
		} else {
			m = first == 'F' || first == 'T' ? PRIVATE.matcher(vis) : CHANNEL.matcher(vis);
			if (first == '[' || !m.find() || m.group(1) == null) return null; // no rank in it: nothing to take away
			for (int i = m.start(1); i < m.end(1); i++) drop[at[i]] = true;
			name = m.group(2);
		}
		Object[] icon = iconAt >= 0 && cfg.chatModeIcons ? modeOf(name) : null;
		if (icon != null && vis.indexOf((String) icon[0]) >= 0) icon = null; // the line says it already
		MutableComponent out = Component.empty();
		StringBuilder run = new StringBuilder();
		Style runStyle = null;
		for (int i = 0; i < n; i++) {
			if (i == iconAt && icon != null) {
				if (run.length() > 0) out.append(Component.literal(run.toString()).withStyle(runStyle));
				run.setLength(0);
				out.append(Component.literal(" " + icon[0]).withStyle(Style.EMPTY.withColor((Integer) icon[1])));
			}
			if (drop[i]) continue;
			Style s = styles.get(i);
			if (run.length() > 0 && !s.equals(runStyle)) {
				out.append(Component.literal(run.toString()).withStyle(runStyle));
				run.setLength(0);
			}
			runStyle = s;
			run.append(raw.charAt(i));
		}
		if (run.length() > 0) out.append(Component.literal(run.toString()).withStyle(runStyle));
		return out;
	}

	// ------------------------------------------------------------------------------------------------ game mode signs

	private static final String SIGNS = "♲Ⓑ☀";
	private static final Pattern TAB_PLAYER = Pattern.compile("^\\s*\\[\\d{1,4}\\] (\\w{2,16})\\b(.*)$");
	/** Name -> {sign, colour}, from the tab list's player lines; read again at most every five seconds, and only when a line asks. */
	private static Map<String, Object[]> modes = Map.of();
	private static long modesAt;

	private static Object[] modeOf(String name) {
		long now = System.currentTimeMillis();
		if (now - modesAt > 5000) {
			modesAt = now;
			Map<String, Object[]> out = new HashMap<>();
			ClientPacketListener con = Minecraft.getInstance().getConnection();
			if (con != null) for (PlayerInfo p : con.getOnlinePlayers()) {
				Component d = p.getTabListDisplayName();
				if (d == null) continue;
				String text = dev.skyglass.util.Rx.noCodes(d.getString());
				Matcher m = TAB_PLAYER.matcher(text);
				if (!m.matches()) continue;
				String rest = m.group(2);
				for (int i = 0; i < rest.length(); i++) {
					char ch = rest.charAt(i);
					if (SIGNS.indexOf(ch) < 0) continue;
					String sign = String.valueOf(ch);
					// the sign's own colour in the tab list (grey when its colour is an old § code)
					Integer col = d.visit((style, t) -> t.contains(sign) && style.getColor() != null ? Optional.of(style.getColor().getValue()) : Optional.<Integer>empty(), Style.EMPTY).orElse(0xAAAAAA);
					out.put(m.group(1), new Object[] {sign, col});
					break;
				}
			}
			modes = out;
		}
		return modes.get(name);
	}
}
