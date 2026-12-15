package dev.skyglass.board;

import dev.skyglass.SkyGlass;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

/**
 * What Hypixel itself tells mods (1.59.28): with the official Hypixel Mod API installed (MIT, an optional mod - SkyGlass runs without
 * it), the server says where you are the moment you get there: the game, the island's id ("crimson_isle") and its name, and the
 * server's name. The island is then known before the tab list is, and with the "Area" widget switched off.
 * <p>
 * The API knows the place, your party, your rank and your ping - nothing of your SkyBlock profile (skills, slayers, items): that
 * comes from what the game shows and, with your own key, from the Hypixel API ({@code data/HypixelApi}). Since 5.5 the island it names
 * comes first ({@link BoardReader#island}).
 * <p>
 * Nothing here names a class of the API: {@link ModApiBridge} does, and it is only loaded when the mod is there.
 */
public final class ModApi {
	private ModApi() {
	}

	private static volatile boolean present;
	private static volatile String serverName = "", serverType = "", mode = "", map = "";
	private static volatile long at;
	private static String mappedFor;
	private static Island mapped = Island.UNKNOWN;

	public static void init() {
		if (FabricLoader.getInstance().isModLoaded("hypixel-mod-api")) {
			// once every mod has started (the API's own start has run by then) and before any server is joined
			net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
				try {
					ModApiBridge.init();
					present = true;
				} catch (Throwable t) { // another version of the API than the one SkyGlass was built for: it runs without
					SkyGlass.LOGGER.warn("Hypixel Mod API found but not usable: {}", t.toString());
				}
			});
		}
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	/** From the server (any thread): where you are now. */
	static void location(String server, String type, String islandId, String islandName) {
		serverName = server == null ? "" : server;
		serverType = type == null ? "" : type;
		mode = islandId == null ? "" : islandId;
		map = islandName == null ? "" : islandName;
		at = System.currentTimeMillis();
	}

	private static void clear() {
		serverName = serverType = mode = map = "";
		at = 0;
	}

	/** The server said you are in SkyBlock. */
	public static boolean skyblock() {
		return at > 0 && serverType.equalsIgnoreCase("SKYBLOCK");
	}

	/** The island the server named, or UNKNOWN (no API, not in SkyBlock, or a name SkyGlass does not know). */
	public static Island island() {
		if (!skyblock()) return Island.UNKNOWN;
		String m = map;
		if (!m.equals(mappedFor)) { // worked out once per name
			mappedFor = m;
			mapped = Island.detect(m, "", "");
		}
		return mapped;
	}

	/** The server you are on ("mini12A"), "" when not known. */
	public static String server() {
		return serverName;
	}

	/** For {@code /sg status}. */
	public static String status() {
		if (!present) return "not installed (optional)";
		if (at == 0) return "installed, nothing received yet";
		return serverType + (mode.isEmpty() ? "" : ", " + mode) + (map.isEmpty() ? "" : " (" + map + ")") + (serverName.isEmpty() ? "" : ", server " + serverName);
	}
}
