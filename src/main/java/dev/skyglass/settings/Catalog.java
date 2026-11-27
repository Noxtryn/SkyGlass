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

/**
 * Every setting of SkyGlass in one place, sorted the way docs/REDESIGN.md (part 4) describes: the sidebar's pages, their groups and
 * the sub pages one level deeper. Built once; the settings screen only draws it. A new setting is added here and nowhere else.
 */
public final class Catalog {
	private Catalog() {
	}

	/** A line of the sidebar: a page, or the heading of the next pages ("" = only a gap). */
	public record Entry(String section, Page page) {
	}

	private static List<Entry> sidebar;
	private static List<Opt> all;

	public static List<Entry> sidebar() {
		if (sidebar == null) build();
		return sidebar;
	}

	/** Every setting, sub pages included, in catalog order (for the search). */
	public static List<Opt> all() {
		if (all == null) build();
		return all;
	}

	// ------------------------------------------------------------------------------------------------ values

	private static final DoubleFunction<String> PCT = v -> Math.round(v * 100) + "%";
	private static final DoubleFunction<String> NUM = v -> String.valueOf(Math.round(v));
	private static final int[] ACCENTS = {0x62C4FF, 0x0A84FF, 0xB48CFF, 0xBF5AF2, 0xFF7AB6, 0xFF453A, 0xFFB454, 0xFFD60A, 0x6BE88A, 0x8E8E93};
	private static final int[] TINTS = {0x0C1424, 0x120C1C, 0x0C1C16, 0x1C1410, 0x101010, 0x1A2234};
	private static final String[] POSITIONS = {"Right middle", "Right top", "Left middle", "Left top"};

	private static DoubleFunction<String> unit(String u) {
		return v -> Math.round(v) + u;
	}

	// ------------------------------------------------------------------------------------------------ building blocks

	static Opt sw(String title, Predicate<GlassConfig> get, BiConsumer<GlassConfig, Boolean> set) {
		Opt o = new Opt(Opt.Kind.SWITCH, title);
		o.isOn = get;
		o.setOn = set;
		return o;
	}

	/** A few short choices side by side. */
	static Opt seg(String title, String[] options, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
		return choice(Opt.Kind.SEGMENTED, title, options, get, set);
	}

	/** More choices: a pop-up menu with a tick at the chosen one. */
	static Opt menu(String title, String[] options, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
		return choice(Opt.Kind.MENU, title, options, get, set);
	}

	private static Opt choice(Opt.Kind kind, String title, String[] options, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
		Opt o = new Opt(kind, title);
		o.options = options;
		o.index = get;
		o.setIndex = set;
		return o;
	}

	/** A value between two ends, moved with a slider (or the arrow keys). */
	static Opt slider(String title, double min, double max, double step, ToDoubleFunction<GlassConfig> get, ObjDoubleConsumer<GlassConfig> set, DoubleFunction<String> fmt) {
		return number(Opt.Kind.SLIDER, title, min, max, step, get, set, fmt);
	}

	/** A small count, changed with - and +. */
	static Opt stepper(String title, double min, double max, double step, ToDoubleFunction<GlassConfig> get, ObjDoubleConsumer<GlassConfig> set, DoubleFunction<String> fmt) {
		return number(Opt.Kind.STEPPER, title, min, max, step, get, set, fmt);
	}

	private static Opt number(Opt.Kind kind, String title, double min, double max, double step, ToDoubleFunction<GlassConfig> get, ObjDoubleConsumer<GlassConfig> set, DoubleFunction<String> fmt) {
		Opt o = new Opt(kind, title);
		o.min = min;
		o.max = max;
		o.step = step;
		o.number = get;
		o.setNumber = set;
		o.format = fmt;
		return o;
	}

	static Opt swatches(String title, int[] colors, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
		Opt o = new Opt(Opt.Kind.SWATCHES, title);
		o.colors = colors;
		o.index = c -> {
			int cur = get.applyAsInt(c) & 0xFFFFFF;
			for (int i = 0; i < colors.length; i++) if (colors[i] == cur) return i;
			return -1;
		};
		o.setIndex = (c, i) -> set.accept(c, colors[i]);
		return o;
	}

	static Opt key(String title, String command) {
		Opt o = new Opt(Opt.Kind.KEY, title);
		o.command = command;
		return o;
	}

	static Opt button(String title, Runnable action) {
		Opt o = new Opt(Opt.Kind.BUTTON, title);
		o.action = action;
		return o;
	}

	static Opt danger(String title, Runnable action) {
		Opt o = button(title, action);
		o.destructive = true;
		return o;
	}

	static Opt link(String title, Page page) {
		Opt o = new Opt(Opt.Kind.LINK, title);
		o.page = page;
		return o;
	}

	static Opt screen(String title, Function<Screen, Screen> open, Supplier<String> value) {
		Opt o = new Opt(Opt.Kind.SCREEN, title);
		o.screen = open;
		o.value = value;
		return o;
	}

	static Opt info(String title, Supplier<String> value) {
		Opt o = new Opt(Opt.Kind.INFO, title);
		o.value = value;
		return o;
	}

	static Page page(String title, String blurb, Symbols.Glyph symbol, int color) {
		return new Page(title, blurb, symbol, color);
	}

	// ------------------------------------------------------------------------------------------------ the catalog

	private static void build() {
		List<Entry> side = new ArrayList<>();

		// ---------------------------------------------------------------- General
		Page general = page("General", "How SkyGlass behaves everywhere.", Symbols.GEAR, Ui.GRAY)
				.group("Motion", "Minimal keeps every animation short and cheap. Full adds glows, sparkles and rings. Off shows everything at once.",
						seg("Effects", new String[] {"Off", "Minimal", "Full"}, c -> Math.max(0, Math.min(2, c.effects)), (c, i) -> c.effects = i)
								.keywords("animation particles fps"),
						sw("Sounds of the luck shows", c -> c.luckSounds, (c, v) -> c.luckSounds = v))
				.group("Outlines", "How far outlines through walls reach. A shorter range costs less.",
						slider("ESP range", 16, 160, 16, c -> c.espRange, (c, v) -> c.espRange = (int) v, unit(" blocks")).keywords("esp outline glow"))
				.group("Screen", "",
						sw("Hide overlays while Tab is held", c -> c.hudHideOnTab, (c, v) -> c.hudHideOnTab = v))
				.group("Advanced", "",
						sw("Keep the item list and prices between starts", c -> c.persistCache, (c, v) -> c.persistCache = v),
						stepper("Path search budget", 500, 10000, 500, c -> c.navBudget, (c, v) -> c.navBudget = (int) v, NUM),
						stepper("Pause between commands", 0, 3000, 100, c -> c.commandCooldownMs, (c, v) -> c.commandCooldownMs = (int) v, unit(" ms")))
				.group("", "Every setting goes back to how SkyGlass starts. Favourite pages and sets stay.",
						danger("Reset All Settings", GlassConfig::resetSettings).confirm("Reset all settings?", "Every SkyGlass setting goes back to its start value. This cannot be undone.", "Reset"));

		// ---------------------------------------------------------------- Appearance
		Page appearance = page("Appearance", "One look for everything SkyGlass draws.", Symbols.APPEARANCE, Ui.BLUE);
		Opt preview = new Opt(Opt.Kind.PREVIEW, "Preview");
		appearance
				.group("", "", preview)
				.group("Style", "SkySupra, Bare and Block bring their own shapes; the others differ in glass, edges and shadows.",
						menu("Theme", themeLabels(), c -> Theme.cur().ordinal(), (c, i) -> c.theme = Theme.values()[i].id).keywords("look style skin"),
						swatches("Accent colour", ACCENTS, c -> c.accent, (c, v) -> c.accent = v).keywords("color"),
						swatches("Glass tint", TINTS, c -> c.tint, (c, v) -> c.tint = v).keywords("color"))
				.group("Glass", "Density counts for Glassy and Minimal.",
						slider("Glass density", 0.15, 0.95, 0.05, c -> c.glassOpacity, (c, v) -> c.glassOpacity = (float) v, PCT).keywords("opacity transparency"),
						stepper("Corner radius", 2, 12, 1, c -> c.cornerRadius, (c, v) -> c.cornerRadius = (int) v, NUM),
						sw("Background blur", c -> c.blur, (c, v) -> c.blur = v))
				.group("Minecraft's own menus", "",
						sw("Glass buttons, sliders, fields, tabs", c -> c.uiGlass, (c, v) -> c.uiGlass = v),
						sw("Glass menu background", c -> c.uiGlassBackground, (c, v) -> c.uiGlassBackground = v),
						sw("Glass lists", c -> c.uiGlassLists, (c, v) -> c.uiGlassLists = v),
						sw("Glass toasts", c -> c.uiGlassToasts, (c, v) -> c.uiGlassToasts = v),
						sw("No blur behind menus in the game", c -> c.noMenuBlurInGame, (c, v) -> c.noMenuBlurInGame = v))
				.group("Extras", "The lava colour needs a restart.",
						sw("Own menu picture (stars, diamonds / background.png)", c -> c.uiBackdrop, (c, v) -> c.uiBackdrop = v),
						sw("Rainbow neon frame around it", c -> c.uiBackdropFrame, (c, v) -> c.uiBackdropFrame = v).when(c -> c.uiBackdrop),
						sw("Soft glow behind cards and items", c -> c.softGlow, (c, v) -> c.softGlow = v).note("With Full effects"),
						sw("Moments in menus", c -> c.menuMoments, (c, v) -> c.menuMoments = v).note("Cards come in and lift; sparkles with Full"),
						sw("Lava in the accent colour, with waves", c -> c.lavaAccent, (c, v) -> c.lavaAccent = v));

		// ---------------------------------------------------------------- Notifications
		Page notifications = page("Notifications", "Titles and moments that tell you something happened.", Symbols.BELL, Ui.RED)
				.group("Moments", "",
						sw("Rare drops as moments", c -> c.rareDropTitles, (c, v) -> c.rareDropTitles = v),
						sw("Title when a pet levels up", c -> c.petLevelTitle, (c, v) -> c.petLevelTitle = v),
						sw("Big show when a pet reaches its top level", c -> c.petMaxShow, (c, v) -> c.petMaxShow = v),
						sw("Big show on a SkyBlock level up", c -> c.skyblockLevelShow, (c, v) -> c.skyblockLevelShow = v))
				.group("Servers", "",
						sw("Title when the server closes", c -> c.serverCloseTitle, (c, v) -> c.serverCloseTitle = v),
						sw("Note when you were on a server lately", c -> c.lastServers, (c, v) -> c.lastServers = v),
						sw("Title when you may rejoin after a kick", c -> c.kickTimer, (c, v) -> c.kickTimer = v))
				.group("Reminders", "",
						sw("Booster Cookie running out", c -> c.cookieReminder, (c, v) -> c.cookieReminder = v),
						sw("Broodmother has spawned", c -> c.broodmotherAlert, (c, v) -> c.broodmotherAlert = v));

		// ---------------------------------------------------------------- HUD & Widgets
		Page hud = page("HUD & Widgets", "What stays on screen while you play.", Symbols.GRID, Ui.PURPLE)
				.group("", "Drag cards where you want them, change their size, or put them back.",
						screen("HUD Layout", p -> new dev.skyglass.hud.HudEditorScreen(p), () -> "Edit").keywords("move editor position"))
				.group("Status bars", "",
						sw("Health, mana and XP bars", c -> c.hudBars, (c, v) -> c.hudBars = v),
						sw("Numbers on the bars", c -> c.hudBarText, (c, v) -> c.hudBarText = v).when(c -> c.hudBars),
						sw("Defense and vitality bars", c -> c.hudSideBars, (c, v) -> c.hudSideBars = v).when(c -> c.hudBars),
						sw("Skill XP bar", c -> c.hudSkillBar, (c, v) -> c.hudSkillBar = v).when(c -> c.hudBars),
						sw("Hide SkyBlock's action bar", c -> c.hudHideActionBar, (c, v) -> c.hudHideActionBar = v).when(c -> c.hudBars),
						sw("Only on SkyBlock", c -> c.hudBarsOnlySkyblock, (c, v) -> c.hudBarsOnlySkyblock = v).when(c -> c.hudBars))
				.group("Hotbar and inventory", "",
						sw("Glass hotbar", c -> c.glassHotbar, (c, v) -> c.glassHotbar = v),
						sw("Inventory panel (27 slots)", c -> c.hudInventory, (c, v) -> c.hudInventory = v),
						sw("Pet tile with level ring", c -> c.petHud, (c, v) -> c.petHud = v))
				.group("Top of the screen", "",
						sw("FPS · Ping · TPS", c -> c.statsHud, (c, v) -> c.statsHud = v),
						sw("Boss bars and event banner", c -> c.bossGlass, (c, v) -> c.bossGlass = v))
				.group("Minecraft", "",
						sw("Hide status effect icons", c -> c.hideEffects, (c, v) -> c.hideEffects = v));

		// ---------------------------------------------------------------- Scoreboard (+ lines)
		Page boardLines = page("Lines", "Which lines the scoreboard shows.", Symbols.LIST, Ui.INDIGO)
				.group("Top", "",
						sw("Time and place", c -> c.boardTimePlace, (c, v) -> c.boardTimePlace = v),
						sw("Lobby code", c -> c.boardLobby, (c, v) -> c.boardLobby = v),
						sw("Island, players, profile", c -> c.boardIsland, (c, v) -> c.boardIsland = v),
						sw("Purse, bits, motes …", c -> c.boardCurrencies, (c, v) -> c.boardCurrencies = v))
				.group("Account", "",
						seg("Mayor", new String[] {"Hidden", "Name", "Perks"}, c -> c.boardMayor, (c, i) -> c.boardMayor = i),
						sw("Cookie buff", c -> c.boardCookie, (c, v) -> c.boardCookie = v),
						sw("Power and tuning", c -> c.boardMaxwell, (c, v) -> c.boardMaxwell = v),
						sw("Tab list info", c -> c.boardTabInfo, (c, v) -> c.boardTabInfo = v),
						sw("Party", c -> c.boardParty, (c, v) -> c.boardParty = v),
						sw("Quiver", c -> c.boardQuiver, (c, v) -> c.boardQuiver = v),
						sw("Skill XP per hour", c -> c.boardSkill, (c, v) -> c.boardSkill = v),
						sw("Stat lines", c -> c.boardStatLines, (c, v) -> c.boardStatLines = v))
				.group("Mining", "",
						sw("Mining info", c -> c.boardMining, (c, v) -> c.boardMining = v),
						sw("Powder", c -> c.boardPowder, (c, v) -> c.boardPowder = v),
						sw("Heart of the Mountain", c -> c.boardHotm, (c, v) -> c.boardHotm = v),
						sw("Forge, pickaxe ability", c -> c.boardCommissions, (c, v) -> c.boardCommissions = v),
						sw("Events, cold, mineshaft", c -> c.boardMineExtra, (c, v) -> c.boardMineExtra = v))
				.group("Activities", "",
						sw("Slayer quest", c -> c.boardSlayer, (c, v) -> c.boardSlayer = v),
						sw("Slayer maths", c -> c.boardSlayerMath, (c, v) -> c.boardSlayerMath = v),
						sw("Garden and farming", c -> c.boardGarden, (c, v) -> c.boardGarden = v),
						sw("Foraging, hunting", c -> c.boardForaging, (c, v) -> c.boardForaging = v),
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
						sw("Glass scoreboard", c -> c.boardEnabled, (c, v) -> c.boardEnabled = v))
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
						sw("Only on SkyBlock", c -> c.boardOnlySkyblock, (c, v) -> c.boardOnlySkyblock = v).when(c -> c.boardEnabled));

		// ---------------------------------------------------------------- Tab list
		Page tab = page("Tab List", "The player list when you hold Tab.", Symbols.PERSON, Ui.CYAN)
				.group("", "",
						sw("Glass tab list", c -> c.tabGlass, (c, v) -> c.tabGlass = v))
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
						sw("Trade adverts in all chat", c -> c.chatHideAds, (c, v) -> c.chatHideAds = v));
		Page chat = page("Chat", "A calmer chat: compact, sorted, with channels.", Symbols.BUBBLE, Ui.GREEN)
				.group("", "",
						sw("Glass chat", c -> c.chatOverlay, (c, v) -> c.chatOverlay = v),
						sw("Overlay when closed", c -> c.chatHudOverlay, (c, v) -> c.chatHudOverlay = v).when(c -> c.chatOverlay),
						sw("Message animations", c -> c.chatAnimations, (c, v) -> c.chatAnimations = v),
						sw("Tab suggestions (/warp, /joininstance …)", c -> c.chatSuggest, (c, v) -> c.chatSuggest = v),
						sw("Tabs switch channel", c -> c.chatSwitchChannel, (c, v) -> c.chatSwitchChannel = v))
				.group("Compacting", "Repeated lines get a counter instead of filling the chat.",
						sw("Repeated lines with counter", c -> c.chatCompact, (c, v) -> c.chatCompact = v),
						sw("Reward blocks in one line", c -> c.chatCompactBlocks, (c, v) -> c.chatCompactBlocks = v),
						sw("Stash reminder in one line", c -> c.chatCompactStash, (c, v) -> c.chatCompactStash = v),
						link("Hidden Messages", hidden).keywords("hide filter"))
				.group("Advanced", "",
						stepper("Chat lift", -120, 120, 2, c -> c.chatLift, (c, v) -> c.chatLift = (int) v, NUM));

		// ---------------------------------------------------------------- Inventory & Items (+ item info)
		Page itemInfo = page("Item Info & Prices", "What item tooltips tell you.", Symbols.BAG, Ui.ORANGE)
				.group("Prices", "Prices come from Skyblocker's public price service.",
						sw("Load prices", c -> c.prices, (c, v) -> c.prices = v),
						sw("NPC sell price", c -> c.priceNpc, (c, v) -> c.priceNpc = v).when(c -> c.prices),
						sw("Bazaar buy / sell", c -> c.priceBazaar, (c, v) -> c.priceBazaar = v).when(c -> c.prices),
						sw("Lowest BIN", c -> c.priceBin, (c, v) -> c.priceBin = v).when(c -> c.prices),
						sw("Average BIN (1 / 3 days)", c -> c.priceAvg, (c, v) -> c.priceAvg = v).when(c -> c.prices),
						sw("Motes price (Rift)", c -> c.priceMotes, (c, v) -> c.priceMotes = v).when(c -> c.prices),
						sw("Estimated value (upgrades)", c -> c.itemEstValue, (c, v) -> c.itemEstValue = v),
						sw("Chest value", c -> c.chestValue, (c, v) -> c.chestValue = v))
				.group("Details", "",
						sw("Museum category", c -> c.itemMuseum, (c, v) -> c.itemMuseum = v),
						sw("Obtained date", c -> c.itemObtained, (c, v) -> c.itemObtained = v),
						sw("Stacking enchant progress", c -> c.itemStacking, (c, v) -> c.itemStacking = v),
						sw("SkyBlock item ID", c -> c.priceShowId, (c, v) -> c.priceShowId = v))
				.group("Enchantments", "",
						sw("Colour by level", c -> c.enchantColors, (c, v) -> c.enchantColors = v),
						sw("Max level in rainbow colours", c -> c.enchantChroma, (c, v) -> c.enchantChroma = v),
						sw("Hide enchantment descriptions", c -> c.enchantHideDesc, (c, v) -> c.enchantHideDesc = v));
		Page inventory = page("Inventory & Items", "Your inventory, menus and what items are worth.", Symbols.BAG, Ui.ORANGE)
				.group("Menus", "",
						sw("Glass inventory and menus", c -> c.glassInventory, (c, v) -> c.glassInventory = v),
						sw("Item tooltips in the theme", c -> c.glassTooltips, (c, v) -> c.glassTooltips = v).note("Off: Minecraft's own"),
						sw("Level numbers on items", c -> c.slotText, (c, v) -> c.slotText = v),
						sw("Item lock", c -> c.itemLock, (c, v) -> c.itemLock = v).note("L over an item: it cannot be dropped"),
						link("Item Info & Prices", itemInfo).keywords("tooltip price bin bazaar npc"))
				.group("Rarity", "",
						sw("Rarity backgrounds", c -> c.rarityBackground, (c, v) -> c.rarityBackground = v),
						slider("Strength", 0.2, 1.0, 0.1, c -> c.rarityOpacity, (c, v) -> c.rarityOpacity = (float) v, PCT),
						sw("Tint common items", c -> c.rarityShowCommon, (c, v) -> c.rarityShowCommon = v),
						sw("Hotbar and off-hand", c -> c.rarityHotbar, (c, v) -> c.rarityHotbar = v),
						sw("Inventory, menus, cursor", c -> c.rarityMenus, (c, v) -> c.rarityMenus = v),
						sw("Tooltip border", c -> c.rarityTooltips, (c, v) -> c.rarityTooltips = v),
						sw("Dropped items, item frames", c -> c.rarityDropped, (c, v) -> c.rarityDropped = v))
				.group("Helpers", "",
						sw("Search overlay (AH, Bazaar, Museum)", c -> c.signHelper, (c, v) -> c.signHelper = v),
						sw("Museum: missing items", c -> c.museumHelper, (c, v) -> c.museumHelper = v),
						sw("Experimentation Table solver", c -> c.experimentSolver, (c, v) -> c.experimentSolver = v),
						sw("Reforge list beside the Blacksmith", c -> c.reforgeHelper, (c, v) -> c.reforgeHelper = v).note("A target reforge stops the button"),
						sw("Protect reforges from reforge stones", c -> c.reforgeProtect, (c, v) -> c.reforgeProtect = v))
				.group("Sacks", "",
						sw("Sack value beside a sack", c -> c.sackValue, (c, v) -> c.sackValue = v),
						sw("Sack value always on the HUD", c -> c.sackHud, (c, v) -> c.sackHud = v),
						sw("Value on [Sacks] messages", c -> c.sackPrices, (c, v) -> c.sackPrices = v),
						seg("Sack prices", new String[] {"Bazaar", "NPC"}, c -> c.sackBazaar ? 0 : 1, (c, i) -> c.sackBazaar = i == 0),
						stepper("Items shown", 3, 20, 1, c -> c.sackRows, (c, v) -> c.sackRows = (int) v, NUM));

		// ---------------------------------------------------------------- Storage & Sets
		Page storage = page("Storage & Sets", "Ender chest, backpacks, wardrobe and equipment in one view.", Symbols.CHEST, Ui.BROWN)
				.group("Storage", "",
						sw("Storage overlay", c -> c.storageOverlay, (c, v) -> c.storageOverlay = v),
						sw("Hide the menu's button row", c -> c.storageHideButtons, (c, v) -> c.storageHideButtons = v).when(c -> c.storageOverlay),
						sw("Toolkit buttons", c -> c.storageToolkits, (c, v) -> c.storageToolkits = v).when(c -> c.storageOverlay),
						stepper("Cards per row", 1, 6, 1, c -> c.storageColumns <= 0 ? 3 : c.storageColumns, (c, v) -> c.storageColumns = (int) v, NUM).when(c -> c.storageOverlay),
						stepper("Visible rows", 1, 6, 1, c -> c.storageRows, (c, v) -> c.storageRows = (int) v, NUM).when(c -> c.storageOverlay),
						slider("Item size", 0.6, 1.0, 0.05, c -> c.itemScale, (c, v) -> c.itemScale = (float) v, PCT).when(c -> c.storageOverlay))
				.group("Wardrobe and equipment", "",
						sw("Wardrobe overlay", c -> c.wardrobeOverlay, (c, v) -> c.wardrobeOverlay = v),
						sw("Equipment overlay", c -> c.equipmentOverlay, (c, v) -> c.equipmentOverlay = v),
						sw("Loadout overlay", c -> c.loadoutOverlay, (c, v) -> c.loadoutOverlay = v),
						sw("Number keys pick a set", c -> c.wardrobeHotkeys, (c, v) -> c.wardrobeHotkeys = v),
						sw("Player models on the set cards", c -> c.playerModels, (c, v) -> c.playerModels = v),
						sw("Labels on the cards", c -> c.cardLabels, (c, v) -> c.cardLabels = v))
				.group("Layout", "",
						stepper("Sets per row", 0, 9, 1, c -> c.setColumns, (c, v) -> c.setColumns = (int) v, v -> v <= 0 ? "Auto" : String.valueOf(Math.round(v))),
						stepper("Loadout columns", 2, 9, 1, c -> c.loadoutColumns, (c, v) -> c.loadoutColumns = (int) v, NUM),
						stepper("Loadout rows", 1, 8, 1, c -> c.loadoutRows, (c, v) -> c.loadoutRows = (int) v, NUM),
						slider("Overlay width", 1.0, 2.5, 0.1, c -> c.widthScale, (c, v) -> c.widthScale = (float) v, PCT));

		// ---------------------------------------------------------------- Navigation
		Page nav = page("Navigation", "Paths, waypoints and teleports.", Symbols.ARROW, Ui.BLUE)
				.group("Path", "",
						sw("Path line", c -> c.navPath, (c, v) -> c.navPath = v),
						sw("Path line in the air, from your view", c -> c.navAir, (c, v) -> c.navAir = v),
						sw("Shortest way through the air (teleport)", c -> c.navFly, (c, v) -> c.navFly = v),
						sw("Target capsule at the top", c -> c.navHud, (c, v) -> c.navHud = v))
				.group("Waypoints", "",
						sw("[Go] on coordinates in chat", c -> c.chatCoords, (c, v) -> c.chatCoords = v),
						sw("Fairy souls", c -> c.fairySouls, (c, v) -> c.fairySouls = v).note("/sg souls"))
				.group("Teleport", "",
						sw("Teleport preview", c -> c.tpPreview, (c, v) -> c.tpPreview = v),
						sw("Smooth teleport camera", c -> c.tpSmooth, (c, v) -> c.tpSmooth = v),
						slider("Glide length", 80, 500, 20, c -> c.tpSmoothMs, (c, v) -> c.tpSmoothMs = (int) v, unit(" ms")).when(c -> c.tpSmooth));

		// ---------------------------------------------------------------- Trackers & Planner
		Page trackers = page("Trackers & Planner", "What you gain, and what to do next.", Symbols.CHART, Ui.PINK)
				.group("Dashboard", "Forge planner, Ironman goals and todos. /sg dashboard opens it too.",
						screen("Dashboard", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open").keywords("forge planner ironman todo"),
						sw("\"Today\" card: the next three todos", c -> c.todayHud, (c, v) -> c.todayHud = v),
						sw("Count what SkyGlass sees", c -> dev.skyglass.planner.PlannerStore.get().autoStock, (c, v) -> {
							dev.skyglass.planner.PlannerStore.get().autoStock = v;
							dev.skyglass.planner.PlannerStore.changed();
						}).note("Sacks, storage and inventory count as \"have\""))
				.group("Profit tracker", "",
						sw("Profit tracker", c -> c.profitTracker, (c, v) -> c.profitTracker = v),
						seg("Shows", new String[] {"Session", "All time"}, c -> c.trackerAllTime ? 1 : 0, (c, i) -> c.trackerAllTime = i == 1).when(c -> c.profitTracker),
						stepper("Items listed", 3, 15, 1, c -> c.profitItems, (c, v) -> c.profitItems = (int) v, NUM).when(c -> c.profitTracker))
				.group("Item pickup log", "",
						sw("Item pickup log", c -> c.pickupLog, (c, v) -> c.pickupLog = v),
						sw("Sack items in the log", c -> c.pickupLogSacks, (c, v) -> c.pickupLogSacks = v).when(c -> c.pickupLog),
						stepper("A line stays", 2, 20, 1, c -> c.pickupLogSeconds, (c, v) -> c.pickupLogSeconds = (int) v, unit(" s")).when(c -> c.pickupLog));

		// ---------------------------------------------------------------- Keys
		Page keys = page("Keys", "Keys for SkyGlass and for commands.", Symbols.KEYBOARD, Ui.GRAY)
				.group("Commands", "Click a key, then press the new one. Esc removes it.",
						key("Dashboard", "@dashboard"),
						key("/loadout", "loadout"),
						key("/stats", "stats"),
						key("/eq", "eq"),
						key("/wardrobe", "wardrobe"));

		// ---------------------------------------------------------------- Mining (+ effects)
		Page miningFx = page("Effects & Moments", "How mining feels.", Symbols.PICKAXE, Ui.MINT)
				.group("", "",
						sw("Mining effects", c -> c.miningFx, (c, v) -> c.miningFx = v),
						sw("Sounds of the effects", c -> c.miningFxSounds, (c, v) -> c.miningFxSounds = v).when(c -> c.miningFx),
						sw("Pristine: sparkles, +gems, combo", c -> c.miningPristineFx, (c, v) -> c.miningPristineFx = v).when(c -> c.miningFx),
						sw("Pristine combo card next to the hotbar", c -> c.pristineCard, (c, v) -> c.pristineCard = v).when(c -> c.miningFx),
						sw("Luck shows: Mineshaft, Goblins, stamps", c -> c.miningLuckFx, (c, v) -> c.miningLuckFx = v).when(c -> c.miningFx),
						sw("Mining event banner", c -> c.miningEventBanner, (c, v) -> c.miningEventBanner = v).when(c -> c.miningFx),
						sw("Confetti on a finished commission", c -> c.miningConfetti, (c, v) -> c.miningConfetti = v).when(c -> c.miningFx),
						sw("Powder chest loot fan", c -> c.miningChestFan, (c, v) -> c.miningChestFan = v).when(c -> c.miningFx),
						sw("Ring when a pickaxe ability is ready", c -> c.miningAbilityRing, (c, v) -> c.miningAbilityRing = v).when(c -> c.miningFx));
		Page mining = page("Mining", "Commissions, the Crystal Hollows, mineshafts and ghosts.", Symbols.PICKAXE, Ui.MINT)
				.group("Commissions", "The guide leads you to the next block of your commission and stays at the vein you mine.",
						sw("Commission HUD", c -> c.mineCommHud, (c, v) -> c.mineCommHud = v),
						sw("Commission guide", c -> c.commGuide, (c, v) -> {
							c.commGuide = v;
							dev.skyglass.mining.CommissionGuide.setOn(v);
						}).note("Path and outline to the next block").keywords("pathfinder"),
						sw("Outline its blocks", c -> c.commHighlight, (c, v) -> c.commHighlight = v),
						sw("Outline in the block's own colour", c -> c.commGlowBlockColor, (c, v) -> c.commGlowBlockColor = v),
						sw("READY / DONE titles", c -> c.miningTitles, (c, v) -> c.miningTitles = v),
						sw("Short title for a Glacite commission", c -> c.commGlaciteTitle, (c, v) -> c.commGlaciteTitle = v),
						sw("Also on the scoreboard", c -> c.mineCommOnBoard, (c, v) -> c.mineCommOnBoard = v))
				.group("Commission card", "",
						sw("Icons", c -> c.mineCommIcons, (c, v) -> c.mineCommIcons = v).when(c -> c.mineCommHud),
						menu("Position", POSITIONS, c -> c.mineCommAnchor, (c, i) -> c.mineCommAnchor = i).when(c -> c.mineCommHud),
						slider("Scale", 0.7, 1.5, 0.05, c -> c.mineCommScale, (c, v) -> c.mineCommScale = (float) v, PCT).when(c -> c.mineCommHud))
				.group("Ghosts (the Mist)", "",
						sw("Ghost card", c -> c.ghostCard, (c, v) -> c.ghostCard = v).note("Kills, Sorrow, Plasma … per hour"),
						sw("Drops fly into the inventory", c -> c.ghostFly, (c, v) -> c.ghostFly = v).note("+1 Sorrow"),
						sw("Outline the ghosts", c -> c.ghostEsp, (c, v) -> c.ghostEsp = v).keywords("esp"))
				.group("Crystal Hollows", "",
						sw("Map", c -> c.hollowsMap, (c, v) -> c.hollowsMap = v).note("Areas, structures, you"),
						sw("Structures: dot with name", c -> c.hollowsStructEsp, (c, v) -> c.hollowsStructEsp = v),
						sw("Powder chests: box, timer, lock", c -> c.powderChests, (c, v) -> c.powderChests = v),
						sw("Metal detector solver", c -> c.metalDetector, (c, v) -> c.metalDetector = v),
						sw("Wishing compass solver", c -> c.wishingCompass, (c, v) -> c.wishingCompass = v),
						sw("Area border walls", c -> c.hollowsWalls, (c, v) -> c.hollowsWalls = v))
				.group("Glacite Mineshaft", "",
						sw("Entrance outline in the tunnels", c -> c.shaftPortal, (c, v) -> c.shaftPortal = v),
						sw("Mobs (pink glow)", c -> c.mineEspMobs, (c, v) -> c.mineEspMobs = v),
						sw("Fossils", c -> c.mineEspFossils, (c, v) -> c.mineEspFossils = v),
						sw("Frozen corpses", c -> c.mineEspCorpses, (c, v) -> c.mineEspCorpses = v),
						sw("Entrance (green)", c -> c.mineEspEntrance, (c, v) -> c.mineEspEntrance = v),
						sw("Corpse profit in chat", c -> c.corpseProfit, (c, v) -> c.corpseProfit = v).note("Loot minus the key"))
				.group("More", "",
						sw("Golden / Diamond Goblins glow", c -> c.goblinGlow, (c, v) -> c.goblinGlow = v),
						link("Effects & Moments", miningFx),
						screen("Forge Planner", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open"));

		// ---------------------------------------------------------------- Combat & Slayer
		Page combat = page("Combat & Slayer", "Bosses, mobs, cooldowns and damage.", Symbols.SWORD, Ui.RED)
				.group("Slayer", "",
						sw("Titles: boss, slain + time, failed", c -> c.slayerAlerts, (c, v) -> c.slayerAlerts = v),
						sw("BOSS SOON when the quest is 90% full", c -> c.slayerSoon, (c, v) -> c.slayerSoon = v),
						sw("Boss card: health, hits, time left", c -> c.slayerBossCard, (c, v) -> c.slayerBossCard = v),
						sw("Slayer session card", c -> c.slayerSessionCard, (c, v) -> c.slayerSessionCard = v).note("Kills, times, XP, RNG"),
						sw("Drops as moments", c -> c.luckDrops, (c, v) -> c.luckDrops = v))
				.group("Your boss", "",
						sw("Line to your boss", c -> c.slayerTracer, (c, v) -> c.slayerTracer = v),
						sw("Hide other players' bosses", c -> c.slayerHideOthers, (c, v) -> c.slayerHideOthers = v),
						sw("Boss mechanics", c -> c.slayerMechanics, (c, v) -> c.slayerMechanics = v).note("Chips, titles, pillar, egg sacs, heads"),
						sw("Boss and miniboss glow", c -> c.slayerGlow, (c, v) -> c.slayerGlow = v),
						sw("Boss ESP: box and health through walls", c -> c.slayerBossEsp, (c, v) -> c.slayerBossEsp = v),
						sw("Voidgloom beacon: red box and title", c -> c.slayerBeacon, (c, v) -> c.slayerBeacon = v))
				.group("Combat", "",
						screen("Custom Mob ESP", p -> new dev.skyglass.combat.MobEspScreen(p), () -> {
							int n = dev.skyglass.combat.MobEsp.entries().size();
							return n == 0 ? "None" : n + (n == 1 ? " mob" : " mobs");
						}).keywords("glow outline"),
						sw("Ability cooldowns on items", c -> c.abilityCooldowns, (c, v) -> c.abilityCooldowns = v),
						sw("Power orb card", c -> c.deployableHud, (c, v) -> c.deployableHud = v))
				.group("Damage numbers", "",
						sw("Own damage numbers", c -> c.damageNumbers, (c, v) -> c.damageNumbers = v).note("Bold, crits glow"),
						sw("Short damage numbers (1.23M)", c -> c.damageShort, (c, v) -> c.damageShort = v),
						sw("Hide damage numbers", c -> c.hideDamageSplash, (c, v) -> c.hideDamageSplash = v));

		// ---------------------------------------------------------------- Fishing
		Page fishing = page("Fishing", "Bites, sea creatures and trophy fish.", Symbols.FISH, Ui.TEAL)
				.group("Alerts", "",
						sw("Bite alert, timer, rare creatures", c -> c.fishingAlerts, (c, v) -> c.fishingAlerts = v),
						sw("Catches as moments", c -> c.fishingMoments, (c, v) -> c.fishingMoments = v),
						sw("Good / great / outstanding catches", c -> c.fishingTreasureTitles, (c, v) -> c.fishingTreasureTitles = v),
						sw("Vanquisher alert", c -> c.vanquisherAlert, (c, v) -> c.vanquisherAlert = v),
						sw("Kill alert: cap reached or 5 minutes", c -> c.fishingCapAlert, (c, v) -> c.fishingCapAlert = v),
						stepper("Sea creature cap", 5, 60, 1, c -> c.fishingCap, (c, v) -> c.fishingCap = (int) v, NUM).when(c -> c.fishingCapAlert),
						sw("Running out of air", c -> c.fishingAirAlert, (c, v) -> c.fishingAirAlert = v),
						sw("Hotspot near you / gone", c -> c.fishingHotspots, (c, v) -> c.fishingHotspots = v),
						sw("Golden fish timer", c -> c.fishingGoldenTimer, (c, v) -> c.fishingGoldenTimer = v))
				.group("Bite", "",
						sw("Bell sound on a bite", c -> c.fishingBiteSound, (c, v) -> c.fishingBiteSound = v),
						sw("Ring around the crosshair", c -> c.fishingBiteRing, (c, v) -> c.fishingBiteRing = v),
						sw("Hide the timer over the bobber", c -> c.fishingHideTag, (c, v) -> c.fishingHideTag = v))
				.group("Sea creatures", "",
						sw("Sea creature card", c -> c.fishingTracker, (c, v) -> c.fishingTracker = v),
						seg("Card shows", new String[] {"Session", "All time"}, c -> c.fishingTrackerTotal ? 1 : 0, (c, i) -> c.fishingTrackerTotal = i == 1).when(c -> c.fishingTracker),
						stepper("Creatures listed", 3, 15, 1, c -> c.fishingTrackerRows, (c, v) -> c.fishingTrackerRows = (int) v, NUM).when(c -> c.fishingTracker),
						sw("Rare creatures nearby: health and glow", c -> c.fishingNearby, (c, v) -> c.fishingNearby = v),
						sw("Rare catch cinematic", c -> c.fishingCinematic, (c, v) -> c.fishingCinematic = v),
						sw("Rare creature slain: stamp with the time", c -> c.fishingKillTime, (c, v) -> c.fishingKillTime = v))
				.group("Trophy fish", "",
						sw("Trophy show", c -> c.trophyShow, (c, v) -> c.trophyShow = v).note("Minimal effects: gold and diamond only"),
						sw("Title for bronze too", c -> c.fishingTrophyBronze, (c, v) -> c.fishingTrophyBronze = v),
						sw("Trophy collection card", c -> c.trophyCard, (c, v) -> c.trophyCard = v),
						sw("Geyser square (Steaming-Hot Flounder)", c -> c.geyserBox, (c, v) -> c.geyserBox = v),
						sw("Hide geyser smoke", c -> c.geyserHideParticles, (c, v) -> c.geyserHideParticles = v))
				.group("Rings", "",
						sw("Lootshare ring around rare creatures", c -> c.fishingLootshareRing, (c, v) -> c.fishingLootshareRing = v),
						sw("Totem of Corruption: time left", c -> c.fishingTotem, (c, v) -> c.fishingTotem = v),
						sw("Totem of Corruption range", c -> c.fishingTotemRing, (c, v) -> c.fishingTotemRing = v))
				.group("Hide", "",
						sw("Other players' chum buckets", c -> c.fishingHideChum, (c, v) -> c.fishingHideChum = v),
						sw("Players close to your bobber", c -> c.fishingHidePlayersNearBobber, (c, v) -> c.fishingHidePlayersNearBobber = v),
						sw("Other players' hooks", c -> c.fishingHideHooks, (c, v) -> c.fishingHideHooks = v))
				.group("Chat and session", "",
						sw("Compact catch lines in chat", c -> c.fishingCompactChat, (c, v) -> c.fishingCompactChat = v),
						sw("Session recap when you stop fishing", c -> c.fishingRecap, (c, v) -> c.fishingRecap = v));

		// ---------------------------------------------------------------- Farming
		Page farming = page("Farming", "The Garden: pests, plots and visitors.", Symbols.LEAF, Ui.YELLOW)
				.group("", "",
						sw("Farming card", c -> c.farmingHud, (c, v) -> c.farmingHud = v).note("Blocks per second, crops per hour, yaw / pitch"))
				.group("Pests", "",
						sw("Pest ESP and infested plots", c -> c.gardenPests, (c, v) -> c.gardenPests = v),
						sw("Plot borders", c -> c.gardenPlotBorders, (c, v) -> c.gardenPlotBorders = v),
						stepper("Build limit", 59, 200, 1, c -> c.gardenBuildTop <= 0 ? 59 : c.gardenBuildTop, (c, v) -> c.gardenBuildTop = v <= 59 ? 0 : (int) v,
								v -> v <= 59 ? "Auto" : "y " + Math.round(v)).when(c -> c.gardenPlotBorders))
				.group("Visitors", "",
						sw("Arrival title, offer cost card", c -> c.visitorHelper, (c, v) -> c.visitorHelper = v));

		// ---------------------------------------------------------------- Foraging & Hunting
		Page foraging = page("Foraging & Hunting", "Trees, shards and the hunt.", Symbols.TREE, Ui.GREEN)
				.group("Foraging", "",
						sw("Foraging card", c -> c.foragingHud, (c, v) -> c.foragingHud = v).note("Tree progress, sweep, toughness, whispers / h"),
						sw("TIMBER and your share of the tree", c -> c.foragingTitles, (c, v) -> c.foragingTitles = v),
						sw("Highlight full honeyhives, lushlilac …", c -> c.foragingHighlight, (c, v) -> c.foragingHighlight = v),
						sw("Tree gift, bonus gifts, Queen Bee moments", c -> c.foragingMoments, (c, v) -> c.foragingMoments = v),
						sw("Hide the Sweep Details chat lines", c -> c.foragingHideSweepChat, (c, v) -> c.foragingHideSweepChat = v),
						sw("Mute the phantoms", c -> c.mutePhantoms, (c, v) -> c.mutePhantoms = v))
				.group("Shards", "",
						sw("Each shard pops up with its value", c -> c.shardMoments, (c, v) -> c.shardMoments = v),
						sw("Shards card", c -> c.shardCard, (c, v) -> c.shardCard = v).note("What came, per hour, worth"))
				.group("Hunting", "",
						sw("Lasso progress under the crosshair", c -> c.lassoHud, (c, v) -> c.lassoHud = v),
						sw("Torrhus / Safari mob ESP", c -> c.huntingEsp, (c, v) -> c.huntingEsp = v),
						sw("Critter Capsule flight and target", c -> c.huntingTrajectory, (c, v) -> c.huntingTrajectory = v),
						stepper("Capsule speed", 50, 400, 5, c -> c.capsuleSpeed, (c, v) -> c.capsuleSpeed = (int) v, v -> String.format(Locale.ROOT, "%.2f", v / 100.0)).when(c -> c.huntingTrajectory),
						stepper("Capsule gravity", 0, 120, 2, c -> c.capsuleGravity, (c, v) -> c.capsuleGravity = (int) v, v -> String.format(Locale.ROOT, "%.3f", v / 1000.0)).when(c -> c.huntingTrajectory));

		// ---------------------------------------------------------------- Dungeons, The End, Events
		Page dungeons = page("Dungeons", "Secrets, keys and what the chests are worth.", Symbols.SKULL, 0x6E6E73)
				.group("Secrets", "",
						sw("Secret ESP: chests, levers, essence, key", c -> c.dungeonSecretEsp, (c, v) -> c.dungeonSecretEsp = v),
						sw("Bat ESP", c -> c.dungeonBatEsp, (c, v) -> c.dungeonBatEsp = v),
						sw("Starred mobs and minibosses", c -> c.dungeonStarredEsp, (c, v) -> c.dungeonStarredEsp = v),
						sw("Wither and Blood key", c -> c.dungeonKeyEsp, (c, v) -> c.dungeonKeyEsp = v))
				.group("Chests", "",
						sw("Reward chest value, cost and profit", c -> c.rewardChestProfit, (c, v) -> c.rewardChestProfit = v));
		Page end = page("The End", "Zealots, specials and dragons.", Symbols.EYE, Ui.PURPLE)
				.group("Zealots", "",
						sw("Rainbow glow around zealots", c -> c.zealotGlow, (c, v) -> c.zealotGlow = v),
						sw("Special zealot title", c -> c.zealotAlert, (c, v) -> c.zealotAlert = v),
						sw("Counter card", c -> c.endKillsHud, (c, v) -> c.endKillsHud = v).note("Zealots, specials, armour kills"),
						sw("Mute the enderman death sound", c -> c.muteEndermanDeath, (c, v) -> c.muteEndermanDeath = v))
				.group("Dragon", "",
						sw("Title when a dragon spawns", c -> c.dragonAlert, (c, v) -> c.dragonAlert = v));
		Page events = page("Events", "Diana, Hoppity, the Chocolate Factory and more.", Symbols.STAR, Ui.ORANGE)
				.group("Calendar", "",
						sw("Calendar tooltips in your clock time", c -> c.eventPanel, (c, v) -> c.eventPanel = v))
				.group("Diana", "",
						sw("Diana card, rare mob titles, [Share]", c -> c.diana, (c, v) -> c.diana = v),
						sw("Waypoint for Inquisitors your party shares", c -> c.dianaShared, (c, v) -> c.dianaShared = v))
				.group("Hoppity's Hunt", "",
						sw("Eggs, new rabbits, duplicates, barn full", c -> c.hoppity, (c, v) -> c.hoppity = v),
						sw("Eggs card", c -> c.hoppityCard, (c, v) -> c.hoppityCard = v))
				.group("Chocolate Factory", "",
						sw("Card beside the menu, best upgrade framed", c -> c.chocolateHelper, (c, v) -> c.chocolateHelper = v),
						sw("Stray rabbits framed, with sound and title", c -> c.chocolateStray, (c, v) -> c.chocolateStray = v))
				.group("Crimson Isle", "",
						sw("Miniboss spawning / down, Pablo's flower", c -> c.crimsonAlerts, (c, v) -> c.crimsonAlerts = v))
				.group("Rift", "",
						sw("Title when the Rift time runs low", c -> c.riftTimeWarnings, (c, v) -> c.riftTimeWarnings = v));

		// ---------------------------------------------------------------- About
		Page about = page("About", "SkyGlass for Hypixel SkyBlock.", Symbols.INFO, Ui.GRAY)
				.group("", "SkyGlass is open source under the MIT license. Item data comes from the NotEnoughUpdates-REPO, the SkyHanni-REPO and SkyblockRepo (all MIT).",
						info("Version", dev.skyglass.SkyGlass::version),
						info("Minecraft", () -> "26.2 · Fabric"),
						info("License", () -> "MIT"));

		side.add(new Entry(null, general));
		side.add(new Entry(null, appearance));
		side.add(new Entry(null, notifications));
		side.add(new Entry("Screen", hud));
		side.add(new Entry(null, board));
		side.add(new Entry(null, tab));
		side.add(new Entry(null, chat));
		side.add(new Entry("Items", inventory));
		side.add(new Entry(null, storage));
		side.add(new Entry("Play", nav));
		side.add(new Entry(null, trackers));
		side.add(new Entry(null, keys));
		side.add(new Entry("Islands & Skills", mining));
		side.add(new Entry(null, combat));
		side.add(new Entry(null, fishing));
		side.add(new Entry(null, farming));
		side.add(new Entry(null, foraging));
		side.add(new Entry(null, dungeons));
		side.add(new Entry(null, end));
		side.add(new Entry(null, events));
		side.add(new Entry("", about));
		sidebar = List.copyOf(side);

		List<Opt> list = new ArrayList<>();
		for (Entry e : side) collect(e.page(), list);
		all = List.copyOf(list);
	}

	private static void collect(Page p, List<Opt> out) {
		for (Group g : p.groups) {
			for (Opt o : g.opts()) {
				if (o.kind != Opt.Kind.PREVIEW && o.kind != Opt.Kind.INFO) out.add(o);
				if (o.kind == Opt.Kind.LINK && o.page != null) collect(o.page, out);
			}
		}
	}

	private static String[] themeLabels() {
		Theme[] t = Theme.values();
		String[] out = new String[t.length];
		for (int i = 0; i < t.length; i++) out[i] = t[i].label;
		return out;
	}
}
