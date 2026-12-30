package dev.skyglass.settings;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * How the settings are divided (SkyGlass 7, docs/CONFIG-7.md): six areas along the top, each with its categories in the sidebar, and <b>Now</b> as the first: the
 * place you are in with what counts there. It is only a layer over the {@link Catalog}: every setting keeps its one place, and what stands on Now is that same row.
 */
final class Front {
	private Front() {
	}

	static final int NOW_ICON = 33, ISLANDS_ICON = 34;
	static final App NOW = new App("Now", NOW_ICON, Ui.PINK, List.of());
	/** Never more than this of one place on Now. */
	static final int MOST = 6;

	/** What counts most in an area, by its category: the titles of its features, with a shorter name behind a "|". */
	static final Map<String, List<String>> TOP = Map.ofEntries(
			Map.entry("Mining", List.of("Commission HUD|Tasks", "Pickaxe ability READY title|Ability ready", "Break timer with ping offset|Break timer", "Pickobulus preview|Pickobulus",
					"DONE title when a commission is complete|Task done", "FORGE READY title|Forge ready")),
			Map.entry("Combat", List.of("Boss card: health, hits, time left|Boss card", "Boss alert: a big title and three notes|Boss alert", "Path to your boss|Boss path", "Miniboss bars at the top|Mini bars",
					"Slayer session card|Slayer card", "Hide other players' bosses|Hide bosses")),
			Map.entry("Fishing", List.of("Bite alert, timer, rare creatures|Bite alert", "Bobber timer", "Sea creature card|Sea mobs", "Totem of Corruption: time left|Totem timer", "Kill alert: cap reached or 5 minutes|Kill alert",
					"Other players' hooks|Hide hooks")),
			Map.entry("Farming", List.of("Farming card", "Crop milestone|Milestones", "Pests|Pest card", "Jacob's contest|Contest", "Title before the end of a lane|Lane end", "Title when pests spawn|Pest spawn")),
			Map.entry("Foraging", List.of("Foraging card|Foraging", "Lasso progress under the crosshair|Lasso", "Tree gift title: your share of the tree|Tree gifts", "Huntrap full: a title|Huntrap full", "Shards card", "Safari card")),
			Map.entry("Desert", List.of("Way to your animal and back to Trevor|Hunt path")),
			Map.entry("Spider's Den", List.of("Arachne on the board|Arachne", "Title when Arachne comes|Spawn alert", "Title when she is imminent|Brood soon", "Title when she has spawned|Brood spawn")),
			Map.entry("The End", List.of("Counter card|Zealot card", "Special zealot title|Rare Zealot", "Title when a dragon spawns|Dragon alert")),
			Map.entry("Crimson Isle", List.of("Crimson Reputation HUD|Reputation", "When a miniboss is back, on the board|Mini timers", "Vanquisher alert|Vanquisher", "Trophy collection card|Trophy fish", "Golden fish timer|Golden fish")),
			Map.entry("Dungeons", List.of("Fire Freeze timer|Fire Freeze", "Who he is, before the ceiling shows it|Who Livid is", "HOLD when he changes (Master Mode)|Livid hold", "WRONG: a shadow in the way|Shadows",
					"Reward chest value, cost and profit|Chest profit")),
			Map.entry("Events", List.of("Remind me a minute before events|Reminders", "Diana card and rare mob titles|Diana card", "Burrow from the spade's trail|Burrow guess", "Eggs card|Eggs",
					"Dark Auction: item and bid on the board|Dark Auction")));

	/** Places that have more to say than their area. */
	private static final Map<Island, List<String>> HERE = Map.of(
			Island.HOLLOWS, List.of("Map|Map", "Crystal Nucleus: where each crystal goes|Nucleus", "Powder card: powder per hour and chest drops|Powder card", "Wishing compass solver|Compass",
					"Scatha farming: alert when a worm comes|Worm alert", "Commission HUD|Tasks"),
			Island.MINESHAFT, List.of("Title: which mineshaft it is|Shaft name", "Cold: time left, titles, frost at the edges|Cold warning", "Title: all corpses looted|All looted",
					"Scoreboard: what leaving pays now|Exit payout", "Fossil solver", "Commission HUD|Tasks"),
			Island.DWARVEN, List.of("Commission HUD|Tasks", "Cold: time left, titles, frost at the edges|Cold warning", "Fossil solver", "Pickaxe ability READY title|Ability ready", "Break timer with ping offset|Break timer",
					"FORGE READY title|Forge ready"),
			Island.SAFARI, List.of("Safari card", "Lasso progress under the crosshair|Lasso", "Shards card", "Huntrap full: a title|Huntrap full"));

	/** What you see all the time, and what helps with items: on Now under every place. */
	static final List<String> SCREEN = List.of("Health, mana and XP bars|Health and mana bars", "Glass scoreboard|Scoreboard", "Glass tab list|Tab list", "Glass hotbar", "Rare drops fly into your inventory|Drops fly to you",
			"Navigation target capsule|Way at the top"),
			ITEMS = List.of("SkyGlass tooltips", "Load prices|Prices on items", "Recipes: R over an item, U for its uses|Recipes on R and U", "Item lock", "Rarity backgrounds", "Shortcuts above the inventory|Inventory shortcuts");

	/** A row of the first level: the setting itself, and what it is called here. */
	/** The compact names on island cards are search aliases too. */
	private static final Map<String, String> aliases = new java.util.HashMap<>();
	static {
		for (var area : List.of(TOP.values(), HERE.values())) for (var rows : area) for (String row : rows) {
			int split = row.indexOf('|');
			if (split >= 0) aliases.put(row.substring(0, split), row.substring(split + 1));
		}
	}

	static String alias(Opt o) {
		return aliases.getOrDefault(o.title, "");
	}

	record Row(Opt opt, String name) {
	}

	/** The category whose place this is, or null. */
	static String area(Island at) {
		return switch (at) {
			case GOLD_MINE, DEEP_CAVERNS, DWARVEN, HOLLOWS, MINESHAFT -> "Mining";
			case GARDEN -> "Farming";
			case FARMING -> "Desert";
			case PARK, GALATEA, TORRHUS, SAFARI -> "Foraging";
			case BAYOU, LOTUS -> "Fishing";
			case SPIDER -> "Spider's Den";
			case END -> "The End";
			case CRIMSON -> "Crimson Isle";
			case DUNGEON_HUB, CATACOMBS -> "Dungeons";
			case WINTER, RIFT, DARK_AUCTION -> "Events";
			default -> null;
		};
	}

	static App app(String title) {
		if (title == null) return null;
		if (NOW.title.equals(title)) return NOW;
		for (App a : Catalog.apps()) if (a.title.equals(title)) return a;
		return null;
	}

	/** The rows behind these names; one that is not in this edition is left out. */
	private static List<Row> rows(List<String> names, List<Opt> from) {
		List<Row> out = new ArrayList<>();
		for (String n : names) {
			int cut = n.indexOf('|');
			String title = cut < 0 ? n : n.substring(0, cut);
			for (Opt o : from) if (o.feature && o.title.equals(title)) {
				out.add(new Row(o, cut < 0 ? title : n.substring(cut + 1)));
				break;
			}
		}
		return out;
	}

	static List<Row> at(Island at) {
		String area = area(at);
		if (area == null) return List.of();
		App a = app(area);
		return a == null ? List.of() : rows(HERE.getOrDefault(at, TOP.get(area)), a.pages.get(0).features());
	}

	// ------------------------------------------------------------------------------------------------ Now

	/** A place for the pictures of the themes (look/LookTest); null in the game. */
	static Island pretend;

	/** The place you are in. */
	static Page now() {
		return now(pretend != null ? pretend : dev.skyglass.board.BoardReader.island());
	}

	private static Page now;
	private static Island nowAt;
	private static boolean nowOn;
	private static List<Opt> nowFrom;
	static List<Row> nowRows = List.of();

	/** The page of the place you are in: a new one when you went elsewhere or its area was switched. Its rows still belong to their own pages. */
	static Page now(Island at) {
		String area = area(at);
		App a = app(area);
		Page of = a == null ? null : a.pages.get(0);
		boolean on = of == null || of.master == null || of.master.on();
		if (now != null && nowAt == at && nowOn == on && nowFrom == Catalog.all()) return now;
		nowAt = at;
		nowOn = on;
		nowFrom = Catalog.all();
		List<Row> here = on ? at(at) : List.of(), screen = rows(SCREEN, Catalog.all()), items = rows(ITEMS, Catalog.all());
		nowRows = java.util.stream.Stream.of(here, screen, items).flatMap(List::stream).toList();
		Page p = new Page(at.display.isEmpty() ? "SkyGlass" : at.display, of == null ? "What you see all the time." : on ? "What helps you right here." : of.title + " is switched off.", Symbols.STAR, Ui.PINK);
		List<Opt> first = new ArrayList<>();
		if (!on) first.add(of.master);
		else if (of != null && of.choice() != null) first.add(of.choice());
		if (!first.isEmpty()) p.groups.add(new Group("", "", first));
		if (!here.isEmpty()) p.groups.add(group("Right here", here));
		p.groups.add(group("On your screen", screen));
		p.groups.add(group("Items", items));
		List<Opt> ways = new ArrayList<>();
		if (of != null) ways.add(Catalog.link("All " + a.title + " settings", of));
		ways.add(Catalog.link("Packages: how much SkyGlass does", Catalog.page("Packages")));
		ways.add(Catalog.link("Keys and shortcuts", Catalog.page("Keys")));
		for (Opt o : Catalog.all()) if (o.title.equals("HUD Layout")) ways.add(o);
		p.groups.add(new Group("Go on", "", ways));
		return now = p;
	}

	private static Group group(String header, List<Row> rows) {
		return new Group(header, "", rows.stream().map(Row::opt).toList());
	}

	/** Whether a row shows on the first level: not what its page hides it for. */
	static boolean shows(Opt o) {
		return !o.locked() && o.wanted();
	}

	/** What counts in the place you are in; where no category has a say, what you see all the time. */
	static List<Row> here() {
		now();
		List<Row> at = nowAt == null || !nowOn ? List.of() : at(nowAt);
		return at.isEmpty() ? rows(SCREEN, Catalog.all()) : at;
	}

	/** The icon and colour on top of Now: those of the area you are in. */
	static App face() {
		App a = nowAt == null ? null : app(area(nowAt));
		return a == null ? NOW : a;
	}

	// ------------------------------------------------------------------------------------------------ the areas

	/** One of the areas along the top: its name, its icon and the categories that stand in the sidebar while it is open. */
	record Area(String title, int icon, List<App> apps) {
	}

	private static List<Area> areas;
	private static List<App> areasFrom;

	static List<Area> areas() {
		if (areas != null && areasFrom == Catalog.apps()) return areas;
		areasFrom = Catalog.apps();
		List<App> isles = Catalog.home().stream().filter(s -> s.title().equals("Islands & Skills")).findFirst().orElseThrow().apps();
		List<Area> out = new ArrayList<>(List.of(new Area("Now", NOW_ICON, List.of(NOW)), new Area("Islands", ISLANDS_ICON, isles),
				area("Screen", App.SCREEN, "HUD", "Appearance", "Notifications", "Chat", "GIF HUD"), area("Items", App.ITEMS, "Items", "Money"),
				area("Tools", App.TRAVEL, "Navigation", "Bestiary", "SkyGlass AI", "SkyAttribute", "SkyForge")));
		List<App> rest = new ArrayList<>();
		for (App a : areasFrom) if (!a.profiles() && out.stream().noneMatch(x -> x.apps().contains(a))) rest.add(a);
		out.add(new Area("System", App.GENERAL, List.copyOf(rest)));
		return areas = List.copyOf(out);
	}

	private static Area area(String title, int icon, String... apps) {
		return new Area(title, icon, java.util.Arrays.stream(apps).map(Front::app).filter(java.util.Objects::nonNull).toList());
	}

	/** The area a category stands in; null for the profiles. */
	static Area areaOf(App a) {
		for (Area x : areas()) if (x.apps().contains(a)) return x;
		return null;
	}

	/** The small word at the end of a category's line: "Off", a package that is not Normal, or nothing. */
	static String state(App a) {
		if (a.title.equals("About") && dev.skyglass.data.UpdateCheck.available()) return "Update";
		if (a.off()) return "Off";
		if (!a.pages.isEmpty()) for (Packs.Pack p : Packs.all) if (p.page == a.pages.get(0)) {
			int l = p.level(GlassConfig.get());
			return l == Packs.QUIET || l == Packs.FULL ? Packs.NAMES[l] : "";
		}
		return "";
	}
}
