package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Session + disk cache of every page that has been opened. Keys look like {@code ec:3}, {@code bp:7},
 * {@code wardrobe:1}, {@code loadout:2}.
 * <p>
 * 5.2 (the owner's wish): <b>one cache per SkyBlock profile.</b> Each profile shows its pages as they were when you closed them or last
 * saw them there - also when you switch profiles in the same game: Hypixel writes "Profile ID: ..." on every way into SkyBlock, and the
 * pages of that profile are shown from then on (the one you left is written first). Its file is
 * {@code cache-<account>-<profile>.json.gz}. Pages seen before the line came belong to the profile it then names. The old file of a
 * whole account ({@code cache-<account>.json.gz}) is left where it is and no longer read: it mixed the profiles.
 */
public final class PageStore {
	private static final PageStore INSTANCE = new PageStore();
	private static final Gson GSON = new Gson();
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SkyGlass-IO");
		t.setDaemon(true);
		return t;
	});
	/** Hypixel's line on every way into SkyBlock (it is also hidden from the chat by the filter). */
	private static final Pattern PROFILE_ID = Pattern.compile("^Profile ID: ([0-9a-fA-F-]{32,36})$");

	/** The pages of every profile seen in this run, by "account/profile". */
	private final Map<String, Map<String, PageData>> byProfile = new HashMap<>();
	/** The pages of the profile you are on (while it is not known yet: those seen so far, given to it when it is). */
	private Map<String, PageData> pages = new LinkedHashMap<>();
	private Map<String, PageData> stash;
	/** "account/profile" you are on, or null while Hypixel has not named it yet. */
	private String current;
	private String loadedFor;
	private boolean dirty;
	private long lastSave;
	/** The game's registries as last seen in a world: a save as you leave can still write the items. */
	private RegistryAccess regs;

	public static PageStore get() {
		return INSTANCE;
	}

	/** The profile line, and leaving a server (what was seen is written first). Call once at start. */
	public static void init() {
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String t = message.getString();
				if (!t.contains("Profile ID")) return;
				String id = profileId(dev.skyglass.util.Rx.noCodes(t).strip());
				if (id != null) INSTANCE.useProfile(id);
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(INSTANCE::onDisconnect));
	}

	/** "Profile ID: 1b2c...": the id without its dashes, lower case; null for any other line. */
	static String profileId(String plain) {
		Matcher m = PROFILE_ID.matcher(plain);
		return m.matches() ? m.group(1).replace("-", "").toLowerCase(java.util.Locale.ROOT) : null;
	}

	/** "account/profile" - the key of a profile's pages (and the two parts of its file's name). */
	static String key(java.util.UUID account, String profile) {
		return account.toString().replace("-", "") + "/" + profile;
	}

	/** 6.12.2026: the id of the profile you are on (without dashes), or null while Hypixel has not named it. */
	public String profileId() {
		return current == null ? null : current.substring(current.indexOf('/') + 1);
	}

	public PageData page(String key) {
		return pages.get(key);
	}

	public PageData getOrCreate(String key, int rows) {
		return pages.computeIfAbsent(key, k -> new PageData(k, rows));
	}

	public Map<String, PageData> all() {
		return pages;
	}

	public void markDirty() {
		if (stash == null) dirty = true;
	}

	/** Demo screens use their own throw-away pages so that fake data never reaches the real cache. */
	public void enterDemo() {
		if (stash != null) return;
		saveNow();
		stash = pages;
		pages = new LinkedHashMap<>();
	}

	public void exitDemo() {
		if (stash == null) return;
		pages = stash;
		stash = null;
	}

	public void clear() {
		pages.clear();
		if (stash == null) {
			dirty = true;
			saveNow();
		}
	}

	/** 5.2: you are on this SkyBlock profile now - its pages are the ones shown from here on. */
	void useProfile(String profile) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || stash != null) return;
		String k = key(mc.player.getUUID(), profile);
		if (k.equals(current)) return;
		if (current != null) saveNow(); // the profile you leave: written as it is now
		Map<String, PageData> seen = current == null ? pages : null; // seen before the profile was known: this profile's
		current = k;
		loadedFor = null;
		pages = byProfile.computeIfAbsent(k, x -> new LinkedHashMap<>());
		if (seen != null && seen != pages && !seen.isEmpty()) {
			for (Map.Entry<String, PageData> e : seen.entrySet()) pages.put(e.getKey(), e.getValue()); // live data is the freshest
			dirty = true;
		}
		SkyGlass.LOGGER.info("Pages of profile {}: {} in memory", profile.substring(0, Math.min(8, profile.length())), pages.size());
		ensureLoaded();
	}

	private Path file(String key) {
		int slash = key.indexOf('/');
		return GlassConfig.dir().resolve("cache-" + key.substring(0, slash) + "-" + key.substring(slash + 1) + ".json.gz");
	}

	private RegistryAccess registries() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) regs = mc.player.registryAccess();
		return regs;
	}

	/** Loads the on-disk cache of the profile you are on, once (nothing while the profile is not known yet). */
	public void ensureLoaded() {
		Minecraft mc = Minecraft.getInstance();
		if (stash != null || !GlassConfig.get().persistCache || mc.player == null || current == null) return;
		if (current.equals(loadedFor)) return;
		loadedFor = current;
		Path f = file(current);
		if (!Files.exists(f)) return;
		int before = pages.size();
		try (Reader r = new InputStreamReader(new GZIPInputStream(Files.newInputStream(f)), StandardCharsets.UTF_8)) {
			JsonObject root = GSON.fromJson(r, JsonObject.class);
			RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries());
			JsonObject pg = root.getAsJsonObject("pages");
			for (Map.Entry<String, JsonElement> e : pg.entrySet()) {
				if (pages.containsKey(e.getKey())) continue; // fresher live data wins
				JsonObject o = e.getValue().getAsJsonObject();
				PageData d = new PageData(e.getKey(), o.get("rows").getAsInt());
				d.title = o.get("title").getAsString();
				d.page = o.get("page").getAsInt();
				d.pages = o.get("pages").getAsInt();
				d.time = o.get("time").getAsLong();
				JsonObject items = o.getAsJsonObject("items");
				for (Map.Entry<String, JsonElement> ie : items.entrySet()) {
					int slot = Integer.parseInt(ie.getKey());
					if (slot < 0 || slot >= d.stacks.length) continue;
					ItemStack.OPTIONAL_CODEC.parse(ops, ie.getValue()).result().ifPresent(s -> d.stacks[slot] = s);
				}
				pages.put(e.getKey(), d);
			}
			SkyGlass.LOGGER.info("Loaded {} cached pages", pages.size() - before);
		} catch (Exception ex) {
			SkyGlass.LOGGER.warn("Could not read page cache", ex);
		}
	}

	/** Saves if something changed and the last save is old enough. */
	public void tick() {
		if (dirty && System.currentTimeMillis() - lastSave > 10_000) saveNow();
	}

	/** Writes the pages of the profile you are on to its own file (not while the profile is not known: they wait for it). */
	public void saveNow() {
		RegistryAccess ra = registries();
		if (stash != null || !dirty || !GlassConfig.get().persistCache || current == null || ra == null) return;
		dirty = false;
		lastSave = System.currentTimeMillis();
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		JsonObject pg = new JsonObject();
		try {
			RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, ra);
			for (PageData d : pages.values()) {
				JsonObject o = new JsonObject();
				o.addProperty("title", d.title);
				o.addProperty("rows", d.rows);
				o.addProperty("page", d.page);
				o.addProperty("pages", d.pages);
				o.addProperty("time", d.time);
				JsonObject items = new JsonObject();
				for (int i = 0; i < d.stacks.length; i++) {
					ItemStack s = d.stacks[i];
					if (s.isEmpty()) continue;
					JsonElement enc = ItemStack.OPTIONAL_CODEC.encodeStart(ops, s).result().orElse(null);
					if (enc != null) items.add(String.valueOf(i), enc);
				}
				o.add("items", items);
				pg.add(d.key, o);
			}
		} catch (Exception ex) {
			SkyGlass.LOGGER.warn("Could not encode page cache", ex);
			return;
		}
		root.add("pages", pg);
		final String json = GSON.toJson(root);
		final Path f = file(current);
		IO.execute(() -> {
			try (Writer w = new java.io.OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(f)), StandardCharsets.UTF_8)) {
				w.write(json);
			} catch (IOException ex) {
				SkyGlass.LOGGER.warn("Could not write page cache", ex);
			}
		});
	}

	/**
	 * Leaving the server: what was seen is written, and the profile is not known again until Hypixel names it (another account, another
	 * profile). The pages of every profile stay in memory for this run.
	 */
	public void onDisconnect() {
		saveNow();
		current = null;
		loadedFor = null;
		if (stash == null) pages = new LinkedHashMap<>();
	}
}
