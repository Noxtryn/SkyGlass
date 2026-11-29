package dev.skyglass.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.function.LongConsumer;

/**
 * One file from the internet, kept only when it is exactly the file that was meant: its size and its SHA-256 are known beforehand
 * (2.x, for the Aetherion pack). Plain Java, nothing of Minecraft in here: call it on a thread of your own.
 */
public final class Download {
	private Download() {
	}

	/**
	 * Downloads {@code url} to {@code target}, through "name.part" beside it. Throws when the answer is not that file (another size,
	 * another SHA-256, no answer for 30 seconds); then nothing is left behind and a file that was there before is untouched.
	 *
	 * @param progress told the bytes so far while it runs, or null
	 */
	public static void fetch(String url, Path target, long size, String sha256, String agent, LongConsumer progress) throws Exception {
		Path dir = target.toAbsolutePath().getParent();
		Files.createDirectories(dir);
		Path part = dir.resolve(target.getFileName() + ".part");
		HttpURLConnection con = (HttpURLConnection) URI.create(url).toURL().openConnection();
		try {
			con.setConnectTimeout(10_000);
			con.setReadTimeout(30_000);
			con.setRequestProperty("User-Agent", agent);
			if (con.getResponseCode() != 200) throw new IOException("answer " + con.getResponseCode());
			long says = con.getContentLengthLong();
			if (says >= 0 && says != size) throw new IOException("another size: " + says);
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			long got = 0;
			try (InputStream in = con.getInputStream(); OutputStream out = Files.newOutputStream(part)) {
				byte[] buf = new byte[1 << 16];
				for (int n; (n = in.read(buf)) >= 0;) {
					if ((got += n) > size) throw new IOException("more than " + size + " bytes");
					md.update(buf, 0, n);
					out.write(buf, 0, n);
					if (progress != null) progress.accept(got);
				}
			}
			if (got != size) throw new IOException("only " + got + " of " + size + " bytes");
			if (!HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(sha256)) throw new IOException("another SHA-256");
			try {
				Files.move(part, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			con.disconnect();
			try {
				Files.deleteIfExists(part);
			} catch (IOException ignored) {
				// in use: the next download writes over it
			}
		}
	}
}
