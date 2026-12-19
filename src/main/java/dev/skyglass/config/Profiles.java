package dev.skyglass.config;
import java.util.Map.Entry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Profiles (2.4, docs/SETTINGS-DASHBOARD.md): whole sets of settings - "Main", "Streaming", "Ironman" - switched with one click in the
 * settings. A profile holds every setting (features, look, HUD places, keys, shortcuts); what belongs to the player stays the same in all
 * of them ({@link #DATA}: slayer bests and levels, the accessory bag, pets, friends, learned warps, menu titles and the soft cheats'
 * lock). Files: {@code config/skyglass/profiles.json} (the list and the active one) and {@code profiles/<id>.json} each. config.json
 * stays the running config, so everything else reads it as before.
 */
public final class Profiles {
	private Profiles() {
	}

	/** One profile in the list. */
	public static final class Profile {
		public String id;
		public String name;
		public int color;

		Profile(String id, String name, int color) {
			this.id = id;
			this.name = name;
			this.color = color;
		}
	}

	private static final class Index {
		String active = "main";
		List<Profile> list = new ArrayList<>();
	}

	/** The player's own data: never part of a profile, the same whichever is active. */
	static final Set<String> DATA = Set.of(
		"accessoryBag",
		"accessoryPages",
		"backpackTitle",
		"enderChestTitle",
		"equipmentSetsTitle",
		"equipmentSlots",
		"equipmentTitle",
		"fairySoulTextures",
		"friends",
		"hinted",
		"honeyhives",
		"learntContacts",
		"learntWarps",
		"cakeYears",
		"localTimecharms",
		"readyAgain",
		"markedPlayers",
		"cakeClaimed",
		"stonksBid",
		"stonksBidAt",
		"stonksWarnedRound",
		"effectSeconds",
		"carnivalDay",
		"loadoutArmorLine",
		"loadoutEquipmentLine",
		"loadoutExtraLines",
		"loadoutTitle",
		"petItems",
		"searchHistory",
		"slayerBest",
		"slayerGoals",
		"slayerLevels",
		"softCheats",
		"storageTitle",
		"wardrobeTitle",
		"favoriteSets",
		"rev",
		"favoritePages",
		"reforgeTargets",
		"aiPetName",
		"rolesNoticed"
	);

	/** The colours a profile can have (a new one gets the next in turn). */
	public static final int[] COLORS = {0x0A84FF, 0x30D158, 0xFF9F0A, 0xBF5AF2, 0xFF375F, 0x64D2FF, 0xFFD60A, 0x8E8E93};

	/** What a new profile starts from. */
	public enum Template {
		COPY("Copy of this one", "Everything as it is now"),
		START("Start settings", "How SkyGlass starts for a new player"),
		MINIMAL("Minimal", "Only what every player needs"),
		STREAMING("Streaming", "Streamer mode on, no effects"),
		IRONMAN("Ironman", "NPC prices only");

		public final String label, note;

		Template(String label, String note) {
			this.label = label;
			this.note = note;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Index index;

	private static Path dir() {
		Path p = GlassConfig.dir().resolve("profiles");
		try {
			Files.createDirectories(p);
		} catch (Exception ignored) {
		}
		return p;
	}

	private static Path file(String id) {
		return dir().resolve(id.replaceAll("[^a-z0-9_-]", "_") + ".json");
	}

	private static Index index() {
		if (index != null) return index;
		Path f = GlassConfig.dir().resolve("profiles.json");
		try {
			if (Files.exists(f)) index = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Index.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read profiles.json", e);
		}
		if (index == null || index.list == null || index.list.isEmpty()) { // the first time: what you have now is "Main"
			index = new Index();
			index.list.add(new Profile("main", "Main", COLORS[0]));
			index.active = "main";
			write("main", settingsOf(GlassConfig.get()));
			writeIndex();
		}
		if (find(index.active) == null) index.active = index.list.get(0).id;
		return index;
	}

	private static void writeIndex() {
		try {
			Files.writeString(GlassConfig.dir().resolve("profiles.json"), GSON.toJson(index), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save profiles.json", e);
		}
	}

	private static void write(String id, JsonObject o) {
		try {
			Files.writeString(file(id), GSON.toJson(o), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save the profile " + id, e);
		}
	}

	private static JsonObject read(String id) {
		try {
			return JsonParser.parseString(Files.readString(file(id), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read the profile " + id, e);
			return null;
		}
	}

	/** The settings of a config without the player's data. */
	static JsonObject settingsOf(GlassConfig c) {
		return strip(GlassConfig.toJson(c));
	}

	private static JsonObject strip(JsonObject o) {
		for (String k : DATA) o.remove(k);
		return o;
	}

	private static Profile find(String id) {
		if (index == null || id == null) return null;
		for (Profile p : index.list) if (p.id.equals(id)) return p;
		return null;
	}

	// ------------------------------------------------------------------------------------------------ asking

	public static List<Profile> list() {
		return List.copyOf(index().list);
	}

	public static Profile active() {
		return find(index().active);
	}

	// ------------------------------------------------------------------------------------------------ changing

	/** Keeps the running settings in the active profile (the settings call it when they close, and before every switch). */
	public static void saveActive() {
		write(index().active, settingsOf(GlassConfig.get()));
	}

	/** Makes a profile the running one: the settings it holds over the player's data that stays. */
	public static void switchTo(String id) {
		Index ix = index();
		if (find(id) == null || id.equals(ix.active)) return;
		saveActive();
		JsonObject target = read(id);
		if (target == null) return;
		apply(target);
		ix.active = id;
		writeIndex();
	}

	/** Puts the settings of a profile over the running config (the player's data stays as it is). */
	private static void apply(JsonObject settings) {
		JsonObject cur = GlassConfig.toJson(GlassConfig.get());
		for (Map.Entry<String, JsonElement> e : settings.entrySet()) if (!DATA.contains(e.getKey())) cur.add(e.getKey(), e.getValue());
		GlassConfig.adopt(GlassConfig.fromJson(cur));
	}

	/** A new profile from a template; it becomes the active one (so you can set it up right away). Returns it. */
	public static Profile create(Template t) {
		Index ix = index();
		saveActive();
		JsonObject s = switch (t) {
			case COPY -> settingsOf(GlassConfig.get());
			case START -> strip(GlassConfig.startJson());
			case MINIMAL -> strip(GlassConfig.essentialsJson());
			case STREAMING -> {
				JsonObject o = settingsOf(GlassConfig.get());
				o.addProperty("streamerMode", true);
				o.addProperty("effects", 0);
				yield o;
			}
			case IRONMAN -> {
				JsonObject o = settingsOf(GlassConfig.get());
				o.addProperty("priceBazaar", false);
				o.addProperty("priceBin", false);
				o.addProperty("priceAvg", false);
				yield o;
			}
		};
		String base = t == Template.COPY ? (active() == null ? "Profile" : active().name) : t.label;
		String id = "p" + Long.toString(System.currentTimeMillis(), 36);
		Profile p = new Profile(id, unique(base), COLORS[ix.list.size() % COLORS.length]);
		ix.list.add(p);
		write(id, s);
		apply(s);
		ix.active = id;
		writeIndex();
		return p;
	}

	/** A name no other profile has: "Streaming", "Streaming 2" ... */
	private static String unique(String base) {
		String n = base;
		for (int i = 2; nameTaken(n); i++) n = base + " " + i;
		return n;
	}

	private static boolean nameTaken(String n) {
		for (Profile p : index().list) if (p.name.equalsIgnoreCase(n)) return true;
		return false;
	}

	public static void rename(String id, String name) {
		Profile p = find(id);
		String n = name == null ? "" : name.strip();
		if (p == null || n.isEmpty() || n.equals(p.name)) return;
		p.name = n.length() > 20 ? n.substring(0, 20) : n;
		writeIndex();
	}

	public static void recolor(String id, int color) {
		Profile p = find(id);
		if (p == null) return;
		p.color = color & 0xFFFFFF;
		writeIndex();
	}

	/** Deletes a profile that is not the active one. */
	public static boolean delete(String id) {
		Index ix = index();
		Profile p = find(id);
		if (p == null || id.equals(ix.active) || ix.list.size() <= 1) return false;
		ix.list.remove(p);
		try {
			Files.deleteIfExists(file(id));
		} catch (Exception ignored) {
		}
		writeIndex();
		return true;
	}
}
