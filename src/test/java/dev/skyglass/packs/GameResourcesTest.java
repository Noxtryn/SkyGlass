package dev.skyglass.packs;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import org.junit.jupiter.api.Test;

/**
 * What SkyGlass brings along for the game itself (its packs, models and the picture filter) fits the Minecraft it is built for. 8.12.2026: 26.4 renamed a shader
 * the filter uses and counts packs from 104 on - and the game takes a pack that says it is older out of the list without a word.
 */
class GameResourcesTest {
	private static Path root() throws Exception {
		return Path.of(GameResourcesTest.class.getResource("/fabric.mod.json").toURI()).getParent();
	}

	private static List<Path> files(String in, String ending) throws Exception {
		Path dir = root().resolve(in);
		if (!Files.isDirectory(dir)) return List.of();
		try (Stream<Path> all = Files.walk(dir)) {
			return all.filter(p -> p.getFileName().toString().endsWith(ending)).toList();
		}
	}

	private static JsonObject json(Path p) throws Exception {
		return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
	}

	private static long format(JsonElement e) {
		JsonArray a = e.isJsonArray() ? e.getAsJsonArray() : null;
		return a == null ? e.getAsInt() * 1000L : a.get(0).getAsInt() * 1000L + a.get(1).getAsInt();
	}

	@Test
	void packsAreForThisMinecraft() throws Exception {
		long game = SharedConstants.RESOURCE_PACK_FORMAT_MAJOR * 1000L + SharedConstants.RESOURCE_PACK_FORMAT_MINOR;
		JsonObject pack = null;
		try (var in = GameResourcesTest.class.getResourceAsStream(PackCarrier.ZIP)) {
			if (in == null) return; // this build carries no pack
			try (var zip = new java.util.zip.ZipInputStream(in)) {
				for (var e = zip.getNextEntry(); e != null && pack == null; e = zip.getNextEntry()) {
					if (e.getName().equals("pack.mcmeta")) pack = JsonParser.parseString(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("pack");
				}
			}
		}
		assertTrue(pack != null, "the carried pack has no pack.mcmeta");
		assertTrue(format(pack.get("min_format")) <= game && game <= format(pack.get("max_format")), "the carried pack is not for resource format " + game / 1000 + "." + game % 1000);
	}

	/** In the game, in SkyGlass itself or in one of its packs. */
	private static boolean there(String id, String kind, String ending) throws Exception {
		String[] a = id.contains(":") ? id.split(":", 2) : new String[] {"minecraft", id};
		String path = "assets/" + a[0] + "/" + kind + "/" + a[1] + ending;
		if (GameResourcesTest.class.getResource("/" + path) != null) return true;
		Path packs = root().resolve("resourcepacks");
		if (!Files.isDirectory(packs)) return false;
		try (Stream<Path> all = Files.list(packs)) {
			return all.anyMatch(p -> Files.exists(p.resolve(path)));
		}
	}

	@Test
	void shadersOfTheFilterExist() throws Exception {
		for (Path p : files("assets/skyglass/post_effect", ".json")) {
			for (JsonElement pass : json(p).getAsJsonArray("passes")) {
				for (String[] kind : new String[][] {{"vertex_shader", ".vsh"}, {"fragment_shader", ".fsh"}}) {
					String id = pass.getAsJsonObject().get(kind[0]).getAsString();
					assertTrue(there(id, "shaders", kind[1]), p.getFileName() + ": no " + kind[0] + " " + id + " in this Minecraft");
				}
			}
		}
	}

	@Test
	void parentsOfTheModelsExist() throws Exception {
		List<String> missing = new ArrayList<>();
		List<Path> models = new ArrayList<>(files("assets/skyglass/models", ".json"));
		for (Path p : files("resourcepacks", ".json")) if (p.toString().replace(java.io.File.separatorChar, '/').contains("/models/")) models.add(p);
		for (Path p : models) {
			JsonElement parent = json(p).get("parent");
			if (parent == null || parent.getAsString().startsWith("builtin/") || parent.getAsString().startsWith("minecraft:builtin/")) continue;
			if (!there(parent.getAsString(), "models", ".json")) missing.add(p.getFileName() + " -> " + parent.getAsString());
		}
		assertTrue(!models.isEmpty(), "no models");
		assertTrue(missing.isEmpty(), "parents this Minecraft does not have: " + missing);
	}
}
