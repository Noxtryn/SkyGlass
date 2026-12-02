package dev.skyglass.events;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skyglass.roles.Role;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

record DianaProfile(String name, String publicNotice, List<SkyBlock> profiles, JsonObject tracker, List<String> sharedGear, Role role, long play, int achievements) {

	record SkyBlock(String name, String mode, boolean selected, long level, JsonObject mythos, JsonObject bestiary, List<String> armor,
			List<String> equipment, List<String> griffins) {
	}

	static DianaProfile read(JsonObject response) {
		JsonObject publicData = object(response, "skyblock"), user = object(response, "user");
		String notice = switch (string(publicData, "status")) {
			case "ok" -> "";
			case "empty" -> "This player has no public SkyBlock profiles.";
			case "unconfigured" -> "The service has no Hypixel API access.";
			case "limited" -> "Hypixel is rate-limiting profile lookups. Try again shortly.";
			default -> "Hypixel profiles are temporarily unavailable.";
		};
		List<SkyBlock> profiles = new ArrayList<>();
		for (JsonElement element : array(publicData, "profiles")) {
			if (!element.isJsonObject()) continue;
			JsonObject p = element.getAsJsonObject();
			String mode = switch (string(p, "mode")) {
				case "", "normal" -> "Classic";
				case "island" -> "Stranded";
				default -> title(string(p, "mode"));
			};
			List<String> griffins = new ArrayList<>();
			for (JsonElement pet : array(p, "griffin")) {
				if (!pet.isJsonObject()) continue;
				JsonObject g = pet.getAsJsonObject();
				griffins.add(title(string(g, "tier")) + " Griffin" + (flag(g, "active") ? " (active)" : ""));
			}
			profiles.add(new SkyBlock(string(p, "name"), mode, flag(p, "selected"), number(p, "level"), object(p, "mythos"),
					object(p, "bestiary"), equipment(string(p, "armor"), true), equipment(string(p, "equipment"), false), List.copyOf(griffins)));
		}
		profiles.sort(Comparator.comparing(SkyBlock::selected).reversed().thenComparing(SkyBlock::name));
		List<String> sharedGear = new ArrayList<>();
		for (JsonElement item : array(user, "gear")) {
			if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) sharedGear.add(item.getAsString());
		}
		String name = string(response, "name");
		if (!name.matches("[A-Za-z0-9_]{2,16}")) throw new IllegalArgumentException("Invalid profile name");
		return new DianaProfile(name, notice, List.copyOf(profiles), object(user, "diana"), List.copyOf(sharedGear),
				Role.of(string(user, "r")), count(user, "play"), array(user, "ach").size());
	}

	private static List<String> equipment(String base64, boolean reverse) {
		if (base64.isEmpty() || base64.length() > 48_000) return List.of();
		try (ByteArrayInputStream data = new ByteArrayInputStream(Base64.getDecoder().decode(base64))) {
			var items = NbtIo.readCompressed(data, NbtAccounter.create(512 * 1024)).getListOrEmpty("i");
			List<String> names = new ArrayList<>();
			for (int i = 0; i < Math.min(items.size(), 8); i++) {
				CompoundTag tag = items.getCompoundOrEmpty(i).getCompoundOrEmpty("tag");
				String name = tag.getCompoundOrEmpty("display").getStringOr("Name", "");
				if (name.isBlank()) name = title(tag.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", ""));
				name = name.replaceAll("§.|[\\p{Cntrl}]", "").strip();
				if (!name.isEmpty()) names.add(name);
			}
			return List.copyOf(reverse ? names.reversed() : names);
		} catch (IOException | RuntimeException ignored) {
			return List.of();
		}
	}

	static JsonObject object(JsonObject json, String key) {
		JsonElement value = json == null ? null : json.get(key);
		return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
	}

	static JsonArray array(JsonObject json, String key) {
		JsonElement value = json == null ? null : json.get(key);
		return value != null && value.isJsonArray() ? value.getAsJsonArray() : new JsonArray();
	}

	static String string(JsonObject json, String key) {
		JsonElement value = json == null ? null : json.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
	}

	private static boolean flag(JsonObject json, String key) {
		JsonElement value = json.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
	}

	static long number(JsonObject json, String key) {
		JsonElement value = json == null ? null : json.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : -1;
	}

	static long count(JsonObject json, String key) {
		return Math.max(0, number(json, key));
	}

	static String title(String id) {
		StringBuilder title = new StringBuilder();
		for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
			if (word.isEmpty()) continue;
			if (!title.isEmpty()) title.append(' ');
			title.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return title.toString();
	}
}
