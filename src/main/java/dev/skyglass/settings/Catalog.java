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
 * <p>
 * Switches are either <b>options</b> ({@link #sw}: how something behaves) or <b>features</b> ({@link #feature}: whether it runs at
 * all). Fresh settings turn on only the {@code essential()} features - what SkyBlock players need everywhere (research in
 * docs/REDESIGN.md, part 7). The pages of the islands and skills have a main switch ({@link #area}) that turns all their features off
 * and back on as they were; the first time, it brings the {@code recommended()} ones. Those features only show where they belong.
 */
public final class Catalog {
	private Catalog() {
	}

	/** A line of the sidebar: a page, or the heading of the next pages ("" = only a gap). */
	public record Entry(String section, Page page) {
	}

	private static List<Entry> sidebar;
	private static List<Opt> all;
	private static List<Page> areas;

	public static List<Entry> sidebar() {
		if (sidebar == null) build();
		return sidebar;
	}

	/** Every setting, sub pages included, in catalog order (for the search). */
	public static List<Opt> all() {
		if (all == null) build();
		return all;
	}

	/** The pages of the islands and skills, each with its main switch (for "What do you play?"). */
	public static List<Page> areas() {
		if (areas == null) build();
		return areas;
	}

	private static Opt ironman;

	/** "Ironman: NPC prices only" (also asked in "What do you play?"). */
	static Opt ironman() {
		if (ironman == null) build();
		return ironman;
	}

	// ------------------------------------------------------------------------------------------------ features

	/** Every feature to its start value: on only what SkyBlock players need everywhere. Fresh settings, a reset and the 1.48 step. */
	public static void applyEssentials(GlassConfig c) {
		for (Opt o : all()) if (o.feature) o.setOn.accept(c, o.essential);
	}

	/** Brings back every feature as it was before 1.48 (from the copy kept then). */
	static void restoreFeatures() {
		GlassConfig old = GlassConfig.readBackup();
		if (old == null) return;
		GlassConfig c = GlassConfig.get();
		for (Opt o : all()) if (o.feature) o.setOn.accept(c, o.isOn.test(old));
		c.areaMemory.clear();
		Opt.dirty = true;
	}

	/** Turns an area on or off: off remembers what was on, on brings that back (the first time: its recommended features). */
	static void setArea(Page p, GlassConfig c, boolean on) {
		List<Opt> fs = p.features();
		if (!on) {
			List<String> was = new ArrayList<>();
			for (Opt f : fs) if (f.isOn.test(c)) was.add(f.title);
			if (!was.isEmpty()) c.areaMemory.put(p.title, was);
			for (Opt f : fs) f.setOn.accept(c, false);
			return;
		}
		List<String> was = c.areaMemory.get(p.title);
		boolean any = false;
		if (was != null) for (Opt f : fs) if (was.contains(f.title)) {
			f.setOn.accept(c, true);
			any = true;
		}
		if (!any) for (Opt f : fs) if (f.essential || f.recommended) {
			f.setOn.accept(c, true);
			any = true;
		}
		if (!any) for (Opt f : fs) f.setOn.accept(c, true);
	}

	static boolean areaOn(Page p, GlassConfig c) {
		for (Opt f : p.features()) if (f.isOn.test(c)) return true;
		return false;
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

	/** What the catalog was built from that can change while you play (the mobs met): the settings build it anew when it differs. */
	private static int builtFrom;

	private static int dynamic() {
		return GlassConfig.get().huntMobs.keySet().hashCode();
	}

	/** Lists that grew since the catalog was built (1.56.7). */
	static boolean stale() {
		return sidebar != null && builtFrom != dynamic();
	}

	/** Builds the catalog anew; pages are new objects afterwards - look them up again with {@link #page}. */
	static void rebuild() {
		sidebar = null;
		all = null;
		areas = null;
		ironman = null;
		build();
	}

	/** The page with this title (sub pages included), or null. */
	static Page page(String title) {
		for (Entry e : sidebar()) {
			Page p = find(e.page(), title);
			if (p != null) return p;
		}
		return null;
	}

	private static Page find(Page p, String title) {
		if (p.title.equals(title)) return p;
		for (Group g : p.groups) {
			for (Opt o : g.opts()) {
				if (o.kind != Opt.Kind.LINK || o.page == null) continue;
				Page f = find(o.page, title);
				if (f != null) return f;
			}
		}
		return null;
	}

	/** The hunting ESP's mobs (1.56.7): what a newly met mob does, all on / all off, and one switch per mob met so far. */
	private static Opt[] huntMobControls() {
		List<Opt> out = new ArrayList<>();
		out.add(sw("A mob met for the first time glows", c -> c.huntMobsNew, (c, v) -> c.huntMobsNew = v).when(c -> c.huntingEsp)
				.note("Off: only the mobs you switch on below").keywords("esp new mobs default"));
		out.add(button("All on", () -> {
			GlassConfig.get().huntMobs.replaceAll((k, v) -> true);
			Opt.dirty = true;
		}).when(c -> c.huntingEsp && !c.huntMobs.isEmpty()));
		out.add(button("All off", () -> {
			GlassConfig.get().huntMobs.replaceAll((k, v) -> false);
			Opt.dirty = true;
		}).when(c -> c.huntingEsp && !c.huntMobs.isEmpty()));
		return out.toArray(new Opt[0]);
	}

	private static Opt[] huntMobList() {
		List<Opt> out = new ArrayList<>();
		List<String> names = new ArrayList<>(GlassConfig.get().huntMobs.keySet());
		names.sort(String.CASE_INSENSITIVE_ORDER);
		for (String n : names) {
			out.add(sw(n, c -> Boolean.TRUE.equals(c.huntMobs.get(n)), (c, v) -> c.huntMobs.put(n, v)).when(c -> c.huntingEsp).keywords("esp mob galatea torrhus " + n));
		}
		return out.toArray(new Opt[0]);
	}

	/** One switch per ore / gemstone of an area (1.56.0), shown while the ESP is on. */
	private static Opt[] espKinds(int area) {
		List<Opt> out = new java.util.ArrayList<>();
		for (dev.skyglass.mining.OreEsp.Kind k : dev.skyglass.mining.OreEsp.KINDS) {
			if (k.area() != area) continue;
			String key = k.key();
			out.add(sw(k.name(), c -> c.oreEsp.contains(key), (c, v) -> {
				if (v) c.oreEsp.add(key);
				else c.oreEsp.remove(key);
			}).when(c -> c.oreEspOn).keywords("esp " + key));
		}
		return out.toArray(new Opt[0]);
	}

	/** An option: how something behaves. Fresh settings and the main switches leave it alone. */
	static Opt sw(String title, Predicate<GlassConfig> get, BiConsumer<GlassConfig, Boolean> set) {
		Opt o = new Opt(Opt.Kind.SWITCH, title);
		o.isOn = get;
		o.setOn = set;
		return o;
	}

	/** A feature: whether something runs at all. Off in fresh settings unless marked {@code essential()}. */
	static Opt feature(String title, Predicate<GlassConfig> get, BiConsumer<GlassConfig, Boolean> set) {
		Opt o = sw(title, get, set);
		o.feature = true;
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

	/** Gives an island or skill page its main switch on top; the rest of the page shows while it is on. */
	private static Page area(Page p, String tile, String footer) {
		Opt main = new Opt(Opt.Kind.SWITCH, p.title);
		main.isOn = c -> areaOn(p, c);
		main.setOn = (c, on) -> setArea(p, c, on);
		p.tile = tile;
		return p.master(main, footer);
	}

	// ------------------------------------------------------------------------------------------------ the catalog

	private static void build() {
		builtFrom = dynamic();
		List<Entry> side = new ArrayList<>();

		// ---------------------------------------------------------------- General
		Page general = page("General", "How SkyGlass behaves everywhere.", Symbols.GEAR, Ui.GRAY)
				.group("", "Choose your islands and skills: SkyGlass turns on what helps there, and shows it only there.",
						button("What do you play?", SettingsScreen::askWhatYouPlay).keywords("setup islands skills welcome"))
				.group("Motion", "Minimal keeps every animation short and cheap. Full adds glows, sparkles and rings. Off shows everything at once.",
						seg("Effects", new String[] {"Off", "Minimal", "Full"}, c -> Math.max(0, Math.min(2, c.effects)), (c, i) -> c.effects = i)
								.keywords("animation particles fps"))
				.group("Outlines", "How far outlines through walls reach. A shorter range costs less.",
						slider("ESP range", 16, 160, 16, c -> c.espRange, (c, v) -> c.espRange = (int) v, unit(" blocks")).keywords("esp outline glow"))
				.group("See more", "Only on your screen - nothing is sent. A key for it: Keys.",
						feature("Fullbright: everything bright", c -> c.fullbright, (c, v) -> c.fullbright = v).note("Night, caves, the Safari's dark corners")
								.keywords("fullbright gamma night vision bright dark cave"))
				.group("Screen", "",
						sw("Hide overlays while Tab is held", c -> c.hudHideOnTab, (c, v) -> c.hudHideOnTab = v))
				.group("Cleaner screen", "Less to draw: a calmer picture and more frames.",
						feature("Hide the fire in front of you", c -> c.hideFire, (c, v) -> c.hideFire = v).essential().keywords("burning flames overlay fps"),
						feature("Hide dying mobs at once", c -> c.hideDeadMobs, (c, v) -> c.hideDeadMobs = v).keywords("dead entities fps"),
						feature("Hide block break particles", c -> c.hideBreakParticles, (c, v) -> c.hideBreakParticles = v).keywords("crumbs mining fps"),
						feature("Hide other players", c -> c.hidePlayers, (c, v) -> c.hidePlayers = v).note("NPCs stay").keywords("crowded hub fps"),
						feature("Hide experience orbs", c -> c.hideXpOrbs, (c, v) -> c.hideXpOrbs = v).keywords("xp fps"))
				.group("Advanced", "",
						sw("Keep the item list and prices between starts", c -> c.persistCache, (c, v) -> c.persistCache = v),
						stepper("Path search budget", 500, 10000, 500, c -> c.navBudget, (c, v) -> c.navBudget = (int) v, NUM),
						stepper("Pause between commands", 0, 3000, 100, c -> c.commandCooldownMs, (c, v) -> c.commandCooldownMs = (int) v, unit(" ms")))
				.group("", "1.48 turned off everything but what players need. This brings your features back as they were before.",
						button("Bring Back My Old Features", Catalog::restoreFeatures).when(c -> GlassConfig.hasBackup())
								.confirm("Bring back your old features?", "Every feature goes back to how it was before 1.48. Your look and layout stay.", "Bring Back"))
				.group("", "Every setting goes back to how SkyGlass starts. Favourite pages and sets stay.",
						danger("Reset All Settings", GlassConfig::resetSettings).confirm("Reset all settings?", "Every SkyGlass setting goes back to its start value. This cannot be undone.", "Reset"));

		// ---------------------------------------------------------------- Appearance
		Page appearance = page("Appearance", "One look for everything SkyGlass draws.", Symbols.APPEARANCE, Ui.BLUE);
		Opt preview = new Opt(Opt.Kind.PREVIEW, "Preview");
		appearance
				.group("", "", preview)
				.group("Style", "Glassy is frosted glass in your tint. SkySupra brings night blue, gold frames and stars. Cupertino is calm and dark, like a system app: colour only in titles.",
						menu("Theme", themeLabels(), c -> Theme.cur().ordinal(), (c, i) -> c.theme = Theme.values()[i].id).keywords("look style skin"),
						swatches("Accent colour", ACCENTS, c -> c.accent, (c, v) -> c.accent = v).keywords("color"),
						swatches("Glass tint", TINTS, c -> c.tint, (c, v) -> c.tint = v).keywords("color"))
				.group("Glass", "Density counts for Glassy.",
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
						feature("Own menu picture (stars, diamonds / background.png)", c -> c.uiBackdrop, (c, v) -> c.uiBackdrop = v),
						sw("Rainbow neon frame around it", c -> c.uiBackdropFrame, (c, v) -> c.uiBackdropFrame = v).when(c -> c.uiBackdrop),
						feature("Soft glow behind cards and items", c -> c.softGlow, (c, v) -> c.softGlow = v).note("With Full effects"),
						feature("Moments in menus", c -> c.menuMoments, (c, v) -> c.menuMoments = v).note("Cards come in and lift; sparkles with Full"),
						feature("Lava in the accent colour, with waves", c -> c.lavaAccent, (c, v) -> c.lavaAccent = v));

		// ---------------------------------------------------------------- Notifications
		Page notifications = page("Notifications", "Titles that tell you to act. The moments are archived.", Symbols.BELL, Ui.RED)
				.group("Moments (archived)", "Moments are the shows of luck: rare drops, catches, shards, gifts, level-ups, records. Off, none of them shows - warnings and what you have to act on stay. On, each one's own switch decides (here and on its skill's page).",
						sw("Moments", c -> c.moments, (c, v) -> c.moments = v).keywords("moments luck show pop stamp archive rare drop celebrate"),
						feature("Title when a pet levels up", c -> c.petLevelTitle, (c, v) -> c.petLevelTitle = v).when(c -> c.moments),
						feature("Big show when a pet reaches its top level", c -> c.petMaxShow, (c, v) -> c.petMaxShow = v).essential().when(c -> c.moments),
						feature("Big show on a SkyBlock level up", c -> c.skyblockLevelShow, (c, v) -> c.skyblockLevelShow = v).essential().when(c -> c.moments),
						sw("Sounds of the moments", c -> c.luckSounds, (c, v) -> c.luckSounds = v).when(c -> c.moments))
				.group("Rare drops", "",
						feature("Title for a very rare drop", c -> c.rareDropTitles, (c, v) -> c.rareDropTitles = v).essential()
								.note("VERY RARE and rarer; a moment instead when Moments is on").keywords("rare drop title rng"))
				.group("Servers", "",
						feature("Title when the server closes", c -> c.serverCloseTitle, (c, v) -> c.serverCloseTitle = v).essential(),
						feature("Note when you were on a server lately", c -> c.lastServers, (c, v) -> c.lastServers = v),
						feature("Title when you may rejoin after a kick", c -> c.kickTimer, (c, v) -> c.kickTimer = v).essential())
				.group("Reminders", "/sg remind 20m Compost sets your own reminder.",
						feature("Booster Cookie running out", c -> c.cookieReminder, (c, v) -> c.cookieReminder = v).essential(),
						feature("Bazaar order filled, auction sold", c -> c.tradeTitles, (c, v) -> c.tradeTitles = v).essential(),
						feature("Broodmother has spawned", c -> c.broodmotherAlert, (c, v) -> c.broodmotherAlert = v));

		// ---------------------------------------------------------------- HUD & Widgets
		Page hud = page("HUD & Widgets", "What stays on screen while you play.", Symbols.GRID, Ui.PURPLE)
				.group("", "Drag cards where you want them, change their size, or put them back. Island cards only show on their island.",
						screen("HUD Layout", p -> new dev.skyglass.hud.HudEditorScreen(p), () -> "Edit").keywords("move editor position"))
				.group("Status bars", "",
						feature("Health, mana and XP bars", c -> c.hudBars, (c, v) -> c.hudBars = v).essential(),
						sw("Numbers on the bars", c -> c.hudBarText, (c, v) -> c.hudBarText = v).when(c -> c.hudBars),
						sw("Defense and vitality bars", c -> c.hudSideBars, (c, v) -> c.hudSideBars = v).when(c -> c.hudBars),
						sw("Skill XP bar", c -> c.hudSkillBar, (c, v) -> c.hudSkillBar = v).when(c -> c.hudBars),
						sw("Hide SkyBlock's action bar", c -> c.hudHideActionBar, (c, v) -> c.hudHideActionBar = v).when(c -> c.hudBars),
						sw("Only on SkyBlock", c -> c.hudBarsOnlySkyblock, (c, v) -> c.hudBarsOnlySkyblock = v).when(c -> c.hudBars))
				.group("Hotbar and inventory", "",
						feature("Glass hotbar", c -> c.glassHotbar, (c, v) -> c.glassHotbar = v).essential(),
						feature("Inventory panel (27 slots)", c -> c.hudInventory, (c, v) -> c.hudInventory = v),
						feature("Pet tile with level ring", c -> c.petHud, (c, v) -> c.petHud = v))
				.group("Top of the screen", "",
						feature("FPS · Ping · TPS", c -> c.statsHud, (c, v) -> c.statsHud = v),
						feature("Boss bars and event banner", c -> c.bossGlass, (c, v) -> c.bossGlass = v).essential())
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
						sw("Trade adverts in all chat", c -> c.chatHideAds, (c, v) -> c.chatHideAds = v));
		Page chat = page("Chat", "A calmer chat: compact, sorted, with channels.", Symbols.BUBBLE, Ui.GREEN)
				.group("", "",
						feature("Glass chat", c -> c.chatOverlay, (c, v) -> c.chatOverlay = v).essential(),
						sw("Overlay when closed", c -> c.chatHudOverlay, (c, v) -> c.chatHudOverlay = v).when(c -> c.chatOverlay),
						sw("Message animations", c -> c.chatAnimations, (c, v) -> c.chatAnimations = v),
						feature("Tab suggestions (/warp, /joininstance …)", c -> c.chatSuggest, (c, v) -> c.chatSuggest = v).essential(),
						sw("Tabs switch channel", c -> c.chatSwitchChannel, (c, v) -> c.chatSwitchChannel = v),
						feature("Ctrl+click a line: copy it", c -> c.chatCopy, (c, v) -> c.chatCopy = v).essential().when(c -> c.chatOverlay)
								.note("The whole message, without colours").keywords("copy chat line clipboard ctrl click"))
				.group("Compacting", "Repeated lines get a counter instead of filling the chat.",
						feature("Repeated lines with counter", c -> c.chatCompact, (c, v) -> c.chatCompact = v).essential(),
						sw("Reward blocks in one line", c -> c.chatCompactBlocks, (c, v) -> c.chatCompactBlocks = v),
						sw("Stash reminder in one line", c -> c.chatCompactStash, (c, v) -> c.chatCompactStash = v),
						link("Hidden Messages", hidden).keywords("hide filter"))
				.group("Advanced", "",
						stepper("Chat lift", -120, 120, 2, c -> c.chatLift, (c, v) -> c.chatLift = (int) v, NUM));

		// ---------------------------------------------------------------- Inventory & Items (+ item info)
		ironman = sw("Ironman: NPC prices only", c -> !c.priceBazaar && !c.priceBin && !c.priceAvg, (c, v) -> {
			c.priceBazaar = !v;
			c.priceBin = !v;
			c.priceAvg = !v;
			if (v) c.sackBazaar = false;
		}).when(c -> c.prices).keywords("ironman npc");
		Page itemInfo = page("Item Info & Prices", "What item tooltips tell you.", Symbols.BAG, Ui.ORANGE)
				.group("Prices", "Prices come from Skyblocker's public price service. Ironman profiles can't use the Bazaar or auctions, so only NPC prices are left.",
						feature("Load prices", c -> c.prices, (c, v) -> c.prices = v).essential(),
						ironman,
						sw("NPC sell price", c -> c.priceNpc, (c, v) -> c.priceNpc = v).when(c -> c.prices),
						sw("Bazaar buy / sell", c -> c.priceBazaar, (c, v) -> c.priceBazaar = v).when(c -> c.prices),
						sw("Lowest BIN", c -> c.priceBin, (c, v) -> c.priceBin = v).when(c -> c.prices),
						sw("Average BIN (1 / 3 days)", c -> c.priceAvg, (c, v) -> c.priceAvg = v).when(c -> c.prices),
						sw("Motes price (Rift)", c -> c.priceMotes, (c, v) -> c.priceMotes = v).when(c -> c.prices),
						feature("Estimated value (upgrades)", c -> c.itemEstValue, (c, v) -> c.itemEstValue = v),
						feature("Stars: next one and all, salvage", c -> c.itemStars, (c, v) -> c.itemStars = v).essential()
								.note("From Hypixel's item list").keywords("star essence upgrade salvage dungeon"),
						feature("Locked gemstone slots and Kuudra prestige: the cost", c -> c.itemGemSlots, (c, v) -> c.itemGemSlots = v).essential()
								.note("From Hypixel's item list, with what you hold").keywords("gemstone slot unlock cost kuudra prestige crimson essence"),
						feature("Chest value", c -> c.chestValue, (c, v) -> c.chestValue = v))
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
						feature("Glass inventory and menus", c -> c.glassInventory, (c, v) -> c.glassInventory = v).essential(),
						feature("Item tooltips in the theme", c -> c.glassTooltips, (c, v) -> c.glassTooltips = v).essential().note("Off: Minecraft's own"),
						feature("Level numbers on items", c -> c.slotText, (c, v) -> c.slotText = v).essential(),
						feature("Item lock", c -> c.itemLock, (c, v) -> c.itemLock = v).essential().note("L over an item: it cannot be dropped"),
						link("Item Info & Prices", itemInfo).keywords("tooltip price bin bazaar npc"))
				.group("Rarity", "",
						feature("Rarity backgrounds", c -> c.rarityBackground, (c, v) -> c.rarityBackground = v).essential(),
						slider("Strength", 0.2, 1.0, 0.1, c -> c.rarityOpacity, (c, v) -> c.rarityOpacity = (float) v, PCT),
						sw("Tint common items", c -> c.rarityShowCommon, (c, v) -> c.rarityShowCommon = v),
						sw("Hotbar and off-hand", c -> c.rarityHotbar, (c, v) -> c.rarityHotbar = v),
						sw("Inventory, menus, cursor", c -> c.rarityMenus, (c, v) -> c.rarityMenus = v),
						sw("Tooltip border", c -> c.rarityTooltips, (c, v) -> c.rarityTooltips = v),
						sw("Dropped items, item frames", c -> c.rarityDropped, (c, v) -> c.rarityDropped = v))
				.group("Items", "Every SkyBlock item with its recipe and its uses. /sg items finds one by name.",
						screen("Item List", p -> new dev.skyglass.inventory.ItemBrowserScreen(p, ""), () -> "Open").keywords("recipes search all items"))
				.group("In every menu", "",
						feature("Search a menu with Ctrl+F", c -> c.menuSearch, (c, v) -> c.menuSearch = v).essential().note("The other items dim"),
						feature("Mouse wheel turns the pages", c -> c.pageFlip, (c, v) -> c.pageFlip = v).essential().note("Presses Next Page / Previous Page"),
						feature("Drill fuel as a bar on the item", c -> c.fuelBar, (c, v) -> c.fuelBar = v).essential(),
						feature("Anvil: books that combine get a frame", c -> c.anvilHelper, (c, v) -> c.anvilHelper = v).essential(),
						feature("Minion: next tier and what you have", c -> c.minionCard, (c, v) -> c.minionCard = v).essential(),
						feature("Shops: coins per Bit, Copper, Mote …", c -> c.shopValue, (c, v) -> c.shopValue = v).essential()
								.note("In the item's tooltip; NPC prices on Ironman").keywords("bits shop calculator copper motes north stars pelts essence coins per"),
						sw("Shops: card with the best offers", c -> c.shopValueCard, (c, v) -> c.shopValueCard = v).when(c -> c.shopValue).keywords("shop value card best"))
				.group("Accessories and pets", "Open each page of your Accessory Bag once - SkyGlass remembers them. Accessory Power was called Magical Power.",
						feature("Accessory Power beside the bag", c -> c.accessoryHelper, (c, v) -> c.accessoryHelper = v).essential()
								.note("Missing, upgrades, recombobulator").keywords("magical power mp accessory bag talisman ring artifact"),
						feature("Pet XP in tooltips", c -> c.petXpTooltip, (c, v) -> c.petXpTooltip = v).essential().note("Total XP and how far to the last level")
								.keywords("pet xp experience level"))
				.group("Keys in menus", "The wiki key is F4 unless you change it under Keys.",
						feature("Shortcuts above the inventory", c -> c.quickNav, (c, v) -> c.quickNav = v).essential().note("Storage, wardrobe, pets, crafting … one click"),
						feature("Wiki key over an item", c -> c.wikiLookup, (c, v) -> c.wikiLookup = v).essential().note("Opens the item on the community wiki").keywords("wiki f4"),
						feature("Recipes: R over an item, U for its uses", c -> c.recipeView, (c, v) -> c.recipeView = v).essential().note("Beside the menu; click an ingredient to go on").keywords("recipe craft forge usage"))
				.group("Abilities", "",
						feature("Ability cooldowns on items", c -> c.abilityCooldowns, (c, v) -> c.abilityCooldowns = v).essential(),
						feature("Ability ready: a pop when it is back", c -> c.abilityReady, (c, v) -> c.abilityReady = v).essential().note("Cooldowns of 10 seconds and more"))
				.group("Menus with extras", "Each only shows in its menu.",
						feature("Calendar times in your clock time", c -> c.eventPanel, (c, v) -> c.eventPanel = v).essential(),
						feature("Search overlay (AH, Bazaar, Museum)", c -> c.signHelper, (c, v) -> c.signHelper = v).essential(),
						feature("Museum: missing items", c -> c.museumHelper, (c, v) -> c.museumHelper = v).essential(),
						feature("Experimentation Table solver", c -> c.experimentSolver, (c, v) -> c.experimentSolver = v),
						sw("Superpairs: only the RNG items stay uncovered", c -> c.pairsRngOnly, (c, v) -> c.pairsRngOnly = v).when(c -> c.experimentSolver)
								.note("Books, Titanic bottle, Experiment the Fish, Serum, Guardian, upgrades").keywords("superpairs books rng experiment"),
						feature("Reforge list beside the Blacksmith", c -> c.reforgeHelper, (c, v) -> c.reforgeHelper = v).essential().note("A target reforge stops the button"),
						sw("Protect reforges from reforge stones", c -> c.reforgeProtect, (c, v) -> c.reforgeProtect = v))
				.group("Sacks", "",
						feature("Sack value beside a sack", c -> c.sackValue, (c, v) -> c.sackValue = v).essential(),
						feature("Sack value card on the HUD", c -> c.sackHud, (c, v) -> c.sackHud = v).note("At home, and while your sacks fill"),
						feature("Value on [Sacks] messages", c -> c.sackPrices, (c, v) -> c.sackPrices = v),
						seg("Sack prices", new String[] {"Bazaar", "NPC"}, c -> c.sackBazaar ? 0 : 1, (c, i) -> c.sackBazaar = i == 0),
						stepper("Items shown", 3, 20, 1, c -> c.sackRows, (c, v) -> c.sackRows = (int) v, NUM));

		// ---------------------------------------------------------------- Storage & Sets
		Page storage = page("Storage & Sets", "Ender chest, backpacks, wardrobe and equipment in one view.", Symbols.CHEST, Ui.BROWN)
				.group("Storage", "",
						feature("Storage overlay", c -> c.storageOverlay, (c, v) -> c.storageOverlay = v).essential(),
						sw("Hide the menu's button row", c -> c.storageHideButtons, (c, v) -> c.storageHideButtons = v).when(c -> c.storageOverlay),
						sw("Toolkit buttons", c -> c.storageToolkits, (c, v) -> c.storageToolkits = v).when(c -> c.storageOverlay),
						stepper("Cards per row", 1, 6, 1, c -> c.storageColumns <= 0 ? 3 : c.storageColumns, (c, v) -> c.storageColumns = (int) v, NUM).when(c -> c.storageOverlay),
						stepper("Visible rows", 1, 6, 1, c -> c.storageRows, (c, v) -> c.storageRows = (int) v, NUM).when(c -> c.storageOverlay),
						slider("Item size", 0.6, 1.0, 0.05, c -> c.itemScale, (c, v) -> c.itemScale = (float) v, PCT).when(c -> c.storageOverlay))
				.group("Wardrobe and equipment", "",
						feature("Wardrobe overlay", c -> c.wardrobeOverlay, (c, v) -> c.wardrobeOverlay = v).essential(),
						feature("Equipment overlay", c -> c.equipmentOverlay, (c, v) -> c.equipmentOverlay = v).essential(),
						feature("Loadout overlay", c -> c.loadoutOverlay, (c, v) -> c.loadoutOverlay = v).essential(),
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
				.group("Path", "The path shows while you go somewhere: a [Go] in chat or a guide.",
						feature("Path line", c -> c.navPath, (c, v) -> c.navPath = v).essential(),
						sw("Path line in the air, from your view", c -> c.navAir, (c, v) -> c.navAir = v),
						sw("Shortest way through the air (teleport)", c -> c.navFly, (c, v) -> c.navFly = v),
						feature("Target capsule at the top", c -> c.navHud, (c, v) -> c.navHud = v).essential())
				.group("Waypoints", "",
						feature("[Go] on coordinates in chat", c -> c.chatCoords, (c, v) -> c.chatCoords = v).essential(),
						feature("Fairy souls", c -> c.fairySouls, (c, v) -> c.fairySouls = v).note("/sg souls"))
				.group("Teleport", "",
						feature("Teleport preview", c -> c.tpPreview, (c, v) -> c.tpPreview = v).essential(),
						feature("Smooth teleport camera", c -> c.tpSmooth, (c, v) -> c.tpSmooth = v),
						slider("Glide length", 80, 500, 20, c -> c.tpSmoothMs, (c, v) -> c.tpSmoothMs = (int) v, unit(" ms")).when(c -> c.tpSmooth));

		// ---------------------------------------------------------------- Trackers & Planner
		Page trackers = page("Trackers & Planner", "What you gain, and what to do next.", Symbols.CHART, Ui.PINK)
				.group("Dashboard", "Forge planner, Ironman goals and todos. /sg dashboard opens it too.",
						screen("Dashboard", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open").keywords("forge planner ironman todo"),
						feature("\"Today\" card: the next three todos", c -> c.todayHud, (c, v) -> c.todayHud = v).note("At home and in the mines"),
						sw("Count what SkyGlass sees", c -> dev.skyglass.planner.PlannerStore.get().autoStock, (c, v) -> {
							dev.skyglass.planner.PlannerStore.get().autoStock = v;
							dev.skyglass.planner.PlannerStore.changed();
						}).note("Sacks, storage and inventory count as \"have\""))
				.group("Profit tracker", "",
						feature("Profit tracker", c -> c.profitTracker, (c, v) -> c.profitTracker = v),
						seg("Shows", new String[] {"Session", "All time"}, c -> c.trackerAllTime ? 1 : 0, (c, i) -> c.trackerAllTime = i == 1).when(c -> c.profitTracker),
						stepper("Items listed", 3, 15, 1, c -> c.profitItems, (c, v) -> c.profitItems = (int) v, NUM).when(c -> c.profitTracker))
				.group("Item pickup log", "",
						feature("Item pickup log", c -> c.pickupLog, (c, v) -> c.pickupLog = v).essential(),
						sw("Sack items in the log", c -> c.pickupLogSacks, (c, v) -> c.pickupLogSacks = v).when(c -> c.pickupLog),
						stepper("A line stays", 2, 20, 1, c -> c.pickupLogSeconds, (c, v) -> c.pickupLogSeconds = (int) v, unit(" s")).when(c -> c.pickupLog));

		// ---------------------------------------------------------------- Keys
		Page keys = page("Keys", "Keys for SkyGlass and for commands.", Symbols.KEYBOARD, Ui.GRAY)
				.group("Commands", "Click a key, then press the new one. Esc removes it. Your own: /sg bind j warp hub (a key) and /sg alias d warp dungeon_hub (a short command); /sg binds lists them.",
						key("Dashboard", "@dashboard"),
						key("Item list", "@items"),
						key("Wiki page of an item (in menus)", "@wiki"),
						key("Recipe of an item (in menus)", "@recipe"),
						key("What an item is used in (in menus)", "@uses"),
						key("Safari guide off / on", "@safariGuide"),
						key("Hideonleaf / Hideonsun route off / on", "@hideouts"),
						key("Fullbright off / on", "@fullbright"),
						key("/warp torrhus (after the Safari)", "warp torrhus"),
						key("/loadout", "loadout"),
						key("/stats", "stats"),
						key("/eq", "eq"),
						key("/wardrobe", "wardrobe"));

		// ---------------------------------------------------------------- Mining (+ effects)
		Page miningFx = page("Effects & Moments", "How mining feels.", Symbols.PICKAXE, Ui.MINT)
				.group("", "",
						feature("Mining effects", c -> c.miningFx, (c, v) -> c.miningFx = v).recommended(),
						sw("Sounds of the effects", c -> c.miningFxSounds, (c, v) -> c.miningFxSounds = v).when(c -> c.miningFx),
						sw("Pristine: sparkles, +gems, combo", c -> c.miningPristineFx, (c, v) -> c.miningPristineFx = v).when(c -> c.miningFx),
						sw("Pristine combo card next to the hotbar", c -> c.pristineCard, (c, v) -> c.pristineCard = v).when(c -> c.miningFx),
						sw("Luck shows: Mineshaft, Goblins, stamps", c -> c.miningLuckFx, (c, v) -> c.miningLuckFx = v).when(c -> c.miningFx),
						sw("Mining event banner", c -> c.miningEventBanner, (c, v) -> c.miningEventBanner = v).when(c -> c.miningFx),
						sw("Confetti on a finished commission", c -> c.miningConfetti, (c, v) -> c.miningConfetti = v).when(c -> c.miningFx),
						sw("Powder chest loot fan", c -> c.miningChestFan, (c, v) -> c.miningChestFan = v).when(c -> c.miningFx),
						sw("Ring when a pickaxe ability is ready", c -> c.miningAbilityRing, (c, v) -> c.miningAbilityRing = v).when(c -> c.miningFx));
		// the ore & gemstone ESP has a switch per kind: a page of its own, one level down (1.56.8)
		Page oreEsp = page("Ore & gemstone ESP", "Through walls, each kind in its colour, gone the moment you mine it. A kind only shows on its island.", Symbols.EYE, Ui.MINT)
				.group("", "A soft cheat, openly marked. A longer reach costs frames.",
						feature("Ore & gemstone ESP", c -> c.oreEspOn, (c, v) -> c.oreEspOn = v)
								.note("Only on the kind's island; soft cheat, openly marked").keywords("esp ore gemstone xray glass vein through walls"),
						stepper("ESP reach", 16, 96, 8, c -> c.oreEspRange, (c, v) -> c.oreEspRange = (int) v, unit(" blocks")).when(c -> c.oreEspOn))
				.group("Crystal Hollows", "", espKinds(dev.skyglass.mining.OreEsp.HOLLOWS))
				.group("Glacite Tunnels and mineshafts", "", espKinds(dev.skyglass.mining.OreEsp.TUNNELS))
				.group("Dwarven Mines", "Mithril and Titanium - in the Crystal Hollows too.", espKinds(dev.skyglass.mining.OreEsp.DWARVEN))
				.group("Deep Caverns", "", espKinds(dev.skyglass.mining.OreEsp.DEEP));
		Page mining = area(page("Mining", "Commissions, the mines, the Crystal Hollows and the Glacite Tunnels.", Symbols.PICKAXE, Ui.MINT)
				.group("Commissions", "The guide leads you to the next block of your commission; where it led you, you stay until the area is mined out.",
						feature("Commission HUD", c -> c.mineCommHud, (c, v) -> c.mineCommHud = v).recommended(),
						feature("Commission guide", c -> c.commGuide, (c, v) -> {
							c.commGuide = v;
							net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
							if (c == GlassConfig.get() && mc != null && mc.player != null) dev.skyglass.mining.CommissionGuide.setOn(v); // not while the settings load
						}).note("Path and outline to the next block").keywords("pathfinder"),
						feature("Outline its blocks", c -> c.commHighlight, (c, v) -> c.commHighlight = v),
						sw("Outline in the block's own colour", c -> c.commGlowBlockColor, (c, v) -> c.commGlowBlockColor = v),
						feature("READY / DONE titles", c -> c.miningTitles, (c, v) -> c.miningTitles = v).recommended(),
						feature("Finished commissions framed in the menu", c -> c.commMenuDone, (c, v) -> c.commMenuDone = v).recommended()
								.keywords("commission claim completed menu royal pigeon emissary"),
						sw("Short title for a Glacite commission", c -> c.commGlaciteTitle, (c, v) -> c.commGlaciteTitle = v),
						sw("Also on the scoreboard", c -> c.mineCommOnBoard, (c, v) -> c.mineCommOnBoard = v))
				.group("Commission card", "",
						sw("Icons", c -> c.mineCommIcons, (c, v) -> c.mineCommIcons = v).when(c -> c.mineCommHud),
						menu("Position", POSITIONS, c -> c.mineCommAnchor, (c, i) -> c.mineCommAnchor = i).when(c -> c.mineCommHud),
						slider("Scale", 0.7, 1.5, 0.05, c -> c.mineCommScale, (c, v) -> c.mineCommScale = (float) v, PCT).when(c -> c.mineCommHud))
				.group("While you mine", "The break timer measures how long each kind of block takes you - Mining Speed, boost and buffs included.",
						feature("Break timer with ping offset", c -> c.breakTimer, (c, v) -> c.breakTimer = v).recommended()
								.note("Green NEXT under the crosshair once the block is as good as broken").keywords("ping offset break timer mining speed next block"),
						stepper("Extra lead", 0, 150, 10, c -> c.breakTimerLead, (c, v) -> c.breakTimerLead = (int) v, unit(" ms")).when(c -> c.breakTimer),
						sw("A soft tick when it turns green", c -> c.breakTimerSound, (c, v) -> c.breakTimerSound = v).when(c -> c.breakTimer),
						feature("Titanium next to you: a pop", c -> c.titaniumAlert, (c, v) -> c.titaniumAlert = v).recommended().keywords("titanium alert"),
						feature("HotM perk costs in the tooltip", c -> c.hotmCalc, (c, v) -> c.hotmCalc = v).recommended()
								.note("Next 10 levels, to max, spent, what your powder buys").keywords("hotm heart of the mountain powder token perk cost max calculator hotf"),
						link("Ore & gemstone ESP", oreEsp).note("Through walls, a switch per kind").keywords("esp ore gemstone xray vein glass"))
				.group("Dwarven Mines", "",
						feature("Fetchur: what he wants, in plain words", c -> c.fetchurHelper, (c, v) -> c.fetchurHelper = v).recommended()
								.note("A title with the item and how many you have").keywords("fetchur riddle daily"),
						feature("Puzzler: the block to mine, boxed", c -> c.puzzlerSolver, (c, v) -> c.puzzlerSolver = v).recommended()
								.keywords("puzzler arrows solver mithril powder"),
						feature("Golden / Diamond Goblins glow", c -> c.goblinGlow, (c, v) -> c.goblinGlow = v))
				.group("The Mist: ghosts", "",
						feature("Ghost card", c -> c.ghostCard, (c, v) -> c.ghostCard = v).recommended().note("Kills, Sorrow, Plasma … per hour"),
						feature("Drops fly into the inventory", c -> c.ghostFly, (c, v) -> c.ghostFly = v).recommended().note("+1 Sorrow").when(c -> c.moments),
						feature("Outline the ghosts", c -> c.ghostEsp, (c, v) -> c.ghostEsp = v).keywords("esp"))
				.group("Crystal Hollows", "",
						feature("Map", c -> c.hollowsMap, (c, v) -> c.hollowsMap = v).recommended().note("Areas, structures, you"),
						feature("Structures: dot with name", c -> c.hollowsStructEsp, (c, v) -> c.hollowsStructEsp = v).recommended(),
						feature("Powder chests: box, timer, lock", c -> c.powderChests, (c, v) -> c.powderChests = v).recommended(),
						feature("Metal detector solver", c -> c.metalDetector, (c, v) -> c.metalDetector = v).recommended(),
						feature("Wishing compass solver", c -> c.wishingCompass, (c, v) -> c.wishingCompass = v).recommended(),
						feature("Area border walls", c -> c.hollowsWalls, (c, v) -> c.hollowsWalls = v))
				.group("Crystal Hollows: Nucleus and worms", "The cards start off: labels, alerts and /sg nucleus work without them.",
						feature("Crystal Nucleus: where each crystal goes", c -> c.nucleusHelper, (c, v) -> c.nucleusHelper = v).recommended()
								.note("Labels in the Nucleus; /sg nucleus shows the way to the next crystal").keywords("nucleus crystal jade amber amethyst sapphire topaz run"),
						sw("Card with the five crystals", c -> c.nucleusCard, (c, v) -> c.nucleusCard = v).when(c -> c.nucleusHelper).keywords("nucleus card hud"),
						feature("Scatha farming: alert when a worm comes", c -> c.wormTracker, (c, v) -> c.wormTracker = v).recommended()
								.note("SCATHA big, a Stoneworm small").keywords("scatha worm stoneworm pet farming"),
						feature("Worm membrane fishing: title at your cap", c -> c.wormFishing, (c, v) -> c.wormFishing = v).recommended()
								.keywords("worm membrane fishing flaming water worm cap"),
						stepper("Title at this many worms", 3, 60, 1, c -> c.wormCap, (c, v) -> c.wormCap = (int) v, NUM).when(c -> c.wormFishing)
								.note("Your own cap is 10 sea creatures"),
						sw("Card: worms, Scathas, next spawn", c -> c.wormCard, (c, v) -> c.wormCard = v).when(c -> c.wormTracker || c.wormFishing).keywords("scatha worm card hud"))
				.group("Glacite Tunnels", "",
						feature("Cold: time left, titles, frost at the edges", c -> c.coldMeter, (c, v) -> c.coldMeter = v).recommended()
								.note("-45 · 2:10 on the board; titles at -50 and -75").keywords("cold freeze glacite tunnels warm"),
						feature("Entrance outline in the tunnels", c -> c.shaftPortal, (c, v) -> c.shaftPortal = v).recommended(),
						feature("Fossil solver", c -> c.fossilSolver, (c, v) -> c.fossilSolver = v).recommended()
								.note("In the Fossil Excavator: the one best tile framed green").keywords("fossil excavator solver chisel suspicious scrap tusk webbed clubbed spine footprint ugly"),
						sw("Card with the possible fossils", c -> c.fossilCard, (c, v) -> c.fossilCard = v).when(c -> c.fossilSolver).keywords("fossil card chance"))
				.group("Glacite Mineshaft", "",
						feature("Mobs (pink glow)", c -> c.mineEspMobs, (c, v) -> c.mineEspMobs = v).recommended(),
						feature("Fossils", c -> c.mineEspFossils, (c, v) -> c.mineEspFossils = v).recommended(),
						feature("Frozen corpses", c -> c.mineEspCorpses, (c, v) -> c.mineEspCorpses = v).recommended(),
						sw("Over each corpse: the key it needs, and yours", c -> c.corpseKeys, (c, v) -> c.corpseKeys = v).when(c -> c.mineEspCorpses)
								.keywords("corpse key umber tungsten skeleton vanguard lapis"),
						feature("Entrance (green)", c -> c.mineEspEntrance, (c, v) -> c.mineEspEntrance = v).recommended(),
						feature("Corpse profit in chat", c -> c.corpseProfit, (c, v) -> c.corpseProfit = v).note("Loot minus the key"))
				.group("Deep Caverns", "",
						feature("Deep Caverns: the Lift Operator of your layer", c -> c.deepLift, (c, v) -> c.deepLift = v).recommended()
								.note("/sg lift shows the way").keywords("deep caverns lift operator layer gunpowder lapis slimehill diamond obsidian"))
				.group("More", "",
						link("Effects & Moments", miningFx).when(c -> c.moments),
						screen("Forge Planner", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open")), "Mining", "Everything for mining. It only shows in the mines, the Crystal Hollows, the Glacite Tunnels and the Mist.");

		// ---------------------------------------------------------------- Combat & Slayer
		Page combat = area(page("Combat & Slayer", "Bosses, mobs and damage.", Symbols.SWORD, Ui.RED)
				.group("Slayer", "",
						feature("Titles: boss, slain + time, failed", c -> c.slayerAlerts, (c, v) -> c.slayerAlerts = v).recommended(),
						feature("BOSS SOON when the quest is 90% full", c -> c.slayerSoon, (c, v) -> c.slayerSoon = v).recommended(),
						feature("Boss card: health, hits, time left", c -> c.slayerBossCard, (c, v) -> c.slayerBossCard = v).recommended(),
						feature("Slayer session card", c -> c.slayerSessionCard, (c, v) -> c.slayerSessionCard = v).note("Kills, times, XP, RNG"),
						feature("Drops as moments", c -> c.luckDrops, (c, v) -> c.luckDrops = v).recommended().when(c -> c.moments))
				.group("Your boss", "",
						feature("Line to your boss", c -> c.slayerTracer, (c, v) -> c.slayerTracer = v),
						feature("Hide other players' bosses", c -> c.slayerHideOthers, (c, v) -> c.slayerHideOthers = v).recommended(),
						feature("Boss mechanics", c -> c.slayerMechanics, (c, v) -> c.slayerMechanics = v).recommended().note("Chips, titles, pillar, egg sacs, heads"),
						feature("Boss and miniboss glow", c -> c.slayerGlow, (c, v) -> c.slayerGlow = v).recommended(),
						feature("Boss ESP: box and health through walls", c -> c.slayerBossEsp, (c, v) -> c.slayerBossEsp = v),
						feature("Voidgloom beacon: red box and title", c -> c.slayerBeacon, (c, v) -> c.slayerBeacon = v).recommended())
				.group("Combat", "",
						screen("Custom Mob ESP", p -> new dev.skyglass.combat.MobEspScreen(p), () -> {
							int n = dev.skyglass.combat.MobEsp.entries().size();
							return n == 0 ? "None" : n + (n == 1 ? " mob" : " mobs");
						}).keywords("glow outline"),
						feature("Power orb card", c -> c.deployableHud, (c, v) -> c.deployableHud = v).recommended())
				.group("Damage numbers", "",
						feature("Own damage numbers", c -> c.damageNumbers, (c, v) -> c.damageNumbers = v).note("Bold, crits glow"),
						sw("Short damage numbers (1.23M)", c -> c.damageShort, (c, v) -> c.damageShort = v),
						feature("Hide damage numbers", c -> c.hideDamageSplash, (c, v) -> c.hideDamageSplash = v)),
				"Slayer", "Slayer bosses and fights. The cards show while your quest runs.");

		// ---------------------------------------------------------------- Fishing
		Page fishing = area(page("Fishing", "Bites, sea creatures and trophy fish.", Symbols.FISH, Ui.TEAL)
				.group("Alerts", "",
						feature("Bite alert, timer, rare creatures", c -> c.fishingAlerts, (c, v) -> c.fishingAlerts = v).recommended(),
						feature("Catches as moments", c -> c.fishingMoments, (c, v) -> c.fishingMoments = v).recommended().when(c -> c.moments),
						feature("Good / great / outstanding catches", c -> c.fishingTreasureTitles, (c, v) -> c.fishingTreasureTitles = v),
						feature("Vanquisher alert", c -> c.vanquisherAlert, (c, v) -> c.vanquisherAlert = v).recommended(),
						feature("Kill alert: cap reached or 5 minutes", c -> c.fishingCapAlert, (c, v) -> c.fishingCapAlert = v).recommended(),
						stepper("Sea creature cap", 5, 60, 1, c -> c.fishingCap, (c, v) -> c.fishingCap = (int) v, NUM).when(c -> c.fishingCapAlert),
						feature("Running out of air", c -> c.fishingAirAlert, (c, v) -> c.fishingAirAlert = v),
						feature("Hotspot near you / gone", c -> c.fishingHotspots, (c, v) -> c.fishingHotspots = v),
						feature("Golden fish timer", c -> c.fishingGoldenTimer, (c, v) -> c.fishingGoldenTimer = v))
				.group("Bite", "",
						feature("Bell sound on a bite", c -> c.fishingBiteSound, (c, v) -> c.fishingBiteSound = v).recommended(),
						feature("Ring around the crosshair", c -> c.fishingBiteRing, (c, v) -> c.fishingBiteRing = v),
						sw("Hide the timer over the bobber", c -> c.fishingHideTag, (c, v) -> c.fishingHideTag = v))
				.group("Sea creatures", "",
						feature("Sea creature card", c -> c.fishingTracker, (c, v) -> c.fishingTracker = v),
						seg("Card shows", new String[] {"Session", "All time"}, c -> c.fishingTrackerTotal ? 1 : 0, (c, i) -> c.fishingTrackerTotal = i == 1).when(c -> c.fishingTracker),
						stepper("Creatures listed", 3, 15, 1, c -> c.fishingTrackerRows, (c, v) -> c.fishingTrackerRows = (int) v, NUM).when(c -> c.fishingTracker),
						feature("Rare creatures nearby: health and glow", c -> c.fishingNearby, (c, v) -> c.fishingNearby = v).recommended(),
						feature("Rare catch cinematic", c -> c.fishingCinematic, (c, v) -> c.fishingCinematic = v).when(c -> c.moments),
						feature("Rare creature slain: stamp with the time", c -> c.fishingKillTime, (c, v) -> c.fishingKillTime = v))
				.group("Trophy fish", "",
						feature("Trophy show", c -> c.trophyShow, (c, v) -> c.trophyShow = v).recommended().note("Minimal effects: gold and diamond only").when(c -> c.moments),
						sw("Title for bronze too", c -> c.fishingTrophyBronze, (c, v) -> c.fishingTrophyBronze = v),
						feature("Trophy collection card", c -> c.trophyCard, (c, v) -> c.trophyCard = v).recommended(),
						feature("Geyser square (Steaming-Hot Flounder)", c -> c.geyserBox, (c, v) -> c.geyserBox = v),
						sw("Hide geyser smoke", c -> c.geyserHideParticles, (c, v) -> c.geyserHideParticles = v))
				.group("Rings", "",
						feature("Lootshare ring around rare creatures", c -> c.fishingLootshareRing, (c, v) -> c.fishingLootshareRing = v).recommended(),
						feature("Totem of Corruption: time left", c -> c.fishingTotem, (c, v) -> c.fishingTotem = v),
						feature("Totem of Corruption range", c -> c.fishingTotemRing, (c, v) -> c.fishingTotemRing = v))
				.group("Hide", "",
						feature("Other players' chum buckets", c -> c.fishingHideChum, (c, v) -> c.fishingHideChum = v),
						feature("Players close to your bobber", c -> c.fishingHidePlayersNearBobber, (c, v) -> c.fishingHidePlayersNearBobber = v),
						feature("Other players' hooks", c -> c.fishingHideHooks, (c, v) -> c.fishingHideHooks = v).recommended())
				.group("Chat and session", "",
						feature("Compact catch lines in chat", c -> c.fishingCompactChat, (c, v) -> c.fishingCompactChat = v).recommended(),
						feature("Session recap when you stop fishing", c -> c.fishingRecap, (c, v) -> c.fishingRecap = v)),
				"Fishing", "Everything for fishing. It shows while your rod is out.");

		// ---------------------------------------------------------------- Farming
		Page farming = area(page("Farming", "The Garden: pests, plots and visitors.", Symbols.LEAF, Ui.YELLOW)
				.group("", "",
						feature("Farming card", c -> c.farmingHud, (c, v) -> c.farmingHud = v).recommended().note("Blocks per second, crops per hour, yaw / pitch"))
				.group("Pests", "",
						feature("Pest ESP and infested plots", c -> c.gardenPests, (c, v) -> c.gardenPests = v).recommended(),
						feature("Plot borders", c -> c.gardenPlotBorders, (c, v) -> c.gardenPlotBorders = v),
						stepper("Build limit", 59, 200, 1, c -> c.gardenBuildTop <= 0 ? 59 : c.gardenBuildTop, (c, v) -> c.gardenBuildTop = v <= 59 ? 0 : (int) v,
								v -> v <= 59 ? "Auto" : "y " + Math.round(v)).when(c -> c.gardenPlotBorders))
				.group("Visitors", "",
						feature("Arrival title, offer cost card", c -> c.visitorHelper, (c, v) -> c.visitorHelper = v).recommended())
				.group("Composter", "",
						feature("Card: what to feed it (organic matter, fuel)", c -> c.composterCard, (c, v) -> c.composterCard = v)
								.note("The cheapest per 1,000 - on Ironman what you hold").keywords("composter organic matter fuel compost cheapest")),
				"Farming", "Everything for the Garden. It only shows there.");

		// ---------------------------------------------------------------- Foraging & Hunting
		Page huntMobsPage = page("Hunting ESP: which mobs", "Galatea and Torrhus Canyon: only the mobs switched on here glow. A mob joins the list when you meet it; the Critter Safari always shows every critter.", Symbols.EYE, Ui.GREEN)
				.group("", "Switch \"met for the first time\" off and only the mobs you switch on below glow.", huntMobControls())
				.group("Mobs met so far", "", huntMobList());
		Page foraging = area(page("Foraging & Hunting", "Trees, shards and the hunt.", Symbols.TREE, Ui.GREEN)
				.group("Trees", "Cutting trees on Galatea and in the Park.",
						feature("Foraging card", c -> c.foragingHud, (c, v) -> c.foragingHud = v).recommended()
								.note("Tree, sweep, toughness, gifts, whispers / h, lottery, weather, hives, traps"),
						feature("Plain tree breaking: no turning logs", c -> c.plainTrees, (c, v) -> c.plainTrees = v).recommended()
								.note("Hypixel's log animation is left out").keywords("fig log turn rotate spin animation tree break"),
						feature("Trees being cut: progress through walls", c -> c.foragingTrees, (c, v) -> c.foragingTrees = v).recommended()
								.note("Fresh ones green - a big share of the gift").keywords("tree progress percent esp share gift"),
						feature("Helix trees: the blocks to cut now", c -> c.helixOrder, (c, v) -> c.helixOrder = v).recommended()
								.note("Beige first, then red - the wrong order halves the logs").keywords("helix order stripped birch mangrove"),
						feature("A mob that fell from a tree glows", c -> c.fallenGlow, (c, v) -> c.fallenGlow = v).recommended()
								.keywords("phantom fell tree mob glow esp"),
						sw("Mute the phantoms", c -> c.mutePhantoms, (c, v) -> c.mutePhantoms = v))
				.group("Tree titles", "Whether they show, how big and where is yours to choose.",
						feature("Tree gift title: your share of the tree", c -> c.treeGiftTitle, (c, v) -> c.treeGiftTitle = v).recommended()
								.note("TREE GIFT - you cut 62% of the Fig Tree").keywords("tree gift title share cut percent"),
						feature("TIMBER title when a tree falls", c -> c.foragingTitles, (c, v) -> c.foragingTitles = v).keywords("timber title tree felled"),
						slider("Tree title size", 50, 250, 10, c -> c.treeTitleSize, (c, v) -> c.treeTitleSize = (int) v, unit(" %"))
								.when(c -> c.treeGiftTitle || c.foragingTitles),
						screen("Tree title place", p -> {
							GlassConfig.save();
							return new dev.skyglass.hud.HudEditorScreen(p);
						}, () -> "HUD editor").when(c -> c.treeGiftTitle || c.foragingTitles).note("Drag \"Tree gift title\" where you want it").keywords("tree title position move where"))
				.group("Tree gifts in chat", "",
						feature("Tree gift in one chat line", c -> c.compactGift, (c, v) -> c.compactGift = v).recommended()
								.note("Hover it for the whole message").keywords("tree gift compact chat"),
						feature("Hide the Sweep Details chat lines", c -> c.foragingHideSweepChat, (c, v) -> c.foragingHideSweepChat = v).recommended(),
						feature("Tree gift, bonus gifts, Queen Bee moments", c -> c.foragingMoments, (c, v) -> c.foragingMoments = v).recommended()
								.note("And the bracket of a Starlyn contest").when(c -> c.moments))
				.group("Galatea", "Moonglade's weather, honeyhives, beacons and what grows there.",
						feature("Moonfall and Thunderstorm times", c -> c.weatherTimer, (c, v) -> c.weatherTimer = v).recommended()
								.note("On the card before it starts, a title when it does").keywords("weather moonfall thunderstorm fortune moonglade"),
						feature("Honeyhives: an hour after looting, through walls", c -> c.hiveTimers, (c, v) -> c.hiveTimers = v).recommended()
								.note("Every hive of Torrhus, a title when one is ready, /sg hives shows the way").keywords("honeyhive timer refill cooldown route"),
						feature("Protected trees: label and a title when you hit one", c -> c.protectedTrees, (c, v) -> c.protectedTrees = v).recommended()
								.note("Cutting one costs 1,000 coins - coat it with honeycomb instead").keywords("tree protection order protected fine honeycomb"),
						feature("Highlight full honeyhives, lushlilacs, sea lumies, veilshrooms", c -> c.foragingHighlight, (c, v) -> c.foragingHighlight = v)
								.keywords("lushlilac sea lumies veilshroom honeyhive esp"),
						feature("Ruby Veilshroom: when it grows back", c -> c.veilshroomTimer, (c, v) -> c.veilshroomTimer = v).recommended()
								.keywords("veilshroom respawn timer"),
						feature("Beacon out of stacks: a title", c -> c.beaconAlert, (c, v) -> c.beaconAlert = v).recommended()
								.keywords("moonglade beacon stacks tune"))
				.group("Hunting", "Torrhus Canyon, Moonglade and the Safari.",
						feature("Lasso progress under the crosshair", c -> c.lassoHud, (c, v) -> c.lassoHud = v).recommended().note("REEL big at the top too"),
						sw("Hide Hypixel's own lasso bar over the mob", c -> c.lassoHideTag, (c, v) -> c.lassoHideTag = v).when(c -> c.lassoHud)
								.note("So it is not there twice").keywords("lasso bar tag double hide reel"),
						feature("Mob ESP: every critter", c -> c.huntingEsp, (c, v) -> c.huntingEsp = v).recommended()
								.note("Torrhus, Moonglade, the Safari - colour by kind or rarity").keywords("critter safari esp glow hideonleaf blue jay birries"),
						sw("Thick box around every critter", c -> c.critterBoxes, (c, v) -> c.critterBoxes = v).when(c -> c.huntingEsp),
						link("Which mobs glow", huntMobsPage).when(c -> c.huntingEsp).note("Galatea and Torrhus: a switch per mob you met").keywords("esp mobs choose galatea torrhus"),
						feature("Huntrap full: a title", c -> c.huntrapAlert, (c, v) -> c.huntrapAlert = v).recommended()
								.keywords("huntrap trap hunting full"),
						button("Hideonleaf / Hideonsun route off / on", dev.skyglass.foraging.ForagingSpots::togglePop)
								.note("From spot to spot, the nearest next - also /sg hideonleaf or a key (Keys)").keywords("hideonleaf hideonsun route spots shulker"),
						stepper("ESP line width", 2, 12, 1, c -> c.espLineWidth, (c, v) -> c.espLineWidth = (int) v, NUM).keywords("esp thick thicker line"))
				.group("Shards", "",
						feature("Each shard pops up with its value", c -> c.shardMoments, (c, v) -> c.shardMoments = v).recommended().when(c -> c.moments),
						feature("Shards card", c -> c.shardCard, (c, v) -> c.shardCard = v).note("What came, per hour, worth"),
						feature("Hunting Box: card with what your shards are worth", c -> c.huntingBox, (c, v) -> c.huntingBox = v)
								.note("And what the next level costs").keywords("hunting box shards value attribute level syphon"))
				.group("Critter Safari", "You play, SkyGlass keeps count and shows the way. Keys for the guide and /warp torrhus: Keys.",
						feature("Safari card", c -> c.safariHud, (c, v) -> c.safariHud = v).recommended()
								.note("Capsules, time, caught per biome, what the big ones need").keywords("safari card hud capsules time biome wumpa doomspiral gemzie"),
						feature("Safari places through walls", c -> c.safariMarkers, (c, v) -> c.safariMarkers = v).recommended()
								.note("Full beehives, floor drops, bells, campfires, Birdfeeder").keywords("safari beehive bee nest honeybug floor drop gem incense bell campfire birdfeeder esp"),
						feature("Safari guide: path to the next critter", c -> c.safariGuide, (c, v) -> c.safariGuide = v).recommended()
								.note("One you have not caught yet, your biome first").keywords("safari guide route path next critter"),
						feature("Critter Capsule flight and target", c -> c.huntingTrajectory, (c, v) -> c.huntingTrajectory = v)
								.note("Green when the capsule will hit").keywords("critter capsule throw arc line trajectory"),
						sw("Aim point for critters that walk", c -> c.capsuleLead, (c, v) -> c.capsuleLead = v).when(c -> c.huntingTrajectory)
								.keywords("aim lead point catch chance rarity"),
						stepper("Line width", 2, 12, 1, c -> c.capsuleLineWidth, (c, v) -> c.capsuleLineWidth = (int) v, NUM).when(c -> c.huntingTrajectory),
						stepper("Capsule speed", 50, 400, 5, c -> c.capsuleSpeed, (c, v) -> c.capsuleSpeed = (int) v, v -> String.format(Locale.ROOT, "%.2f", v / 100.0)).when(c -> c.huntingTrajectory),
						stepper("Capsule gravity", 0, 120, 2, c -> c.capsuleGravity, (c, v) -> c.capsuleGravity = (int) v, v -> String.format(Locale.ROOT, "%.3f", v / 1000.0)).when(c -> c.huntingTrajectory)),
				"Foraging", "Everything for the Park, Galatea and the hunt. It only shows there.");

		// ---------------------------------------------------------------- Dungeons, The End, Events
		Page dungeons = area(page("Dungeons", "Secrets, keys and what the chests are worth.", Symbols.SKULL, 0x6E6E73)
				.group("Solvers", "You click; SkyGlass marks what is right.",
						feature("Terminals (Floor 7 / M7)", c -> c.terminalSolver, (c, v) -> c.terminalSolver = v)
								.note("Panes, click in order, starts with, select colour: what to click framed, the rest dimmed").keywords("terminal f7 m7 goldor solver"),
						feature("Three Weirdos: the right chest", c -> c.weirdosSolver, (c, v) -> c.weirdosSolver = v)
								.keywords("three weirdos puzzle chest solver"),
						feature("Spirit Leap: classes on the heads", c -> c.leapOverlay, (c, v) -> c.leapOverlay = v)
								.note("Colour band and letter per class, dead players darkened").keywords("spirit leap infinileap class teammates"))
				.group("Secrets", "",
						feature("Secret ESP: chests, levers, essence, key", c -> c.dungeonSecretEsp, (c, v) -> c.dungeonSecretEsp = v).recommended(),
						feature("Bat ESP", c -> c.dungeonBatEsp, (c, v) -> c.dungeonBatEsp = v),
						feature("Starred mobs and minibosses", c -> c.dungeonStarredEsp, (c, v) -> c.dungeonStarredEsp = v).recommended(),
						feature("Wither and Blood key", c -> c.dungeonKeyEsp, (c, v) -> c.dungeonKeyEsp = v).recommended())
				.group("Chests", "",
						feature("Reward chest value, cost and profit", c -> c.rewardChestProfit, (c, v) -> c.rewardChestProfit = v).recommended()),
				"Dungeons", "Everything for the Catacombs. It only shows in a run.");
		Page end = area(page("The End", "Zealots, specials and dragons.", Symbols.EYE, Ui.PURPLE)
				.group("Zealots", "",
						feature("Rainbow glow around zealots", c -> c.zealotGlow, (c, v) -> c.zealotGlow = v),
						feature("Special zealot title", c -> c.zealotAlert, (c, v) -> c.zealotAlert = v).recommended(),
						feature("Counter card", c -> c.endKillsHud, (c, v) -> c.endKillsHud = v).recommended().note("Zealots, specials, armour kills"),
						sw("Mute the enderman death sound", c -> c.muteEndermanDeath, (c, v) -> c.muteEndermanDeath = v))
				.group("Dragon", "",
						feature("Title when a dragon spawns", c -> c.dragonAlert, (c, v) -> c.dragonAlert = v).recommended()),
				"The End", "Everything for the End. It only shows there.");
		Page reminders = page("Reminders", "A title a minute before an event starts.", Symbols.BELL, Ui.ORANGE);
		List<Opt> each = new ArrayList<>();
		for (dev.skyglass.events.SbEvents.Event e : dev.skyglass.events.SbEvents.ALL) {
			String name = e.name();
			each.add(sw(name, c -> dev.skyglass.events.EventReminders.on(c, name), (c, v) -> c.eventRemind.put(name, v)));
		}
		reminders.group("Events", "Jacob's contest and the Dark Auction come every hour, so they start off.", each.toArray(new Opt[0]));
		Page events = area(page("Events", "Diana, Hoppity, the Chocolate Factory and more.", Symbols.STAR, Ui.ORANGE)
				.group("Reminders", "",
						feature("Remind me a minute before events", c -> c.eventReminders, (c, v) -> c.eventReminders = v).recommended(),
						link("Which Events", reminders).when(c -> c.eventReminders))
				.group("Diana", "",
						feature("Diana card, rare mob titles, [Share]", c -> c.diana, (c, v) -> c.diana = v).recommended().note("In the Hub, while you dig"),
						feature("Waypoint for Inquisitors your party shares", c -> c.dianaShared, (c, v) -> c.dianaShared = v).recommended())
				.group("Hoppity's Hunt", "",
						feature("Eggs, new rabbits, duplicates, barn full", c -> c.hoppity, (c, v) -> c.hoppity = v).recommended(),
						feature("Eggs card", c -> c.hoppityCard, (c, v) -> c.hoppityCard = v).recommended().note("While you hunt eggs"))
				.group("Chocolate Factory", "",
						feature("Card beside the menu, best upgrade framed", c -> c.chocolateHelper, (c, v) -> c.chocolateHelper = v).recommended(),
						feature("Stray rabbits framed, with sound and title", c -> c.chocolateStray, (c, v) -> c.chocolateStray = v).recommended())
				.group("Crimson Isle", "",
						feature("Miniboss spawning / down, Pablo's flower", c -> c.crimsonAlerts, (c, v) -> c.crimsonAlerts = v).recommended())
				.group("Rift", "",
						feature("Title when the Rift time runs low", c -> c.riftTimeWarnings, (c, v) -> c.riftTimeWarnings = v).recommended()),
				"Events", "Events, the Crimson Isle and the Rift. Each shows only where and while it runs.");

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
		areas = List.of(mining, combat, fishing, farming, foraging, dungeons, end, events);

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
