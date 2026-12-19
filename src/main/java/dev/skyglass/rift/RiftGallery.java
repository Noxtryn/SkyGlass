package dev.skyglass.rift;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skyglass.data.PageStore;
import dev.skyglass.config.GlassConfig;
import java.util.LinkedHashMap;

import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** A read-only view of the existing profile response. Never infer missing data from a closed API. */
public final class RiftGallery {
	private RiftGallery() {}
	enum Charm {
		WYLDLY_SUPREME("Supreme"), CHICKEN_N_EGG("Chicken N Egg"), MIRRORED("Mirror"),
		CITIZEN("SkyBlock Citizen"), LAZY_LIVING("Living"), SLIME("Globulate"),
		VAMPIRIC("Vampiric"), MOUNTAIN("Celestial");
		final String title;
		Charm(String title) { this.title = title; }
	}
	record Snapshot(String account, String profile, Map<Charm, Integer> secured) {
		String summary() { return secured.size() + "/" + Charm.values().length; }
		boolean matches(String user, String id) {
			return account.equalsIgnoreCase(user) && !profile.isEmpty() && profile.equalsIgnoreCase(id);
		}
	}
	private static Snapshot latest;

	public static void read(String uuid, JsonObject profile, JsonObject member) {
		latest = null;
		if (!profile.has("profile_id") || !profile.get("profile_id").isJsonPrimitive()) return;
		String id = profile.get("profile_id").getAsString().replace("-", "");
		latest = parse(uuid, id, member);
	}

	static Snapshot parse(String uuid, String id, JsonObject member) {
		if (!member.has("rift") || !member.get("rift").isJsonObject()) return null;
		var rift = member.getAsJsonObject("rift");
		if (!rift.has("gallery") || !rift.get("gallery").isJsonObject()) return null;
		var gallery = rift.getAsJsonObject("gallery");
		if (!gallery.has("secured_trophies") || !gallery.get("secured_trophies").isJsonArray()) return null;
		Map<Charm, Integer> trophies = new LinkedHashMap<>();
		for (JsonElement el : gallery.getAsJsonArray("secured_trophies")) {
			JsonObject row = el.isJsonObject() ? el.getAsJsonObject() : null;
			JsonElement value = row == null ? el : row.get("type");
			if (value == null || !value.isJsonPrimitive()) continue;
			String key = value.getAsString().toUpperCase(Locale.ROOT).replaceFirst("^RIFT_TROPHY_", "");
			try {
				Charm charm = Charm.valueOf(key);
				int visits = 0;
				if (row != null && row.has("visits") && row.get("visits").isJsonPrimitive()
						&& row.getAsJsonPrimitive("visits").isNumber()) visits = row.get("visits").getAsInt();
				trophies.put(charm, Math.max(visits, trophies.getOrDefault(charm, 0)));
			} catch (IllegalArgumentException unknown) {
				// Server may add more trophy types.
			}
		}
		return new Snapshot(uuid, id, Map.copyOf(trophies));
	}

	public static void clear() { latest = null; }
	record View(String key, Snapshot api, int checks) {
		boolean checked(Charm charm) {
			return api != null ? api.secured.containsKey(charm) : checks >= 0 && (checks & (1 << charm.ordinal())) != 0;
		}
		boolean editable() { return key != null && api == null; }
		String count() {
			if (api != null) return api.summary();
			return (checks < 0 ? "?" : Integer.toString(Integer.bitCount(checks & 255))) + "/8";
		}
	}

	static View view() {
		var player = Minecraft.getInstance().player;
		String id = PageStore.get().profileId();
		if (player == null || id == null || id.isBlank()) return new View(null, null, -1);
		String user = player.getUUID().toString().replace("-", "");
		String key = user + "/" + id;
		Snapshot api = latest != null && latest.matches(user, id) ? latest : null;
		return new View(key, api, GlassConfig.get().localTimecharms.getOrDefault(key, -1));
	}

	static void toggle(Charm charm) {
		View current = view();
		if (!current.editable()) return;
		int mask = Math.max(0, current.checks) ^ (1 << charm.ordinal());
		GlassConfig.get().localTimecharms.put(current.key, mask);
		GlassConfig.save();
	}

	public static String summary() {
		View data = view();
		if (data.api != null) return data.count();
		return data.checks < 0 ? "" : data.count() + " local";
	}
}
