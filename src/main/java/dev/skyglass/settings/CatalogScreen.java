package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.screens.Screen;

import static dev.skyglass.settings.Catalog.*;

/** The settings pages of what stays on screen: HUD, scoreboard, tab list and chat (4.28: the catalog split by area; {@link Catalog} puts them together). */
final class CatalogScreen {
	private CatalogScreen() {
	}

	record Pages(Page hud, Page board, Page tab, Page chat) {
	}

	static Pages build() {
		// ---------------------------------------------------------------- HUD & Widgets
		Page hud = page("HUD & Widgets", "What stays on screen while you play.", Symbols.GRID, Ui.PURPLE)
				.group("", "Click a card to change it, drag it to move it. Edit does the same on the whole screen.",
						new Opt(Opt.Kind.PREVIEW, SettingsScreen.HUD_PICTURE),
						screen("HUD Layout", p -> new dev.skyglass.hud.HudEditorScreen(p), () -> "Edit").keywords("move editor position"))
				.group("Status bars", "",
						feature("Health, mana and XP bars", c -> c.hudBars, (c, v) -> c.hudBars = v).essential(),
						sw("Numbers on the bars", c -> c.hudBarText, (c, v) -> c.hudBarText = v).when(c -> c.hudBars),
						sw("Cards beside the hotbar", c -> c.hudSideBars, (c, v) -> c.hudSideBars = v).when(c -> c.hudBars)
								.note("Right: vitality, charges, drill fuel - left: arrows or bait").keywords("charge charges vitality drill fuel arrows quiver bait side bars felthorn"),
						sw("Skill XP bar", c -> c.hudSkillBar, (c, v) -> c.hudSkillBar = v).when(c -> c.hudBars),
						sw("Hide SkyBlock's action bar", c -> c.hudHideActionBar, (c, v) -> c.hudHideActionBar = v).when(c -> c.hudBars),
						sw("Only on SkyBlock", c -> c.hudBarsOnlySkyblock, (c, v) -> c.hudBarsOnlySkyblock = v).when(c -> c.hudBars))
				.group("Hotbar and inventory", "",
						feature("Glass hotbar", c -> c.glassHotbar, (c, v) -> c.glassHotbar = v).essential(),
						feature("Inventory panel (27 slots)", c -> c.hudInventory, (c, v) -> c.hudInventory = v),
						feature("Pet tile with level ring", c -> c.petHud, (c, v) -> c.petHud = v))
				.group("Top of the screen", "",
						sw("Hide overlays while Tab is held", c -> c.hudHideOnTab, (c, v) -> c.hudHideOnTab = v),
						feature("FPS · Ping · TPS · CPS", c -> c.statsHud, (c, v) -> c.statsHud = v).note("Ping measured, TPS from the server where it tells it"),
						feature("Boss bars and event banner", c -> c.bossGlass, (c, v) -> c.bossGlass = v).essential())
				.group("Equipment", "",
						feature("Live player HUD", c -> c.livePlayerHud, (c, v) -> c.livePlayerHud = v).note("Your skin, equipment and live movement viewed from the front"),
						feature("Player HUD glass background", c -> c.livePlayerHudBackground, (c, v) -> c.livePlayerHudBackground = v),
						feature("Crown of Avarice HUD", c -> c.crownAvariceHud, (c, v) -> c.crownAvariceHud = v)
								.note("While equipped: coins consumed, milestones and coins per hour")
								.keywords("crown helmet mask diana mythological progress tracker"),
						feature("Now playing (Spotify)", c -> c.nowPlaying, (c, v) -> c.nowPlaying = v)
								.note("Song, artist, cover and time from Windows or Linux - no login. /sg music play, next, prev").keywords("spotify music song player media now playing"),
						feature("Discord status", c -> c.discordStatus, (c, v) -> c.discordStatus = v).apart()
								.note("Shows in Discord what you do in SkyBlock. Own text: /sg discord text ...  Own app: /sg discord app <id>")
								.keywords("discord rpc rich presence status activity"),
						menu("Discord: top line", dev.skyglass.hud.DiscordStatus.LINES, c -> c.discordTop, (c, v) -> c.discordTop = v).when(c -> c.discordStatus),
						menu("Discord: bottom line", dev.skyglass.hud.DiscordStatus.LINES, c -> c.discordBottom, (c, v) -> c.discordBottom = v).when(c -> c.discordStatus),
						sw("Discord: \"Get SkyGlass\" button", c -> c.discordButton, (c, v) -> c.discordButton = v).when(c -> c.discordStatus))
				.group("Navigation HUD", "",
						feature("Navigation target capsule", c -> c.navHud, (c, v) -> c.navHud = v).essential()
								.keywords("path target capsule at the top"),
						feature("Route progress HUD", c -> c.routeHud, (c, v) -> c.routeHud = v).essential()
								.keywords("waypoints route tracker progress navigation"))
				.group("Minecraft", "",
						sw("Hide status effect icons", c -> c.hideEffects, (c, v) -> c.hideEffects = v));

		// ---------------------------------------------------------------- Scoreboard (+ lines)
		Page boardLines = page("Lines", "Which lines the scoreboard shows.", Symbols.LIST, Ui.INDIGO)
				.group("Top", "",
						sw("Time and place", c -> c.boardTimePlace, (c, v) -> c.boardTimePlace = v),
						sw("Lobby code", c -> c.boardLobby, (c, v) -> c.boardLobby = v),
						sw("Real time", c -> c.boardClock, (c, v) -> c.boardClock = v).keywords("clock time real hour"),
						sw("SkyBlock XP gains", c -> c.boardSbXp, (c, v) -> c.boardSbXp = v).note("A few seconds after each gain").keywords("skyblock xp level gain"),
						sw("Island, players, profile", c -> c.boardIsland, (c, v) -> c.boardIsland = v),
						sw("Purse, bits, motes …", c -> c.boardCurrencies, (c, v) -> c.boardCurrencies = v))
				.group("Account", "",
						seg("Mayor", new String[] {"Hidden", "Name", "Perks"}, c -> c.boardMayor, (c, i) -> c.boardMayor = i),
						sw("Cookie buff", c -> c.boardCookie, (c, v) -> c.boardCookie = v),
						sw("Bits available", c -> c.bitsLeft, (c, v) -> c.bitsLeft = v)
								.note("Open the Booster Cookie menu once - a title when none are left, + bits on a cookie")
								.keywords("bits available farm booster cookie community shop"),
						sw("God Potion and effects", c -> c.boardEffects, (c, v) -> c.boardEffects = v).keywords("potion timer god pot effects"),
						sw("Power and tuning", c -> c.boardMaxwell, (c, v) -> c.boardMaxwell = v),
						sw("Tab list info", c -> c.boardTabInfo, (c, v) -> c.boardTabInfo = v),
						sw("Party", c -> c.boardParty, (c, v) -> c.boardParty = v),
						sw("Quiver", c -> c.boardQuiver, (c, v) -> c.boardQuiver = v),
						sw("Skill XP per hour", c -> c.boardSkill, (c, v) -> c.boardSkill = v),
						info("Skill goal", dev.skyglass.board.SkillGoal::summary)
								.note("/sg goal farming 30 - the XP to go and, while you train it, the time; /sg goal off")
								.keywords("skill goal target level xp left time scoreboard farming mining"),
						sw("Stat lines", c -> c.boardStatLines, (c, v) -> c.boardStatLines = v))
				.group("Mining", "",
						sw("Mining info", c -> c.boardMining, (c, v) -> c.boardMining = v),
						sw("Powder", c -> c.boardPowder, (c, v) -> c.boardPowder = v),
						sw("Whispers", c -> c.boardWhispers, (c, v) -> c.boardWhispers = v).note("Forest and Desert Whispers on foraging islands")
								.keywords("forest desert whispers foraging powder hotf"),
						sw("Heart of the Mountain", c -> c.boardHotm, (c, v) -> c.boardHotm = v),
						sw("Forge, pickaxe ability", c -> c.boardCommissions, (c, v) -> c.boardCommissions = v),
						sw("Events, cold, mineshaft", c -> c.boardMineExtra, (c, v) -> c.boardMineExtra = v)
								.note("Also the pity's time left and the worms").keywords("pity mineshaft eta worms scatha"))
				.group("Activities", "",
						sw("Slayer quest", c -> c.boardSlayer, (c, v) -> c.boardSlayer = v),
						sw("Slayer maths", c -> c.boardSlayerMath, (c, v) -> c.boardSlayerMath = v),
						sw("Garden and farming", c -> c.boardGarden, (c, v) -> c.boardGarden = v),
						sw("Foraging, hunting", c -> c.boardForaging, (c, v) -> c.boardForaging = v),
						sw("Heart of the Forest", c -> c.boardHotf, (c, v) -> c.boardHotf = v).note("On Galatea: tier, bar, XP to the next tier")
								.keywords("hotf heart of the forest tier xp board galatea"),
						sw("Fishing", c -> c.boardFishing, (c, v) -> c.boardFishing = v),
						sw("End, Crimson, Dungeons", c -> c.boardCombat, (c, v) -> c.boardCombat = v),
						sw("Rift", c -> c.boardRift, (c, v) -> c.boardRift = v))
				.group("Bottom", "",
						sw("Event lines", c -> c.boardEvents, (c, v) -> c.boardEvents = v),
						sw("Objective and events", c -> c.boardOther, (c, v) -> c.boardOther = v),
						sw("Session and counters", c -> c.boardSession, (c, v) -> c.boardSession = v),
						sw("Footer line", c -> c.boardFooter, (c, v) -> c.boardFooter = v));
		Page board = page("Scoreboard", "SkyBlock's sidebar, sorted and easy to read.", Symbols.LIST, Ui.INDIGO)
				.group("", "",
						feature("Glass scoreboard", c -> c.boardEnabled, (c, v) -> c.boardEnabled = v).essential())
				.group("Look", "",
						seg("Style", new String[] {"Full", "Balanced", "Compact"}, c -> c.boardMode, (c, i) -> {
							c.boardMode = i;
							c.boardCompact = i == 2;
						}).when(c -> c.boardEnabled),
						menu("Position", POSITIONS, c -> c.boardAnchor, (c, i) -> c.boardAnchor = i).when(c -> c.boardEnabled),
						slider("Scale", 0.8, 1.3, 0.05, c -> c.boardScale, (c, v) -> c.boardScale = (float) v, PCT).when(c -> c.boardEnabled).keywords("size"))
				.group("Content", "",
						link("Lines", boardLines).when(c -> c.boardEnabled),
						sw("Alerts card", c -> c.boardAlerts, (c, v) -> c.boardAlerts = v).when(c -> c.boardEnabled),
						sw("Gain pop-ups (+250)", c -> c.boardGains, (c, v) -> c.boardGains = v).when(c -> c.boardEnabled),
						sw("Per-hour rates", c -> c.boardRates, (c, v) -> c.boardRates = v).when(c -> c.boardEnabled),
						sw("Sowdust earned this session", c -> c.boardSowdustSession, (c, v) -> c.boardSowdustSession = v)
								.when(c -> c.boardEnabled && c.boardCurrencies)
								.keywords("sowdust garden currency chips farming gains"),
						feature("Marked players: name coloured in the chat", c -> c.markedChat, (c, v) -> c.markedChat = v)
								.essential()
								.keywords("mark player name highlight chat friend"),
						feature("Marked players outlined", c -> c.markedGlow, (c, v) -> c.markedGlow = v).soft().essential().keywords("mark player glow esp outline"),
						feature("Party members outlined", c -> c.partyGlow, (c, v) -> c.partyGlow = v).soft().keywords("party member glow esp outline highlight"),
						sw("Only on SkyBlock", c -> c.boardOnlySkyblock, (c, v) -> c.boardOnlySkyblock = v).when(c -> c.boardEnabled));

		// ---------------------------------------------------------------- Tab list
		Page tab = page("Tab List", "The player list when you hold Tab.", Symbols.PERSON, Ui.CYAN)
				.group("", "",
						feature("Glass tab list", c -> c.tabGlass, (c, v) -> c.tabGlass = v).essential())
				.group("Look", "",
						slider("Size", 0.5, 1.2, 0.05, c -> c.tabScale, (c, v) -> c.tabScale = (float) v, PCT).when(c -> c.tabGlass).keywords("scale"),
						slider("Width", 1.0, 1.8, 0.05, c -> c.tabWidth, (c, v) -> c.tabWidth = (float) v, PCT).when(c -> c.tabGlass),
						sw("Player heads", c -> c.tabFaces, (c, v) -> c.tabFaces = v).when(c -> c.tabGlass),
						sw("Ping bars", c -> c.tabPing, (c, v) -> c.tabPing = v).when(c -> c.tabGlass),
						sw("Server footer text", c -> c.tabFooter, (c, v) -> c.tabFooter = v).when(c -> c.tabGlass));

		// ---------------------------------------------------------------- Chat (+ hidden messages)
		Page hidden = page("Hidden Messages", "Chat lines SkyGlass keeps out of your way.", Symbols.BUBBLE, Ui.GREEN)
				.group("Hide", "",
						sw("Lobby join messages", c -> c.chatHideLobby, (c, v) -> c.chatHideLobby = v),
						sw("Watchdog reports", c -> c.chatHideWatchdog, (c, v) -> c.chatHideWatchdog = v),
						sw("\"Unspent Tokens of the Mountain\"", c -> c.chatHideHotmTokens, (c, v) -> c.chatHideHotmTokens = v),
						sw("Warping lines", c -> c.chatHideWarping, (c, v) -> c.chatHideWarping = v),
						sw("Ability cooldown, mana", c -> c.chatHideAbility, (c, v) -> c.chatHideAbility = v),
						sw("Kill combo", c -> c.chatHideCombo, (c, v) -> c.chatHideCombo = v),
						sw("Friend / guild join, leave", c -> c.chatHideFriendGuild, (c, v) -> c.chatHideFriendGuild = v),
						sw("Healing messages", c -> c.chatHideHeal, (c, v) -> c.chatHideHeal = v),
						sw("Autopet equipped", c -> c.chatHideAutopet, (c, v) -> c.chatHideAutopet = v),
						sw("Teleport pads", c -> c.chatHideTeleportPad, (c, v) -> c.chatHideTeleportPad = v),
						sw("Sky Mall / Lottery / Beekeeper buffs", c -> c.chatHideDailyBuff, (c, v) -> c.chatHideDailyBuff = v),
						sw("Dungeon Breaker refusals", c -> c.chatHideBreaker, (c, v) -> c.chatHideBreaker = v),
						sw("Trade adverts in all chat", c -> c.chatHideAds, (c, v) -> c.chatHideAds = v),
						sw("[Sacks] lines", c -> c.chatHideSacks, (c, v) -> c.chatHideSacks = v).note("The pickup log shows the items")
								.keywords("sacks items last 5s pickup log"),
						sw("Other players' deaths", c -> c.chatHideDeaths, (c, v) -> c.chatHideDeaths = v).note("Your team's in a dungeon and in Kuudra stay")
								.keywords("death killed skull dungeon ghost team"),
						sw("Other players' deaths, except near you", c -> c.chatDeathsNear, (c, v) -> c.chatDeathsNear = v).when(c -> !c.chatHideDeaths)
								.note("Within 32 blocks they stay").keywords("death killed skull near close party"),
						sw("Chocolate Factory upgrades", c -> c.chatHideChocolateUpgrades, (c, v) -> c.chatHideChocolateUpgrades = v)
								.note("Rabbits promoted, chocolate per click, barn capacity").keywords("chocolate factory rabbit promoted barn upgrade chat"),
						sw("Slayer minibosses and kill heal", c -> c.chatHideSlayerSpam, (c, v) -> c.chatHideSlayerSpam = v)
								.note("SkyGlass shows the miniboss itself").keywords("slayer miniboss spawned kill credit heal chat"),
						sw("Items shown with /show", c -> c.chatHideShow, (c, v) -> c.chatHideShow = v).keywords("show holding wearing"),
						sw("Welcome line and profile ID", c -> c.chatHideWelcome, (c, v) -> c.chatHideWelcome = v).keywords("welcome profile id join"),
						sw("Fire Sale announcements", c -> c.chatHideFireSale, (c, v) -> c.chatHideFireSale = v).keywords("fire sale community shop"),
						sw("Empty lines", c -> c.chatHideEmpty, (c, v) -> c.chatHideEmpty = v).keywords("blank empty lines"));
		Page chat = page("Chat", "A calmer chat: compact, sorted, with channels.", Symbols.BUBBLE, Ui.GREEN)
				.group("", "",
						feature("Glass chat", c -> c.chatOverlay, (c, v) -> c.chatOverlay = v).essential(),
						sw("Overlay when closed", c -> c.chatHudOverlay, (c, v) -> c.chatHudOverlay = v).when(c -> c.chatOverlay),
						sw("Message animations", c -> c.chatAnimations, (c, v) -> c.chatAnimations = v),
						feature("Tab suggestions (/warp, /joininstance …)", c -> c.chatSuggest, (c, v) -> c.chatSuggest = v).essential(),
						sw("Tabs switch channel", c -> c.chatSwitchChannel, (c, v) -> c.chatSwitchChannel = v),
						feature("Co-op message: title", c -> c.coopTitle, (c, v) -> c.coopTitle = v).loud().essential()
								.note("\"New Coop Message\" when a co-op member writes").keywords("coop co-op cc chat message title notification alert"),
						sw("Co-op message: sound", c -> c.coopSound, (c, v) -> c.coopSound = v)
								.note("A chime of its own, only for this").keywords("coop co-op cc chat message sound ping notification alert"),
						feature("Ctrl+click a line: copy it", c -> c.chatCopy, (c, v) -> c.chatCopy = v).essential().when(c -> c.chatOverlay)
								.note("The whole message, without colours").keywords("copy chat line clipboard ctrl click"),
						feature("Players' lines without brackets and rank", c -> c.chatCleanNames, (c, v) -> c.chatCleanNames = v)
								.note("[312] [MVP+] Steve: hi becomes 312 Steve: hi").keywords("player chat level rank brackets clean compact name"),
						sw("Ironman and Bingo sign beside the level", c -> c.chatModeIcons, (c, v) -> c.chatModeIcons = v).when(c -> c.chatCleanNames)
								.note("From the tab list: only players in your lobby").keywords("ironman bingo stranded icon symbol"))
				.group("Compacting", "Repeated lines get a counter instead of filling the chat.",
						feature("Repeated lines with counter", c -> c.chatCompact, (c, v) -> c.chatCompact = v).essential(),
						sw("Reward blocks in one line", c -> c.chatCompactBlocks, (c, v) -> c.chatCompactBlocks = v),
						sw("Stash reminder in one line", c -> c.chatCompactStash, (c, v) -> c.chatCompactStash = v),
						sw("Experiment rewards in one line", c -> c.chatCompactExperiments, (c, v) -> c.chatCompactExperiments = v)
								.note("Chronomatron · Ultrasequencer · Superpairs").keywords("experiment experimentation table rewards claimed superpairs chronomatron ultrasequencer chat compact"),
						screen("Your chat rules", p -> new dev.skyglass.chat.RulesScreen(p), () -> dev.skyglass.chat.ChatRules.rules().size() + " rules")
								.note("Hide, gray, title, action bar, sound or replace - also /sg rule").keywords("chat rule rules regex filter hide replace gray action bar own custom"),
						sw("Long coin numbers short (1.23M)", c -> c.chatShortCoins, (c, v) -> c.chatShortCoins = v).keywords("coins short number million compact chat"),
						// #full
						feature("A warp on cooldown is sent again", c -> c.warpRetry, (c, v) -> c.warpRetry = v).apart().essential()
								.note("Your own /warp, /is, /hub, /visit - once the wait is over").keywords("warp cooldown again retry command"),
						// #end
						link("Hidden Messages", hidden).keywords("hide filter"))
				.group("Advanced", "",
						stepper("Chat lift", -120, 120, 2, c -> c.chatLift, (c, v) -> c.chatLift = (int) v, NUM));
		return new Pages(hud, board, tab, chat);
	}
}
