package dev.skyglass.chat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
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
	/** Hypixel's own lines about a server restart; SkyGlass shows its title instead (1.56.10). */
	private static final Pattern REBOOT = Pattern.compile("^(?:\\[Important] This server will restart soon:.*|You have \\d+ (?:seconds?|minutes?) to warp out!.*)$");
	private static final Pattern FRIEND_GUILD = Pattern.compile("^(?:Friend|Guild) > \\w{1,16} (?:joined|left)\\.$");

	private static final String NUM = "-?[\\d,]+(?:\\.\\d+)?";
	private static final Pattern HEAL = Pattern.compile("^(?:You healed yourself for " + NUM + " health!|\\w{2,16} healed you for " + NUM + " health!)$");
	private static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your .*! VIEW RULE$");
	private static final Pattern TELEPORT_PAD = Pattern.compile("^(?:Warped from the .* Teleport Pad to the .* Teleport Pad!|This Teleport Pad does not have a destination set!)$");
	private static final Pattern DAILY_BUFF = Pattern.compile("^(?:New day! Your (?:Sky Mall|Lottery|Beekeeper) buff changed!|New buff: .+|You can disable this messaging by toggling (?:Sky Mall|Lottery|BeeKeeper) in your /hot[mf]!)$");
	private static final Pattern BREAKER = Pattern.compile("^(?:A mystical force prevents you (?:from digging that block|digging in this room|digging there)|You don't have enough charges to break this block right now)!$");
	private static final Pattern ADS = Pattern.compile("(?i)(?:^|\\W)(?:(?:i(?:m|'m| am)? |any(?: ?one|1) )?(?:buy|sell|lowball|trade?)(?:ing)?(?:\\W|$)|(?:on|in|check|at) my (?:ah|bin)(?:\\W|$)|visit me|/visit)");
	/**
	 * A question is an ad only when it plainly offers or looks for something: "anyone selling a drill?", "buying wheat?", a /visit, "my ah".
	 * "where do i buy a drill?" asks how and stays (1.56.29: every question with buy / sell / trade in it was hidden).
	 */
	private static final Pattern ASKED_AD = Pattern.compile("(?i)(?:^|\\W)(?:any(?: ?one|1) (?:buy|sell|lowball|trade?)(?:ing)?(?:\\W|$)|(?:buy|sell|lowball|trad)ing(?:\\W|$)|(?:on|in|check|at) my (?:ah|bin)(?:\\W|$)|visit me|/visit)");
	/**
	 * A player's public chat: "[312] [MVP+] Steve: msg". The SkyBlock level in front is always there in SkyBlock's public chat (see
	 * ChatClassifier); 1.56.29: it was optional, so "[NPC] Farm Merchant: You can buy and sell ..." counted as a player's ad.
	 */
	private static final Pattern ALL_CHAT = Pattern.compile("^\\[\\d+] (?:\\S+ )?(?:\\[[^\\]]+] )?\\w{2,16}(?: \\S+)?: (.*)$");

	// 1.58, each with its own switch and off unless chosen
	/** Someone else's death (" ☠ Steve was killed by a Zombie."); your own ("☠ You ...") stays. */
	private static final Pattern DEATH = Pattern.compile("^☠ (?!You\\b)\\w{1,16} .{3,120}$");
	/** /show: "[MVP+] Steve is holding [Hyperion]", "... is wearing [...]", "... is friends with a [...]", "... has [...]". */
	private static final Pattern SHOW = Pattern.compile("^(?:\\[\\d+] )?(?:\\S{1,2} )?(?:\\[[^\\]]{2,16}] )?\\w{1,16}(?: \\S{1,2})? (?:is holding|is wearing|is friends with an?|has) \\[.+]$");
	private static final Pattern WELCOME = Pattern.compile("^(?:Welcome to Hypixel SkyBlock!|Profile ID: [0-9a-f-]{32,36})$");
	/** The Fire Sale announcements: their heading and the lines that start with the hot springs sign. */
	private static final Pattern FIRE_SALE = Pattern.compile("^(?:(?:\\S )?FIRE SALE(?: \\S)?|♨ .+)$");

	// 1.58, the Garden (Settings > Farming > Chat), each with its own switch and off unless chosen
	/** An NPC's line: "[NPC] Jerry: ...". Hidden only for a visitor of yours on the Garden (garden/Visitors.talk). */
	private static final Pattern NPC_LINE = Pattern.compile("^\\[NPC] ([^:]{2,40}): .+$");
	/** 6.12.2026: the lines of pests that spawned (the title and the pest card say it), and the Harvest Feast's thanks - SkyHanni-REPO, MIT. */
	private static final Pattern PEST_SPAWN = Pattern.compile("^[A-Z]+! (?:\\d+|A) .{0,3}Pests? ha(?:ve|s) (?:spawned|appeared) in .{1,20}!$");
	private static final String KERNEL = ": Thanks for the donation! I've added a Kernel to your purse.";
	/** The vacuum's answer when no pest is alive. */
	private static final Pattern NO_PESTS = Pattern.compile("^There are(?: not any|n't any| no) Pests on your Garden right now!.*$");

	/** 5.2: a slayer quest's lines that say again what SkyGlass shows (the miniboss title, its bar) - from the owner's logs. */
	private static final Pattern SLAYER_SPAM = Pattern.compile("^(?:(?:SLAYER )?MINI-?BOSS!? .+ spawned!|You received kill credit for assisting on a slayer miniboss!"
			+ "|Your Slayer Kill gave you [\\d,]+ HP healing for \\d+ seconds!)(?: \\(\\d+\\))?$");
	/** 5.2 (phase 15): what the Chocolate Factory says for every upgrade - from the owner's logs. */
	private static final Pattern CHOC_UPGRADE = Pattern.compile("^(?:Rabbit .{2,30} has been promoted to \\[\\d+] .{2,20}!"
			+ "|You will now produce \\+[\\d,.]+ Chocolate per click!|Your Rabbit Barn capacity has been increased to [\\d,]+ Rabbits!)(?: \\(\\d+\\))?$");
	/** The player a death line names ("☠ Steve was killed by a Zombie."). */
	private static final Pattern DEATH_NAME = Pattern.compile("^☠ (\\w{1,16}) ");

	/** 5.2: whether the player a death line names stands near you (32 blocks). */
	private static boolean near(String plain) {
		java.util.regex.Matcher m = DEATH_NAME.matcher(plain);
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (!m.find() || mc.player == null || mc.level == null) return false;
		for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
			if (p.getGameProfile().name().equalsIgnoreCase(m.group(1))) return p.distanceToSqr(mc.player) < 32 * 32;
		}
		return false;
	}

	/** Whether a death line is about your team: in a dungeon and in Kuudra it says who is down, gone or back (23.12.2026). */
	private static boolean team(String plain) {
		if (plain.endsWith(" became a ghost.") || plain.endsWith(" reconnected.")) return true; // only a dungeon says so
		Island island = BoardReader.island();
		return island == Island.CATACOMBS || island == Island.KUUDRA;
	}

	private static long buffAt;

	/** "New buff: ..." only right after a "New day!" line (other "New buff" lines are left alone). */
	private static boolean buffDay() {
		return System.currentTimeMillis() - buffAt < 3000;
	}

	/** Buying, selling, trading, a /visit; a question only when it plainly offers or looks for something ({@link #ASKED_AD}). */
	private static boolean ad(String msg) {
		return ADS.matcher(msg).find() && (!msg.endsWith("?") || ASKED_AD.matcher(msg).find());
	}

	/** Whether this line (its plain text, already stripped) is hidden. */
	public static boolean hidden(String plain) {
		GlassConfig c = GlassConfig.get();
		if (plain.isEmpty()) return false;
		if (dev.skyglass.fishing.PartyCatch.hideReply(plain)) return true; // "not in a party" after SkyGlass's rare catch line (1.59.32)
		if (plain.startsWith("New day! Your")) buffAt = System.currentTimeMillis();
		if (c.chatHideLobby && LOBBY.matcher(plain).matches()) return true;
		if (c.serverCloseTitle && REBOOT.matcher(plain).matches()) return true;
		if (c.chatHideWatchdog && WATCHDOG.matcher(plain).matches()) return true;
		if (c.chatHideHotmTokens && plain.startsWith("You have unspent Tokens of the Mountain!")) return true;
		if (c.chatHideWarping && WARPING.matcher(plain).matches()) return true;
		if (c.chatHideAbility && ABILITY.matcher(plain).matches()) return true;
		if (c.chatHideCombo && COMBO.matcher(plain).matches()) return true;
		if (c.chatHideHeal && HEAL.matcher(plain).matches()) return true;
		if (c.chatHideAutopet && AUTOPET.matcher(plain).matches()) return true;
		if (c.chatHideTeleportPad && TELEPORT_PAD.matcher(plain).matches()) return true;
		if (c.chatHideDailyBuff && DAILY_BUFF.matcher(plain).matches() && (!plain.startsWith("New buff:") || buffDay())) return true;
		if (c.chatHideBreaker && BREAKER.matcher(plain).matches()) return true;
		// "[Sacks] +131 items. (Last 5s.)": the pickup log shows the same items while it runs (the tracker read the line before this)
		if (c.chatHideSacks && plain.startsWith("[Sacks] ")) return true; // 5.2: its own switch, with the pickup log or without
		// other players' deaths: all of them, or (5.2) all but those near you - your team's stay either way
		if ((c.chatHideDeaths || c.chatDeathsNear) && plain.charAt(0) == '☠' && DEATH.matcher(plain).matches() && !team(plain)
				&& (c.chatHideDeaths || !near(plain))) return true;
		if (c.chatHideSlayerSpam && SLAYER_SPAM.matcher(plain).matches()) return true;
		if (c.chatHideChocolateUpgrades && CHOC_UPGRADE.matcher(plain).matches()) return true;
		if (plain.charAt(0) == '[' && dev.skyglass.combat.Arachne.hideLine(plain)) return true; // 6.12.2026: her lines away from her Sanctuary
		if (c.chatHideShow && plain.endsWith("]") && SHOW.matcher(plain).matches()) return true;
		if (c.chatHideWelcome && WELCOME.matcher(plain).matches()) return true;
		if (c.chatHideFireSale && FIRE_SALE.matcher(plain).matches()) return true;
		if (c.chatHideNoPests && plain.startsWith("There are") && NO_PESTS.matcher(plain).matches()) return true;
		if (c.chatHideKernels && plain.startsWith("[NPC] ") && plain.endsWith(KERNEL)) return true;
		if (c.chatHidePestSpawn && (PEST_SPAWN.matcher(plain).matches() || plain.equals("CLICK HERE to teleport to the plot!"))) return true;
		if (c.chatHideVisitorTalk && plain.startsWith("[NPC] ") && BoardReader.island() == Island.GARDEN) {
			java.util.regex.Matcher v = NPC_LINE.matcher(plain);
			if (v.matches() && dev.skyglass.garden.Visitors.talk(v.group(1))) return true;
		}
		// only players' public chat: party, guild, private messages, co-op and NPC lines never count as ads
		if (c.chatHideAds && !ChatClassifier.NOT_PUBLIC.matcher(plain).find()) {
			java.util.regex.Matcher m = ALL_CHAT.matcher(plain);
			if (m.matches() && ad(m.group(1))) return true;
		}
		return c.chatHideFriendGuild && FRIEND_GUILD.matcher(plain).matches();
	}
}
