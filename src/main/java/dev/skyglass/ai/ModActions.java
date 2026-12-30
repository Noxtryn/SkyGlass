package dev.skyglass.ai;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.TunnelOres;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Route;
import dev.skyglass.nav.RouteLibrary;
import dev.skyglass.settings.AiSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * What SkyGlass AI does in the mod (4.25, Phase 13): settings, the HUD's cards, ways and routes, and naming a window. Changes are
 * made at once and each leaves a line under the answer with Undo; a window only opens by the player's click. The limits are fixed in
 * the code behind each tool ({@link AiSettings}); nothing here sends a command, clicks in the game or writes to anyone. Runs on the
 * client thread.
 */
final class ModActions {
	private ModActions() {
	}

	static final String SETTINGS = "mod_settings", HUD = "mod_hud", ROUTE = "mod_route", OPEN = "mod_open";
	static final List<String> NAMES = List.of(SETTINGS, HUD, ROUTE, OPEN);

	static boolean is(String tool) {
		return NAMES.contains(tool);
	}

	static String label(ChatRequest.Call c) {
		return switch (c.name()) {
			case SETTINGS -> c.arg("operation").equals("set") ? "Changing settings" : "Looking through the settings";
			case HUD -> "Arranging the HUD";
			case ROUTE -> "Looking up the way";
			default -> "Preparing a button";
		};
	}

	/** Whether the player lets the AI change things (Settings > SkyGlass AI). */
	static boolean allowed() {
		return GlassConfig.get().aiActions;
	}

	static String run(ChatRequest.Call c) {
		return switch (c.name()) {
			case SETTINGS -> settings(c);
			case HUD -> hud(c.arg("operation"), c.arg("card"), c.arg("value"));
			case ROUTE -> route(c.arg("operation"), c.arg("name"));
			default -> open(c.arg("window"), c.arg("setting"));
		};
	}

	private static String settings(ChatRequest.Call c) {
		switch (c.arg("operation")) {
			case "find":
				return AiSettings.find(c.arg("query"));
			case "set": {
				List<AiSettings.Wish> wishes = new ArrayList<>();
				if (c.input() != null && c.input().get("changes") instanceof com.google.gson.JsonArray list) {
					for (com.google.gson.JsonElement e : list) {
						if (e instanceof com.google.gson.JsonObject o) wishes.add(new AiSettings.Wish(text(o, "id"), text(o, "value")));
					}
				}
				AiSettings.Done done = AiSettings.set(wishes);
				if (done.undo() != null) {
					GlassConfig.save();
					Runnable back = done.undo();
					ClientTools.done("Settings", done.summary(), () -> {
						back.run();
						GlassConfig.save();
					});
				}
				return done.report();
			}
			default:
				return "Use operation \"find\" (with query) or \"set\" (with changes).";
		}
	}

	private static String text(com.google.gson.JsonObject o, String key) {
		return o.get(key) instanceof com.google.gson.JsonPrimitive p ? p.getAsString() : "";
	}

	// ------------------------------------------------------------------------------------------------ the HUD

	private static final String CORNERS = "top-left, top, top-right, left, right, bottom-left, bottom, bottom-right";

	/** {fx, fy} of a corner's name, or null. */
	static float[] corner(String name) {
		return switch (name.strip().toLowerCase(Locale.ROOT).replace(' ', '-')) {
			case "top-left" -> new float[]{0, 0};
			case "top", "top-center" -> new float[]{.5f, 0};
			case "top-right" -> new float[]{1, 0};
			case "left", "middle-left" -> new float[]{0, .5f};
			case "right", "middle-right" -> new float[]{1, .5f};
			case "bottom-left" -> new float[]{0, 1};
			case "bottom", "bottom-center" -> new float[]{.5f, 1};
			case "bottom-right" -> new float[]{1, 1};
			default -> null;
		};
	}

	static HudLayout.Element card(String words) {
		String w = words.strip().toLowerCase(Locale.ROOT);
		if (w.isEmpty()) return null;
		for (HudLayout.Element e : HudLayout.ELEMENTS) if (e.id().equals(w) || e.name().toLowerCase(Locale.ROOT).equals(w)) return e;
		List<HudLayout.Element> part = HudLayout.ELEMENTS.stream().filter(e -> e.name().toLowerCase(Locale.ROOT).contains(w)).toList();
		return part.size() == 1 ? part.get(0) : null;
	}

	private static String cards() {
		StringBuilder b = new StringBuilder("Cards (id = name): ");
		for (HudLayout.Element e : HudLayout.ELEMENTS) b.append(e.id()).append(" = ").append(e.name()).append("; ");
		return b + "Turning a card on or off is a setting: use mod_settings.";
	}

	private static String hud(String operation, String which, String value) {
		if (operation.equals("list")) return cards();
		HudLayout.Element e = card(which);
		if (e == null) return "No card \"" + which + "\". " + cards();
		GlassConfig cfg = GlassConfig.get();
		GlassConfig.HudPos was = copy(cfg.hudPos.get(e.id()));
		String said;
		switch (operation) {
			case "move": {
				float[] at = corner(value);
				if (at == null) return "Where to? One of: " + CORNERS + ".";
				GlassConfig.HudPos p = cfg.hudPos.computeIfAbsent(e.id(), k -> new GlassConfig.HudPos());
				p.fx = inset(at[0]);
				p.fy = inset(at[1]);
				said = e.name() + " moved " + value.strip().toLowerCase(Locale.ROOT);
				break;
			}
			case "scale": {
				float size;
				try {
					size = Float.parseFloat(value.replace("%", "").strip().replace(',', '.'));
				} catch (NumberFormatException x) {
					return "Give the size as a factor (0.5 to 2) or in percent (50% to 200%).";
				}
				if (size > 4) size /= 100f;
				size = Math.max(.5f, Math.min(2f, Math.round(size * 20f) / 20f));
				cfg.hudPos.computeIfAbsent(e.id(), k -> new GlassConfig.HudPos()).scale = size;
				said = e.name() + " size " + Math.round(size * 100) + "%";
				break;
			}
			case "reset":
				HudLayout.reset(e);
				said = e.name() + " back to its usual place";
				break;
			default:
				return "Use operation list, move (value: " + CORNERS + "), scale (value: factor) or reset.";
		}
		GlassConfig.save();
		ClientTools.done("HUD", said, () -> {
			GlassConfig c = GlassConfig.get();
			if (was == null) c.hudPos.remove(e.id());
			else c.hudPos.put(e.id(), copy(was));
			GlassConfig.save();
		});
		return "Done: " + said + " (the player sees an Undo button).";
	}

	/** A hair inside the edge, not on it. */
	private static float inset(float f) {
		return f <= 0 ? .005f : f >= 1 ? .995f : f;
	}

	private static GlassConfig.HudPos copy(GlassConfig.HudPos p) {
		if (p == null) return null;
		GlassConfig.HudPos c = new GlassConfig.HudPos();
		c.fx = p.fx;
		c.fy = p.fy;
		c.scale = p.scale;
		return c;
	}

	// ------------------------------------------------------------------------------------------------ ways and routes

	private static final int COLOR = 0x62C4FF;

	private static String route(String operation, String name) {
		String want = name.strip().toLowerCase(Locale.ROOT);
		Island here = null;
		try {
			here = BoardReader.island();
		} catch (RuntimeException ignored) {
			// not in SkyBlock
		}
		switch (operation) {
			case "find": {
				List<String> out = new ArrayList<>();
				if (here != null) {
					for (String place : IslandGraph.namesHere()) if (place.toLowerCase(Locale.ROOT).contains(want) && out.size() < 40) out.add("place: " + place);
				}
				for (String ore : TunnelOres.names()) if (!want.isEmpty() && (ore.contains(want) || want.contains(ore))) out.add("ore or gemstone of the Glacite Tunnels: " + ore);
				for (String gem : TunnelOres.lookedFor()) if (!want.isEmpty() && (gem.contains(want) || want.contains(gem))) out.add("gemstone the mod looks for around the player (no known place in the Glacite Tunnels): " + gem);
				for (RouteLibrary.Saved r : RouteLibrary.all()) {
					if ((r.name() + " " + r.island()).toLowerCase(Locale.ROOT).contains(want) && out.size() < 60) out.add("saved route: " + r.name() + " (" + r.island() + ", " + r.points().size() + " points)");
				}
				String where = here == null || here == Island.UNKNOWN ? "The player is not on a known island." : "The player is in the " + here.display + ".";
				return where + (out.isEmpty() ? " Nothing named like \"" + name + "\" here or in the saved routes (places are only known for the island the player is on)." : "\n" + String.join("\n", out));
			}
			case "start": {
				if (want.isEmpty()) return "Name the place or saved route (use find).";
				// a running route is the player's: not replaced without saying so
				if (Route.active()) return "A route is already running (" + Route.status() + "). Stop it first (operation stop) if the player wants the new one.";
				RouteLibrary.Saved saved = RouteLibrary.all().stream().filter(r -> r.name().toLowerCase(Locale.ROOT).equals(want)).findFirst().orElse(null);
				if (saved != null) {
					String said = Route.start(saved);
					if (!Route.active()) return said;
					ClientTools.done("Route", "Route \"" + saved.name() + "\" started", Route::stop);
					return said + " (the player sees an Undo button)";
				}
				String said = IslandGraph.go(name.strip(), COLOR);
				if (said == null) { // "jade": to the nearest one in the Glacite Tunnels - or, from elsewhere, what the player has to do first
					said = TunnelOres.guide(name);
					if (said != null && !TunnelOres.leading()) return TunnelOres.waits() ? said + " (the player warps there: /warp base)" : said;
				}
				if (said == null) return "\"" + name + "\" is no place of the island the player is on and no saved route. Use find.";
				Navigator.Target to = Navigator.target();
				String way = to == null ? "" : to.name();
				ClientTools.done("Way", "Way to " + (way.isEmpty() ? name.strip() : way) + " shown", () -> {
					Navigator.Target now = Navigator.target();
					if (now != null && now.name().equals(way)) Navigator.stop(); // a way asked for since stays
				});
				return said + " (the player sees an Undo button)";
			}
			case "stop": {
				boolean had = Route.active() || Navigator.target() != null;
				Route.stop();
				Navigator.stop(); // an island way ends with its navigator
				return had ? "The route and the way are stopped." : "Nothing was running.";
			}
			default:
				return "Use operation find, start or stop.";
		}
	}

	// ------------------------------------------------------------------------------------------------ windows

	private static final String WINDOWS = "settings (with setting: an id from mod_settings find), coach (what to do next, goals, gear, guides), planner, hud_editor, waypoints, diana_profile, skyattribute, skyforge";

	private static String open(String window, String setting) {
		String title;
		Function<Screen, Screen> make;
		switch (window.strip().toLowerCase(Locale.ROOT)) {
			case "settings": {
				String id = setting.isBlank() ? null : AiSettings.target(setting);
				if (!setting.isBlank() && id == null) return "No setting \"" + setting + "\" - use mod_settings find.";
				title = id == null ? "the settings" : id;
				make = id == null ? dev.skyglass.settings.SettingsScreen::new : p -> AiSettings.show(p, id);
				break;
			}
			case "coach":
				title = "the coach";
				make = dev.skyglass.coach.CoachScreen::new;
				break;
			case "planner":
				title = "the planner";
				make = dev.skyglass.planner.DashboardScreen::new;
				break;
			case "hud_editor":
				title = "the HUD editor";
				make = dev.skyglass.hud.HudEditorScreen::new;
				break;
			case "waypoints":
				title = "the waypoint library";
				make = dev.skyglass.nav.RouteScreen::new;
				break;
			case "diana_profile": {
				String me = Minecraft.getInstance().getUser().getName();
				title = "your Diana profile";
				make = p -> new dev.skyglass.events.DianaProfileScreen(p, me);
				break;
			}
			case "skyattribute", "skyforge": {
				AiTools.Tool t = AiTools.of(window.strip().toLowerCase(Locale.ROOT));
				if (t == null) return "That tool is not in this build.";
				title = t.name();
				make = p -> {
					Screen s = t.open(p);
					return s != null ? s : p;
				};
				break;
			}
			default:
				return "Windows: " + WINDOWS + ".";
		}
		ClientTools.window(title, make);
		return "A button \"Open " + title + "\" is under your answer - the window opens when the player clicks it. Say so in a few words.";
	}
}
