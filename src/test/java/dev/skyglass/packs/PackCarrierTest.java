package dev.skyglass.packs;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The pack in the jar lands in the resourcepacks folder once, and nothing of the player's is lost. */
class PackCarrierTest {
	@TempDir Path dir;

	private static byte[] bytes(String s) {
		return s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
	}

	private boolean lay(String pack) throws IOException {
		Path p = Files.write(dir.resolve("sum"), bytes(pack));
		return PackCarrier.lay(() -> new ByteArrayInputStream(bytes(pack)), PackCarrier.sum(p), dir.resolve("resourcepacks"), dir.resolve("config/pack.txt"));
	}

	private String there() throws IOException {
		return Files.readString(dir.resolve("resourcepacks").resolve(PackCarrier.NAME));
	}

	@Test void laidOnceAndAnewWithAnUpdate() throws IOException {
		assertTrue(lay("one"));
		assertEquals("one", there());
		assertFalse(lay("one"));
		assertTrue(lay("two"));
		assertEquals("two", there());
		assertFalse(Files.exists(dir.resolve("config/pack-before.zip")), "the one before was ours");
	}

	@Test void aPackPutThereByHandStays() throws IOException {
		lay("one");
		Files.writeString(dir.resolve("resourcepacks").resolve(PackCarrier.NAME), "mine");
		assertFalse(lay("one"));
		assertEquals("mine", there());
		assertTrue(lay("two"), "a new version of the mod brings its pack");
		assertEquals("mine", Files.readString(dir.resolve("config/pack-before.zip")));
	}

	@Test void theSamePackIsOnlyNoted() throws IOException {
		Files.createDirectories(dir.resolve("resourcepacks"));
		Files.writeString(dir.resolve("resourcepacks").resolve(PackCarrier.NAME), "one");
		assertFalse(lay("one"));
		assertFalse(lay("one"));
		assertFalse(Files.exists(dir.resolve("config/pack-before.zip")));
	}

	@Test void aBrokenCopyChangesNothing() throws IOException {
		lay("one");
		assertThrows(IOException.class, () -> PackCarrier.lay(() -> new ByteArrayInputStream(bytes("tw")), "00", dir.resolve("resourcepacks"), dir.resolve("config/pack.txt")));
		assertEquals("one", there());
		try (var l = Files.list(dir.resolve("resourcepacks"))) {
			assertEquals(1, l.count());
		}
	}

	@Test void withoutCatharsisItGetsThePlainDescription() throws IOException {
		Path zip = dir.resolve("full.zip");
		try (var z = new java.util.zip.ZipOutputStream(Files.newOutputStream(zip))) {
			for (String[] e : new String[][] {{"pack.mcmeta", "with conditions"}, {PackCarrier.PLAIN, "plain"}, {"assets/a.txt", "a"}}) {
				z.putNextEntry(new java.util.zip.ZipEntry(e[0]));
				z.write(bytes(e[1]));
				z.closeEntry();
			}
		}
		Path folder = dir.resolve("resourcepacks"), mark = dir.resolve("config/pack.txt");
		assertTrue(PackCarrier.lay(() -> Files.newInputStream(zip), PackCarrier.sum(zip), folder, mark, true));
		assertEquals("plain", entry(folder, "pack.mcmeta"));
		assertEquals("a", entry(folder, "assets/a.txt"));
		assertFalse(PackCarrier.lay(() -> Files.newInputStream(zip), PackCarrier.sum(zip), folder, mark, true), "once");
		assertTrue(PackCarrier.lay(() -> Files.newInputStream(zip), PackCarrier.sum(zip), folder, mark, false), "Catharsis came");
		assertEquals("with conditions", entry(folder, "pack.mcmeta"));
		assertFalse(Files.exists(dir.resolve("config/pack-before.zip")), "both were ours");
	}

	private static String entry(Path folder, String name) throws IOException {
		try (var z = new java.util.zip.ZipFile(folder.resolve(PackCarrier.NAME).toFile())) {
			return new String(z.getInputStream(z.getEntry(name)).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		}
	}
}
