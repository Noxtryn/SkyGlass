package dev.skyglass.update;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

/**
 * The second half of SkyGlass's updater (1.59.38): run by the updater in a Java of its own when Minecraft closes, with only the JDK (no
 * Minecraft, no Fabric) - copied out of the mod's jar first, because the jar it replaces must not be in use. It waits until the game is
 * gone, moves the old SkyGlass jar out of mods (into the update folder's "old"), then copies the new one in. Never two SkyGlass jars: the
 * new one goes in only once the old one is out; if that does not work within ten minutes, nothing changes. A copy that went wrong puts the
 * old one back. Everything it does is written to update.log.
 * <p>
 * Arguments: the game's process id, the old jar in mods, the new jar in the update folder, the log file.
 */
public final class Swap {
	private Swap() {
	}

	public static void main(String[] a) {
		if (a.length < 4) return;
		Path log = Path.of(a[3]);
		try {
			long pid = Long.parseLong(a[0]);
			Path oldJar = Path.of(a[1]), newJar = Path.of(a[2]);
			log(log, "waiting for the game (pid " + pid + ") to close");
			ProcessHandle.of(pid).ifPresent(h -> h.onExit().join());
			Thread.sleep(2000);
			if (!Files.isRegularFile(newJar)) {
				log(log, "new jar missing - nothing changed");
				return;
			}
			Path target = oldJar.getParent().resolve(newJar.getFileName());
			Path backup = newJar.getParent().resolve("old").resolve(oldJar.getFileName());
			long deadline = System.currentTimeMillis() + 10 * 60_000;
			while (Files.exists(oldJar)) {
				try {
					Files.createDirectories(backup.getParent());
					Files.move(oldJar, backup, StandardCopyOption.REPLACE_EXISTING);
					log(log, "old " + oldJar.getFileName() + " -> " + backup.getParent());
				} catch (IOException e) {
					if (System.currentTimeMillis() > deadline) {
						log(log, "gave up: the old jar is still in use (" + e + ") - the new one was NOT copied");
						return;
					}
					Thread.sleep(3000);
				}
			}
			try {
				Files.copy(newJar, target, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				log(log, "could not copy the new jar (" + e + ") - the old one goes back");
				restore(backup, oldJar, log);
				return;
			}
			if (!Arrays.equals(sha256(newJar), sha256(target))) {
				log(log, "the copy of " + target.getFileName() + " differs - the old one goes back");
				Files.deleteIfExists(target);
				restore(backup, oldJar, log);
				return;
			}
			log(log, "installed " + target.getFileName() + ", hash ok");
			Files.deleteIfExists(newJar);
			dropOlder(backup);
		} catch (Exception e) {
			log(log, "failed: " + e);
		}
	}

	/** Of the jars kept in "old" only the one just replaced stays (4.10: before, every update left one more there). */
	private static void dropOlder(Path keep) {
		try (java.util.stream.Stream<Path> s = Files.list(keep.getParent())) {
			for (Path p : (Iterable<Path>) s::iterator) {
				if (p.equals(keep) || !Files.isRegularFile(p)) continue;
				try {
					Files.delete(p);
				} catch (IOException ignored) {
					// in use: the next update takes it
				}
			}
		} catch (IOException ignored) {
			// nothing to tidy
		}
	}

	private static void restore(Path backup, Path oldJar, Path log) {
		try {
			Files.move(backup, oldJar, StandardCopyOption.REPLACE_EXISTING);
			log(log, "the old jar is back in mods");
		} catch (IOException e) {
			log(log, "could not put the old jar back (" + e + ") - it is in " + backup.getParent());
		}
	}

	static byte[] sha256(Path p) throws Exception {
		MessageDigest md = MessageDigest.getInstance("SHA-256");
		try (InputStream in = Files.newInputStream(p)) {
			byte[] buf = new byte[1 << 16];
			for (int n; (n = in.read(buf)) > 0;) md.update(buf, 0, n);
		}
		return md.digest();
	}

	private static void log(Path log, String line) {
		try {
			Files.writeString(log, "[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "] " + line + System.lineSeparator(),
					StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException ignored) {
			// nowhere to write: the swap goes on without a log
		}
	}
}
