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
	/** The home screen (2.4): its sections of apps, and every app. */
	private static List<App.Section> home;
	private static List<App> apps;

	public static List<App.Section> home() {
		if (home == null) build();
		return home;
	}

	/** The accent colours of the look (the home screen's Look widget offers them too). */
	static int[] accents() {
		return ACCENTS;
	}

	public static List<App> apps() {
		if (apps == null) build();
		return apps;
	}

	/** The app that holds a page (null for none). */
	public static App appOf(Page p) {
		for (App a : apps()) if (a.holds(p)) return a;
		return null;
	}

	static String sectionOf(Page page) {
		App app = appOf(page);
		if (app == null) return "";
		for (App.Section section : home()) if (section.apps().contains(app)) return section.title();
		return "";
	}

	public static List<Entry> sidebar() {
		if (sidebar == null) build();
		return sidebar;
	}

	/** Every setting, sub pages included, in catalog order (for the search). */
	public static List<Opt> all() {
		if (all == null) build();
		return all;
	}

	/** "Ironman: NPC prices only", in the Prices group. */
	private static Opt ironman;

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

	/** Debug (1.57.9): one switch for a whole page - its features off (remembered) and on again. */
	private static Opt part(Page p) {
		return sw(p.title, c -> areaOn(p, c), (c, v) -> {
			setArea(p, c, v);
			Opt.dirty = true;
		}).keywords("debug part " + p.title);
	}

	/** The general parts of the Debug page, and a switch for each page of an extra part (1.59.38). */
	private static Opt[] generalParts(List<Page> extra, Opt... base) {
		List<Opt> out = new ArrayList<>(List.of(base));
		for (Page p : extra) out.add(part(p));
		return out.toArray(new Opt[0]);
	}

	/** Every feature of every page off - ESP included; what was on is remembered per page. */
	private static void allOff() {
		GlassConfig c = GlassConfig.get();
		for (Entry e : sidebar()) setArea(e.page(), c, false);
		for (Opt o : all()) if (o.feature) o.setOn.accept(c, false); // sub pages too
		Opt.dirty = true;
		GlassConfig.save();
		dev.skyglass.gui.LuckShow.say("Everything is off", 0xFF453A);
	}

	/** Every page back as it was before it was switched off (pages never switched off stay as they are). */
	private static void allBack() {
		GlassConfig c = GlassConfig.get();
		for (Entry e : sidebar()) if (c.areaMemory.containsKey(e.page().title)) setArea(e.page(), c, true);
		Opt.dirty = true;
		GlassConfig.save();
		dev.skyglass.gui.LuckShow.say("Everything is back", 0x30D158);
	}

	static boolean areaOn(Page p, GlassConfig c) {
		for (Opt f : p.features()) if (f.isOn.test(c)) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ values

	private static final DoubleFunction<String> PCT = v -> Math.round(v * 100) + "%";
	private static final DoubleFunction<String> NUM = v -> String.valueOf(Math.round(v));
	private static final int[] ACCENTS = {0x62C4FF, 0x0A84FF, 0xB48CFF, 0xBF5AF2, 0xFF7AB6, 0xFF453A, 0xFFB454, 0xFFD60A, 0x6BE88A, 0x8E8E93};
	/** The whip beam: soul cyan, flame, red, violet, pink, gold, green, white. */
	private static final int[] WHIP_COLORS = {0x62E6FF, 0xFF7A2E, 0xFF453A, 0xBF5AF2, 0xFF7AB6, 0xFFD60A, 0x6BE88A, 0xFFFFFF};
	private static final int[] TINTS = {0x0C1424, 0x120C1C, 0x0C1C16, 0x1C1410, 0x101010, 0x1A2234, 0x050507};
	private static final String[] POSITIONS = {"Right middle", "Right top", "Left middle", "Left top"};

	private static DoubleFunction<String> unit(String u) {
		return v -> Math.round(v) + u;
	}

	// ------------------------------------------------------------------------------------------------ building blocks

	/** What the catalog was built from that can change while you play (the mobs met): the settings build it anew when it differs. */
	private static int builtFrom;

	private static int dynamic() {
		GlassConfig c = GlassConfig.get();
		// 1.59.39: your own keys and shortcuts are rows of the Keys page
		return (c.huntMobs.keySet().hashCode() * 31 + (c.aliases == null ? 0 : c.aliases.hashCode())) * 31 + ownKeys(c).hashCode();
	}

	/** The commands of the keys list that have a row of their own on the Keys page. */
	private static final java.util.Set<String> FIXED_KEYS = java.util.Set.of("warp torrhus", "loadout", "stats", "eq", "wardrobe");

	/** Your own keys (1.59.39): every command with a key that is not one of SkyGlass's own ("@...") or of the fixed rows, sorted. */
	private static List<String> ownKeys(GlassConfig c) {
		List<String> out = new ArrayList<>();
		if (c.keybinds != null) for (String k : c.keybinds.keySet()) if (k != null && !k.startsWith("@") && !FIXED_KEYS.contains(k)) out.add(k);
		out.sort(String::compareTo);
		return out;
	}

	private static Opt[] ownKeyRows() {
		List<Opt> out = new ArrayList<>();
		for (String cmd : ownKeys(GlassConfig.get())) out.add(key("/" + cmd, cmd).keywords("own key bind command " + cmd));
		out.add(screen("Add a key", p -> new ShortcutScreen(p, ShortcutScreen.Mode.KEY, null), () -> "Add").note("Type the command, then press its key")
				.keywords("own key bind keybind hotkey command add new custom"));
		return out.toArray(new Opt[0]);
	}

	private static Opt[] shortcutRows() {
		List<Opt> out = new ArrayList<>();
		java.util.Map<String, String> a = GlassConfig.get().aliases;
		if (a != null) {
			List<String> words = new ArrayList<>(a.keySet());
			words.sort(String::compareTo);
			for (String w : words) {
				out.add(screen("/" + w, p -> new ShortcutScreen(p, ShortcutScreen.Mode.SHORTCUT, w), () -> "/" + GlassConfig.get().aliases.getOrDefault(w, ""))
						.keywords("shortcut alias short command " + w + " " + a.get(w)));
			}
		}
		out.add(screen("Add a shortcut", p -> new ShortcutScreen(p, ShortcutScreen.Mode.SHORTCUT, null), () -> "Add").note("/h for /hub, /d for /warp dungeon_hub")
				.keywords("shortcut alias short command add new custom hub warp"));
		return out.toArray(new Opt[0]);
	}

	/** Lists that grew since the catalog was built (1.56.7). */
	static boolean stale() {
		return sidebar != null && builtFrom != dynamic();
	}

	/** Builds the catalog anew; pages are new objects afterwards - look them up again with {@link #page}. */
	static void rebuild() {
		sidebar = null;
		all = null;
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

	/** The goal of one slayer: "None", then everything that is made of its material (combat/SlayerGoal). */
	private static Opt goalMenu(String title, dev.skyglass.combat.SlayerHelper.Kind k) {
		return menuLazy(title, () -> dev.skyglass.combat.SlayerGoal.names(k), c -> dev.skyglass.combat.SlayerGoal.index(k), (c, i) -> dev.skyglass.combat.SlayerGoal.pick(k, i))
				.when(c -> c.slayerSessionCard && c.slayerGoalRows).keywords("goal ironman recipe slayer item bosses cost");
	}

	/** A pop-up menu whose choices are worked out when the row is first drawn (1.57.17). */
	static Opt menuLazy(String title, Supplier<String[]> options, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
		Opt o = choice(Opt.Kind.MENU, title, null, get, set);
		o.lazyOptions = options;
		return o;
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

	/**
	 * The page of an AI tool (SkyAttribute, SkyForge; 30.11.2026): shipped inside the SkyGlass jar, opened through its bridge
	 * ({@link dev.skyglass.ai.AiTools}). Without it (an old version of its own jar wins) the page says so.
	 */
	private static Page toolPage(String mod, String name, String blurb, Symbols.Glyph symbol, int color) {
		Page tp = page(name, blurb, symbol, color)
				.group("", name + " comes inside SkyGlass. Its own key and its /" + mod + " command work as before; its chats show up in SkyGlass AI.",
						screen("Open " + name, p -> {
							dev.skyglass.ai.AiTools.Tool t = dev.skyglass.ai.AiTools.of(mod);
							Screen s = t == null ? null : t.open(p);
							return s != null ? s : p;
						}, () -> "Open").when(c -> dev.skyglass.ai.AiTools.of(mod) != null).keywords(mod + " ai tools open dashboard"),
						info("Version", () -> {
							dev.skyglass.ai.AiTools.Tool t = dev.skyglass.ai.AiTools.of(mod);
							return t != null ? t.version() : dev.skyglass.ai.AiTools.loaded(mod) ? "Too old for SkyGlass - update it" : "Not installed";
						}));
		dev.skyglass.ai.AiTools.Tool t = dev.skyglass.ai.AiTools.of(mod);
		if (t != null) toolSettings(tp, t, name, symbol, color);
		return tp;
	}

	/**
	 * The tool's own settings, made into SkyGlass rows (R2, 30.11.2026: "jede einstellung für die mods sollen in skyglass gemacht werden"):
	 * one sub page per page of the tool, its groups as groups. The tool keeps and saves the values; its look follows SkyGlass
	 * ({@link dev.skyglass.api.Look}), so there is no appearance among them.
	 */
	@SuppressWarnings("unchecked")
	private static void toolSettings(Page p, dev.skyglass.ai.AiTools.Tool t, String name, Symbols.Glyph symbol, int color) {
		java.util.Map<String, java.util.Map<String, List<Opt>>> pages = new java.util.LinkedHashMap<>();
		for (java.util.Map<String, Object> m : t.settings()) {
			Opt o = toolOpt(t, m);
			if (o == null) continue;
			String page = text(m.get("page"), "General"), group = text(m.get("group"), "");
			pages.computeIfAbsent(page, k -> new java.util.LinkedHashMap<>()).computeIfAbsent(group, k -> new ArrayList<>()).add(o);
		}
		if (pages.isEmpty()) return;
		List<Opt> links = new ArrayList<>();
		for (var pe : pages.entrySet()) {
			Page sub = page(name + " · " + pe.getKey(), name + ": " + pe.getKey() + ".", symbol, color);
			for (var ge : pe.getValue().entrySet()) sub.group(ge.getKey(), "", ge.getValue().toArray(new Opt[0]));
			links.add(link(pe.getKey(), sub).keywords(name.toLowerCase(java.util.Locale.ROOT) + " " + pe.getKey().toLowerCase(java.util.Locale.ROOT) + " settings"));
		}
		// R6 (30.11.2026): every entry brings its start value ("default"): one button puts them all back
		List<java.util.Map<String, Object>> withDefault = new ArrayList<>();
		for (java.util.Map<String, Object> m : t.settings()) if (m.containsKey("default") && m.get("set") instanceof java.util.function.Consumer<?>) withDefault.add(m);
		if (!withDefault.isEmpty()) links.add(danger("Reset " + name + "'s settings", () -> {
			for (java.util.Map<String, Object> m : withDefault) {
				try {
					((java.util.function.Consumer<Object>) m.get("set")).accept(m.get("default"));
				} catch (RuntimeException e) {
					dev.skyglass.SkyGlass.LOGGER.warn("SkyGlass: {} did not reset {}", t.mod(), m.get("id"), e);
				}
			}
			t.saved();
		}).note("Back to how " + name + " starts").keywords(name.toLowerCase(java.util.Locale.ROOT) + " reset default settings"));
		p.group("Settings", name + " keeps these itself. Its colours follow SkyGlass's Appearance.", links.toArray(new Opt[0]));
	}

	private static String text(Object o, String fallback) {
		return o instanceof String s && !s.isBlank() ? s : fallback;
	}

	/** One setting of a tool as a SkyGlass row, or null when its kind is unknown. Every change is saved by the tool at once. */
	@SuppressWarnings("unchecked")
	private static Opt toolOpt(dev.skyglass.ai.AiTools.Tool t, java.util.Map<String, Object> m) {
		String label = text(m.get("label"), null);
		if (label == null) return null;
		Supplier<Object> get = m.get("get") instanceof Supplier<?> s ? (Supplier<Object>) s : () -> null;
		java.util.function.Consumer<Object> set = m.get("set") instanceof java.util.function.Consumer<?> c ? (java.util.function.Consumer<Object>) c : v -> {
		};
		java.util.function.Consumer<Object> put = v -> {
			try {
				set.accept(v);
				t.saved();
			} catch (RuntimeException e) {
				dev.skyglass.SkyGlass.LOGGER.warn("SkyGlass: {} did not take {}", t.mod(), label, e);
			}
		};
		Opt o = switch (text(m.get("kind"), "")) {
			case "toggle" -> sw(label, c -> safe(get) instanceof Boolean b && b, (c, v) -> put.accept(v));
			case "choice" -> {
				String[] options = m.get("options") instanceof List<?> l ? l.stream().map(String::valueOf).toArray(String[]::new)
						: m.get("options") instanceof String[] a ? a : new String[0];
				if (options.length == 0) yield null;
				ToIntFunction<GlassConfig> idx = c -> Math.max(0, java.util.Arrays.asList(options).indexOf(String.valueOf(safe(get))));
				ObjIntConsumer<GlassConfig> pick = (c, i) -> put.accept(options[Math.max(0, Math.min(options.length - 1, i))]);
				yield options.length <= 3 ? seg(label, options, idx, pick) : menu(label, options, idx, pick);
			}
			case "slider" -> {
				double min = num(m.get("min"), 0), max = num(m.get("max"), 1), step = num(m.get("step"), 0);
				yield slider(label, min, max, step, c -> num(safe(get), min), (c, v) -> put.accept(v),
						v -> step >= 1 || step == 0 && max - min > 10 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.2f", v));
			}
			case "button" -> m.get("run") instanceof Runnable r ? button(label, r) : null;
			default -> null;
		};
		if (o == null) return null;
		if (m.get("hint") instanceof String h && !h.isBlank()) o.note(h);
		return o.keywords(t.mod() + " " + label.toLowerCase(java.util.Locale.ROOT));
	}

	private static Object safe(Supplier<Object> get) {
		try {
			return get.get();
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static double num(Object o, double fallback) {
		return o instanceof Number n ? n.doubleValue() : fallback;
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

	/**
	 * A row that opens and closes the rows under it (1.56.14): a chevron that points down while it is open. The rows it holds ask for
	 * it with {@code when}; whether it is open is only kept while the game runs.
	 */
	static Opt fold(String title, java.util.function.BooleanSupplier open, Runnable toggle) {
		Opt o = new Opt(Opt.Kind.FOLD, title);
		o.isOn = c -> open.getAsBoolean();
		o.action = toggle;
		return o;
	}

	/** Whether "Ghosts" under Money Making Methods is open. */
	private static boolean ghostsOpen;
	/** Set by the settings screen while a search runs: a search finds what a closed section holds, so sections count as open then. */
	static boolean searching;

	private static boolean ghosts() {
		return ghostsOpen || searching;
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
		Page particles = page("Particles", "Kinds of particles that are not drawn. What reads them still works.", Symbols.GEAR, Ui.GRAY)
				.group("Hide", "Block break particles have their switch under Cleaner screen.",
						feature("Explosions", c -> c.hideExplosionParticles, (c, v) -> c.hideExplosionParticles = v).keywords("explosion poof particles fps"),
						feature("Smoke, flames, lava", c -> c.hideSmokeParticles, (c, v) -> c.hideSmokeParticles = v).keywords("smoke flame fire lava ash particles fps"),
						feature("Hits and crits", c -> c.hideHitParticles, (c, v) -> c.hideHitParticles = v).note("Diana's burrows show with these - leave them on for her")
								.keywords("crit enchanted hit damage sweep particles fps"),
						feature("Potion swirls", c -> c.hideEffectParticles, (c, v) -> c.hideEffectParticles = v).keywords("potion effect swirl witch particles fps"));
		Page general = page("General", "How SkyGlass behaves everywhere.", Symbols.GEAR, Ui.GRAY)
				.group("Soft cheats", "ESP: mobs, blocks and drops shown through walls. Hypixel does not allow it - use it at your own risk. Click the SkyGlass card 15 times within two seconds to lock and hide all of it again.",
						sw("Streamer mode", c -> c.streamerMode, (c, v) -> c.streamerMode = v).soft().note("Only what is in sight - nothing shows through walls")
								.keywords("streamer stream mode esp walls sight highlight record video"))
				.group("Outlines", "How far outlines through walls reach. A shorter range costs less.",
						slider("ESP range", 16, 160, 16, c -> c.espRange, (c, v) -> c.espRange = (int) v, unit(" blocks")).soft().keywords("esp outline glow"),
						sw("Boxes instead of glow", c -> c.espBoxes, (c, v) -> c.espBoxes = v).soft().note("Off: mobs glow with an outline")
								.keywords("esp box hitbox outline glow"))
				.group("Advanced", "",
						sw("Keep the item list and prices between starts", c -> c.persistCache, (c, v) -> c.persistCache = v),
						stepper("Path search budget", 500, 10000, 500, c -> c.navBudget, (c, v) -> c.navBudget = (int) v, NUM),
						stepper("Pause between commands", 0, 3000, 100, c -> c.commandCooldownMs, (c, v) -> c.commandCooldownMs = (int) v, unit(" ms")))
				.group("", "1.48 turned off everything but what players need. This brings your features back as they were before.",
						button("Bring Back My Old Features", Catalog::restoreFeatures).when(c -> GlassConfig.hasBackup())
								.confirm("Bring back your old features?", "Every feature goes back to how it was before 1.48. Your look and layout stay.", "Bring Back"))
				.group("", "Every setting goes back to how SkyGlass starts. Favourite pages and sets stay.",
						danger("Reset All Settings", GlassConfig::resetSettings).confirm("Reset all settings?", "Every SkyGlass setting goes back to its start value. This cannot be undone.", "Reset"));

		Page renderOptimizer = page("Render Optimizer", "Reduce how much the client draws.", Symbols.GRID, Ui.TEAL)
				.group("Performance", "",
						feature("Render optimizer", c -> c.visualRenderOptimizer, (c, v) -> c.visualRenderOptimizer = v)
								.note("Reduces distant entities, empty armor stands and explosion effects").keywords("performance culling fps"))
				.group("Cleaner screen", "Less to draw: a calmer picture and more frames.",
						feature("Hide the fire in front of you", c -> c.hideFire, (c, v) -> c.hideFire = v).essential().keywords("burning flames overlay fps"),
						feature("Hide dying mobs at once", c -> c.hideDeadMobs, (c, v) -> c.hideDeadMobs = v).keywords("dead entities fps"),
						feature("Hide block break particles", c -> c.hideBreakParticles, (c, v) -> c.hideBreakParticles = v).keywords("crumbs mining fps"),
						feature("Hide other players", c -> c.hidePlayers, (c, v) -> c.hidePlayers = v).note("NPCs stay").keywords("crowded hub fps"),
						feature("Hide experience orbs", c -> c.hideXpOrbs, (c, v) -> c.hideXpOrbs = v).keywords("xp fps"),
						feature("Hide far entities", c -> c.hideFarEntities, (c, v) -> c.hideFarEntities = v).note("What SkyGlass outlines stays")
								.keywords("entities distance far mobs players armor stands fps"),
						slider("Entities up to", 16, 128, 8, c -> c.farEntityRange, (c, v) -> c.farEntityRange = (int) v, unit(" blocks")).when(c -> c.hideFarEntities),
						feature("Hide empty armor stands", c -> c.hideEmptyStands, (c, v) -> c.hideEmptyStands = v).note("Invisible, no name, nothing on them")
								.keywords("armor stand useless invisible fps"),
						feature("Hide pet name tags", c -> c.hidePetTags, (c, v) -> c.hidePetTags = v).keywords("pets nametag lvl fps"),
						feature("Hide lightning", c -> c.hideLightning, (c, v) -> c.hideLightning = v).note("The bolt and the sky's flicker")
								.keywords("lightning thunder storm flash moonglade"),
						link("Particles", particles).keywords("particles explosion smoke crit potion fps"));
		Page hand = page("Hand Item Tools", "Adjust held items in first person.", Symbols.BAG, Ui.INDIGO)
				.group("Held items", "",
						feature("Customize held items", c -> c.visualHandEnabled, (c, v) -> c.visualHandEnabled = v),
						slider("Offset sideways", -.5, .5, .05, c -> c.visualHandX, (c, v) -> c.visualHandX = (float) v, Catalog::signedOffset).when(c -> c.visualHandEnabled),
						slider("Offset up and down", -.5, .5, .05, c -> c.visualHandY, (c, v) -> c.visualHandY = (float) v, Catalog::signedOffset).when(c -> c.visualHandEnabled),
						slider("Offset depth", -.5, .5, .05, c -> c.visualHandZ, (c, v) -> c.visualHandZ = (float) v, Catalog::signedOffset).when(c -> c.visualHandEnabled),
						slider("Item scale", .5, 1.5, .05, c -> c.visualHandScale, (c, v) -> c.visualHandScale = (float) v, PCT).when(c -> c.visualHandEnabled),
						slider("Swing intensity", 0, 1, .05, c -> c.visualHandSwing, (c, v) -> c.visualHandSwing = (float) v, PCT).when(c -> c.visualHandEnabled),
						feature("Steady hand", c -> c.steadyHand, (c, v) -> c.steadyHand = v)
								.note("Keeps the hand steady when item data updates").keywords("hand bob swap animation item update drill reequip"));
		Page visuals = page("Visuals", "World shaders, interface motion and first-person rendering.", Symbols.APPEARANCE, Ui.INDIGO)
				.group("World shader", "",
						feature("SkyGlass shader", c -> c.visualShader, (c, v) -> c.visualShader = v).note("Pauses while an Iris shader pack is active"),
						button("Aurora-inspired preset", () -> visualPreset(true)).when(c -> c.visualShader),
						button("Neutral preset", () -> visualPreset(false)).when(c -> c.visualShader))
				.group("Color grading", "",
						slider("Saturation", 0, 2, .05, c -> c.visualSaturation, (c, v) -> c.visualSaturation = (float) v, PCT).when(c -> c.visualShader),
						slider("Vibrance", 0, 1, .05, c -> c.visualVibrance, (c, v) -> c.visualVibrance = (float) v, PCT).when(c -> c.visualShader),
						slider("Contrast", .65, 1.55, .05, c -> c.visualContrast, (c, v) -> c.visualContrast = (float) v, PCT).when(c -> c.visualShader),
						slider("Exposure", -1, 1, .05, c -> c.visualExposure, (c, v) -> c.visualExposure = (float) v, v -> signedOffset(v) + " EV").when(c -> c.visualShader),
						slider("Color temperature", -1, 1, .05, c -> c.visualTemperature, (c, v) -> c.visualTemperature = (float) v, Catalog::signedOffset).when(c -> c.visualShader),
						slider("Vignette", 0, .6, .05, c -> c.visualVignette, (c, v) -> c.visualVignette = (float) v, PCT).when(c -> c.visualShader),
						slider("Sharpen", 0, .6, .05, c -> c.visualSharpen, (c, v) -> c.visualSharpen = (float) v, PCT).when(c -> c.visualShader))
				.group("Camera motion blur", "",
						slider("Motion blur", 0, 1, .05, c -> c.visualMotionBlur, (c, v) -> c.visualMotionBlur = (float) v, PCT)
								.when(c -> c.visualShader).note("Blurs camera turns; zero disables the filter"),
						menu("Blur quality", new String[] {"Fast · 5 taps", "Balanced · 9 taps", "High · 13 taps"},
								c -> Math.clamp(c.visualBlurQuality, 0, 2), (c, v) -> c.visualBlurQuality = v).when(c -> c.visualShader && c.visualMotionBlur > 0),
						slider("Blur radius limit", .004, .05, .002, c -> c.visualBlurRadius, (c, v) -> c.visualBlurRadius = (float) v,
								v -> String.format(Locale.ROOT, "%.1f%%", v * 100)).when(c -> c.visualShader && c.visualMotionBlur > 0),
						slider("Edge protection", 0, 1, .05, c -> c.visualBlurEdge, (c, v) -> c.visualBlurEdge = (float) v, PCT)
								.when(c -> c.visualShader && c.visualMotionBlur > 0).note("Reduces bleed across depth and contrast edges"))
				.group("Dark mode", "",
						sw("Darken glass surfaces", c -> c.visualDarkMode, (c, v) -> c.visualDarkMode = v),
						sw("Animate dark mode", c -> c.visualDarkAnimation, (c, v) -> c.visualDarkAnimation = v))
				.group("Animation", "Minimal keeps every animation short and cheap. Full adds glows, sparkles and rings. Off shows everything at once.",
						seg("Effects", new String[] {"Off", "Minimal", "Full"}, c -> Math.max(0, Math.min(2, c.effects)), (c, i) -> c.effects = i)
								.keywords("animation particles fps"))
				.group("Rendering", "",
						feature("Fullbright: everything bright", c -> c.fullbright, (c, v) -> c.fullbright = v).keywords("fullbright gamma night vision bright dark cave"),
						link("Render Optimizer", renderOptimizer).keywords("culling fps particles"),
						link("Hand Item Tools", hand).keywords("swing viewmodel animation item scale"));

		// ---------------------------------------------------------------- Appearance
		Page appearance = page("Appearance", "One look for everything SkyGlass draws.", Symbols.APPEARANCE, Ui.BLUE);
		Opt preview = new Opt(Opt.Kind.PREVIEW, "Preview");
		appearance
				.group("", "", preview)
				.group("Style", "Frosted glass in your tint, drawn sharp at your screen's own resolution.",
						swatches("Accent colour", ACCENTS, c -> c.accent, (c, v) -> c.accent = v).keywords("color"),
						swatches("Glass tint", TINTS, c -> c.tint, (c, v) -> c.tint = v).keywords("color"))
				.group("Glass", "",
						slider("Glass density", 0.15, 1.0, 0.05, c -> c.glassOpacity, (c, v) -> c.glassOpacity = (float) v, PCT)
								.note("Also controls item tooltip backgrounds").keywords("opacity transparency tooltip hover background"),
						stepper("Corner radius", 0, 12, 1, c -> c.cornerRadius, (c, v) -> c.cornerRadius = (int) v, NUM),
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
						feature("Rare drops fly into your inventory", c -> c.dropFly, (c, v) -> c.dropFly = v).essential()
								.note("+1 Plasma - the drop's chat line is left out").keywords("rare drop fly animation chat hide rng ghost plasma sorrow"),
						feature("Title for a very rare drop", c -> c.rareDropTitles, (c, v) -> c.rareDropTitles = v).essential()
								.note("VERY RARE and rarer, when the drops do not fly").keywords("rare drop title rng").when(c -> !c.dropFly))
				.group("Servers", "",
						feature("Title when the server closes", c -> c.serverCloseTitle, (c, v) -> c.serverCloseTitle = v).essential()
								.note("Hypixel's own chat lines about the restart are left out").keywords("reboot restart server closing warp out"),
						feature("Note when you were on a server lately", c -> c.lastServers, (c, v) -> c.lastServers = v),
						feature("Title when you may rejoin after a kick", c -> c.kickTimer, (c, v) -> c.kickTimer = v).essential())
				.group("Reminders", "/sg remind 20m Compost sets your own reminder.",
						feature("Booster Cookie running out", c -> c.cookieReminder, (c, v) -> c.cookieReminder = v).note("Once under a day, once when it is gone"),
						feature("God Potion running out", c -> c.effectAlert, (c, v) -> c.effectAlert = v).note("One title; the time comes from the tab list")
								.keywords("god potion effects expire timer alchemy"),
						stepper("God Potion: minutes before", 1, 30, 1, c -> c.effectAlertMinutes, (c, v) -> c.effectAlertMinutes = (int) v, unit(" min")).when(c -> c.effectAlert),
						feature("Bazaar order filled, auction sold", c -> c.tradeTitles, (c, v) -> c.tradeTitles = v).essential(),
						feature("Broodmother has spawned", c -> c.broodmotherAlert, (c, v) -> c.broodmotherAlert = v));

		// ---------------------------------------------------------------- HUD & Widgets
		Page hud = page("HUD & Widgets", "What stays on screen while you play.", Symbols.GRID, Ui.PURPLE)
				.group("", "Drag cards where you want them, change their size, or put them back. Island cards only show on their island.",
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
						feature("Crown of Avarice HUD", c -> c.crownAvariceHud, (c, v) -> c.crownAvariceHud = v)
								.note("While equipped: coins consumed, milestones and coins per hour")
								.keywords("crown helmet mask diana mythological progress tracker"))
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
						sw("Island, players, profile", c -> c.boardIsland, (c, v) -> c.boardIsland = v),
						sw("Purse, bits, motes …", c -> c.boardCurrencies, (c, v) -> c.boardCurrencies = v))
				.group("Account", "",
						seg("Mayor", new String[] {"Hidden", "Name", "Perks"}, c -> c.boardMayor, (c, i) -> c.boardMayor = i),
						sw("Cookie buff", c -> c.boardCookie, (c, v) -> c.boardCookie = v),
						sw("God Potion and effects", c -> c.boardEffects, (c, v) -> c.boardEffects = v).keywords("potion timer god pot effects"),
						sw("Power and tuning", c -> c.boardMaxwell, (c, v) -> c.boardMaxwell = v),
						sw("Tab list info", c -> c.boardTabInfo, (c, v) -> c.boardTabInfo = v),
						sw("Party", c -> c.boardParty, (c, v) -> c.boardParty = v),
						sw("Quiver", c -> c.boardQuiver, (c, v) -> c.boardQuiver = v),
						sw("Skill XP per hour", c -> c.boardSkill, (c, v) -> c.boardSkill = v),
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
						sw("[Sacks] lines while the pickup log runs", c -> c.chatHideSacks, (c, v) -> c.chatHideSacks = v).when(c -> c.pickupLog && c.pickupLogSacks)
								.keywords("sacks items last 5s pickup log"),
						sw("Other players' deaths", c -> c.chatHideDeaths, (c, v) -> c.chatHideDeaths = v).keywords("death killed skull"),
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
						feature("Ctrl+click a line: copy it", c -> c.chatCopy, (c, v) -> c.chatCopy = v).essential().when(c -> c.chatOverlay)
								.note("The whole message, without colours").keywords("copy chat line clipboard ctrl click"),
						feature("Players' lines without brackets and rank", c -> c.chatCleanNames, (c, v) -> c.chatCleanNames = v)
								.note("[312] [MVP+] Steve: hi becomes 312 Steve: hi").keywords("player chat level rank brackets clean compact name"),
						sw("Ironman and Bingo sign beside the level", c -> c.chatModeIcons, (c, v) -> c.chatModeIcons = v).when(c -> c.chatCleanNames)
								.note("From the tab list: only players in your lobby").keywords("ironman bingo stranded icon symbol"))
				.group("Compacting", "Repeated lines get a counter instead of filling the chat.",
						feature("Repeated lines with counter", c -> c.chatCompact, (c, v) -> c.chatCompact = v).essential(),
						sw("Reward blocks in one line", c -> c.chatCompactBlocks, (c, v) -> c.chatCompactBlocks = v),
						sw("Stash reminder in one line", c -> c.chatCompactStash, (c, v) -> c.chatCompactStash = v)
								.note("Your own rules: /sg rule hide <text> | title | sound | replace  -  /sg rule list").keywords("chat rule rules regex filter hide replace own custom"),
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
						sw("Estimated value: also what it is made of", c -> c.itemEstParts, (c, v) -> c.itemEstParts = v).when(c -> c.itemEstValue),
						feature("Stars: next one and all, salvage", c -> c.itemStars, (c, v) -> c.itemStars = v).essential()
								.note("From Hypixel's item list").keywords("star essence upgrade salvage dungeon"),
						feature("Locked gemstone slots: the cost", c -> c.itemGemSlots, (c, v) -> c.itemGemSlots = v).essential()
								.note("From Hypixel's item list, with what you hold").keywords("gemstone slot unlock cost"),
						feature("Craft line: what it is made of", c -> c.itemCraft, (c, v) -> c.itemCraft = v).essential()
								.note("Green what you have, red what is missing - not on items you carry").keywords("craft recipe ingredients forge can make ironman"),
						feature("Chest value", c -> c.chestValue, (c, v) -> c.chestValue = v))
				.group("Details", "",
						sw("Museum: donated (green) or not (red)", c -> c.itemMuseum, (c, v) -> c.itemMuseum = v).keywords("museum donated category"),
						sw("Obtained date", c -> c.itemObtained, (c, v) -> c.itemObtained = v),
						sw("Stacking enchant progress", c -> c.itemStacking, (c, v) -> c.itemStacking = v),
						sw("SkyBlock item ID", c -> c.priceShowId, (c, v) -> c.priceShowId = v))
				.group("Enchantments", "",
						sw("Colour by level", c -> c.enchantColors, (c, v) -> c.enchantColors = v),
						sw("Max level in rainbow colours", c -> c.enchantChroma, (c, v) -> c.enchantChroma = v),
						sw("Levels as numbers (Sharpness 7)", c -> c.enchantNumbers, (c, v) -> c.enchantNumbers = v).when(c -> c.enchantColors).keywords("roman numerals numbers level"),
						sw("Hide enchantment descriptions", c -> c.enchantHideDesc, (c, v) -> c.enchantHideDesc = v));
		Page inventory = page("Inventory & Items", "Your inventory, menus and what items are worth.", Symbols.BAG, Ui.ORANGE)
				.group("Menus", "",
						feature("Glass inventory and menus", c -> c.glassInventory, (c, v) -> c.glassInventory = v).essential(),
						feature("Item tooltips in the theme", c -> c.glassTooltips, (c, v) -> c.glassTooltips = v).essential().note("Off: Minecraft's own"),
						feature("Level numbers on items", c -> c.slotText, (c, v) -> c.slotText = v).essential()
								.note("Pets, books, minions, potions, cakes, perks …").keywords("slot number level potion cake year"),
						sw("Stars as a number on items", c -> c.slotStars, (c, v) -> c.slotStars = v).when(c -> c.slotText).keywords("stars number dungeon master crimson"),
						sw("Books: short name in the corner", c -> c.bookShort, (c, v) -> c.bookShort = v).when(c -> c.slotText)
								.note("Sha for Sharpness; ultimate enchantments pink with a star").keywords("enchanted book abbreviation ultimate name"),
						feature("Long tooltips scroll with the mouse wheel", c -> c.tooltipScroll, (c, v) -> c.tooltipScroll = v).essential()
								.note("Only a tooltip taller than the screen").keywords("tooltip scroll long wheel"),
						feature("Item lock", c -> c.itemLock, (c, v) -> c.itemLock = v).essential().note("L over an item: it cannot be dropped"),
						link("Item Info & Prices", itemInfo).keywords("tooltip price bin bazaar npc"))
				.group("Rarity", "",
						feature("Rarity backgrounds", c -> c.rarityBackground, (c, v) -> c.rarityBackground = v).essential(),
						slider("Strength", 0.2, 1.0, 0.1, c -> c.rarityOpacity, (c, v) -> c.rarityOpacity = (float) v, PCT),
						sw("Tint common items", c -> c.rarityShowCommon, (c, v) -> c.rarityShowCommon = v),
						sw("Hotbar and off-hand", c -> c.rarityHotbar, (c, v) -> c.rarityHotbar = v),
						sw("Inventory, menus, cursor", c -> c.rarityMenus, (c, v) -> c.rarityMenus = v),
						sw("Tooltip border", c -> c.rarityTooltips, (c, v) -> c.rarityTooltips = v),
						sw("Dropped items, item frames", c -> c.rarityDropped, (c, v) -> c.rarityDropped = v).soft())
				.group("Items", "Every SkyBlock item with its recipe and its uses. /sg items finds one by name.",
						screen("Item List", p -> new dev.skyglass.inventory.ItemBrowserScreen(p, ""), () -> "Open").keywords("recipes search all items"))
				.group("In every menu", "",
						feature("Search a menu with Ctrl+F", c -> c.menuSearch, (c, v) -> c.menuSearch = v).essential().note("The other items dim"),
						feature("Mouse wheel turns the pages", c -> c.pageFlip, (c, v) -> c.pageFlip = v).essential().note("Presses Next Page / Previous Page"),
						feature("Drill fuel as a bar on the item", c -> c.fuelBar, (c, v) -> c.fuelBar = v).essential().note("In the hotbar too"),
						feature("Charges as a bar on the item", c -> c.chargeBar, (c, v) -> c.chargeBar = v).essential()
								.note("Charges: 3/5 - cyan, in the hotbar too").keywords("charges weapon bar hotbar chisel"),
						feature("Anvil: books that combine get a frame", c -> c.anvilHelper, (c, v) -> c.anvilHelper = v).essential()
								.note("Green: it combines. Red: same enchantment, another level").keywords("anvil books combine level mismatch"),
						feature("Your XP levels under a cost in levels", c -> c.xpCostLine, (c, v) -> c.xpCostLine = v).essential()
								.note("Anvil, enchanting table, Hex: green when you have enough").keywords("xp experience levels cost anvil enchant hex"),
						feature("The mouse stays between menus", c -> c.keepCursor, (c, v) -> c.keepCursor = v).essential()
								.note("When a menu closes and the next one opens at once").keywords("mouse cursor position reset center menu"),
						feature("Minion: next tier and what you have", c -> c.minionCard, (c, v) -> c.minionCard = v).essential(),
						feature("Shops: coins per Bit, Copper, Mote …", c -> c.shopValue, (c, v) -> c.shopValue = v).essential()
								.note("In the item's tooltip; NPC prices on Ironman").keywords("bits shop calculator copper motes north stars pelts essence coins per"),
						sw("Shops: card with the best offers", c -> c.shopValueCard, (c, v) -> c.shopValueCard = v).when(c -> c.shopValue).keywords("shop value card best"))
				.group("Accessories and pets", "Open each page of your Accessory Bag once - SkyGlass remembers them. Accessory Power was called Magical Power.",
						feature("Accessory Power beside the bag", c -> c.accessoryHelper, (c, v) -> c.accessoryHelper = v).essential()
								.note("Missing, upgrades, recombobulator - and a line in every accessory's tooltip").keywords("magical power mp accessory bag talisman ring artifact"),
						feature("Pet XP in tooltips", c -> c.petXpTooltip, (c, v) -> c.petXpTooltip = v).essential().note("Total XP, how far to the last level, candy used")
								.keywords("pet xp experience level candy"),
						feature("Pets menu: your active pet framed", c -> c.petActiveFrame, (c, v) -> c.petActiveFrame = v).essential().keywords("pets menu active pet frame despawn"))
				.group("Keys in menus", "The wiki key is F4 unless you change it under Keys.",
						feature("Shortcuts above the inventory", c -> c.quickNav, (c, v) -> c.quickNav = v).essential().note("Storage, wardrobe, pets, crafting … one click"),
						feature("Wiki key over an item", c -> c.wikiLookup, (c, v) -> c.wikiLookup = v).essential().note("Opens the item on the community wiki").keywords("wiki f4"),
						feature("Recipes: R over an item, U for its uses", c -> c.recipeView, (c, v) -> c.recipeView = v).essential().note("Beside the menu; click an ingredient to go on").keywords("recipe craft forge usage"))
				.group("Abilities", "",
						feature("Ability cooldowns on items", c -> c.abilityCooldowns, (c, v) -> c.abilityCooldowns = v).essential(),
						feature("Wand reach as a ring", c -> c.wandRadius, (c, v) -> c.wandRadius = v).essential()
								.note("Gyrokinetic Wand: 10 blocks where you look - Fire Veil: 5 around you").keywords("gyro gyrokinetic wand fire veil radius range ring"))
				.group("Menus with extras", "Each only shows in its menu.",
						feature("Calendar times in your clock time", c -> c.eventPanel, (c, v) -> c.eventPanel = v).essential(),
						feature("Search overlay (AH, Bazaar, Museum)", c -> c.signHelper, (c, v) -> c.signHelper = v).essential(),
						feature("Auction House & Bazaar menus", c -> c.marketOverlay, (c, v) -> c.marketOverlay = v),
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
						sw("Shortest way through the air (teleport)", c -> c.navFly, (c, v) -> c.navFly = v))
				.group("Waypoints", "",
						feature("[Go] on coordinates in chat", c -> c.chatCoords, (c, v) -> c.chatCoords = v).essential(),
						feature("Fairy souls", c -> c.fairySouls, (c, v) -> c.fairySouls = v).note("/sg souls - in the Rift: /sg enigma for the Enigma Souls")
								.keywords("fairy soul enigma rift souls guide"))
				.group("Teleport", "",
						feature("Etherwarp: outline of the block you would land on", c -> c.tpPreview, (c, v) -> c.tpPreview = v).essential()
								.note("Green when it works, red when there is no room").keywords("etherwarp ether transmission teleport preview block outline"),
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
				.group("Profit tracker", "Per island, and on it per activity: mining, farming, foraging, fishing, combat, slayer. Only what fits what you do counts; crafts are followed by their recipe.",
						feature("Profit tracker", c -> c.profitTracker, (c, v) -> c.profitTracker = v).keywords("profit tracker island skill grind coins per hour"),
						seg("Shows", new String[] {"Session", "All time"}, c -> c.trackerAllTime ? 1 : 0, (c, i) -> c.trackerAllTime = i == 1).when(c -> c.profitTracker),
						stepper("Items listed", 3, 15, 1, c -> c.profitItems, (c, v) -> c.profitItems = (int) v, NUM).when(c -> c.profitTracker))
				.group("Item pickup log", "",
						feature("Item pickup log", c -> c.pickupLog, (c, v) -> c.pickupLog = v).essential(),
						sw("Sack items in the log", c -> c.pickupLogSacks, (c, v) -> c.pickupLogSacks = v).when(c -> c.pickupLog),
						stepper("A line stays", 2, 20, 1, c -> c.pickupLogSeconds, (c, v) -> c.pickupLogSeconds = (int) v, unit(" s")).when(c -> c.pickupLog));

		// ---------------------------------------------------------------- pages of extra parts (1.59.38: a build of its own; none in the public one)
		List<Page> extra = new ArrayList<>();
		for (Object o : dev.skyglass.Addons.pages()) if (o instanceof Page p) extra.add(p);

		// ---------------------------------------------------------------- Keys
		Page keys = page("Keys", "Keys for SkyGlass and for commands.", Symbols.KEYBOARD, Ui.GRAY)
				.group("Commands", "Click a key, then press the new one. Esc removes it.",
						key("Dashboard", "@dashboard"),
						key("Item list", "@items"),
						key("Wiki page of an item (in menus)", "@wiki"),
						key("Recipe of an item (in menus)", "@recipe"),
						key("What an item is used in (in menus)", "@uses"),
						key("Missing ingredient from the sacks (in menus)", "@gfs").keywords("gfs sack getfromsacks ingredient forge recipe ironman"),
						key("Safari guide off / on", "@safariGuide").soft(),
						key("Hideonleaf / Hideonsun route off / on", "@hideouts"),
						key("Fullbright off / on", "@fullbright"),
						key("Talk to the pet (hold)", dev.skyglass.ai.PetVoice.KEY).keywords("agent pet voice talk microphone push to talk"),
						key("/warp torrhus (after the Safari)", "warp torrhus"),
						key("/loadout", "loadout"),
						key("/stats", "stats"),
						key("/eq", "eq"),
						key("/wardrobe", "wardrobe"))
				.group("Your keys", "A key that sends a command of your choice. Click its key to change it; Esc removes it.", ownKeyRows())
				.group("Shortcuts", "A short word for a long command: type /h and /hub is sent. What you type after it is kept.", shortcutRows());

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
						sw("Powder chest loot fan", c -> c.miningChestFan, (c, v) -> c.miningChestFan = v).when(c -> c.miningFx));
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
		// ---------------------------------------------------------------- Money Making Methods (MMM, 1.56.14)
		// Every method is one row that opens: its settings stay out of the way until you want them.
		Page mmm = page("Money Making Methods", "MMM: what you grind for coins. Every method opens with a click.", Symbols.DOLLAR, Ui.GREEN)
				.group("", "",
						sw("Goals, records and the running number", c -> c.mmmGoals, (c, v) -> c.mmmGoals = v).note("On every method's card: 250k, 500k, 1M … and your best hour")
								.keywords("mmm goals records money profit milestone"),
						fold("Ghosts", () -> ghostsOpen, () -> ghostsOpen = !ghostsOpen).note("The Mist in the Dwarven Mines")
								.keywords("mmm money making ghost ghosts mist sorrow plasma volta"),
						feature("Ghost card", c -> c.ghostCard, (c, v) -> c.ghostCard = v).note("Money, every drop, gemstones, your pace - instead of the profit card")
								.when(c -> ghosts()).keywords("ghost tracker card"),
						feature("Ghost area texture pack", c -> c.ghostAreaPack, (c, v) -> c.ghostAreaPack = v)
								.note("Automatically on in the Mist, automatically off everywhere else; includes the Ghost and Vacuum looks")
								.when(c -> ghosts()).keywords("ghost area pack vacuum texture mist automatically"),
						feature("Vacuum Gemstone Gauntlet", c -> c.ghostVacuumGauntlet, (c, v) -> c.ghostVacuumGauntlet = v)
								.note("Show the custom vacuum model for your Gemstone Gauntlet in the Mist")
								.when(c -> ghosts()).keywords("ghost vacuum gemstone gauntlet skin model texture"),
						menu("Ghosts look like", dev.skyglass.combat.GhostLook.NAMES, c -> dev.skyglass.combat.GhostLook.preset(), (c, i) -> c.ghostLook = i)
								.note("Drawn in full instead of invisible").when(c -> ghosts() && !c.ghostAreaPack)
								.keywords("ghost visible invisible texture look preset smoke black pink creeper aurora ember gold esp"),
						slider("Ghost size", 1.0, 1.6, 0.05, c -> c.ghostSize, (c, v) -> c.ghostSize = (float) v, v -> Math.round(v * 100) + "%")
								.when(c -> ghosts() && c.ghostLook != 0).keywords("ghost size bigger scale wide"),
						feature("Drops burst into coins", c -> c.ghostCoins, (c, v) -> c.ghostCoins = v).note("They fly into your money - the drop's colour glows at the edge")
								.when(c -> ghosts()).keywords("ghost coins money particles drop effect glow ring pulse"),
						feature("Drops as one chat line", c -> c.ghostChat, (c, v) -> c.ghostChat = v).note("Bold, in the drop's colour - the same drop counts up")
								.when(c -> ghosts()).keywords("ghost chat line rare drop compact colour bold"),
						feature("Outline through walls", c -> c.ghostEsp, (c, v) -> c.ghostEsp = v).soft().when(c -> ghosts()).keywords("ghost esp box outline"),
						feature("Line to the nearest ghost", c -> c.ghostTracer, (c, v) -> c.ghostTracer = v).soft().when(c -> ghosts()).keywords("ghost tracer line esp"),
						feature("Crosshair marks a ghost in reach", c -> c.ghostReach, (c, v) -> c.ghostReach = v).note("Green strokes: a click would hit")
								.when(c -> ghosts()).keywords("ghost reach crosshair hit range"),
						feature("Low health warning at 15%", c -> c.ghostLowHealth, (c, v) -> c.ghostLowHealth = v).note("A title while you are that low")
								.when(c -> ghosts()).keywords("low health hp warning ghost"));

		Page mining = area(page("Mining", "Commissions, the mines, the Crystal Hollows and the Glacite Tunnels.", Symbols.PICKAXE, Ui.MINT)
				.group("Commissions", "The guide leads you to the next block of your commission; where it led you, you stay until the area is mined out.",
						feature("Commission HUD", c -> c.mineCommHud, (c, v) -> c.mineCommHud = v).recommended(),
						feature("Commission guide", c -> c.commGuide, (c, v) -> {
							c.commGuide = v;
							net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
							if (c == GlassConfig.get() && mc != null && mc.player != null) dev.skyglass.mining.CommissionGuide.setOn(v); // not while the settings load
						}).note("Path and outline to the next block: tunnels, mines, Hollows").keywords("pathfinder mithril titanium gemstone collector lava springs royal mines"),
						feature("Outline its blocks", c -> c.commHighlight, (c, v) -> c.commHighlight = v).soft(),
						sw("Outline in the block's own colour", c -> c.commGlowBlockColor, (c, v) -> c.commGlowBlockColor = v).soft(),
						feature("Commission mobs glow", c -> c.commMobGlow, (c, v) -> c.commMobGlow = v).soft().recommended()
								.note("Goblins, Glacite Walkers, Treasure Hoarders … while it is open")
								.keywords("commission mob glow esp goblin slayer glacite ice walker treasure hoarder automaton yog sludge thyst star sentry team treasurite corleone"),
						feature("DONE title when a commission is complete", c -> c.miningTitles, (c, v) -> c.miningTitles = v).recommended(),
						feature("Pickaxe ability READY title", c -> c.pickaxeReadyTitle, (c, v) -> c.pickaxeReadyTitle = v).essential()
								.note("Big blue READY when it is back").keywords("pickaxe ability ready mining speed boost pickobulus cooldown"),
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
						feature("HotM and HotF perk costs in the tooltip", c -> c.hotmCalc, (c, v) -> c.hotmCalc = v).recommended()
								.note("Next 10 levels, to max, spent; a green level: your powder or whispers pay the next")
								.keywords("hotm heart of the mountain powder token perk cost max calculator hotf heart of the forest whispers afford green"),
						link("Ore & gemstone ESP", oreEsp).soft().note("Through walls, a switch per kind").keywords("esp ore gemstone xray vein glass"))
				.group("Dwarven Mines", "",
						feature("Fetchur: what he wants, in plain words", c -> c.fetchurHelper, (c, v) -> c.fetchurHelper = v).recommended()
								.note("A title with the item and how many you have").keywords("fetchur riddle daily"),
						feature("Puzzler: the block to mine, boxed", c -> c.puzzlerSolver, (c, v) -> c.puzzlerSolver = v).recommended()
								.keywords("puzzler arrows solver mithril powder"),
						feature("Golden / Diamond Goblins glow", c -> c.goblinGlow, (c, v) -> c.goblinGlow = v).soft())
				.group("Crystal Hollows", "",
						feature("Map", c -> c.hollowsMap, (c, v) -> c.hollowsMap = v).recommended().note("Areas, structures, you"),
						feature("Structures: dot with name", c -> c.hollowsStructEsp, (c, v) -> c.hollowsStructEsp = v).soft().recommended(),
						feature("Powder chests: glow, seconds, lock", c -> c.powderChests, (c, v) -> c.powderChests = v).soft().recommended()
								.note("They glow through walls; a point shows where to aim").keywords("powder chest treasure lockpick glow esp timer"),
						sw("Line to the chest with the least time", c -> c.powderChestLine, (c, v) -> c.powderChestLine = v).soft().when(c -> c.powderChests)
								.note("Matches the chest countdown colour").keywords("powder chest line tracer route gradient"),
						sw("How many wait, over the crosshair", c -> c.powderChestCount, (c, v) -> c.powderChestCount = v).soft().when(c -> c.powderChests)
								.keywords("powder chest count number crosshair"),
						sw("Title at 25 s left, then 30 s quiet", c -> c.powderChestAlert, (c, v) -> c.powderChestAlert = v).soft().when(c -> c.powderChests)
								.note("With a soft chime: time to open them all").keywords("powder chest alert title sound despawn"),
						feature("Powder card: powder per hour and chest drops", c -> c.powderCard, (c, v) -> c.powderCard = v).recommended()
								.note("Only what the chests gave, most valuable first").keywords("powder card tracker gemstone powder per hour drops chest profit"),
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
								.note("-45 · 2:10 on the board; a title at your cold").keywords("cold freeze glacite tunnels warm"),
						stepper("Warn at", 20, 95, 5, c -> c.coldWarnAt, (c, v) -> c.coldWarnAt = (int) v, v -> "-" + Math.round(v)).when(c -> c.coldMeter)
								.note("The title says to use an Ascension Rope").keywords("cold warning threshold ascension rope"),
						feature("Entrance outline in the tunnels", c -> c.shaftPortal, (c, v) -> c.shaftPortal = v).soft().recommended(),
						feature("Fossil solver", c -> c.fossilSolver, (c, v) -> c.fossilSolver = v).recommended()
								.note("In the Fossil Excavator: the one best tile framed green").keywords("fossil excavator solver chisel suspicious scrap tusk webbed clubbed spine footprint ugly"),
						sw("Card with the possible fossils", c -> c.fossilCard, (c, v) -> c.fossilCard = v).when(c -> c.fossilSolver).keywords("fossil card chance"))
				.group("Glacite Mineshaft", "",
						feature("Title: which mineshaft it is", c -> c.shaftTitle, (c, v) -> c.shaftTitle = v).recommended()
								.note("Right when you enter: JADE 1, RUBY CRYSTAL, VANGUARD").keywords("mineshaft type variant crystal vanguard littlefoot title which"),
						feature("Mobs (pink glow)", c -> c.mineEspMobs, (c, v) -> c.mineEspMobs = v).soft().recommended(),
						feature("Fossils", c -> c.mineEspFossils, (c, v) -> c.mineEspFossils = v).soft().recommended(),
						feature("Frozen corpses", c -> c.mineEspCorpses, (c, v) -> c.mineEspCorpses = v).soft().recommended(),
						sw("Over each corpse: the key it needs, and yours", c -> c.corpseKeys, (c, v) -> c.corpseKeys = v).soft().when(c -> c.mineEspCorpses)
								.keywords("corpse key umber tungsten skeleton vanguard lapis"),
						feature("Entrance (green)", c -> c.mineEspEntrance, (c, v) -> c.mineEspEntrance = v).soft().recommended(),
						feature("Corpse profit", c -> c.corpseProfit, (c, v) -> c.corpseProfit = v).note("Loot minus the key"))
				.group("Deep Caverns", "",
						feature("Deep Caverns: the Lift Operator of your layer", c -> c.deepLift, (c, v) -> c.deepLift = v).recommended()
								.note("/sg lift shows the way").keywords("deep caverns lift operator layer gunpowder lapis slimehill diamond obsidian"))
				.group("More", "",
						link("Effects & Moments", miningFx).when(c -> c.moments),
						feature("FORGE READY title", c -> c.forgeReadyTitle, (c, v) -> c.forgeReadyTitle = v).recommended()
								.note("With the item, once - on every island").keywords("forge ready title claim slot done"),
						screen("Forge Planner", p -> {
							GlassConfig.save();
							return new dev.skyglass.planner.DashboardScreen(p);
						}, () -> "Open")), "Mining", "Everything for mining. It only shows in the mines, the Crystal Hollows, the Glacite Tunnels and the Mist.");

		// ---------------------------------------------------------------- Combat & Slayer
		Page combat = area(page("Combat & Slayer", "Bosses, mobs and damage.", Symbols.SWORD, Ui.RED)
				.group("Slayer", "",
						feature("Titles: boss, slain + time, failed", c -> c.slayerAlerts, (c, v) -> c.slayerAlerts = v).recommended(),
						feature("Park: every miniboss until you hit it once", c -> c.miniTag, (c, v) -> c.miniTag = v).recommended()
								.note("A title, a glow through walls; first hit bright note, second low").keywords("miniboss mini boss park howling cave wolf sven tag hit loot"),
						feature("Sven: title before the pups come", c -> c.svenPups, (c, v) -> c.svenPups = v).recommended()
								.note("At a little over half health").keywords("sven wolf slayer pups packmaster"),
						feature("BOSS SOON when the quest is 90% full", c -> c.slayerSoon, (c, v) -> c.slayerSoon = v).recommended(),
						feature("Boss card: health, hits, time left", c -> c.slayerBossCard, (c, v) -> c.slayerBossCard = v).recommended(),
						feature("Slayer session card", c -> c.slayerSessionCard, (c, v) -> c.slayerSessionCard = v).note("Quest, bosses, level, RNG"),
						feature("Goal in the card: recipe steps, big show on the drop", c -> c.slayerGoalRows, (c, v) -> c.slayerGoalRows = v).recommended()
								.when(c -> c.slayerSessionCard).note("/sg goal <item> sets it, /sg goal off removes it").keywords("goal ironman recipe overflux capacitor golden tooth wolf sack"),
						feature("Drops as moments", c -> c.luckDrops, (c, v) -> c.luckDrops = v).recommended().when(c -> c.moments))
				.group("Goals", "What you slay for. The card shows the steps, the bosses it takes and what the quests cost.",
						goalMenu("Zombie", dev.skyglass.combat.SlayerHelper.Kind.REVENANT), goalMenu("Spider", dev.skyglass.combat.SlayerHelper.Kind.TARANTULA),
						goalMenu("Wolf", dev.skyglass.combat.SlayerHelper.Kind.SVEN), goalMenu("Enderman", dev.skyglass.combat.SlayerHelper.Kind.VOID),
						goalMenu("Blaze", dev.skyglass.combat.SlayerHelper.Kind.INFERNO), goalMenu("Vampire", dev.skyglass.combat.SlayerHelper.Kind.VAMPIRE))
				.group("Your boss", "",
						feature("Line to your boss", c -> c.slayerTracer, (c, v) -> c.slayerTracer = v).soft(),
						feature("Hide other players' bosses", c -> c.slayerHideOthers, (c, v) -> c.slayerHideOthers = v).recommended(),
						feature("Boss mechanics", c -> c.slayerMechanics, (c, v) -> c.slayerMechanics = v).recommended().note("Chips, titles, pillar, egg sacs, heads"),
						feature("Boss and miniboss glow", c -> c.slayerGlow, (c, v) -> c.slayerGlow = v).soft().recommended(),
						feature("Boss ESP: box and health through walls", c -> c.slayerBossEsp, (c, v) -> c.slayerBossEsp = v).soft(),
						feature("Voidgloom beacon: box, line and timer", c -> c.slayerBeacon, (c, v) -> c.slayerBeacon = v).recommended())
				.group("Combat", "",
						screen("Custom Mob ESP", p -> new dev.skyglass.combat.MobEspScreen(p), () -> {
							int n = dev.skyglass.combat.MobEsp.entries().size();
							return n == 0 ? "None" : n + (n == 1 ? " mob" : " mobs");
						}).soft().keywords("glow outline"),
						feature("Power orb card", c -> c.deployableHud, (c, v) -> c.deployableHud = v).recommended(),
						feature("Whip as a beam", c -> c.whipBeam, (c, v) -> c.whipBeam = v).note("Soul Whip, Flaming Flay: a line instead of particles")
								.keywords("whip flay soul flaming beam line particles"),
						swatches("Beam colour", WHIP_COLORS, c -> c.whipColor, (c, v) -> c.whipColor = v).when(c -> c.whipBeam).keywords("whip beam color"),
						sw("Mobs it hits flash", c -> c.whipHitFlash, (c, v) -> c.whipHitFlash = v).when(c -> c.whipBeam).keywords("whip hit flash damage"))
				.group("Damage numbers", "",
						feature("Own damage numbers", c -> c.damageNumbers, (c, v) -> c.damageNumbers = v).note("Bold, crits glow"),
						sw("Short damage numbers (1.23M)", c -> c.damageShort, (c, v) -> c.damageShort = v),
						feature("Hide damage numbers", c -> c.hideDamageSplash, (c, v) -> c.hideDamageSplash = v)),
				"Slayer", "Slayer bosses and fights. The cards show while your quest runs.");

		// ---------------------------------------------------------------- Fishing
		Page fishing = area(page("Fishing", "Bites, sea creatures and fishing sessions.", Symbols.FISH, Ui.TEAL)
				.group("Alerts", "",
						feature("Bite alert, timer, rare creatures", c -> c.fishingAlerts, (c, v) -> c.fishingAlerts = v).recommended(),
						feature("Big entrance for mythic catches", c -> c.fishingCinematic, (c, v) -> c.fishingCinematic = v).recommended()
								.note("Lord Jawbus, Thunder and the other mythic ones").when(c -> c.fishingAlerts)
								.keywords("jawbus thunder mythic rare catch animation cinematic entrance title"),
						feature("Catches as moments", c -> c.fishingMoments, (c, v) -> c.fishingMoments = v).recommended().when(c -> c.moments),
						feature("Good / great / outstanding catches", c -> c.fishingTreasureTitles, (c, v) -> c.fishingTreasureTitles = v),
						feature("Rare catch: tell your party where", c -> c.partyCatchShare, (c, v) -> c.partyCatchShare = v).recommended()
								.note("One short party line with your coordinates - Feesh and SkyHanni understand it. A Yeti adds \"Lootshare!\"")
								.when(c -> c.fishingAlerts)
								.keywords("party share chat coordinates waypoint yeti jerry reindrake jawbus rare catch feesh"),
						feature("Party's rare catches: title and way", c -> c.partyCatchShow, (c, v) -> c.partyCatchShow = v).recommended()
								.note("Their title with their name, and the path to them when nothing else is shown")
								.keywords("party rare catch title waypoint path coordinates feesh skyhanni"),
						feature("Kill alert: cap reached or 5 minutes", c -> c.fishingCapAlert, (c, v) -> c.fishingCapAlert = v).recommended(),
						stepper("Sea creature cap", 5, 60, 1, c -> c.fishingCap, (c, v) -> c.fishingCap = (int) v, NUM).when(c -> c.fishingCapAlert),
						feature("Running out of air", c -> c.fishingAirAlert, (c, v) -> c.fishingAirAlert = v)
								.note("Also when you dive without a rod").keywords("air breath bubbles dive diving underwater drown galatea sea lumies"),
						feature("Hotspot near you / gone", c -> c.fishingHotspots, (c, v) -> c.fishingHotspots = v))
				.group("Bite", "",
						feature("Bell sound on a bite", c -> c.fishingBiteSound, (c, v) -> c.fishingBiteSound = v).recommended(),
						feature("Ring around the crosshair", c -> c.fishingBiteRing, (c, v) -> c.fishingBiteRing = v),
						feature("Bobber timer", c -> c.fishingBobberTimer, (c, v) -> c.fishingBobberTimer = v).recommended()
								.note("Seconds in water or lava beside it; green from 20 s in lava (Slugfish)")
								.keywords("bobber timer seconds hook water lava slugfish trophy wait"),
						sw("Hide the timer over the bobber", c -> c.fishingHideTag, (c, v) -> c.fishingHideTag = v),
						sw("Smooth bobber", c -> c.fishingSmoothBobber, (c, v) -> c.fishingSmoothBobber = v)
								.note("It flies by itself, no stops or hanging").keywords("bobber hook stuck stops hangs cast throw smooth"))
				.group("Sea creatures", "",
						feature("Sea creature card", c -> c.fishingTracker, (c, v) -> c.fishingTracker = v),
						seg("Card shows", new String[] {"Session", "All time"}, c -> c.fishingTrackerTotal ? 1 : 0, (c, i) -> c.fishingTrackerTotal = i == 1).when(c -> c.fishingTracker),
						stepper("Creatures listed", 3, 15, 1, c -> c.fishingTrackerRows, (c, v) -> c.fishingTrackerRows = (int) v, NUM).when(c -> c.fishingTracker),
						feature("Rare creatures nearby: health and glow", c -> c.fishingNearby, (c, v) -> c.fishingNearby = v).soft().recommended(),
						feature("Rare creature slain: stamp with the time", c -> c.fishingKillTime, (c, v) -> c.fishingKillTime = v).recommended()
								.note("Last kill on the scoreboard; the stamp only with Moments").keywords("kill time fight slain jawbus thunder"))
				.group("Scoreboard", "In the scoreboard's Fishing part while you fish, each row only while it has a value. Golden fish, totem, cap, health and kill time come from their own switches.",
						feature("Rows while you fish", c -> c.fishingBoardRows, (c, v) -> c.fishingBoardRows = v).recommended()
								.note("Nearby 7/10 · 4:12, Lord Jawbus 45%, Totem, Festival, Spirit Mask")
								.keywords("scoreboard board rows sidebar golden fish totem nearby cap despawn clock jawbus thunder health last kill festival marina sharks spirit mask cooldown"))
				.group("Rings", "",
						feature("Lootshare ring around rare creatures", c -> c.fishingLootshareRing, (c, v) -> c.fishingLootshareRing = v).recommended(),
						feature("Totem of Corruption: time left", c -> c.fishingTotem, (c, v) -> c.fishingTotem = v).recommended()
								.note("On the scoreboard; a title when it has run out").keywords("totem corruption time left remaining"),
						feature("Totem: title 30 s before it ends", c -> c.fishingTotemWarn, (c, v) -> c.fishingTotemWarn = v).recommended().when(c -> c.fishingTotem)
								.note("Place a new one").keywords("totem corruption warning runs out place new title"),
						feature("Totem of Corruption range", c -> c.fishingTotemRing, (c, v) -> c.fishingTotemRing = v))
				.group("Hide", "",
						feature("Other players' chum buckets", c -> c.fishingHideChum, (c, v) -> c.fishingHideChum = v),
						feature("Players close to your bobber", c -> c.fishingHidePlayersNearBobber, (c, v) -> c.fishingHidePlayersNearBobber = v),
						feature("Other players' hooks", c -> c.fishingHideHooks, (c, v) -> c.fishingHideHooks = v).recommended())
				.group("Chat and session", "",
						feature("Compact catch lines in chat", c -> c.fishingCompactChat, (c, v) -> c.fishingCompactChat = v).recommended()
								.note("Hover: Hypixel's line, what a trophy fish needs").keywords("chat catch line compact trophy condition requirement needs hover slugfish"),
						feature("Since the last one of each", c -> c.fishingSinceEach, (c, v) -> c.fishingSinceEach = v).recommended()
								.note("LORD JAWBUS · after 312, Radioactive Vial · after 23 Jawbus")
								.keywords("since last jawbus thunder rare catch drop radioactive vial after count"),
						feature("Session recap when you stop fishing", c -> c.fishingRecap, (c, v) -> c.fishingRecap = v)),
				"Fishing", "Everything for fishing. It shows while your rod is out. Keep two Hypixel settings on: Fishing Status Holograms (bite timer, !!!) and Sea Creature Chat (catch lines).");

		// ---------------------------------------------------------------- Farming
		Page farming = area(page("Farming", "The Garden: pests, plots and visitors.", Symbols.LEAF, Ui.YELLOW)
				.group("", "",
						feature("Farming card", c -> c.farmingHud, (c, v) -> c.farmingHud = v).recommended().note("Blocks per second, crops per hour, yaw / pitch"),
						sw("Coins per hour on the card", c -> c.farmingCoins, (c, v) -> c.farmingCoins = v).note("What your crops are worth - on Ironman at the NPC")
								.when(c -> c.farmingHud).keywords("coins per hour profit npc crops farming money"),
						key("Mouse lock off / on", "@mouseLock").note("The camera stays while you farm; lets go after a minute without farming")
								.keywords("mouse lock camera angle yaw pitch sensitivity farming"))
				.group("Pests", "",
						feature("Pest ESP and infested plots", c -> c.gardenPests, (c, v) -> c.gardenPests = v).soft().recommended(),
						key("Teleport to an infested plot", "@pestPlot").note("One /plottp per press").keywords("pest plot teleport plottp key warp infested"),
						feature("Pests by kind on the profit card", c -> c.pestProfit, (c, v) -> c.pestProfit = v).recommended()
								.note("How many of each, what their drops were worth").keywords("pest profit kind slug rat drops tracker"),
						feature("Plot borders", c -> c.gardenPlotBorders, (c, v) -> c.gardenPlotBorders = v),
						stepper("Build limit", 59, 200, 1, c -> c.gardenBuildTop <= 0 ? 59 : c.gardenBuildTop, (c, v) -> c.gardenBuildTop = v <= 59 ? 0 : (int) v,
								v -> v <= 59 ? "Auto" : "y " + Math.round(v)).when(c -> c.gardenPlotBorders))
				.group("Visitors", "",
						feature("Arrival title, offer cost card", c -> c.visitorHelper, (c, v) -> c.visitorHelper = v).recommended(),
						feature("Your stock on Accept Offer", c -> c.visitorStock, (c, v) -> c.visitorStock = v).recommended()
								.note("Tooltip: have / need, stacks, craftable - sacks, storage, inventory").keywords("visitor stock have need items required sacks ironman craftable stacks"),
						feature("Rare reward: gold frame, Refuse locked", c -> c.visitorRareGuard, (c, v) -> c.visitorRareGuard = v).recommended()
								.note("Hold Ctrl to refuse anyway").keywords("visitor rare reward refuse lock bouquet bandana dedication overgrown grass"))
				.group("Greenhouse", "",
						screen("Mutation planner", dev.skyglass.garden.Greenhouse::screen, () -> "Open")
								.keywords("greenhouse mutation bed layout scan plants crops"))
				.group("Composter", "",
						feature("Card: what to feed it (organic matter, fuel)", c -> c.composterCard, (c, v) -> c.composterCard = v)
								.note("The cheapest per 1,000 - on Ironman what you hold").keywords("composter organic matter fuel compost cheapest"))
				.group("Chat", "Hide lines on the Garden.",
						sw("Visitors' talk", c -> c.chatHideVisitorTalk, (c, v) -> c.chatHideVisitorTalk = v).note("Not Beth, Maeve and Spaceman")
								.keywords("chat hide visitor npc talk dialogue garden"),
						sw("\"No pests\" line of the vacuum", c -> c.chatHideNoPests, (c, v) -> c.chatHideNoPests = v).keywords("chat hide pests vacuum not any")),
				"Farming", "Everything for the Garden. It only shows there.");

		// ---------------------------------------------------------------- Mushroom Desert (1.59.39)
		Page desert = area(page("Mushroom Desert", "Glowing mushrooms and Trevor's hunt.", Symbols.MUSHROOM, Ui.ORANGE)
				.group("Glowing Mushroom Cave", "Only the mushrooms with particles give Glowing Mushrooms. A soft cheat, openly marked.",
						feature("Glowing mushrooms (ESP)", c -> c.glowingMushrooms, (c, v) -> c.glowingMushrooms = v).soft().recommended()
								.note("Outlined through walls, gone the moment you pick them").keywords("glowing mushroom cave highlight esp moby chum shears red brown"))
				.group("Trevor the Trapper", "Trevor names the area. SkyGlass leads there, finds the animal and leads you back for the next one.",
						feature("Way to your animal and back to Trevor", c -> c.peltGuide, (c, v) -> c.peltGuide = v).recommended()
								.note("/sg goto stop ends it for this hunt").keywords("trevor trapper pelt pelts animal hunt path pathfinder way route oasis gorge settlement"),
						feature("Your animal glows (ESP)", c -> c.peltEsp, (c, v) -> c.peltEsp = v).soft().recommended()
								.note("Through walls, in its rarity's colour").keywords("trevor trapper pelt animal esp glow trackable untrackable undetected endangered elusive")),
				"Mushroom Desert", "Everything for the Mushroom Desert. It only shows there.");

		// ---------------------------------------------------------------- Foraging & Hunting
		Page huntMobsPage = page("Hunting ESP: which mobs", "Galatea and Torrhus Canyon: only the mobs switched on here glow. A mob joins the list when you meet it; the Critter Safari always shows every critter.", Symbols.EYE, Ui.GREEN)
				.group("", "Switch \"met for the first time\" off and only the mobs you switch on below glow.", huntMobControls())
				.group("Mobs met so far", "", huntMobList());
		Page foraging = area(page("Foraging & Hunting", "Trees, shards and the hunt.", Symbols.TREE, Ui.GREEN)
				.group("Trees", "Cutting trees on Galatea and in the Park.",
						feature("Foraging card", c -> c.foragingHud, (c, v) -> c.foragingHud = v).recommended()
								.note("Tree, sweep, toughness, gifts, logs / h, whispers / h, lottery, weather, hives, traps")
								.keywords("foraging card tree sweep logs per hour fig mangrove rate whispers"),
						feature("Plain tree breaking: no turning logs", c -> c.plainTrees, (c, v) -> c.plainTrees = v).recommended()
								.note("Hypixel's log animation is left out").keywords("fig log turn rotate spin animation tree break"),
						feature("Trees being cut: progress through walls", c -> c.foragingTrees, (c, v) -> c.foragingTrees = v).soft().recommended()
								.note("Fresh ones green - a big share of the gift").keywords("tree progress percent esp share gift"),
						feature("Helix trees: the blocks to cut now", c -> c.helixOrder, (c, v) -> c.helixOrder = v).recommended()
								.note("Beige first, then red - the wrong order halves the logs").keywords("helix order stripped birch mangrove"),
						feature("A mob that fell from a tree glows", c -> c.fallenGlow, (c, v) -> c.fallenGlow = v).soft().recommended()
								.keywords("phantom fell tree mob glow esp"),
						sw("Mute the phantoms", c -> c.mutePhantoms, (c, v) -> c.mutePhantoms = v)
								.note("On the foraging islands and in the Safari").keywords("phantom sound mute silent quiet safari galatea"))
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
								.note("And the bracket of a Starlyn contest").when(c -> c.moments),
						feature("Contest result in one chat line", c -> c.contestOneLine, (c, v) -> c.contestOneLine = v).recommended()
								.note("Bracket, points, where to claim - hover it for every line").keywords("starlyn contest agatha miria result bracket points personal best chat compact"))
				.group("Galatea", "Moonglade's weather, honeyhives, beacons and what grows there.",
						feature("Moonfall and Thunderstorm times", c -> c.weatherTimer, (c, v) -> c.weatherTimer = v).recommended()
								.note("On the card before it starts, a title when it does").keywords("weather moonfall thunderstorm fortune moonglade"),
						feature("Honeyhives: an hour after looting, through walls", c -> c.hiveTimers, (c, v) -> c.hiveTimers = v).recommended()
								.note("Every hive of Torrhus, a title when one is ready, /sg hives shows the way").keywords("honeyhive timer refill cooldown route"),
						feature("Protected trees: label and a title when you hit one", c -> c.protectedTrees, (c, v) -> c.protectedTrees = v).recommended()
								.note("Cutting one costs 1,000 coins - coat it with honeycomb instead").keywords("tree protection order protected fine honeycomb"),
						feature("Highlight full honeyhives, lushlilacs, sea lumies, veilshrooms", c -> c.foragingHighlight, (c, v) -> c.foragingHighlight = v).soft()
								.keywords("lushlilac sea lumies veilshroom honeyhive esp"),
						feature("Ruby Veilshroom: when it grows back", c -> c.veilshroomTimer, (c, v) -> c.veilshroomTimer = v).recommended()
								.keywords("veilshroom respawn timer"),
						feature("Beacon out of stacks: a title", c -> c.beaconAlert, (c, v) -> c.beaconAlert = v).recommended()
								.keywords("moonglade beacon stacks tune"))
				.group("Hunting", "Torrhus Canyon, Moonglade and the Safari.",
						feature("Lasso progress under the crosshair", c -> c.lassoHud, (c, v) -> c.lassoHud = v).recommended().note("REEL big at the top too"),
						sw("Hide Hypixel's own lasso bar over the mob", c -> c.lassoHideTag, (c, v) -> c.lassoHideTag = v).when(c -> c.lassoHud)
								.note("So it is not there twice").keywords("lasso bar tag double hide reel"),
						feature("Mob ESP: every critter", c -> c.huntingEsp, (c, v) -> c.huntingEsp = v).soft().recommended()
								.note("Torrhus, Moonglade, the Safari - colour by kind or rarity").keywords("critter safari esp glow hideonleaf blue jay birries"),
						sw("Thick box around every critter", c -> c.critterBoxes, (c, v) -> c.critterBoxes = v).soft().when(c -> c.huntingEsp && c.espBoxes),
						link("Which mobs glow", huntMobsPage).soft().when(c -> c.huntingEsp).note("Galatea and Torrhus: a switch per mob you met").keywords("esp mobs choose galatea torrhus"),
						feature("Huntrap full: a title", c -> c.huntrapAlert, (c, v) -> c.huntrapAlert = v).recommended()
								.keywords("huntrap trap hunting full"),
						feature("Empty Huntrap: no click in the toolkit", c -> c.huntrapGuard, (c, v) -> c.huntrapGuard = v).recommended()
								.note("Red frame; hold Ctrl to click it anyway").keywords("huntrap trap misclick guard lock protect toolkit empty click"),
						feature("Floor drops through walls", c -> c.huntFloorDrops, (c, v) -> c.huntFloorDrops = v).soft().recommended()
								.note("Galatea and Torrhus: a box and a beam, like in the Safari").keywords("floor drop shard ground esp box beam moonglade galatea torrhus"),
						button("Hideonleaf / Hideonsun route off / on", dev.skyglass.foraging.ForagingSpots::togglePop)
								.note("From spot to spot, the nearest next - also /sg hideonleaf or a key (Keys)").keywords("hideonleaf hideonsun route spots shulker"),
						stepper("ESP line width", 2, 12, 1, c -> c.espLineWidth, (c, v) -> c.espLineWidth = (int) v, NUM).soft().keywords("esp thick thicker line"))
				.group("Shards", "",
						feature("Each shard pops up with its value", c -> c.shardMoments, (c, v) -> c.shardMoments = v).recommended().when(c -> c.moments),
						feature("Short shard lines in chat", c -> c.huntingCompactChat, (c, v) -> c.huntingCompactChat = v).recommended()
								.note("Capture, charm, loot share; repeats count up. Hover: Hypixel's line").keywords("shard capture charm loot share chat compact short spam hunting repeat fold"),
						feature("Shards card", c -> c.shardCard, (c, v) -> c.shardCard = v).note("What came, per hour, worth"),
						feature("Hunting Box: card with what your shards are worth", c -> c.huntingBox, (c, v) -> c.huntingBox = v)
								.note("And what the next level costs").keywords("hunting box shards value attribute level syphon"))
				.group("Critter Safari", "You play, SkyGlass keeps count and shows the way. Keys for the guide and /warp torrhus: Keys.",
						feature("Safari card", c -> c.safariHud, (c, v) -> c.safariHud = v).recommended()
								.note("Capsules, time, caught per biome, what the big ones need").keywords("safari card hud capsules time biome wumpa doomspiral gemzie"),
						feature("Safari places through walls", c -> c.safariMarkers, (c, v) -> c.safariMarkers = v).soft().recommended()
								.note("Full beehives, floor drops, bells, campfires, Birdfeeder").keywords("safari beehive bee nest honeybug floor drop gem incense bell campfire birdfeeder esp"),
						feature("Safari guide: path to the next critter", c -> c.safariGuide, (c, v) -> c.safariGuide = v).soft().recommended()
								.note("One you have not caught yet, your biome first").keywords("safari guide route path next critter"),
						feature("Critter Capsule flight and target", c -> c.huntingTrajectory, (c, v) -> c.huntingTrajectory = v).soft()
								.note("Green when the capsule will hit").keywords("critter capsule throw arc line trajectory"),
						sw("Aim point for critters that walk", c -> c.capsuleLead, (c, v) -> c.capsuleLead = v).soft().when(c -> c.huntingTrajectory)
								.keywords("aim lead point catch chance rarity"),
						stepper("Line width", 2, 12, 1, c -> c.capsuleLineWidth, (c, v) -> c.capsuleLineWidth = (int) v, NUM).soft().when(c -> c.huntingTrajectory),
						stepper("Capsule speed", 50, 400, 5, c -> c.capsuleSpeed, (c, v) -> c.capsuleSpeed = (int) v, v -> String.format(Locale.ROOT, "%.2f", v / 100.0)).soft().when(c -> c.huntingTrajectory),
						stepper("Capsule gravity", 0, 120, 2, c -> c.capsuleGravity, (c, v) -> c.capsuleGravity = (int) v, v -> String.format(Locale.ROOT, "%.3f", v / 1000.0)).soft().when(c -> c.huntingTrajectory)),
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
						feature("Secret ESP: chests, levers, essence, key", c -> c.dungeonSecretEsp, (c, v) -> c.dungeonSecretEsp = v).soft().recommended(),
						feature("Bat ESP", c -> c.dungeonBatEsp, (c, v) -> c.dungeonBatEsp = v).soft(),
						feature("Starred mobs and minibosses", c -> c.dungeonStarredEsp, (c, v) -> c.dungeonStarredEsp = v).soft().recommended(),
						feature("Wither and Blood key", c -> c.dungeonKeyEsp, (c, v) -> c.dungeonKeyEsp = v).soft().recommended())
				.group("Chests", "",
						feature("Reward chest value, cost and profit", c -> c.rewardChestProfit, (c, v) -> c.rewardChestProfit = v).recommended()),
				"Dungeons", "Everything for the Catacombs. It only shows in a run.");
		Page end = area(page("The End", "Zealots, specials and dragons.", Symbols.EYE, Ui.PURPLE)
				.group("Zealots", "",
						feature("Rainbow glow around zealots", c -> c.zealotGlow, (c, v) -> c.zealotGlow = v).soft(),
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
			Opt o = sw(name, c -> dev.skyglass.events.EventReminders.on(c, name), (c, v) -> c.eventRemind.put(name, v));
			if (e == dev.skyglass.events.SbEvents.FISHING_FESTIVAL) o.note("While Marina's perk runs (mayor or minister)").keywords("fishing festival marina sharks");
			each.add(o);
		}
		reminders.group("Events", "Jacob's contest and the Dark Auction come every hour, so they start off.", each.toArray(new Opt[0]));
		Page events = area(page("Events", "Diana, Hoppity, the Chocolate Factory and more.", Symbols.STAR, Ui.ORANGE)
				.group("Reminders", "",
						feature("Remind me a minute before events", c -> c.eventReminders, (c, v) -> c.eventReminders = v).recommended(),
						link("Which Events", reminders).when(c -> c.eventReminders))
				.group("Diana", "",
						feature("Diana card and rare mob titles", c -> c.diana, (c, v) -> c.diana = v).recommended().note("Profit, burrows, mobs, loot, the Sphinx's answer - in the Hub, while you dig")
								.keywords("diana mythological ritual burrow inquisitor sphinx manticore king minos chimera tracker loot sbo"),
						feature("Rare mobs: health, loot share ring, titles", c -> c.dianaMobs, (c, v) -> c.dianaMobs = v).recommended().when(c -> c.diana)
								.note("Inquisitor, Sphinx, King Minos, Manticore - green inside the 30 blocks of loot share").keywords("diana inquisitor sphinx king minos manticore lootshare ring health"),
						feature("Shuriken status above the crosshair", c -> c.dianaShurikenHud, (c, v) -> c.dianaShurikenHud = v).recommended().when(c -> c.diana)
								.note("Shows whether the nearest visible rare Diana mob is tagged").keywords("diana shuriken magic find rare mob crosshair"),
						feature("Rare mobs through walls, with a line", c -> c.dianaMobEsp, (c, v) -> c.dianaMobEsp = v).soft().recommended().when(c -> c.diana && c.dianaMobs)
								.keywords("diana inquisitor esp glow line walls"),
						key("Diana: warp to the burrow or the shared mob", "@dianaWarp"),
						key("Diana: tell the party where my rare mob is", "@dianaShare"),
						key("Diana: tell the party the rare mob's health", "@dianaHp"),
						stepper("Diana: show warp hint when it saves", 20, 150, 10, c -> c.dianaWarpMin, (c, v) -> c.dianaWarpMin = (int) v, unit(" blocks")).when(c -> c.diana),
						sw("Diana warp: Hub", c -> c.dianaWarpHub, (c, v) -> c.dianaWarpHub = v).when(c -> c.diana),
						sw("Diana warp: Castle", c -> c.dianaWarpCastle, (c, v) -> c.dianaWarpCastle = v).when(c -> c.diana),
						sw("Diana warp: Crypt", c -> c.dianaWarpCrypt, (c, v) -> c.dianaWarpCrypt = v).when(c -> c.diana),
						sw("Diana warp: Dark Auction", c -> c.dianaWarpDa, (c, v) -> c.dianaWarpDa = v).when(c -> c.diana),
						sw("Diana warp: Museum", c -> c.dianaWarpMuseum, (c, v) -> c.dianaWarpMuseum = v).when(c -> c.diana),
						sw("Diana warp: Wizard", c -> c.dianaWarpWizard, (c, v) -> c.dianaWarpWizard = v).when(c -> c.diana),
						sw("Diana warp: Stonks", c -> c.dianaWarpStonks, (c, v) -> c.dianaWarpStonks = v).when(c -> c.diana),
						sw("Diana warp: Taylor", c -> c.dianaWarpTaylor, (c, v) -> c.dianaWarpTaylor = v).when(c -> c.diana),
						menu("Diana: tone of a big drop", new String[] {"Level up", "Chime", "Bell", "Fanfare", "None"}, c -> c.dianaDropSound, (c, i) -> c.dianaDropSound = i)
								.when(c -> c.diana).keywords("diana sound tone chimera drop"),
						feature("Curved way to the next burrow", c -> c.dianaRainbow, (c, v) -> c.dianaRainbow = v).recommended().when(c -> c.diana && c.dianaGuess)
								.note("An arc in the burrow's colour that glides with you - off: a straight line").keywords("diana line arc way path burrow colour curve"),
						feature("Burrow tones", c -> c.dianaSounds, (c, v) -> c.dianaSounds = v).recommended().when(c -> c.diana)
								.note("The spade found one - its kind is known (a tone each) - it waits to be closed").keywords("diana sound tone burrow found close"),
						feature("What you dig out as one chat line", c -> c.dianaChat, (c, v) -> c.dianaChat = v).recommended().when(c -> c.diana)
								.note("Bold, in colour - mobs, feathers and coins count up, the chain's step at the end").keywords("diana chat line compact burrow coins feather"),
						feature("Detected burrows, by kind", c -> c.dianaBurrows, (c, v) -> c.dianaBurrows = v).recommended().when(c -> c.diana)
								.note("Verified Hub targets, even far away; blue, red, gold and pink for Close").keywords("diana burrow particles start mob treasure waypoint box"),
						feature("Loot roll", c -> c.dianaRoll, (c, v) -> c.dianaRoll = v).recommended().when(c -> c.diana)
								.note("A rare mob's loot runs through a row of items for three seconds and stops on what you got; its chat line comes after").keywords("diana roll slot machine loot animation chimera"),
						feature("Burrow from the spade's trail", c -> c.dianaGuess, (c, v) -> c.dianaGuess = v).recommended().when(c -> c.diana)
								.note("The spade and arrows mark verified Hub terrain; the path leads to the nearest eligible burrow").keywords("diana spade guess burrow line warp echo curve arrow next"),
						menu("Diana: go for", new String[] {"All burrows", "Treasure", "Mobs"}, c -> c.dianaPrefer, (c, i) -> c.dianaPrefer = i).when(c -> c.diana)
								.note("Treasure: mob burrows are left lying, a new start takes their place - Mobs: the other way round").keywords("diana prefer treasure mob skip burrow more less"),
						stepper("Diana: chains open at once", 1, 8, 1, c -> c.dianaMaxChains, (c, v) -> c.dianaMaxChains = (int) v, unit(" chains")).when(c -> c.diana)
								.note("With that many open, start burrows wait until a chain is finished").keywords("diana multi burrow chain start close"),
						stepper("Diana: burrows marked at once", 1, 10, 1, c -> c.dianaMaxShown, (c, v) -> c.dianaMaxShown = (int) v, unit(" burrows")).when(c -> c.diana)
								.keywords("diana multi burrow shown beam maximum"),
						feature("Waypoints for mobs your party shares", c -> c.dianaShared, (c, v) -> c.dianaShared = v).recommended()
								.note("With the mob's and the player's name - choose the mobs below").keywords("diana party share waypoint inquisitor lootshare friend"),
						feature("Tell the party when I dig one of them out", c -> c.dianaAutoShare, (c, v) -> c.dianaAutoShare = v).recommended().when(c -> c.diana)
								.note("One party line with the place, by itself - only the mobs chosen below").keywords("diana party share auto announce inquisitor"),
						feature("Tell the party my rare mob's health", c -> c.dianaAutoHealth, (c, v) -> c.dianaAutoHealth = v).recommended().when(c -> c.diana)
								.note("At half, a quarter and a tenth, and when the mob goes down - one party line each").keywords("diana party health hp auto inquisitor low"),
						feature("Sync shared mob deaths", c -> c.dianaSharedDeath, (c, v) -> c.dianaSharedDeath = v).recommended().when(c -> c.diana)
								.note("Confirmed kills remove party waypoints even for distant players").keywords("diana shared waypoint death party sync"),
						feature("Answer party commands (!burrows, !since ...)", c -> c.dianaPartyCommands, (c, v) -> c.dianaPartyCommands = v).recommended().when(c -> c.diana)
								.note("!playtime !burrows !mobs !since !chim !stick !relic !feathers !profit !stats - one party line with your numbers").keywords("diana party command chat stats playtime since chim sbo"),
						sw("Party mob: Minos Inquisitor", c -> dev.skyglass.events.DianaParty.on(c, "Minos Inquisitor"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Minos Inquisitor", v)).when(c -> c.diana),
						sw("Party mob: Sphinx", c -> dev.skyglass.events.DianaParty.on(c, "Sphinx"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Sphinx", v)).when(c -> c.diana),
						sw("Party mob: King Minos", c -> dev.skyglass.events.DianaParty.on(c, "King Minos"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "King Minos", v)).when(c -> c.diana),
						sw("Party mob: Manticore", c -> dev.skyglass.events.DianaParty.on(c, "Manticore"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Manticore", v)).when(c -> c.diana),
						sw("Party mob: Minotaur", c -> dev.skyglass.events.DianaParty.on(c, "Minotaur"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Minotaur", v)).when(c -> c.diana),
						sw("Party mob: Minos Champion", c -> dev.skyglass.events.DianaParty.on(c, "Minos Champion"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Minos Champion", v)).when(c -> c.diana),
						sw("Party mob: Gaia Construct", c -> dev.skyglass.events.DianaParty.on(c, "Gaia Construct"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Gaia Construct", v)).when(c -> c.diana),
						sw("Party: coordinates without a mob's name", c -> dev.skyglass.events.DianaParty.on(c, "Coordinates"), (c, v) -> dev.skyglass.events.DianaParty.set(c, "Coordinates", v)).when(c -> c.diana))
				.group("Hoppity's Hunt", "",
						feature("Eggs, new rabbits, duplicates, barn full", c -> c.hoppity, (c, v) -> c.hoppity = v).recommended()
								.note("/sg eggs shows where eggs can lie on this island").keywords("hoppity egg eggs places locations where spots"),
						feature("Eggs card", c -> c.hoppityCard, (c, v) -> c.hoppityCard = v).recommended().note("While you hunt eggs"))
				.group("Chocolate Factory", "",
						feature("Card beside the menu, best upgrade framed", c -> c.chocolateHelper, (c, v) -> c.chocolateHelper = v).recommended(),
						feature("Stray rabbits framed, with sound and title", c -> c.chocolateStray, (c, v) -> c.chocolateStray = v).recommended())
				.group("Rift", "",
						feature("Title when the Rift time runs low", c -> c.riftTimeWarnings, (c, v) -> c.riftTimeWarnings = v).recommended())
				.group("Jerry's Workshop", "",
						feature("Frozen treasures in the Glacial Cave (ESP)", c -> c.frozenTreasureEsp, (c, v) -> c.frozenTreasureEsp = v).soft().recommended()
								.note("Through the ice, with their name - gold for the rare ones (Red Gift, Talisman, Frozen Bait)")
								.keywords("jerry workshop winter glacial cave frozen treasure gift bait ice talisman esp highlight")),
				"Events", "Seasonal events and the Rift. Each shows only where and while it runs.");

		// ---------------------------------------------------------------- Crimson Isle
		Page crimsonIsle = area(page("Crimson Isle", "Faction quests, bosses, Dojo, Heavy Pearls and trophy fishing.", Symbols.STAR, Ui.RED)
				.group("Faction reputation", "",
						screen("Reputation Helper", dev.skyglass.board.CrimsonReputationScreen::new, () -> "Open")
								.keywords("mage barbarian faction town board kuudra dailies reputation rescue fetch"),
						screen("Dojo progress", dev.skyglass.board.CrimsonReputationScreen::dojo, () -> "Open")
								.keywords("master tao score rank belt force stamina mastery discipline swiftness control tenacity"),
						feature("Crimson Reputation HUD", c -> c.crimsonReputationHud, (c, v) -> c.crimsonReputationHud = v),
						feature("Quest and boss success animations", c -> c.crimsonSuccess, (c, v) -> c.crimsonSuccess = v)
								.note("Uses your Effects setting"),
						feature("Pablo's requested flower and nearby boss spawn", c -> c.crimsonAlerts, (c, v) -> c.crimsonAlerts = v).recommended())
				.group("Minibosses and Matriarch", "",
						feature("Vanquisher alert", c -> c.vanquisherAlert, (c, v) -> c.vanquisherAlert = v).recommended(),
						feature("Heavy Pearls: the shortest round and the way out", c -> c.heavyPearls, (c, v) -> c.heavyPearls = v).recommended()
								.note("In the Belly of the Beast: on foot and over jumps, upwards, then to the pigs")
								.keywords("heavy pearl pearls matriarch belly beast route path exit balls crimson"))
				.group("Trophy fish", "",
						feature("Trophy show", c -> c.trophyShow, (c, v) -> c.trophyShow = v).recommended().note("Minimal effects: gold and diamond only").when(c -> c.moments),
						sw("Title for bronze too", c -> c.fishingTrophyBronze, (c, v) -> c.fishingTrophyBronze = v),
						feature("Trophy collection card", c -> c.trophyCard, (c, v) -> c.trophyCard = v).recommended(),
						feature("Geyser square (Steaming-Hot Flounder)", c -> c.geyserBox, (c, v) -> c.geyserBox = v),
						sw("Hide geyser smoke", c -> c.geyserHideParticles, (c, v) -> c.geyserHideParticles = v),
						feature("Golden fish timer", c -> c.fishingGoldenTimer, (c, v) -> c.fishingGoldenTimer = v).recommended()
								.note("Lava fishing time on the Crimson Isle").keywords("golden fish timer lava crimson"),
						seg("Hide repeat trophies", new String[] {"Off", "Bronze", "Both"}, c -> c.fishingTrophyHide, (c, i) -> c.fishingTrophyHide = i)
								.when(c -> c.fishingCompactChat && c.fishingAlerts).note("Bronze, or bronze and silver you have - never a new tier")
								.keywords("trophy fish duplicate repeat bronze silver hide chat spam lava")),
				"Crimson Isle", "Island-specific helpers and the faction planner.");

		// ---------------------------------------------------------------- Debug (1.57.9, for testers: whole parts off and on)
		Page debug = page("Debug", "For testing and bug reports: switch whole parts of SkyGlass off and on.", Symbols.INFO, Ui.GRAY)
				.group("Everything", "Off turns every feature and every ESP off - nothing of SkyGlass runs. Back brings each part back as it was.",
						button("Turn everything off", Catalog::allOff).keywords("debug disable all features esp off test bug"),
						button("Bring everything back", Catalog::allBack).keywords("debug enable all features restore"))
				.group("Islands and skills", "One switch per page. Off remembers what was on; on brings that back.",
						part(mining), part(combat), part(fishing), part(farming), part(desert), part(foraging), part(dungeons), part(end), part(crimsonIsle), part(events))
				.group("General", "",
						generalParts(extra, part(hud), part(board), part(tab), part(chat), part(inventory), part(storage), part(nav), part(trackers),
								part(mmm), part(notifications), part(general)));

		// ---------------------------------------------------------------- Aetherion (2.0): the texture pack by Freelocs, and his other projects
		Page aetherion = page("Aetherion", "The SkyBlock texture pack by Freelocs.", Symbols.GEM, Ui.TEAL)
				.group("Texture pack", "Aetherion gives Hypixel SkyBlock its own look: items, mining and foraging blocks, cursors, skies. It needs two mods: Catharsis (Aetherion is a Catharsis pack) and Entity Texture Features (ETF). It is off until you turn it on; the first time, SkyGlass downloads it from GitHub.",
						info("Catharsis", dev.skyglass.packs.Aetherion::catharsis),
						button("Get Catharsis", () -> net.minecraft.util.Util.getPlatform().openUri(dev.skyglass.packs.Aetherion.CATHARSIS_PAGE))
								.when(c -> !dev.skyglass.packs.Aetherion.hasCatharsis()).note("Opens its page on Modrinth").keywords("catharsis mod download modrinth aetherion"),
						info("Entity Texture Features (ETF)", dev.skyglass.packs.Aetherion::etf),
						button("Get Entity Texture Features", () -> net.minecraft.util.Util.getPlatform().openUri(dev.skyglass.packs.Aetherion.ETF_PAGE))
								.when(c -> !dev.skyglass.packs.Aetherion.hasEtf()).note("Opens its page on Modrinth").keywords("etf entity texture features mod download modrinth aetherion"),
						info("Aetherion", dev.skyglass.packs.Aetherion::status),
						sw("Use Aetherion", c -> dev.skyglass.packs.Aetherion.on() || dev.skyglass.packs.Aetherion.coming(), (c, v) -> dev.skyglass.packs.Aetherion.set(v))
								.note("Loads the game's resources anew").keywords("aetherion texture resource pack catharsis etf entity texture features freelocs download"),
						button("Update Aetherion", dev.skyglass.packs.Aetherion::update).when(c -> dev.skyglass.packs.Aetherion.outdated())
								.keywords("aetherion texture resource pack update new version download"),
						button("Open the resource pack folder", dev.skyglass.packs.Aetherion::openFolder).keywords("aetherion texture resource pack folder install"))
				.group("More by Freelocs", "SkyAttribute: shards, attributes and fusions for Hypixel SkyBlock - a lexicon, a fusion calculator, a planner and an assistant. github.com/Noxtryn/SkyAttribute",
						button("SkyAttribute on GitHub", () -> net.minecraft.util.Util.getPlatform().openUri(dev.skyglass.packs.Aetherion.SKYATTRIBUTE))
								.keywords("skyattribute other projects freelocs github shards attributes fusion"));

		// ---------------------------------------------------------------- AI Tools (30.11.2026): SkyGlass AI, SkyAttribute, SkyForge
		Page ai = page("SkyGlass AI", "Ask anything about SkyBlock. Claude answers, searches the web and names its sources.", Symbols.STAR, Ui.PURPLE)
				.group("", "Chats, projects and screenshots in one window: /sg ai. Your chats with SkyAttribute and SkyForge are there too (read only).",
						screen("SkyGlass AI", p -> new dev.skyglass.ai.AiScreen(p), () -> "Open").keywords("ai assistant claude chat ask question help bingo wiki skyglass ai"),
						info("Questions left today", () -> dev.skyglass.ai.AiCloud.left() < 0 ? "-" : String.valueOf(dev.skyglass.ai.AiCloud.left())),
						info("Online service", () -> dev.skyglass.ai.AiCloud.available() ? "Claude (Sonnet 5.5)" : "Not in this build"))
				.group("Agent Pet", "A little glass spirit bottom right. Write \"hey " + "<name> …\" in the chat: it opens a storage page, a backpack, a menu or a warp from its list (one command, on your word), or asks SkyGlass AI and says the start of the answer. The line is not sent to the server. It breathes with Effects Minimal and Full, blinks with Full.",
						sw("Agent Pet", c -> c.aiPet, (c, v) -> c.aiPet = v).keywords("agent pet ai companion spirit hey name assistant bottom right"),
						screen("Name", p -> new dev.skyglass.ai.PetNameScreen(p), dev.skyglass.ai.AgentPet::name).when(c -> c.aiPet)
								.note("The word after \"hey\"").keywords("agent pet name hey call"),
						seg("Size", new String[]{"Small", "Normal", "Large"}, c -> c.aiPetSize, (c, i) -> c.aiPetSize = i).when(c -> c.aiPet)
								.keywords("agent pet size small large"),
						sw("Voice (push to talk)", c -> c.aiVoice, (c, v) -> c.aiVoice = v).when(c -> c.aiPet)
								.note("Hold Keys > Talk to the pet and speak. The microphone is only on while you hold it (red dot, at most 15 s)")
								.keywords("agent pet voice speak talk microphone mic push to talk speech whisper"),
						sw("Read answers aloud", c -> c.aiSpeak, (c, v) -> c.aiSpeak = v).when(c -> c.aiPet)
								.note("What is in its bubble. The talk key stops it")
								.keywords("agent pet read aloud speak voice tts text to speech sound answer"),
						slider("Voice volume", 0, 1, 0.05, c -> c.aiPetVolume, (c, v) -> c.aiPetVolume = (float) v, PCT).when(c -> c.aiPet && c.aiSpeak)
								.keywords("agent pet voice volume loud quiet read aloud sound"))
				.group("Privacy", "A question goes to the SkyGlass service and to Claude (Anthropic) with the chat so far and an attached screenshot. With Voice on, what you say while holding the key goes to the SkyGlass service (Cloudflare) and comes back as text. Read aloud sends the bubble's text to the service and Microsoft Azure. Nothing is stored there.",
						sw("Questions may go out", c -> c.aiConsent, (c, v) -> c.aiConsent = v).keywords("ai consent privacy online claude anthropic allow"),
						sw("Send what SkyGlass knows", c -> c.aiContext, (c, v) -> c.aiContext = v).note("Island, Ironman, language, scoreboard and your tab widgets, armour, todos, your name and profile, SkyAttribute and SkyForge - also lets Claude ask them and your item counts")
								.keywords("ai context island ironman language privacy"));
		Page skyAttribute = toolPage("skyattribute", "SkyAttribute", "Shards, attributes and fusions: a lexicon, a fusion calculator, a planner and an assistant.", Symbols.GEM, Ui.PURPLE);
		Page skyForge = toolPage("skyforge", "SkyForge", "Every forge recipe, a goal planner without the Bazaar, forge slots and timers, and an assistant.", Symbols.PICKAXE, Ui.ORANGE);

		// ---------------------------------------------------------------- About
		// 3.4: roles and Chroma (docs/PARTY-ROLES-PLAN.md)
		Page roles = page("Roles", "Everyone who uses SkyGlass has a role. It grows with the days and the hours you play.", Symbols.PERSON, Ui.PINK)
				.group("You", "",
						screen("My role, progress and achievements", p -> new dev.skyglass.roles.RolesScreen(p, dev.skyglass.roles.RolesScreen.ROLE), () -> dev.skyglass.roles.RolesCloud.signedIn() ? dev.skyglass.roles.RolesCloud.myRole().title : "Not signed in")
								.keywords("role roles rank progress achievements new member regular veteran elite legend mythic friend owner"),
						screen("Users", p -> new dev.skyglass.roles.RolesScreen(p, dev.skyglass.roles.RolesScreen.USERS), () -> "Owner").when(c -> dev.skyglass.roles.RolesCloud.owner())
								.note("Everyone who uses SkyGlass - give a role"))
				.group("Shown", "",
						feature("Diamonds before the names of SkyGlass users", c -> c.roleBadges, (c, v) -> c.roleBadges = v).recommended()
								.note("In the tab list, above heads, in the chat and on the scoreboard - in the role's colour").keywords("badge diamond role icon tab chat nametag scoreboard"),
						feature("The looks others gave their names", c -> c.roleNames, (c, v) -> c.roleNames = v).recommended().when(c -> c.roleBadges)
								.note("Off: only the diamond, the names stay as the game colours them").keywords("chroma name colour gradient look style"))
				.group("SkyGlass chat", "Everyone who uses SkyGlass reads it, on any server. The service keeps the lines for a day.",
						feature("Chat between SkyGlass users", c -> c.ircChat, (c, v) -> c.ircChat = v).recommended().when(c -> c.rolesOnline)
								.note("/sgc <text> - with the diamond of your role and your name's look").keywords("irc chat skyglass users global sgc"),
						feature("A line when a SkyGlass user comes online", c -> c.ircOnline, (c, v) -> c.ircOnline = v).recommended().when(c -> c.rolesOnline)
								.note("With their role").keywords("irc online join notice user role"))
				.group("Online", "Signing in tells the SkyGlass service your Minecraft account (its id and name, confirmed by Mojang - your session never leaves the game) "
						+ "and counts the time you play with the mod. Off: nothing is sent and your entry is taken away.",
						feature("Show me to other SkyGlass users", c -> c.rolesOnline, (c, v) -> c.rolesOnline = v).recommended()
								.note("Your role, its diamond and your name's look").keywords("roles online sign in privacy service account"),
						feature("My Diana numbers and what I wear on my profile", c -> c.rolesProfile, (c, v) -> c.rolesProfile = v).recommended().when(c -> c.rolesOnline)
								.note("What others see with /sg diana profile <your name>").keywords("diana profile stats gear share"));
		Page chroma = page("Chroma", "The look of your name - for you and everyone with SkyGlass.", Symbols.GEM, Ui.PURPLE)
				.group("", "More opens with your role: your own colour from Member, a second from Regular, gradients from Veteran, motion from Elite, signs from Legend, "
						+ "a text of your own and bold from Mythic. Friend and Owner have everything.",
						screen("Edit my name", p -> new dev.skyglass.roles.RolesScreen(p, dev.skyglass.roles.RolesScreen.NAME), () -> dev.skyglass.roles.RolesCloud.myRole().title)
								.keywords("chroma name colour color gradient rainbow bold italic prefix suffix symbol look style"),
						feature("The looks others gave their names", c -> c.roleNames, (c, v) -> c.roleNames = v).recommended());
		Page about = page("About", "SkyGlass for Hypixel SkyBlock.", Symbols.INFO, Ui.GRAY)
				.group("", "SkyGlass is open source under the MIT license. Item data comes from the NotEnoughUpdates-REPO, the SkyHanni-REPO and SkyblockRepo (all MIT).",
						info("Version", dev.skyglass.SkyGlass::version),
						info("Minecraft", () -> "26.2 · Fabric"),
						info("License", () -> "MIT"))
				.group("Testing", "Found a bug? Switch parts off until it is gone, and report which part it was.",
						button("Turn everything off", Catalog::allOff).keywords("disable all features esp off"),
						link("Debug", debug).keywords("debug test bug report parts categories"))
				.group("More by Freelocs", "Other projects by the maker of SkyGlass.",
						button("SkyAttribute on GitHub", () -> net.minecraft.util.Util.getPlatform().openUri(dev.skyglass.packs.Aetherion.SKYATTRIBUTE))
								.note("Shards, attributes and fusions for Hypixel SkyBlock").keywords("skyattribute other projects freelocs github shards attributes fusion"),
						info("Aetherion texture pack", () -> "See the page Aetherion"))
				.group("Updates", "SkyGlass updates itself: a new version on GitHub is downloaded in the background and goes in when you close Minecraft. Until then a title asks you to restart, every 30 minutes.",
						sw("Update by itself", c -> c.updateCheck, (c, v) -> {
							c.updateCheck = v;
							if (v) dev.skyglass.data.UpdateCheck.ask();
						}).keywords("update auto updater new version release github check download install restart"),
						info("Now", dev.skyglass.data.UpdateCheck::status),
						button("Open the Release Page", () -> net.minecraft.util.Util.getPlatform().openUri(dev.skyglass.data.UpdateCheck.PAGE))
								.when(c -> dev.skyglass.data.UpdateCheck.available()).keywords("download update release"));

		Page bestiary = page("Bestiary", "Progress from Hypixel's tab widget.", Symbols.SKULL, Ui.MINT)
				.group("Mob display", "Enable Bestiary and all details in /widget on each island.",
						feature("Bestiary HUD", c -> c.bestiaryHud, (c, v) -> c.bestiaryHud = v),
						menu("Mob selection", new String[] {"Automatic", "Selected mobs"}, c -> c.bestiaryMode, (c, v) -> c.bestiaryMode = v),
						screen("Choose mobs", dev.skyglass.board.BestiaryPicker::new, () -> "Open"))
				.group("Level-up alerts", "Show a smaller gold and glass-white title for each mob level-up.",
						feature("Bestiary level-up title", c -> c.bestiaryLevelUpTitle, (c, v) -> c.bestiaryLevelUpTitle = v).essential());
		Page waypoints = page("Waypoints", "Saved routes and waypoint markers.", Symbols.ARROW, Ui.BLUE)
				.group("Route library", "",
						screen("Waypoint library", dev.skyglass.nav.RouteScreen::new, () -> "Open"),
						sw("Automatically skip missed waypoints", c -> c.routeAutoSkip, (c, v) -> c.routeAutoSkip = v));
		List<App> core = List.of(
				new App("General", App.GENERAL, Ui.GRAY, List.of(general, keys)),
				new App("Look", App.LOOK, Ui.INDIGO, List.of(appearance)),
				new App("Visuals", App.VISUALS, Ui.INDIGO, List.of(visuals)),
				new App("HUD & Widgets", App.SCREEN, Ui.PURPLE, List.of(hud, board, tab, notifications)),
				new App("Chat", App.CHAT, Ui.GREEN, List.of(chat)),
				new App("Items", App.ITEMS, Ui.ORANGE, List.of(inventory, storage)),
				new App("Money", App.MONEY, Ui.PINK, List.of(trackers, mmm)),
				new App("Events", App.EVENTS, Ui.ORANGE, List.of(events)),
				new App("Profiles", App.PROFILES, Ui.INDIGO, List.of()));
		List<App> player = List.of(
				new App("Roles", App.ROLES, Ui.PINK, List.of(roles)),
				new App("Chroma", App.CHROMA, Ui.PURPLE, List.of(chroma)));
		List<App> tools = List.of(
				new App("Waypoints", App.WAYPOINTS, Ui.BLUE, List.of(waypoints)),
				new App("Navigation", App.TRAVEL, Ui.BLUE, List.of(nav)),
				new App("Bestiary", App.BESTIARY, Ui.MINT, List.of(bestiary)));
		List<App> isles = List.of(
				new App("Mining", App.MINING, Ui.MINT, List.of(mining)),
				new App("Combat", App.COMBAT, Ui.RED, List.of(combat)),
				new App("Fishing", App.FISHING, Ui.TEAL, List.of(fishing)),
				new App("Farming", App.FARMING, Ui.YELLOW, List.of(farming)),
				new App("Foraging", App.FORAGING, Ui.GREEN, List.of(foraging)),
				new App("Desert", App.DESERT, Ui.ORANGE, List.of(desert)),
				new App("The End", App.END, Ui.PURPLE, List.of(end)),
				new App("Crimson Isle", App.CRIMSON, Ui.RED, List.of(crimsonIsle)),
				new App("Dungeons", App.DUNGEONS, 0x6E6E73, List.of(dungeons)));
		List<App> more = new ArrayList<>(List.of(
				new App("Aetherion", App.AETHERION, Ui.TEAL, List.of(aetherion)),
				new App("About", App.ABOUT, Ui.GRAY, List.of(about))));
		for (Page p : extra) more.add(new App(p.title, App.EXTRA, p.color, List.of(p)));
		List<App> aiTools = List.of(new App("SkyGlass AI", App.AI, Ui.PURPLE, List.of(ai)), new App("SkyAttribute", App.SKYATTRIBUTE, Ui.PURPLE, List.of(skyAttribute)),
				new App("SkyForge", App.SKYFORGE, Ui.ORANGE, List.of(skyForge)));
		home = List.of(
				new App.Section("SkyGlass", core),
				new App.Section("Player", player),
				new App.Section("Tools", tools),
				new App.Section("AI Tools", aiTools),
				new App.Section("Islands & Skills", isles),
				new App.Section("More", List.copyOf(more)));
		apps = home.stream().flatMap(section -> section.apps().stream()).toList();

		for (App.Section section : home) {
			String heading = section.title();
			for (App app : section.apps()) {
				for (Page page : app.pages) {
					side.add(new Entry(heading, page));
					heading = null;
				}
			}
		}
		sidebar = List.copyOf(side);

		List<Opt> list = new ArrayList<>();
		for (Entry e : side) collect(e.page(), list);
		all = List.copyOf(list);
	}

	private static void visualPreset(boolean aurora) {
		GlassConfig cfg = GlassConfig.get();
		cfg.visualSaturation = aurora ? 1.18f : 1f;
		cfg.visualVibrance = aurora ? .15f : 0f;
		cfg.visualContrast = aurora ? 1.07f : 1f;
		cfg.visualExposure = 0f;
		cfg.visualTemperature = aurora ? -.15f : 0f;
		cfg.visualVignette = aurora ? .12f : 0f;
		cfg.visualSharpen = aurora ? .12f : 0f;
		GlassConfig.save();
	}

	private static String signedOffset(double value) {
		return String.format(Locale.ROOT, "%+.2f", value);
	}

	private static void collect(Page p, List<Opt> out) {
		for (Group g : p.groups) {
			for (Opt o : g.opts()) {
				if (o.kind != Opt.Kind.PREVIEW && o.kind != Opt.Kind.INFO) out.add(o);
				if (o.kind == Opt.Kind.LINK && o.page != null) collect(o.page, out);
			}
		}
	}

}
