package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 26.12.2026: the file with the pages is written in pieces, and stays the file it was. */
class PageFileTest {
	@TempDir
	Path dir;

	private static JsonObject page(String title) {
		JsonObject o = new JsonObject();
		o.addProperty("title", title);
		o.addProperty("rows", 6);
		return o;
	}

	/** The way every SkyGlass before read it: the whole file at once. */
	private static JsonObject whole(Path f) throws IOException {
		try (var r = new InputStreamReader(new GZIPInputStream(Files.newInputStream(f)), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(r).getAsJsonObject();
		}
	}

	private static Map<String, String> read(Path f) throws IOException {
		Map<String, String> m = new LinkedHashMap<>();
		new PageFile(f).read((k, o) -> m.put(k, o.get("title").getAsString()));
		return m;
	}

	/** As it was packed until 6.5. */
	private static void old(Path f, String json) throws IOException {
		try (var z = new GZIPOutputStream(Files.newOutputStream(f))) {
			z.write(json.getBytes(StandardCharsets.UTF_8));
		}
	}

	@Test
	void whatIsWrittenIsOneFileOfTheSameKind() throws Exception {
		Path f = dir.resolve("a.json.gz");
		PageFile p = new PageFile(f);
		p.fetch();
		p.write();
		assertEquals(0, whole(f).getAsJsonObject("pages").size(), "no page yet");
		for (int i = 1; i <= 40; i++) p.put("ec:" + i, page("Grün \"" + i + "\" <b>"));
		p.write();
		JsonObject w = whole(f);
		assertEquals(1, w.get("version").getAsInt());
		assertEquals(40, w.getAsJsonObject("pages").size());
		assertEquals("Grün \"17\" <b>", w.getAsJsonObject("pages").getAsJsonObject("ec:17").get("title").getAsString());
		assertEquals("Grün \"40\" <b>", read(f).get("ec:40"));
		assertFalse(Files.exists(dir.resolve("a.json.gz.tmp")));
	}

	@Test
	void onePageChangesAndTheOthersStay() throws Exception {
		Path f = dir.resolve("b.json.gz");
		old(f, "{\"version\":1,\"pages\":{\"ec:1\":{\"title\":\"one\"},\"ec:2\":{\"title\":\"two\"},\"bp:1\":{\"title\":\"bag\"}},\"later\":[1,2]}");
		PageFile p = new PageFile(f);
		p.fetch(); // a save that comes before anybody looked into the file
		p.put("ec:2", page("new"));
		p.remove("bp:1");
		p.write();
		assertEquals("{ec:1=one, ec:2=new}", read(f).toString());
		p.put("ec:3", page("three"));
		p.write();
		assertEquals("{ec:1=one, ec:2=new, ec:3=three}", read(f).toString());
		p.clear();
		p.write();
		assertEquals("{}", read(f).toString());
	}

	/** Read again for the game after a save: the page written since stays the newer one in the file. */
	@Test
	void whatWasWrittenSinceIsNewer() throws Exception {
		Path f = dir.resolve("c.json.gz");
		old(f, "{\"version\":1,\"pages\":{\"ec:1\":{\"title\":\"old\"},\"ec:2\":{\"title\":\"two\"}}}");
		PageFile p = new PageFile(f);
		p.put("ec:1", page("fresh"));
		Map<String, String> seen = new LinkedHashMap<>();
		p.read((k, o) -> seen.put(k, o.get("title").getAsString()));
		assertEquals(2, seen.size(), "the game hears of every page");
		p.write();
		assertEquals("{ec:1=fresh, ec:2=two}", read(f).toString());
	}

	@Test
	void aBrokenFileIsKeptBeside() throws Exception {
		Path f = dir.resolve("d.json.gz");
		StringBuilder big = new StringBuilder("{\"version\":1,\"pages\":{");
		for (int i = 0; i < 3000; i++) big.append(i == 0 ? "" : ",").append("\"ec:").append(i).append("\":{\"title\":\"").append(Integer.toHexString(i * 7919)).append("\"}");
		old(f, big + "}}");
		byte[] all = Files.readAllBytes(f), half = java.util.Arrays.copyOf(all, all.length / 2);
		Files.write(f, half);
		PageFile p = new PageFile(f);
		assertThrows(IOException.class, p::fetch);
		assertTrue(p.size() > 100, "what could be read stays");
		assertArrayEquals(half, Files.readAllBytes(dir.resolve("d.json.gz.broken")));
		p.fetch(); // not a second time
		p.write();
		assertEquals(p.size(), read(f).size());
		Files.writeString(f, "no gzip at all");
		assertThrows(IOException.class, new PageFile(f)::fetch);
	}

	@Test
	void aLinkStaysALink() throws Exception {
		Path real = dir.resolve("real.json.gz"), link = dir.resolve("e.json.gz");
		old(real, "{\"version\":1,\"pages\":{}}");
		try {
			Files.createSymbolicLink(link, real);
		} catch (IOException | UnsupportedOperationException e) {
			return; // Windows without the right to
		}
		PageFile p = new PageFile(link);
		p.fetch();
		p.put("ec:1", page("one"));
		p.write();
		assertTrue(Files.isSymbolicLink(link));
		assertEquals("{ec:1=one}", read(real).toString());
	}
}
