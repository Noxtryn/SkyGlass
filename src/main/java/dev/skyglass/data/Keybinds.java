package dev.skyglass.data;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** Keys that send a command (/wardrobe, /eq, ...) the moment they are pressed; chosen in the settings under Inventory > Keybinds. */
public final class Keybinds {
	private Keybinds() {
	}

	private static final Set<Integer> DOWN = new HashSet<>();

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Keybinds::tick);
	}

	private static void tick(Minecraft mc) {
		Map<String, Integer> binds = GlassConfig.get().keybinds;
		if (binds == null || binds.isEmpty() || mc.player == null) return;
		boolean free = mc.gui.screen() == null; // not while typing in the chat or with a menu open
		for (Map.Entry<String, Integer> e : binds.entrySet()) {
			Integer key = e.getValue();
			if (key == null || key < 0) continue;
			boolean down = InputConstants.isKeyDown(mc.getWindow(), key);
			if (down && DOWN.add(key) && free) {
				if (e.getKey().startsWith("@")) action(mc, e.getKey()); // our own screens, not a command for the server
				else mc.player.connection.sendCommand(e.getKey());
			}
			if (!down) DOWN.remove(key);
		}
	}

	private static void action(Minecraft mc, String name) {
		if (name.equals("@dashboard")) mc.gui.setScreen(new dev.skyglass.planner.DashboardScreen(null));
		if (name.equals("@items")) mc.gui.setScreen(new dev.skyglass.inventory.ItemBrowserScreen(null, ""));
		if (name.equals("@safariGuide")) dev.skyglass.foraging.SafariGuide.toggle();
		if (name.equals("@hideouts")) dev.skyglass.foraging.ForagingSpots.togglePop(); // the Hideonleaf / Hideonsun route (a pop, no chat line)
		if (name.equals("@fullbright")) {
			GlassConfig c = GlassConfig.get();
			c.fullbright = !c.fullbright;
			GlassConfig.save();
			dev.skyglass.gui.LuckShow.pop(c.fullbright ? "Fullbright on" : "Fullbright off", 0xFFD60A, null);
		}
	}
}
