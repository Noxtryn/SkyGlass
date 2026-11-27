package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import java.util.regex.Pattern;

/**
 * Lines that are hidden from the chat, by category (each has a switch in /skyglass > Chat). Only well-known Hypixel spam: lobby join
 * announcements, Watchdog reports, the "warping" lines, ability cooldown / mana / "blocks in the way" lines, kill combo lines and friend /
 * guild join-leave lines. Anything that does not match stays.
 */
public final class ChatFilter {
	private ChatFilter() {
	}

	private static final Pattern LOBBY = Pattern.compile("^(?:>>> )?(?:\\[[^\\]]+] )?\\w{1,16} (?:joined|spooked into|slid into|entered|swooped into|sled into|ran into|jumped into) the lobby!(?: <<<)?$");
	private static final Pattern WATCHDOG = Pattern.compile("^(?:\\[WATCHDOG ANNOUNCEMENT]|Watchdog has banned [\\d,]+ players in the last 7 days\\.|Staff have banned an additional [\\d,]+ in the last 7 days\\.|Blacklisted modifications are a bannable offense!)$");
	private static final Pattern WARPING = Pattern.compile("^(?:Warping\\.\\.\\.|Warping you to .+|Sending to server .+|Request join for .+|Evacuating to Hub\\.\\.\\.)$");
	private static final Pattern ABILITY = Pattern.compile("^(?:This ability is on cooldown for \\d+s\\.|This ability is currently on cooldown for \\d+ more seconds?\\.|There are blocks in the way!|You do not have enough mana to do this!|Your (?:Implosion|Molten Wave|Spirit Sceptre|Giant's Sword) hit .+|Used .+! \\(\\d+ Mana\\))$");
	private static final Pattern COMBO = Pattern.compile("^(?:\\+\\d+ Kill Combo.*|Your Kill Combo has expired!.*)$");
	private static final Pattern FRIEND_GUILD = Pattern.compile("^(?:Friend|Guild) > \\w{1,16} (?:joined|left)\\.$");

	private static final String NUM = "-?[\\d,]+(?:\\.\\d+)?";
	private static final Pattern HEAL = Pattern.compile("^(?:You healed yourself for " + NUM + " health!|\\w{2,16} healed you for " + NUM + " health!)$");
	private static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your .*! VIEW RULE$");
	private static final Pattern TELEPORT_PAD = Pattern.compile("^(?:Warped from the .* Teleport Pad to the .* Teleport Pad!|This Teleport Pad does not have a destination set!)$");
	private static final Pattern DAILY_BUFF = Pattern.compile("^(?:New day! Your (?:Sky Mall|Lottery|Beekeeper) buff changed!|New buff: .+|You can disable this messaging by toggling (?:Sky Mall|Lottery|BeeKeeper) in your /hot[mf]!)$");
	private static final Pattern BREAKER = Pattern.compile("^(?:A mystical force prevents you (?:from digging that block|digging in this room|digging there)|You don't have enough charges to break this block right now)!$");
	private static final Pattern ADS = Pattern.compile("(?i)(?:^|\\W)(?:(?:i(?:m|'m| am)? |any(?: ?one|1) )?(?:buy|sell|lowball|trade?)(?:ing)?(?:\\W|$)|(?:on|in|check|at) my (?:ah|bin)(?:\\W|$)|visit me|/visit)");
	private static final Pattern ALL_CHAT = Pattern.compile("^(?:\\[\\d+] )?(?:\\S+ )?(?:\\[[^\\]]+] )?\\w{2,16}(?: \\S+)?: (.*)$");

	private static long buffAt;

	/** "New buff: ..." only right after a "New day!" line (other "New buff" lines are left alone). */
	private static boolean buffDay(String plain) {
		return System.currentTimeMillis() - buffAt < 3000;
	}

	/** Whether this line (its plain text, already stripped) is hidden. */
	public static boolean hidden(String plain) {
		GlassConfig c = GlassConfig.get();
		if (plain.isEmpty()) return false;
		if (plain.startsWith("New day! Your")) buffAt = System.currentTimeMillis();
		if (c.chatHideLobby && LOBBY.matcher(plain).matches()) return true;
		if (c.chatHideWatchdog && WATCHDOG.matcher(plain).matches()) return true;
		if (c.chatHideHotmTokens && plain.startsWith("You have unspent Tokens of the Mountain!")) return true;
		if (c.chatHideWarping && WARPING.matcher(plain).matches()) return true;
		if (c.chatHideAbility && ABILITY.matcher(plain).matches()) return true;
		if (c.chatHideCombo && COMBO.matcher(plain).matches()) return true;
		if (c.chatHideHeal && HEAL.matcher(plain).matches()) return true;
		if (c.chatHideAutopet && AUTOPET.matcher(plain).matches()) return true;
		if (c.chatHideTeleportPad && TELEPORT_PAD.matcher(plain).matches()) return true;
		if (c.chatHideDailyBuff && DAILY_BUFF.matcher(plain).matches() && (!plain.startsWith("New buff:") || buffDay(plain))) return true;
		if (c.chatHideBreaker && BREAKER.matcher(plain).matches()) return true;
		if (c.chatHideAds && !plain.startsWith("Party >") && !plain.startsWith("Guild >") && !plain.startsWith("From ") && !plain.startsWith("To ")) {
			java.util.regex.Matcher m = ALL_CHAT.matcher(plain);
			if (m.matches() && ADS.matcher(m.group(1)).find()) return true;
		}
				return c.chatHideFriendGuild && FRIEND_GUILD.matcher(plain).matches();
	}
}
