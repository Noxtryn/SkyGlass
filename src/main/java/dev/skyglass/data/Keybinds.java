package dev.skyglass.data;

import dev.skyglass.pace.Beat;
import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;

/** Keys that send a command (/wardrobe, /eq, ...) the moment they are pressed; chosen in the settings under Inventory > Keybinds. */
public final class Keybinds {
	private Keybinds() {
	}

	/**
	 * The bindings whose key is held, by name (1.56.29: it was by key, so of two bindings on one key only the first ever fired - and
	 * a key also used by a menu-only binding did nothing in the world).
	 */
	private static final Set<String> DOWN = new HashSet<>();
	/** Bindings for item menus (wiki, recipe, uses, from the sacks - 1.57.1): the screens read them, here they are left alone. */
	private static final Set<String> MENU_ONLY = Set.of("@wiki", "@recipe", "@uses", "@gfs", "@focus", "@marketSearch");

	public static void init() {
		Beat.end("data.Keybinds", Keybinds::tick);
	}

	private static void tick(Minecraft mc) {
		Map<String, Integer> binds = GlassConfig.get().keybinds;
		if (binds == null || mc.player == null) return;
		gift(mc, GlassConfig.get());
		if (binds.isEmpty()) return;
		boolean free = mc.gui.screen() == null; // not while typing in the chat or with a menu open
		for (Map.Entry<String, Integer> e : binds.entrySet()) {
			String name = e.getKey();
			Integer key = e.getValue();
			if (name == null || key == null || key < 0 || dev.skyglass.mining.HoldAttack.KEY.equals(name) || MENU_ONLY.contains(name) || name.startsWith(dev.skyglass.garden.FarmKeys.PREFIX)) continue;
			boolean down = dev.skyglass.util.Mc.keyDown(key);
			if (down && DOWN.add(name) && free) {
				if (name.startsWith("@")) action(mc, name); // our own screens, not a command for the server
				else mc.player.connection.sendCommand(name);
			}
			if (!down) DOWN.remove(name);
		}
	}

	/** Keys for what is new, once: only ones that do nothing yet, neither here nor in Minecraft's own list - so it waits until that is there. */
	private static void gift(Minecraft mc, GlassConfig cfg) {
		if (cfg.rev != 24) return;
		cfg.rev = 25;
		Set<Integer> used = new HashSet<>(cfg.keybinds.values());
		for (net.minecraft.client.KeyMapping m : mc.options.keyMappings) if (!m.isUnbound()) used.add(dev.skyglass.garden.FarmKeys.usual(m));
		give(cfg.keybinds, dev.skyglass.wheel.WheelScreen.KEY, used, 88, 67, 86, 342, 92, 93, 345); // X, C, V, left Alt ...
		give(cfg.keybinds, dev.skyglass.photo.Photo.KEY, used, 296, 299, 297, 295, 298); // F7, F10 ...
		GlassConfig.save();
	}

	static void give(Map<String, Integer> binds, String name, Set<Integer> used, int... keys) {
		if (binds.containsKey(name)) return;
		for (int k : keys) if (used.add(k)) {
			binds.put(name, k);
			return;
		}
	}

	/** What one of SkyGlass's own keys does; the Glass Wheel does it, too. */
	public static void action(Minecraft mc, String name) {
		if (name.equals(dev.skyglass.wheel.WheelScreen.KEY)) dev.skyglass.wheel.WheelScreen.open(mc); // SkyGlass 7: held, pointed, let go
		if (name.equals(dev.skyglass.hud.StreamBreak.KEY)) {
			dev.skyglass.hud.StreamBreak.toggle();
			return;
		}
		if (name.equals(dev.skyglass.photo.Photo.KEY)) dev.skyglass.photo.Photo.take(mc);
		if (name.equals("@race")) dev.skyglass.race.Ghost.key(mc); // SkyGlass 7: start and finish of a course of your own
		if (name.equals("@replay")) mc.gui.setScreen(new dev.skyglass.replay.ReplayScreen());
		if (name.equals("@dashboard")) mc.gui.setScreen(new dev.skyglass.planner.DashboardScreen(null));
		if (name.equals(dev.skyglass.coach.CoachScreen.KEY)) mc.gui.setScreen(new dev.skyglass.coach.CoachScreen(null)); // 24.12.2026: what to do next
		// 6.12.2026 (asked for): the item list is what you own - storage, pets, island chests, museum - and takes you there
		if (name.equals("@items") || name.equals("@finder")) mc.gui.setScreen(new dev.skyglass.finder.ItemFinderScreen(null, ""));
		if (name.equals("@npcs")) mc.gui.setScreen(new dev.skyglass.nav.NpcScreen(null, "")); // 15.12.2026: every NPC, and the way there
		if (name.equals("@parties")) mc.gui.setScreen(new dev.skyglass.party.PartyScreen(null)); // 6.4: SBO's party finder
		if (name.equals("@safariGuide")) dev.skyglass.foraging.SafariGuide.toggle();
		if (name.equals(dev.skyglass.map.MapScreen.KEY) && dev.skyglass.Preview.MAP) mc.gui.setScreen(new dev.skyglass.map.MapScreen(null));
		if (name.equals("@mapCloser") || name.equals("@mapFarther")) dev.skyglass.map.MiniMap.zoom(name.equals("@mapCloser") ? -1 : 1);
		// 3.2, Diana: one key, one command - the warp nearest to the burrow or the shared mob, and your rare mob's place to the party
		if (name.equals("@dianaWarp")) dev.skyglass.gui.LuckShow.say(dev.skyglass.events.Diana.warp(), 0xFFAA00);
		if (name.equals("@dianaShare")) dev.skyglass.gui.LuckShow.say(dev.skyglass.events.Diana.share(), 0xFFAA00);
		if (name.equals("@dianaHp")) dev.skyglass.gui.LuckShow.say(dev.skyglass.events.DianaParty.health(), 0xFFAA00); // 3.4: the rare mob's health to the party
		if (name.equals("@hideouts")) dev.skyglass.foraging.ForagingSpots.togglePop(); // the Hideonleaf / Hideonsun route (a pop, no chat line)
		if (dev.skyglass.Addons.key(name)) return; // an extra part's own key (1.59.38: none in the public build)
		if (name.equals("@pestPlot")) dev.skyglass.nav.GardenPests.plotKey(); // one /plottp to an infested plot
		if (name.equals("@mouseLock")) dev.skyglass.garden.FarmingHud.toggleLock();
		// 5.2, routes: record one while you play it, and step through the one you follow
		if (name.equals("@routeRecord")) dev.skyglass.nav.RouteRecorder.toggle();
		if (name.equals("@routeAdd")) dev.skyglass.nav.RouteRecorder.add();
		if (name.equals("@routeUndo")) dev.skyglass.nav.RouteRecorder.undo();
		if (name.equals("@routeNext") || name.equals("@routePrev")) {
			if (dev.skyglass.nav.Route.active()) {
				dev.skyglass.nav.Route.skip(name.equals("@routeNext") ? 1 : -1);
				dev.skyglass.gui.LuckShow.say("Waypoint " + dev.skyglass.nav.Route.number(), 0x62C4FF);
			} else dev.skyglass.gui.LuckShow.say("No route is running - /sg wp", 0x9CA8BC);
		}
		if (name.equals("@routeStop")) {
			boolean was = dev.skyglass.nav.Route.active();
			dev.skyglass.nav.Route.stop();
			dev.skyglass.gui.LuckShow.say(was ? "Route stopped" : "No route is running", 0x9CA8BC);
		}
		if (name.equals("@fullbright")) {
			GlassConfig c = GlassConfig.get();
			c.fullbright = !c.fullbright;
			GlassConfig.save();
			dev.skyglass.gui.LuckShow.say(c.fullbright ? "Fullbright on" : "Fullbright off", 0xFFD60A);
		}
	}
}
