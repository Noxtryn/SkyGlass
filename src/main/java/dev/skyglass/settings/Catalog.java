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

	static List<Entry> sidebar;
	static List<Opt> all;
	/** The home screen (2.4): its sections of apps, and every app. */
	static List<App.Section> home;
	static List<App> apps;

	public static List<App.Section> home() {
		if (home == null) build();
		return home;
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
	static Opt ironman;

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
	static Opt part(Page p) {
		Opt o = sw(p.title, c -> areaOn(p, c), (c, v) -> {
			setArea(p, c, v);
			Opt.dirty = true;
		}).keywords("debug part " + p.title);
		o.aggregate = true;
		return o;
	}

	/** The general parts of the Debug page, and a switch for each page of an extra part (1.59.38). */
	static Opt[] generalParts(List<Page> extra, Opt... base) {
		List<Opt> out = new ArrayList<>(List.of(base));
		for (Page p : extra) out.add(part(p));
		return out.toArray(new Opt[0]);
	}

	/** Every feature of every page off - ESP included; what was on is remembered per page. */
	static void allOff() {
		GlassConfig c = GlassConfig.get();
		for (Entry e : sidebar()) setArea(e.page(), c, false);
		for (Opt o : all()) if (o.feature) o.setOn.accept(c, false); // sub pages too
		Opt.dirty = true;
		GlassConfig.save();
		dev.skyglass.gui.LuckShow.say("Everything is off", 0xFF453A);
	}

	/** Every page back as it was before it was switched off (pages never switched off stay as they are). */
	static void allBack() {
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

	static final DoubleFunction<String> PCT = v -> Math.round(v * 100) + "%";
	static final DoubleFunction<String> NUM = v -> String.valueOf(Math.round(v));
	static final int[] ACCENTS = {0x62C4FF, 0x0A84FF, 0xB48CFF, 0xBF5AF2, 0xFF7AB6, 0xFF453A, 0xFFB454, 0xFFD60A, 0x6BE88A, 0x8E8E93};
	/** The whip beam: soul cyan, flame, red, violet, pink, gold, green, white. */
	static final int[] WHIP_COLORS = {0x62E6FF, 0xFF7A2E, 0xFF453A, 0xBF5AF2, 0xFF7AB6, 0xFFD60A, 0x6BE88A, 0xFFFFFF};
	static final int[] TINTS = {0x0C1424, 0x120C1C, 0x0C1C16, 0x1C1410, 0x101010, 0x1A2234, 0x050507};
	static final String[] POSITIONS = {"Right middle", "Right top", "Left middle", "Left top"};

	static DoubleFunction<String> unit(String u) {
		return v -> Math.round(v) + u;
	}

	// ------------------------------------------------------------------------------------------------ building blocks

	/** What the catalog was built from that can change while you play (the mobs met): the settings build it anew when it differs. */
	static int builtFrom;

	static int dynamic() {
		GlassConfig c = GlassConfig.get();
		// 1.59.39: your own keys and shortcuts are rows of the Keys page
		return (c.huntMobs.keySet().hashCode() * 31 + (c.aliases == null ? 0 : c.aliases.hashCode())) * 31 + ownKeys(c).hashCode();
	}

	/** The commands of the keys list that have a row of their own on the Keys page. */
	static final java.util.Set<String> FIXED_KEYS = java.util.Set.of("warp torrhus", "loadout", "stats", "eq", "wardrobe");

	/** Your own keys (1.59.39): every command with a key that is not one of SkyGlass's own ("@...") or of the fixed rows, sorted. */
	static List<String> ownKeys(GlassConfig c) {
		List<String> out = new ArrayList<>();
		if (c.keybinds != null) for (String k : c.keybinds.keySet()) if (k != null && !k.startsWith("@") && !FIXED_KEYS.contains(k)) out.add(k);
		out.sort(String::compareTo);
		return out;
	}

	static Opt[] ownKeyRows() {
		List<Opt> out = new ArrayList<>();
		for (String cmd : ownKeys(GlassConfig.get())) out.add(key("/" + cmd, cmd).keywords("own key bind command " + cmd));
		out.add(screen("Add a key", p -> new ShortcutScreen(p, ShortcutScreen.Mode.KEY, null), () -> "Add").note("Type the command, then press its key")
				.keywords("own key bind keybind hotkey command add new custom"));
		return out.toArray(new Opt[0]);
	}

	private static final String[] WHEEL = {"Top", "Upper right", "Right", "Lower right", "Bottom", "Lower left", "Left", "Upper left"};

	/** The Glass Wheel (SkyGlass 7): its switch, its key, and what stands at each place. */
	static Opt[] wheelRows() {
		List<Opt> out = new ArrayList<>();
		out.add(feature("Glass Wheel", c -> c.glassWheel, (c, v) -> c.glassWheel = v).essential().note("Warps, sets, storage and your shortcuts around the crosshair").keywords("wheel radial menu quick warp storage wardrobe ring"));
		out.add(key("Show it (hold)", dev.skyglass.wheel.WheelScreen.KEY).when(c -> c.glassWheel).keywords("wheel radial hold key"));
		for (int i = 0; i < WHEEL.length; i++) {
			int at = i;
			out.add(menuLazy(WHEEL[i], () -> {
				List<String> names = new ArrayList<>(List.of("By itself"));
				for (dev.skyglass.wheel.Slot s : dev.skyglass.wheel.WheelBook.choices(GlassConfig.get().aliases)) names.add(s.name());
				return names.toArray(new String[0]);
			}, c -> {
				List<dev.skyglass.wheel.Slot> all = dev.skyglass.wheel.WheelBook.choices(c.aliases);
				for (int k = 0; k < all.size(); k++) if (at < c.wheel.size() && all.get(k).id().equals(c.wheel.get(at))) return k + 1;
				return 0;
			}, (c, k) -> {
				while (c.wheel.size() <= at) c.wheel.add("");
				c.wheel.set(at, k == 0 ? "" : dev.skyglass.wheel.WheelBook.choices(c.aliases).get(k - 1).id());
			}).when(c -> c.glassWheel).keywords("wheel place slot warp command shortcut"));
		}
		return out.toArray(new Opt[0]);
	}

	static Opt[] shortcutRows() {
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

	static Page find(Page p, String title) {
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
	static Opt[] huntMobControls() {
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

	static Opt[] huntMobList() {
		List<Opt> out = new ArrayList<>();
		List<String> names = new ArrayList<>(GlassConfig.get().huntMobs.keySet());
		names.sort(String.CASE_INSENSITIVE_ORDER);
		for (String n : names) {
			out.add(sw(n, c -> Boolean.TRUE.equals(c.huntMobs.get(n)), (c, v) -> c.huntMobs.put(n, v)).when(c -> c.huntingEsp).keywords("esp mob galatea torrhus " + n));
		}
		return out.toArray(new Opt[0]);
	}

	/** One switch per ore / gemstone of an area (1.56.0), shown while the ESP is on. */
	static Opt[] espKinds(int area) {
		List<Opt> out = new java.util.ArrayList<>();
		for (dev.skyglass.mining.OreEsp.Kind k : dev.skyglass.mining.OreEsp.KINDS) {
			if (k.area() != area) continue;
			String key = k.key();
			out.add(sw(k.name(), c -> c.oreEsp.contains(key), (c, v) -> {
				if (v) c.oreEsp.add(key);
				else c.oreEsp.remove(key);
			}).when(c -> c.oreEspOn).keywords("esp " + key.replace('_', ' ')));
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
	static Opt goalMenu(String title, dev.skyglass.combat.SlayerHelper.Kind k) {
		return menuLazy(title, () -> dev.skyglass.combat.SlayerGoal.names(k), c -> dev.skyglass.combat.SlayerGoal.index(k), (c, i) -> dev.skyglass.combat.SlayerGoal.pick(k, i))
				.when(c -> c.slayerSessionCard && c.slayerGoalRows).keywords("goal ironman recipe slayer item bosses cost");
	}

	/** A pop-up menu whose choices are worked out when the row is first drawn (1.57.17). */
	static Opt menuLazy(String title, Supplier<String[]> options, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
		Opt o = choice(Opt.Kind.MENU, title, null, get, set);
		o.lazyOptions = options;
		return o;
	}

	/** A loadout to pick (6.12.2026): "Not set", then yours as the Loadouts menu showed them (garden/Loadouts) - asked anew each time. */
	static Opt loadoutMenu(String title, Function<GlassConfig, String> get, BiConsumer<GlassConfig, String> set) {
		Opt o = menuLazy(title, () -> dev.skyglass.garden.Loadouts.choices(get.apply(GlassConfig.get())), c -> {
			String[] all = dev.skyglass.garden.Loadouts.choices(get.apply(c));
			for (int i = 1; i < all.length; i++) if (all[i].equals(get.apply(c))) return i;
			return 0;
		}, (c, i) -> {
			String[] all = dev.skyglass.garden.Loadouts.choices(get.apply(c));
			set.accept(c, i <= 0 || i >= all.length ? "" : all[i]);
		});
		o.liveOptions = true;
		return o;
	}

	static Opt choice(Opt.Kind kind, String title, String[] options, ToIntFunction<GlassConfig> get, ObjIntConsumer<GlassConfig> set) {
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

	static Opt number(Opt.Kind kind, String title, double min, double max, double step, ToDoubleFunction<GlassConfig> get, ObjDoubleConsumer<GlassConfig> set, DoubleFunction<String> fmt) {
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
	static Page toolPage(String mod, String name, String blurb, Symbols.Glyph symbol, int color) {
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
	static void toolSettings(Page p, dev.skyglass.ai.AiTools.Tool t, String name, Symbols.Glyph symbol, int color) {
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

	static String text(Object o, String fallback) {
		return o instanceof String s && !s.isBlank() ? s : fallback;
	}

	/** One setting of a tool as a SkyGlass row, or null when its kind is unknown. Every change is saved by the tool at once. */
	@SuppressWarnings("unchecked")
	static Opt toolOpt(dev.skyglass.ai.AiTools.Tool t, java.util.Map<String, Object> m) {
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

	static Object safe(Supplier<Object> get) {
		try {
			return get.get();
		} catch (RuntimeException e) {
			return null;
		}
	}

	static double num(Object o, double fallback) {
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
	static boolean ghostsOpen;
	/** Set by the settings screen while a search runs: a search finds what a closed section holds, so sections count as open then. */
	static boolean searching;

	static boolean ghosts() {
		return ghostsOpen || searching;
	}

	static Page page(String title, String blurb, Symbols.Glyph symbol, int color) {
		return new Page(title, blurb, symbol, color);
	}

	/** Gives an island or skill page its main switch on top; the rest of the page shows while it is on. */
	static Page area(Page p, String tile, String footer) {
		Opt main = new Opt(Opt.Kind.SWITCH, p.title);
		main.isOn = c -> areaOn(p, c);
		main.setOn = (c, on) -> setArea(p, c, on);
		main.aggregate = true;
		p.tile = tile;
		return p.master(main, footer);
	}

	// ------------------------------------------------------------------------------------------------ the catalog

	private static void build() {
		builtFrom = dynamic();
		List<Entry> side = new ArrayList<>();

		CatalogGeneral.Pages generalPages = CatalogGeneral.build();
		Page general = generalPages.general();
		Page visuals = generalPages.visuals();
		Page appearance = generalPages.appearance();
		Page notifications = generalPages.notifications();
		CatalogScreen.Pages screenPages = CatalogScreen.build();
		Page hud = screenPages.hud();
		Page gifs = page("GIF HUD", "Animated images on your screen.", Symbols.GRID, 0x40C8E0)
				.group("", "Drop a GIF into the editor or paste a direct link. Files are saved locally.",
						sw("Show GIFs in game", c -> c.gifHud, (c, v) -> c.gifHud = v).essential(),
						screen("GIF editor", dev.skyglass.hud.GifEditor::new, () -> "Open")
								.note("Drag to move, scroll to resize. Press H to hide the toolbar."));
		Page board = screenPages.board();
		Page tab = screenPages.tab();
		Page chat = screenPages.chat();
		Page performance = generalPages.performance();
		CatalogItems.Pages itemsPages = CatalogItems.build();
		Page inventory = itemsPages.inventory().last("Keys in menus");
		Page storage = itemsPages.storage();
		Page nav = itemsPages.nav();
		Page trackers = itemsPages.trackers();
		Page tooltips = itemsPages.tooltips();
		Page items = itemsPages.items();

		// ---------------------------------------------------------------- pages of extra parts (1.59.38: a build of its own; none in the public one)
		List<Page> extra = new ArrayList<>();
		for (Object o : dev.skyglass.Addons.pages()) if (o instanceof Page p) {
			p.foreign = true;
			extra.add(p);
		}

		// ---------------------------------------------------------------- Keys
		Page keys = page("Keys", "Keys for SkyGlass and for commands.", Symbols.KEYBOARD, Ui.GRAY)
				.group("Commands", "Click a key, then press the new one. Esc removes it.",
						key("Coach: what to do next", dev.skyglass.coach.CoachScreen.KEY).keywords("coach what now next step goal gear guide help todo progress"),
						key("Dashboard", "@dashboard"),
						key("Item list: what you own", "@items").keywords("item list finder search where storage chest island pets museum"),
						key("NPC list: the way to every NPC", "@npcs").keywords("npc npcs find search way path guide coordinates coords island where"),
						key("SBO Party Finder", "@parties").keywords("party finder sbo skyblockoverhaul join list lfg diana"),
						key("Wiki page of an item (in menus)", "@wiki"),
						key("Recipe of an item (in menus)", "@recipe"),
						key("What an item is used in (in menus)", "@uses"),
						key("Search the item in the Bazaar or AH (in menus)", "@marketSearch").keywords("bazaar auction house search bz ahs key item market"),
						key("Missing ingredient from the sacks (in menus)", "@gfs").keywords("gfs sack getfromsacks ingredient forge recipe ironman visitor accept offer"),
						key("Call Maddox", "call maddox").keywords("maddox call abiphone slayer"),
						key("Call Trevor", "call trevor").keywords("trevor trapper call abiphone pelts desert hunt"),
						key("Chat peek (hold)", "@chatPeek").keywords("chat peek history show hold key"),
						key("Tooltips: only the name while held", "@focus").keywords("focus tooltip name only short hide lore"),
						key("Safari guide off / on", "@safariGuide").soft(),
						key("Hideonleaf / Hideonsun route off / on", "@hideouts"),
						key("Fullbright off / on", "@fullbright"),
						key("Route: record on / off", "@routeRecord").note("A new route in the library; the waypoints so far show in the world").keywords("route record waypoint recorder make create"),
						key("Route: add a waypoint where I stand", "@routeAdd").keywords("route record waypoint add here"),
						key("Route: take back the last waypoint", "@routeUndo").keywords("route record waypoint undo remove last"),
						key("Route: next waypoint", "@routeNext").keywords("route skip next waypoint"),
						key("Route: previous waypoint", "@routePrev").keywords("route back previous waypoint"),
						key("Route: stop", "@routeStop").keywords("route stop end"),
						key("Talk to the pet (hold)", dev.skyglass.ai.PetVoice.KEY).keywords("agent pet voice talk microphone push to talk"),
						key("/warp torrhus (after the Safari)", "warp torrhus"),
						key("/loadout", "loadout"),
						key("/stats", "stats"),
						key("/eq", "eq"),
						key("/wardrobe", "wardrobe"))
				.group("Glass Wheel", "Hold its key, point, let go: that sends the one command you pointed at. Let go in the middle and nothing happens. The three places at the right change with the island.", wheelRows())
				.group("Stream", "",
						key("Raucherpause", dev.skyglass.hud.StreamBreak.KEY).note("Eight-minute stream countdown. Press again to end early.").keywords("stream pause break rauchen zigarette timer countdown"))
				.group("Photo", "Takes the world without the HUD; then you choose its light, its frame and an item to go with it. It is kept with your screenshots.",
						key("Take a photo", dev.skyglass.photo.Photo.KEY).keywords("photo picture screenshot camera frame polaroid share"),
						sw("Your hand in it, too", c -> c.photoHand, (c, v) -> c.photoHand = v).keywords("photo hand item first person"))
				.group("Ghost race and replay", "",
						key("Your course: start, then finish", "@race").keywords("ghost race course start finish own lap"),
						key("Replay of this session", "@replay").keywords("replay session map timeline drops"))
				.group("Your keys", "A key that sends a command of your choice. Click its key to change it; Esc removes it.", ownKeyRows())
				.group("Shortcuts", "A short word for a long command: type /h and /hub is sent. What you type after it is kept.", shortcutRows());

		CatalogMining.Pages miningPages = CatalogMining.build();
		Page mmm = miningPages.mmm();
		Page mining = miningPages.mining();
		CatalogSkills.Pages skillsPages = CatalogSkills.build();
		Page combat = skillsPages.combat();
		Page fishing = skillsPages.fishing();
		Page farming = skillsPages.farming();
		Page desert = skillsPages.desert();
		Page foraging = skillsPages.foraging();
		CatalogWorld.Pages worldPages = CatalogWorld.build();
		Page dungeons = worldPages.dungeons();
		Page end = worldPages.end();
		Page events = worldPages.events();
		Page crimsonIsle = worldPages.crimsonIsle();
		Page spidersDen = worldPages.spidersDen();

		// ---------------------------------------------------------------- Debug (1.57.9, for testers: whole parts off and on)
		Page debug = page("Debug", "For testing and bug reports: switch whole parts of SkyGlass off and on.", Symbols.INFO, Ui.GRAY)
				.group("Everything", "Off turns every feature off - nothing of SkyGlass runs. Back brings each part back as it was.",
						button("Turn everything off", Catalog::allOff).keywords("debug disable all features esp off test bug"),
						button("Bring everything back", Catalog::allBack).keywords("debug enable all features restore"))
				.group("Islands and skills", "One switch per page. Off remembers what was on; on brings that back.",
						part(mining), part(combat), part(fishing), part(farming), part(desert), part(foraging), part(dungeons), part(spidersDen), part(end),
						part(crimsonIsle), part(events))
				.group("General", "",
						generalParts(extra, part(hud), part(board), part(tab), part(chat), part(inventory), part(tooltips), part(items), part(storage), part(nav),
								part(trackers), part(mmm), part(notifications), part(performance), part(general)));

		// SkyGlass 7: Quiet, Normal or Full in the place of dozens of switches; made last, when every page has its groups
		List<Packs.Pack> packs = new ArrayList<>();
		Packs.give(packs, 1, hud); // the layout stays over it
		Packs.give(packs, 0, notifications, chat, inventory, tooltips, items, mmm, mining, combat, fishing, farming, foraging, desert, spidersDen, end, crimsonIsle, dungeons, events);
		Packs.all = List.copyOf(packs);
		Page packages = Packs.overview();

		CatalogMore.Pages morePages = CatalogMore.build(debug);
		Page pack = morePages.pack();
		Page ai = morePages.ai();
		Page skyAttribute = morePages.skyAttribute();
		Page skyForge = morePages.skyForge();
		Page roles = morePages.roles();
		Page chroma = morePages.chroma();
		Page about = morePages.about();
		Page bestiary = morePages.bestiary();
		Page waypoints = morePages.waypoints();

		// 5.2 (5.12.2026, the owner: "alle features neu sortieren ... übersichtlicher"): fewer, clearer places. A category with more than one
		// page shows them as tabs; no page holds the whole of a category any more (Items had 85 rows on one page, Diana 40 in Events).
		List<App> core = List.of(
				new App("General", App.GENERAL, Ui.GRAY, List.of(general, packages, keys)),
				new App("Appearance", App.LOOK, Ui.INDIGO, List.of(appearance, visuals, performance)),
				new App("HUD", App.SCREEN, Ui.PURPLE, List.of(hud, board, tab)),
				new App("GIF HUD", App.GIF_HUD, 0x40C8E0, List.of(gifs)),
				new App("Notifications", App.NOTIFICATIONS, Ui.RED, List.of(notifications)),
				new App("Chat", App.CHAT, Ui.GREEN, List.of(chat)),
				new App("Profiles", App.PROFILES, Ui.INDIGO, List.of()));
		List<App> itemsAndMoney = List.of(
				new App("Items", App.ITEMS, Ui.ORANGE, List.of(inventory, tooltips, items, storage)),
				new App("Money", App.MONEY, Ui.PINK, List.of(trackers, mmm)));
		List<App> player = List.of(new App("Roles", App.ROLES, Ui.PINK, List.of(roles, chroma)));
		List<App> tools = List.of(
				new App("Navigation", App.TRAVEL, Ui.BLUE, dev.skyglass.Preview.MAP ? List.of(nav, itemsPages.map(), waypoints) : List.of(nav, waypoints)),
				new App("Bestiary", App.BESTIARY, Ui.MINT, List.of(bestiary)));
		List<App> isles = List.of(
				new App("Mining", App.MINING, Ui.MINT, List.of(mining)),
				new App("Combat", App.COMBAT, Ui.RED, List.of(combat)),
				new App("Fishing", App.FISHING, Ui.TEAL, List.of(fishing)),
				new App("Farming", App.FARMING, Ui.YELLOW, List.of(farming)),
				new App("Foraging", App.FORAGING, Ui.GREEN, List.of(foraging)),
				new App("Desert", App.DESERT, Ui.ORANGE, List.of(desert)),
				new App("Spider's Den", App.SPIDER, CatalogWorld.SPIDER_COLOR, List.of(spidersDen)), // 6.12.2026
				new App("The End", App.END, Ui.PURPLE, List.of(end)),
				new App("Crimson Isle", App.CRIMSON, Ui.RED, List.of(crimsonIsle)),
				new App("Dungeons", App.DUNGEONS, 0x6E6E73, List.of(dungeons)),
				new App("Events", App.EVENTS, Ui.ORANGE, List.of(events)));
		List<App> more = new ArrayList<>(List.of(
				new App("SkyGlass Pack", App.PACK, Ui.TEAL, List.of(pack)),
				new App("About", App.ABOUT, Ui.GRAY, List.of(about))));
		for (Page p : extra) more.add(new App(p.title, App.EXTRA, p.color, List.of(p)));
		List<App> aiTools = List.of(new App("SkyGlass AI", App.AI, Ui.PURPLE, List.of(ai)), new App("SkyAttribute", App.SKYATTRIBUTE, Ui.PURPLE, List.of(skyAttribute)),
				new App("SkyForge", App.SKYFORGE, Ui.ORANGE, List.of(skyForge)));
		home = List.of(
				new App.Section("SkyGlass", core),
				new App.Section("Items & Money", itemsAndMoney),
				new App.Section("Islands & Skills", isles),
				new App.Section("Tools", tools),
				new App.Section("AI", aiTools),
				new App.Section("You", player),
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

	/** Which of the three looks is set: 1 calm, 2 normal, 3 full; 0 when something differs. */
	static int look(GlassConfig c) {
		if (c.clearSky) for (int i = 1; i <= 3; i++) if (c.effects == i - 1 && c.mood == Math.max(1, i - 1) && c.ambience == i - 1) return i;
		return 0;
	}

	static void look(GlassConfig c, int i) {
		if (i < 1 || i > 3) return;
		c.clearSky = true;
		c.effects = c.ambience = i - 1;
		c.mood = Math.max(1, i - 1);
	}

	static void visualPreset(boolean aurora) {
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

	static String signedOffset(double value) {
		return String.format(Locale.ROOT, "%+.2f", value);
	}

	static void collect(Page p, List<Opt> out) {
		for (Group g : p.groups) {
			for (Opt o : g.opts()) {
				if (o.kind != Opt.Kind.PREVIEW && o.kind != Opt.Kind.INFO) out.add(o);
				if (o.kind == Opt.Kind.LINK && o.page != null) collect(o.page, out);
			}
		}
	}

}
