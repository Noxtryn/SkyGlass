package dev.skyglass.board;

import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket;

/**
 * The only class that names the Hypixel Mod API (1.59.28). {@link ModApi} loads it when the mod "hypixel-mod-api" is installed - so
 * without the mod nothing here is ever looked at, and SkyGlass starts as before.
 */
final class ModApiBridge {
	private ModApiBridge() {
	}

	static void init() {
		HypixelModAPI api = HypixelModAPI.getInstance();
		api.subscribeToEventPacket(ClientboundLocationPacket.class); // the server then sends the place on every change
		api.createHandler(ClientboundLocationPacket.class, p -> ModApi.location(p.getServerName(), p.getServerType().map(t -> t.name()).orElse(""),
				p.getMode().orElse(""), p.getMap().orElse("")));
	}
}
