package dev.skyglass.data;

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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
	private static final PageStore INSTANCE = new PageStore(task -> Minecraft.getInstance().execute(task), GlassConfig::dir);
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SkyGlass-IO");
		t.setDaemon(true);
		return t;
	});
	/** Hypixel's line on every way into SkyBlock (it is also hidden from the chat by the filter). */
	private static final Pattern PROFILE_ID = Pattern.compile("^Profile ID: ([0-9a-fA-F-]{32,36})$");

	/** Runs a task on the game's own thread. */
	private final java.util.concurrent.Executor game;
	private final java.util.function.Supplier<Path> dir;
	/** The pages of every profile seen in this run, by "account/profile". */
	private final Map<String, Map<String, PageData>> byProfile = new HashMap<>();
	/** The pages of the profile you are on (while it is not known yet: those seen so far, given to it when it is). */
	private Map<String, PageData> pages = new LinkedHashMap<>();
	private Map<String, PageData> stash;
	/** "account/profile" you are on, or null while Hypixel has not named it yet. */
	private String current;
	/** The profiles whose file was fetched in this run. */
	private final Set<String> loaded = new HashSet<>();
	/** Per profile: which state of each page is in its file ({@link PageData#version}). */
	private final Map<String, Map<String, Long>> written = new HashMap<>();
	/** The files as they are written, one per profile. Only {@link #IO}'s thread touches them. */
	private final Map<String, PageFile> disks = new HashMap<>();
	/** Counts "clear": a file that was still being read then no longer counts. */
	private int clears;
	private boolean dirty;
	/** Counts what comes and goes among the pages shown. */
	private long changes;
	private long lastSave;
	/** The game's registries as last seen in a world: a save as you leave can still write the items. */
	private RegistryAccess regs;

	PageStore(java.util.concurrent.Executor game, java.util.function.Supplier<Path> dir) {
		this.game = game;
		this.dir = dir;
	}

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
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> INSTANCE.finish());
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
		return pages.computeIfAbsent(key, k -> {
			changes++;
			return new PageData(k, rows);
		});
	}

	public Map<String, PageData> all() {
		return pages;
	}

	/** Another number whenever any page is not as it was before: what was worked out from the pages is still right as long as this one stays (26.12.2026). */
	public long version() {
		return changes + PageData.updates;
	}

	public void markDirty() {
		changes++;
		if (stash == null) dirty = true;
	}

	/** Demo screens use their own throw-away pages so that fake data never reaches the real cache. */
	public void enterDemo() {
		if (stash != null) return;
		saveNow();
		stash = pages;
		pages = new LinkedHashMap<>();
		changes++;
	}

	public void exitDemo() {
		if (stash == null) return;
		pages = stash;
		stash = null;
		changes++;
	}

	public void clear() {
		pages.clear();
		changes++;
		if (stash != null) return;
		clears++;
		dirty = false;
		if (current == null || !GlassConfig.get().persistCache) return;
		String profile = current;
		Path f = file(profile);
		written.remove(profile);
		loaded.add(profile); // nothing to fetch from it any more
		IO.execute(() -> {
			PageFile p = disk(profile, f);
			p.clear();
			write(p);
		});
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
		changes++;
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
		return dir.get().resolve("cache-" + key.substring(0, slash) + "-" + key.substring(slash + 1) + ".json.gz");
	}

	private RegistryAccess registries() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) regs = mc.player.registryAccess();
		return regs;
	}

	/**
	 * Fetches the file of the profile you are on, once in a run (nothing while the profile is not known yet). It is read and its items are made beside the
	 * game (26.12.2026: a full one is 14 MB unpacked, the picture stood still for that long); its pages are there a moment later.
	 */
	public void ensureLoaded() {
		Minecraft mc = Minecraft.getInstance();
		if (stash != null || !GlassConfig.get().persistCache || mc.player == null || current == null || !loaded.add(current)) return;
		String profile = current;
		Path f = file(profile);
		RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries());
		int run = clears;
		IO.execute(() -> {
			List<PageData> read = new ArrayList<>();
			try {
				disk(profile, f).read((key, o) -> {
					try {
						read.add(decode(key, o, ops));
					} catch (RuntimeException ex) {
						SkyGlass.LOGGER.warn("Could not read page {}", key, ex); // the others are fine
					}
				});
			} catch (IOException ex) {
				SkyGlass.LOGGER.warn("Could not read page cache", ex); // what was read until then stays
			}
			game.execute(() -> {
				if (run == clears) merge(profile, read);
			});
		});
	}

	/** The pages from the file, back in the game: what was seen since is fresher and stays. */
	private void merge(String profile, List<PageData> read) {
		Map<String, PageData> into = byProfile.computeIfAbsent(profile, x -> new LinkedHashMap<>());
		Map<String, Long> known = written.computeIfAbsent(profile, x -> new HashMap<>());
		int n = 0;
		for (PageData d : read) {
			if (into.putIfAbsent(d.key, d) != null) continue;
			known.put(d.key, d.version);
			n++;
		}
		if (n > 0) SkyGlass.LOGGER.info("Loaded {} cached pages", n);
		changes++;
	}

	static PageData decode(String key, JsonObject o, RegistryOps<JsonElement> ops) {
		PageData d = new PageData(key, o.get("rows").getAsInt());
		d.title = o.get("title").getAsString();
		d.page = o.get("page").getAsInt();
		d.pages = o.get("pages").getAsInt();
		d.time = o.get("time").getAsLong();
		for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("items").entrySet()) {
			int slot = Integer.parseInt(e.getKey());
			if (slot < 0 || slot >= d.stacks.length) continue;
			ItemStack.OPTIONAL_CODEC.parse(ops, e.getValue()).result().ifPresent(s -> d.stacks[slot] = s);
		}
		return d;
	}

	/** A page as it is right now: it is written on another thread while the game goes on (its stacks are copies nobody changes, data/PageData). */
	record Snapshot(String key, String title, int rows, int page, int pages, long time, ItemStack[] stacks) {
		static Snapshot of(PageData d) {
			return new Snapshot(d.key, d.title, d.rows, d.page, d.pages, d.time, d.stacks.clone());
		}

		JsonObject encode(RegistryOps<JsonElement> ops) {
			JsonObject o = new JsonObject();
			o.addProperty("title", title);
			o.addProperty("rows", rows);
			o.addProperty("page", page);
			o.addProperty("pages", pages);
			o.addProperty("time", time);
			JsonObject items = new JsonObject();
			for (int i = 0; i < stacks.length; i++) {
				if (stacks[i].isEmpty()) continue;
				JsonElement enc = ItemStack.OPTIONAL_CODEC.encodeStart(ops, stacks[i]).result().orElse(null);
				if (enc != null) items.add(String.valueOf(i), enc);
			}
			o.add("items", items);
			return o;
		}
	}

	/** Saves if something changed and the last save is old enough. */
	public void tick() {
		if (dirty && System.currentTimeMillis() - lastSave > 10_000) saveNow();
	}

	/**
	 * Writes what changed in the pages of the profile you are on to its file (not while the profile is not known: they wait for it). Here only the
	 * changed pages are noted; packing and writing happens beside the game (26.12.2026: every save packed all pages, up to half a second of still picture
	 * at each turn of a storage page).
	 */
	public void saveNow() {
		RegistryAccess ra = registries();
		if (stash != null || !dirty || !GlassConfig.get().persistCache || current == null || ra == null) return;
		dirty = false;
		lastSave = System.currentTimeMillis();
		Map<String, Long> known = written.computeIfAbsent(current, x -> new HashMap<>());
		List<Snapshot> changed = new ArrayList<>();
		for (PageData d : pages.values()) {
			Long was = known.put(d.key, d.version);
			if (was == null || was != d.version) changed.add(Snapshot.of(d));
		}
		List<String> gone = new ArrayList<>();
		known.keySet().removeIf(k -> !pages.containsKey(k) && gone.add(k));
		if (changed.isEmpty() && gone.isEmpty()) return;
		String profile = current;
		Path f = file(profile);
		RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, ra);
		IO.execute(() -> {
			PageFile p = disk(profile, f);
			try {
				p.fetch();
			} catch (IOException ex) {
				SkyGlass.LOGGER.warn("Could not read page cache", ex);
			}
			for (String k : gone) p.remove(k);
			for (Snapshot s : changed) {
				try {
					p.put(s.key(), s.encode(ops));
				} catch (RuntimeException ex) {
					SkyGlass.LOGGER.warn("Could not encode page {}", s.key(), ex);
				}
			}
			write(p);
		});
	}

	/** Only on the writing thread. */
	private PageFile disk(String profile, Path f) {
		return disks.computeIfAbsent(profile, k -> new PageFile(f));
	}

	private static void write(PageFile p) {
		try {
			p.write();
		} catch (IOException ex) {
			SkyGlass.LOGGER.warn("Could not write page cache", ex); // the next save writes all of it again
		}
	}

	/** The game ends: what is still on its way to the file gets there (two seconds at most). */
	private void finish() {
		saveNow();
		if (!settle(2000)) SkyGlass.LOGGER.warn("The page cache was still being written");
	}

	/** Waits until the writing thread is done with all it was given; false when that takes longer. */
	static boolean settle(long millis) {
		try {
			IO.submit(() -> {
			}).get(millis, java.util.concurrent.TimeUnit.MILLISECONDS);
			return true;
		} catch (InterruptedException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
			return false;
		}
	}

	/**
	 * Leaving the server: what was seen is written, and the profile is not known again until Hypixel names it (another account, another
	 * profile). The pages of every profile stay in memory for this run.
	 */
	public void onDisconnect() {
		saveNow();
		current = null;
		changes++;
		if (stash == null) pages = new LinkedHashMap<>();
	}
}
