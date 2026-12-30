package dev.skyglass.settings;

import dev.skyglass.pace.Beat;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.skyglass.Edition;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * SkyGlass beside other SkyBlock mods (8.12.2026, asked for): nearly every new player has SkyHanni or Skyblocker already, and SkyGlass put itself on
 * top of them - dozens of things were there twice. What they show stands in their own settings files: those are read (never written), and what would
 * be there twice is asked about once ({@link OtherModsScreen}): only what is missing, everything from SkyGlass, or one switch for each.
 * <p>
 * Which SkyGlass setting is the same as which of theirs: {@code data/other_mods.json}. What was left to another mod is remembered with its name
 * ({@link GlassConfig#leftToOthers}): when that mod is gone, SkyGlass shows it again by itself.
 */
public final class OtherMods {
	private OtherMods() {
	}

	/** Another SkyBlock mod: its id, its name, the file of its settings inside the config folder and a second one ("" for none). */
	record Mod(String id, String name, String file, String more) {
	}

	/** A SkyGlass setting others can show, too: what it needs to show anything ("" for nothing, "a|b": one of them) and, per mod, the places that say "on". */
	record Part(String field, String needs, Map<String, List<String>> theirs) {
	}

	/** One thing in the window: the group it stands in, its name and the settings behind it. */
	record Topic(String group, String what, List<Part> parts) {
	}

	record Table(List<Mod> mods, List<Topic> topics) {
	}

	/** A thing that is there twice: which of its settings, and for each the mods that show it. */
	record Twice(Topic topic, Map<Part, List<Mod>> parts) {
		/** Everyone who shows some of it. */
		List<Mod> by() {
			Set<Mod> all = new LinkedHashSet<>();
			for (List<Mod> m : parts.values()) all.addAll(m);
			return List.copyOf(all);
		}

		boolean on(GlassConfig c) {
			for (Part p : parts.keySet()) if (get(c, p.field())) return true;
			return false;
		}
	}

	// ================================================================================================ the list

	private static Table table;

	static Table table() {
		if (table == null) {
			try (InputStream in = OtherMods.class.getResourceAsStream("/assets/skyglass/data/other_mods.json")) {
				table = table(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("SkyGlass: the list of other SkyBlock mods could not be read", e);
				table = new Table(List.of(), List.of());
			}
		}
		return table;
	}

	static Table table(JsonObject o) {
		List<Mod> mods = new ArrayList<>();
		for (var e : o.getAsJsonObject("mods").entrySet()) {
			JsonObject m = e.getValue().getAsJsonObject();
			mods.add(new Mod(e.getKey(), m.get("name").getAsString(), m.get("file").getAsString(), m.has("more") ? m.get("more").getAsString() : ""));
		}
		List<Topic> topics = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("twice")) {
			JsonObject t = e.getAsJsonObject();
			List<Part> parts = new ArrayList<>();
			for (var p : t.getAsJsonObject("ours").entrySet()) {
				if (Edition.WITHOUT.contains(p.getKey())) continue; // not in this edition: the other mod keeps it
				Map<String, List<String>> theirs = new LinkedHashMap<>();
				String needs = "";
				for (var m : p.getValue().getAsJsonObject().entrySet()) {
					if (m.getKey().equals("needs")) needs = m.getValue().getAsString();
					else if (m.getValue().isJsonArray()) {
						List<String> places = new ArrayList<>();
						for (JsonElement place : m.getValue().getAsJsonArray()) places.add(place.getAsString());
						theirs.put(m.getKey(), List.copyOf(places));
					} else theirs.put(m.getKey(), List.of(m.getValue().getAsString()));
				}
				parts.add(new Part(p.getKey(), needs, theirs));
			}
			if (!parts.isEmpty()) topics.add(new Topic(t.get("group").getAsString(), t.get("what").getAsString(), List.copyOf(parts)));
		}
		return new Table(List.copyOf(mods), List.copyOf(topics));
	}

	// ================================================================================================ the other mods

	private static List<Mod> here;

	/** The mods of the list that run beside SkyGlass (they cannot change while the game does). */
	static List<Mod> here() {
		if (here == null) {
			List<Mod> out = new ArrayList<>();
			for (Mod m : table().mods()) if (FabricLoader.getInstance().isModLoaded(m.id())) out.add(m);
			here = List.copyOf(out);
		}
		return here;
	}

	/** Whether another SkyBlock mod is there at all: the settings have a row for it then. */
	public static boolean any() {
		return !here().isEmpty();
	}

	/** "SkyHanni", "SkyHanni and Skyblocker", "SkyHanni, Skyblocker and 3 more". */
	static String names(List<Mod> mods) {
		if (mods.isEmpty()) return "";
		if (mods.size() == 1) return mods.get(0).name();
		int shown = mods.size() > 3 ? 2 : mods.size() - 1;
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < shown; i++) b.append(i == 0 ? "" : ", ").append(mods.get(i).name());
		return b + " and " + (mods.size() > 3 ? mods.size() - shown + " more" : mods.get(shown).name());
	}

	public static String hereNames() {
		return names(here());
	}

	/** Another mod's settings as they lie on the disk now; null when there are none yet or they cannot be read (then counts how that mod starts). */
	private static JsonElement read(String file) {
		Path p = FabricLoader.getInstance().getConfigDir().resolve(file);
		if (!Files.isRegularFile(p)) return null;
		try (Reader in = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
			return parse(in);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("SkyGlass: {} could not be read, taking how that mod starts", file, e);
			return null;
		}
	}

	/** JSON with comments in it, as SkyOcean and Feesh write it. */
	static JsonElement parse(Reader in) {
		com.google.gson.stream.JsonReader r = new com.google.gson.stream.JsonReader(in);
		r.setStrictness(com.google.gson.Strictness.LENIENT);
		return JsonParser.parseReader(r);
	}

	/** Their files, each read once. */
	private static Function<String, JsonElement> disk() {
		Map<String, JsonElement> read = new HashMap<>();
		return f -> {
			if (!read.containsKey(f)) read.put(f, read(f));
			return read.get(f);
		};
	}

	/** Whether the mod shows it: one of the places says so ("a & b": both). */
	static boolean shows(Mod m, List<String> places, Function<String, JsonElement> files) {
		for (String place : places) {
			boolean all = true;
			for (String one : place.split(" & ")) all &= on(m, one.strip(), files);
			if (all) return true;
		}
		return false;
	}

	private static boolean on(Mod m, String place, Function<String, JsonElement> files) {
		boolean start = place.endsWith("=on");
		if (start) place = place.substring(0, place.length() - 3);
		boolean second = place.startsWith("more:");
		JsonElement root = files.apply(second ? m.more() : m.file());
		List<JsonElement> found = new ArrayList<>();
		if (root != null) walk(root, (second ? place.substring(5) : place).split("\\."), 0, found);
		if (found.isEmpty()) return start; // no settings yet, or another version that keeps them elsewhere: how it starts
		for (JsonElement e : found) if (says(e)) return true;
		return false;
	}

	private static void walk(JsonElement e, String[] way, int at, List<JsonElement> out) {
		if (at == way.length) {
			out.add(e);
			return;
		}
		if (!e.isJsonObject()) return;
		JsonObject o = e.getAsJsonObject();
		if (way[at].equals("*")) for (var x : o.entrySet()) walk(x.getValue(), way, at + 1, out);
		else if (o.has(way[at])) walk(o.get(way[at]), way, at + 1, out);
	}

	/** On: true, a word that is not off, a list or group with something in it. */
	private static boolean says(JsonElement e) {
		if (e.isJsonArray()) return !e.getAsJsonArray().isEmpty();
		if (e.isJsonObject()) return !e.getAsJsonObject().isEmpty();
		if (!(e instanceof JsonPrimitive p)) return false;
		if (p.isBoolean()) return p.getAsBoolean();
		if (p.isNumber()) return p.getAsDouble() != 0;
		return switch (p.getAsString().toLowerCase(Locale.ROOT)) {
			case "", "off", "none", "disabled", "never" -> false;
			default -> true;
		};
	}

	/**
	 * Whether NoammAddons or Odin show this feature themselves (26.12.2026, asked for: nothing twice). Both keep one list of features, each with its name and a
	 * switch. It reads their files: not for the game's thread.
	 */
	public static boolean listed(String feature) {
		return listed("noammaddons", "NoammAddons/config.json", feature) || listed("odin", "odin/odin-config.json", feature);
	}

	private static boolean listed(String mod, String file, String feature) {
		return FabricLoader.getInstance().isModLoaded(mod) && listed(read(file), feature);
	}

	static boolean listed(JsonElement root, String feature) {
		if (root != null && root.isJsonObject()) root = root.getAsJsonObject().get("config");
		if (root == null || !root.isJsonArray()) return false;
		for (JsonElement e : root.getAsJsonArray()) {
			if (!(e instanceof JsonObject o) || !(o.get("name") instanceof JsonPrimitive n) || !n.getAsString().equals(feature)) continue;
			return o.get("enabled") instanceof JsonPrimitive on && on.isBoolean() && on.getAsBoolean();
		}
		return false;
	}

	// ================================================================================================ SkyGlass's settings

	private static final Map<String, Field> FIELDS = new HashMap<>();

	private static Field field(String name) {
		return FIELDS.computeIfAbsent(name, n -> {
			try {
				Field f = GlassConfig.class.getField(n);
				return f.getType() == boolean.class ? f : null;
			} catch (NoSuchFieldException e) {
				return null;
			}
		});
	}

	static boolean get(GlassConfig c, String name) {
		Field f = field(name);
		try {
			return f != null && f.getBoolean(c);
		} catch (IllegalAccessException e) {
			return false;
		}
	}

	static void set(GlassConfig c, String name, boolean on) {
		Field f = field(name);
		try {
			if (f != null) f.setBoolean(c, on);
		} catch (IllegalAccessException ignored) { // a public field
		}
	}

	/** What the setting needs to show anything is on - or was left to another mod with it, and comes back with it. */
	private static boolean has(GlassConfig c, Part p) {
		if (p.needs().isEmpty()) return true;
		for (String n : p.needs().split("\\|")) if (get(c, n) || c.leftToOthers.containsKey(n)) return true;
		return false;
	}

	/** The things these mods show and SkyGlass can show, too; {@code ours}: which of its settings count. */
	static List<Twice> find(Table t, GlassConfig c, Collection<Mod> mods, Function<String, JsonElement> files, Predicate<Part> ours) {
		List<Twice> out = new ArrayList<>();
		for (Topic topic : t.topics()) {
			Map<Part, List<Mod>> parts = new LinkedHashMap<>();
			for (Part p : topic.parts()) {
				if (field(p.field()) == null || !ours.test(p) || !has(c, p)) continue;
				List<Mod> by = new ArrayList<>();
				for (Mod m : mods) {
					List<String> places = p.theirs().get(m.id());
					if (places != null && shows(m, places, files)) by.add(m);
				}
				if (!by.isEmpty()) parts.put(p, List.copyOf(by));
			}
			if (!parts.isEmpty()) out.add(new Twice(topic, parts));
		}
		return out;
	}

	/** What is there twice right now: SkyGlass shows it and one of these mods, too. */
	static List<Twice> twice(Table t, GlassConfig c, Collection<Mod> mods, Function<String, JsonElement> files) {
		return find(t, c, mods, files, p -> get(c, p.field()));
	}

	/** Everything they show that SkyGlass shows, was showing or starts with - to choose from in the settings. */
	static List<Twice> both(Table t, GlassConfig c, GlassConfig start, Collection<Mod> mods, Function<String, JsonElement> files) {
		return find(t, c, mods, files, p -> get(c, p.field()) || c.leftToOthers.containsKey(p.field()) || get(start, p.field()));
	}

	/** Leaves it to the others: off in SkyGlass, and remembered for the day they are gone. */
	static void leave(GlassConfig c, Twice t) {
		for (var e : t.parts().entrySet()) {
			if (!get(c, e.getKey().field())) continue;
			set(c, e.getKey().field(), false);
			StringBuilder ids = new StringBuilder();
			for (Mod m : e.getValue()) ids.append(ids.isEmpty() ? "" : ",").append(m.id());
			c.leftToOthers.put(e.getKey().field(), ids.toString());
		}
	}

	/** SkyGlass shows it (again). */
	static void take(GlassConfig c, Twice t) {
		for (Part p : t.parts().keySet()) {
			set(c, p.field(), true);
			c.leftToOthers.remove(p.field());
		}
	}

	/**
	 * What was left to a mod that is not there any more comes back, and that mod is asked about anew should it return. Something the player
	 * switched on again is simply no longer left to anyone. True when something changed.
	 */
	static boolean comeBack(GlassConfig c, Set<String> ids) {
		boolean changed = c.otherModsAsked.removeIf(id -> !ids.contains(id));
		for (Iterator<Map.Entry<String, String>> it = c.leftToOthers.entrySet().iterator(); it.hasNext();) {
			Map.Entry<String, String> e = it.next();
			boolean gone = true;
			for (String id : e.getValue().split(",")) if (ids.contains(id)) gone = false;
			if (!gone && !get(c, e.getKey())) continue;
			if (gone) set(c, e.getKey(), true);
			it.remove();
			changed = true;
		}
		return changed;
	}

	// ================================================================================================ once at the start

	private static boolean looked;

	public static void init() {
		Beat.end("settings.OtherMods", OtherMods::tick);
	}

	/** Once per start, as soon as the title screen (or a world) is there - after the legit edition's question about the online features. */
	private static void tick(Minecraft mc) {
		if (looked || !Edition.online()) return;
		Screen s = mc.gui.screen();
		if (!(s instanceof TitleScreen) && (s != null || mc.player == null)) return;
		looked = true;
		GlassConfig c = GlassConfig.get();
		Set<String> ids = new LinkedHashSet<>();
		List<Mod> fresh = new ArrayList<>();
		for (Mod m : here()) {
			ids.add(m.id());
			if (!c.otherModsAsked.contains(m.id())) fresh.add(m);
		}
		if (comeBack(c, ids)) GlassConfig.save();
		if (fresh.isEmpty()) return;
		List<Twice> twice = twice(table(), c, fresh, disk());
		if (!twice.isEmpty()) mc.gui.setScreen(new OtherModsScreen(s, fresh, twice, true)); // nothing twice: nothing to ask
	}

	/** The same window from the settings: with everything the other mods show now. */
	public static Screen open(Screen parent) {
		return new OtherModsScreen(parent, here(), both(table(), GlassConfig.get(), GlassConfig.fromJson(GlassConfig.startJson()), here(), disk()), false);
	}
}
