package dev.skyglass.packs;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.pace.Beat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * The SkyGlass Pack inside the mod (1.1.2027, asked for in place of the three small packs that came with it): a build made with -Ppack carries the
 * zip, and at the start of the game it is laid into the resourcepacks folder before the game looks there. So it is the same pack, under the same name
 * and with the same stored choices, as if the player had put it there.
 * <p>
 * It is written once per pack, not per start: config/skyglass/pack.txt remembers which one. A pack put there by hand afterwards stays.
 * <p>
 * The options of the pack are Catharsis's: without that mod the game cannot read the pack's description. For such a game the copy gets the plain
 * description that lies in the zip as well ({@link #PLAIN}); then it is the menu icons alone.
 */
public final class PackCarrier {
	private PackCarrier() {
	}

	static final String ZIP = "/skyglass-pack.zip", SUM = "/skyglass-pack.txt", NAME = "SkyGlass Pack.zip", PLAIN = "pack-plain.mcmeta";

	/** Opens the zip in the jar. */
	interface Source {
		InputStream open() throws IOException;
	}

	/** The sum of the pack in this jar, or null when it carries none. */
	static String carried() {
		try (InputStream in = PackCarrier.class.getResourceAsStream(SUM)) {
			return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
		} catch (IOException e) {
			return null;
		}
	}

	public static boolean carries() {
		return carried() != null;
	}

	static boolean lay(Source source, String sum, Path folder, Path mark) throws IOException {
		return lay(source, sum, folder, mark, false);
	}

	/**
	 * Lays the pack into the folder if this one was not there yet. A file of that name that is not from here is kept beside the mark. True: written.
	 * The mark: the sum of the carried pack (with " plain" behind it for a game without Catharsis), and in a second line the sum of the file as written.
	 */
	static boolean lay(Source source, String carried, Path folder, Path mark, boolean plain) throws IOException {
		Path pack = folder.resolve(NAME);
		String[] marked = (Files.isRegularFile(mark) ? Files.readString(mark, StandardCharsets.UTF_8).trim() : "").split("\\R");
		String last = marked[0].trim(), written = marked.length > 1 ? marked[1].trim() : last, sum = plain ? carried + " plain" : carried;
		boolean there = Files.isRegularFile(pack);
		if (there && sum.equals(last)) return false;
		Files.createDirectories(folder);
		Files.createDirectories(mark.toAbsolutePath().getParent());
		if (there) {
			String now = sum(pack);
			if (!plain && now.equals(sum)) {
				Files.writeString(mark, sum, StandardCharsets.UTF_8);
				return false;
			}
			if (!now.equals(written)) Files.copy(pack, mark.resolveSibling("pack-before.zip"), StandardCopyOption.REPLACE_EXISTING);
		}
		Path fresh = folder.resolve(NAME + ".new");
		try {
			try (InputStream in = source.open()) {
				Files.copy(in, fresh, StandardCopyOption.REPLACE_EXISTING);
			}
			if (!sum(fresh).equals(carried)) throw new IOException("the copy is not whole");
			if (plain) plain(fresh);
			written = sum(fresh);
			Files.move(fresh, pack, StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(fresh);
		}
		Files.writeString(mark, plain ? sum + "\n" + written : sum, StandardCharsets.UTF_8);
		return true;
	}

	/** Puts the plain description in the place of the one with Catharsis's conditions; a pack without one stays as it is. */
	private static void plain(Path zip) throws IOException {
		try (FileSystem in = FileSystems.newFileSystem(java.net.URI.create("jar:" + zip.toUri()), java.util.Map.of())) {
			Path p = in.getPath("/" + PLAIN);
			if (Files.exists(p)) Files.copy(p, in.getPath("/pack.mcmeta"), StandardCopyOption.REPLACE_EXISTING);
		}
	}

	static String sum(Path file) throws IOException {
		try (InputStream in = Files.newInputStream(file)) {
			MessageDigest d = MessageDigest.getInstance("SHA-256");
			byte[] part = new byte[1 << 16];
			for (int n; (n = in.read(part)) > 0;) d.update(part, 0, n);
			return HexFormat.of().formatHex(d.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
	}

	/** Once: the pack that came with the mod is switched on. After that the game's list and the switch decide. */
	private static void offer(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (cfg.skyGlassPackOffered || mc.gui.overlay() != null || mc.getResourcePackRepository() == null) return;
		cfg.skyGlassPackOffered = true;
		GlassConfig.save();
		if (!SkyGlassPack.on()) SkyGlassPack.set(true);
	}

	/** At the start of the mod: the game makes its list of packs after that. */
	public static void init() {
		String sum = carried();
		if (sum == null) return;
		try {
			if (lay(() -> PackCarrier.class.getResourceAsStream(ZIP), sum, FabricLoader.getInstance().getGameDir().resolve("resourcepacks"), GlassConfig.dir().resolve("pack.txt"), !SkyGlassPack.hasCatharsis()))
				SkyGlass.LOGGER.info("The SkyGlass Pack of this version is in the resourcepacks folder");
		} catch (IOException | RuntimeException e) {
			SkyGlass.LOGGER.warn("The SkyGlass Pack could not be laid into the resourcepacks folder: {}", e.toString());
		}
		Beat.end("packs.PackCarrier", PackCarrier::offer);
	}
}
