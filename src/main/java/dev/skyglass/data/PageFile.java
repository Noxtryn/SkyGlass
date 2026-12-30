package dev.skyglass.data;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The file with the pages of one profile (26.12.2026). It used to be packed whole at every save: 270 pages for one that had changed. Now each page is
 * packed on its own and kept packed, so a save packs only what is new and writes the rest as it is.
 * <p>
 * To a reader nothing changed: packed pieces one after the other are one gzip file, and what comes out is the same JSON as before, so an older SkyGlass
 * reads it too. One thread at a time ({@link PageStore}'s own); it knows nothing of the game.
 */
final class PageFile {
	private static final Gson GSON = new Gson();
	private static final byte[] START = pack("{\"version\":1,\"pages\":{"), COMMA = pack(","), END = pack("}}");

	private final Path file;
	private final Map<String, byte[]> pages = new LinkedHashMap<>();
	private boolean fetched;

	PageFile(Path file) {
		this.file = file;
	}

	/**
	 * Every page of the file, one after the other (never all of them unpacked at once), each to {@code each}. One that was written since stays as it is
	 * here; a file that cannot be read to its end is kept beside, as the next save writes a new one.
	 */
	void read(BiConsumer<String, JsonObject> each) throws IOException {
		fetched = true;
		if (!Files.exists(file)) return;
		try (JsonReader r = new JsonReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(file), 1 << 16), StandardCharsets.UTF_8))) {
			r.beginObject();
			while (r.hasNext()) {
				if (!r.nextName().equals("pages")) {
					r.skipValue();
					continue;
				}
				r.beginObject();
				while (r.hasNext()) {
					String key = r.nextName();
					JsonObject page = JsonParser.parseReader(r).getAsJsonObject();
					if (!pages.containsKey(key)) pages.put(key, pack(entry(key, page)));
					each.accept(key, page);
				}
				r.endObject();
			}
			r.endObject();
		} catch (IOException | IllegalStateException | com.google.gson.JsonParseException e) {
			Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			throw e instanceof IOException io ? io : new IOException("not a page file", e);
		}
	}

	/** Has to come before the first change: a save writes the whole file, so the pages already in it have to be here. */
	void fetch() throws IOException {
		if (!fetched) read((key, page) -> {
		});
	}

	void put(String key, JsonObject page) {
		pages.put(key, pack(entry(key, page)));
	}

	void remove(String key) {
		pages.remove(key);
	}

	void clear() {
		pages.clear();
		fetched = true; // what is in the file does not count any more
	}

	int size() {
		return pages.size();
	}

	/** Beside the old one first, then in its place: whoever pulls the plug keeps the old file, never half a one. */
	void write() throws IOException {
		Path to = Files.exists(file) ? file.toRealPath() : file; // a link stays a link
		Path part = to.resolveSibling(to.getFileName() + ".tmp"); // by this ending, what copies the folder knows that it is not finished
		try (OutputStream out = new java.io.BufferedOutputStream(Files.newOutputStream(part), 1 << 16)) {
			out.write(START);
			boolean first = true;
			for (byte[] p : pages.values()) {
				if (!first) out.write(COMMA);
				first = false;
				out.write(p);
			}
			out.write(END);
		}
		try {
			Files.move(part, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static String entry(String key, JsonObject page) {
		return GSON.toJson(key) + ":" + GSON.toJson(page);
	}

	private static byte[] pack(String text) {
		ByteArrayOutputStream b = new ByteArrayOutputStream(Math.max(64, text.length() / 6));
		try (GZIPOutputStream z = new GZIPOutputStream(b, 1 << 13)) {
			z.write(text.getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e); // into memory: does not happen
		}
		return b.toByteArray();
	}
}
