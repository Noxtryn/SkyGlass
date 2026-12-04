package dev.skyglass.packs;

import dev.skyglass.SkyGlass;
import dev.skyglass.data.Download;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Util;

/**
 * Aetherion, the SkyBlock resource pack by Freelocs (2.0, asked for): its own page in the settings says what it needs - the mods
 * Catharsis (the pack is a Catharsis pack) and Entity Texture Features - and has a switch that turns the pack on and off like the game's
 * own resource pack screen does. It is off until you turn it on.
 * <p>
 * The pack is not inside SkyGlass's jar (36 MB; every update would carry it). The first time the switch is turned on, SkyGlass
 * downloads it from GitHub into the resourcepacks folder: a release of its own, {@code aetherion-<version>}, that is never the "latest"
 * one. Only the file with the size and the SHA-256 written down here is kept. A pack put into the folder by hand (any file whose name
 * says "aetherion") is used as it is.
 * <p>
 * A new version of the pack: {@code tools/aetherion_pack.py} builds the download and prints the three lines below; then the page offers
 * "Update Aetherion" to everyone whose pack was downloaded by SkyGlass.
 */
public final class Aetherion {
	private Aetherion() {
	}

	public static final String SKYATTRIBUTE = "https://github.com/Noxtryn/SkyAttribute";
	public static final String CATHARSIS_PAGE = "https://modrinth.com/mod/catharsis";
	public static final String ETF_PAGE = "https://modrinth.com/mod/entitytexturefeatures";

	public static final String VERSION = "0.3.1";
	private static final long SIZE = 38027715L;
	private static final String SHA256 = "20099e42029877e0a1836c4a7057f435958facac5a462613187d379396627271";

	private static final String FILE = "Aetherion-" + VERSION + ".zip";
	private static final String URL = "https://github.com/Noxtryn/SkyGlass/releases/download/aetherion-" + VERSION + "/" + FILE;
	/** The id of this version's download among the game's resource packs. */
	private static final String OURS = "file/" + FILE;
	/** A download of SkyGlass in any version. */
	private static final Pattern DOWNLOAD = Pattern.compile("^file/Aetherion-\\d+(\\.\\d+)*\\.zip$");

	/** A download runs. */
	private static volatile boolean loading;
	/** The pack comes on when the download is in. */
	private static volatile boolean wanted;
	private static volatile long got;
	/** Why the last download was not kept, for the page. */
	private static volatile String failed = "";

	private static PackRepository repo() {
		return Minecraft.getInstance().getResourcePackRepository();
	}

	private static boolean aetherion(String id) {
		return id.toLowerCase(Locale.ROOT).contains("aetherion");
	}

	// ------------------------------------------------------------------------------------------ what is there

	/**
	 * What the game's resource packs hold of Aetherion.
	 *
	 * @param use   the pack the switch means: the one in use, else this version's download, else any other; null when there is none
	 * @param on    one of them is in use
	 * @param has   this version's download is there
	 * @param older an older download of SkyGlass is there
	 */
	private record Look(String use, boolean on, boolean has, boolean older) {
	}

	private static Look look;
	private static long lookAt;

	/** The page asks several times per frame while it is open: looked up four times a second, and anew after every change here. */
	private static Look look() {
		long now = System.currentTimeMillis();
		Look l = look;
		if (l != null && now - lookAt < 250) return l;
		PackRepository r = repo();
		Collection<String> picked = r.getSelectedIds();
		String use = null;
		int best = 0;
		boolean on = false, has = false, older = false;
		for (Pack p : r.getAvailablePacks()) {
			String id = p.getId();
			if (!aetherion(id)) continue;
			boolean inUse = picked.contains(id);
			on |= inUse;
			if (id.equals(OURS)) has = true;
			else if (DOWNLOAD.matcher(id).matches()) older = true;
			int rank = inUse ? 3 : id.equals(OURS) ? 2 : 1;
			if (rank > best) {
				best = rank;
				use = id;
			}
		}
		lookAt = now;
		return look = new Look(use, on, has, older);
	}

	public static boolean found() {
		return look().use != null;
	}

	public static boolean on() {
		return look().on;
	}

	/** The switch shows on while the pack it was turned on for is still coming. */
	public static boolean coming() {
		return loading && wanted;
	}

	/** An older download of SkyGlass is there and this version's is not: the page offers the update. */
	public static boolean outdated() {
		Look l = look();
		return l.older && !l.has && !loading;
	}

	public static String status() {
		if (loading) return "Downloading " + Math.min(99, got * 100 / SIZE) + "%";
		if (!failed.isEmpty()) return failed;
		Look l = look();
		if (l.use == null) return "Not downloaded yet · " + Math.round(SIZE / 1048576.0) + " MB";
		String now = l.on ? "On" : "Off";
		return l.older && !l.has ? now + " · " + VERSION + " is out" : now;
	}

	// ------------------------------------------------------------------------------------------ on and off

	/**
	 * The switch. On: the pack that is there comes on; when there is none, it is downloaded first. Off: every Aetherion goes out of
	 * the packs in use (a download that still runs is kept, but it does not come on).
	 */
	public static void set(boolean on) {
		wanted = false;
		failed = "";
		try {
			if (!on) {
				use(null);
				return;
			}
			if (!found()) lookAgain(); // put into the folder by hand while the game runs
			String use = look().use;
			if (use != null) use(use);
			else {
				wanted = true;
				download();
			}
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not switch the Aetherion pack: {}", e.toString());
		}
	}

	/** The button "Update Aetherion": this version's pack comes; it takes the place of the older one when that was on. */
	public static void update() {
		failed = "";
		wanted = on();
		download();
	}

	/**
	 * Puts {@code id} among the packs in use and takes every other Aetherion out (null: all of them). When that changed something the
	 * game loads its resources anew, as its resource pack screen does.
	 */
	private static void use(String id) {
		PackRepository r = repo();
		boolean changed = false;
		for (String other : List.copyOf(r.getSelectedIds())) {
			if (!other.equals(id) && aetherion(other)) changed |= r.removePack(other);
		}
		if (id != null && !r.getSelectedIds().contains(id)) changed |= r.addPack(id);
		look = null;
		if (changed) Minecraft.getInstance().options.updateResourcePacks(r);
	}

	/** Reads the resourcepacks folder again. */
	private static void lookAgain() {
		try {
			repo().reload();
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not read the resource packs again: {}", e.toString());
		}
		look = null;
	}

	// ------------------------------------------------------------------------------------------ the download

	private static void download() {
		if (loading) return;
		loading = true;
		got = 0;
		Path target = Minecraft.getInstance().getResourcePackDirectory().resolve(FILE);
		String agent = "SkyGlass/" + SkyGlass.version() + " (Fabric mod)";
		Thread t = new Thread(() -> {
			try {
				Download.fetch(URL, target, SIZE, SHA256, agent, n -> got = n);
				Minecraft.getInstance().execute(Aetherion::arrived);
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Could not download Aetherion: {}", e.toString());
				failed = "The download failed - try again";
				wanted = false;
				loading = false;
			}
		}, "SkyGlass Aetherion");
		t.setDaemon(true);
		t.start();
	}

	/** The download is in the folder (on the game's thread): the game learns of it, and it comes on when that was asked for. */
	private static void arrived() {
		boolean on = wanted;
		wanted = false;
		loading = false;
		try {
			lookAgain();
			Look l = look();
			if (!l.has) {
				failed = "Downloaded - turn it on in the game's resource packs";
				return;
			}
			if (on || l.on) use(OURS);
			// an older download went out of use just now: its file goes once the game has let go of it
			if (l.older) CompletableFuture.delayedExecutor(20, TimeUnit.SECONDS).execute(() -> Minecraft.getInstance().execute(Aetherion::sweep));
		} catch (RuntimeException e) {
			SkyGlass.LOGGER.warn("Could not turn the Aetherion pack on: {}", e.toString());
		}
	}

	/** After an update: the older downloads of SkyGlass that are not in use go (a file the game still holds stays until the next update). */
	private static void sweep() {
		Path dir = Minecraft.getInstance().getResourcePackDirectory();
		if (!Files.isRegularFile(dir.resolve(FILE))) return;
		Collection<String> picked = repo().getSelectedIds();
		boolean gone = false;
		try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "Aetherion-*.zip")) {
			for (Path p : files) {
				String id = "file/" + p.getFileName();
				if (id.equals(OURS) || !DOWNLOAD.matcher(id).matches() || picked.contains(id)) continue;
				try {
					gone |= Files.deleteIfExists(p);
				} catch (IOException e) {
					// still held by the game
				}
			}
		} catch (IOException e) {
			// the folder cannot be read: nothing to tidy
		}
		if (gone) lookAgain();
	}

	// ------------------------------------------------------------------------------------------ the rest of the page

	public static void openFolder() {
		dev.skyglass.util.Mc.openPath(Minecraft.getInstance().getResourcePackDirectory());
	}

	public static boolean hasCatharsis() {
		return FabricLoader.getInstance().isModLoaded("catharsis");
	}

	public static boolean hasEtf() {
		return FabricLoader.getInstance().isModLoaded("entity_texture_features");
	}

	public static String catharsis() {
		return hasCatharsis() ? "Installed" : "Missing";
	}

	public static String etf() {
		return hasEtf() ? "Installed" : "Missing";
	}
}
