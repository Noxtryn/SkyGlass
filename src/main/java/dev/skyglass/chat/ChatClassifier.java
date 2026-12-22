package dev.skyglass.chat;

import java.util.function.IntSupplier;
import java.util.regex.Pattern;

/**
 * Decides which Hypixel chat channel a line belongs to, purely from its text. Anything that is not clearly a party, guild
 * or public player line (NPC dialogue, private messages, system noise) returns null and is only shown in the All tab.
 */
public final class ChatClassifier {
	private ChatClassifier() {
	}

	private static final int GRAY = 0xAAAAAA;

	private static final Pattern PARTY_LINE = Pattern.compile(
			"^Party\\s*>|"
					+ "\\bjoined the party\\b|\\bhas left the party\\b|\\bleft the party\\b|\\bthe party was disbanded\\b|"
					+ "\\bdisbanded the party\\b|\\binvited .{1,40} to (?:the|your) party\\b|\\binvited you to join their party\\b|"
					+ "\\bhas been removed from the party\\b|\\bremoved .{1,40} from the party\\b|^You have joined .{1,40}'s? party\\b|"
					+ "^Party (?:Members|Leader|Moderators)\\b|\\bpromoted .{1,40} to Party\\b|\\btransferred the party\\b|"
					+ "^You (?:are not|aren't) in a party\\b|^You have 60 seconds to accept\\b|\\bClick here to join\\b|\\bthe party leader\\b");
	private static final Pattern GUILD_LINE = Pattern.compile("^(?:Guild|Officer)\\s*>");
	private static final Pattern COOP_LINE = Pattern.compile("^Co-?op\\s*>");
	private static final Pattern CHANNEL_SWITCH = Pattern.compile("^You are now in the (ALL|PARTY|GUILD|OFFICER) channel");

	/** "[301] [MVP+] Name: msg", the SkyBlock level in front is always there in SkyBlock public chat. */
	private static final String NAME = "[A-Za-z0-9_]{1,16}(?:\\s+\\S{1,2})?:\\s";
	private static final Pattern PUBLIC_LEVEL = Pattern.compile("^\\[\\d{1,4}\\]\\s+(?:\\[[^\\]]{2,16}\\]\\s+)?" + NAME);
	private static final Pattern PUBLIC_RANK = Pattern.compile(
			"^\\[(?:VIP\\+?|MVP\\+{0,2}|YOUTUBE|PIG\\+{0,3}|MOD|HELPER|ADMIN|GM|OWNER|SLOTH|BUILD TEAM|EVENTS|APPLE)\\]\\s+" + NAME);
	private static final Pattern PUBLIC_TIDY = Pattern.compile("^\\d{1,4}\\s+(?:[^\\s\\w\\[]{1,2}\\s+){0,2}" + NAME);
	private static final Pattern PUBLIC_PLAIN =Pattern.compile("^" + NAME);
	/** Lines that are never a player's public chat; the ad filter (ChatFilter) leaves them alone too. "[NPC]" has no word boundary after its bracket. */
	static final Pattern NOT_PUBLIC = Pattern.compile("^(?:(?:From|To|Party|Guild|Officer|Co-?op|Friend)\\b|\\[NPC\\])");

	/**
	 * @param text       the line without formatting codes
	 * @param firstColor lazily gives the colour (0xRRGGBB, or -1) of the first visible character; only asked for plain
	 *                   "Name: message" lines, where unranked players are written in gray
	 */
	public static ChatChannel classify(String text, IntSupplier firstColor) {
		if (text == null || text.isEmpty()) return null;
		if (GUILD_LINE.matcher(text).find()) return ChatChannel.GUILD;
		if (COOP_LINE.matcher(text).find()) return ChatChannel.COOP;
		var sw = CHANNEL_SWITCH.matcher(text);
		if (sw.find()) {
			return switch (sw.group(1)) {
				case "PARTY" -> ChatChannel.PARTY;
				case "GUILD", "OFFICER" -> ChatChannel.GUILD;
				default -> ChatChannel.PUBLIC;
			};
		}
		if (PARTY_LINE.matcher(text).find()) return ChatChannel.PARTY;
		if (NOT_PUBLIC.matcher(text).find()) return null;
		if (PUBLIC_LEVEL.matcher(text).find() || PUBLIC_RANK.matcher(text).find()) return ChatChannel.PUBLIC;
		// 1.58: a public line as chat/PlayerLine tidies it ("312 ⚔ Steve: hi") - only looked for while that is switched on
		if (dev.skyglass.config.GlassConfig.get().chatCleanNames && PUBLIC_TIDY.matcher(text).find()) return ChatChannel.PUBLIC;
		if (PUBLIC_PLAIN.matcher(text).find() && firstColor.getAsInt() == GRAY) return ChatChannel.PUBLIC;
		return null;
	}
}
