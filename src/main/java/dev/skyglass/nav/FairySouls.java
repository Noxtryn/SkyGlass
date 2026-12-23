package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.properties.Property;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/**
 * The fairy soul guide, as SkyHanni's "Fast Fairy Souls" (rebuilt 20.12.2026; before, it went to the soul nearest as the crow flies and
 * let the free path finder cut across the island, and souls seen live were counted beside their list entries). {@code /sg souls} works out
 * a route through every soul of this island you have not found - nearest next along the island's paths (the SkyHanni-REPO island graphs),
 * then made shorter by turning parts of it round (2-opt) - and leads along the paths to the first; a dark purple box marks the soul's
 * block. "SOUL! You found a Fairy Soul!" and "You have already found that Fairy Soul!" mark the soul nearest to you (within 10 blocks) and
 * the route goes on. The "Fairy Souls Guide" menu marks an island whose souls are all found. {@code /sg souls reset} and
 * {@code /sg souls foundall} do what SkyHanni's /shsoulsreset and /shsoulsfoundall do. The souls themselves: the NotEnoughUpdates-REPO's
 * list (MIT), remembered per island in config/skyglass/fairysouls.json.
 */
public final class FairySouls {
	private FairySouls() {
	}

	private static final int PURPLE = 0xAA00AA; // SkyHanni's DARK_PURPLE
	private static final Pattern NEW = Pattern.compile("^SOUL! You found a Fairy Soul!$");
	private static final Pattern AGAIN = Pattern.compile("^You have already found that Fairy Soul!$");
	private static final Pattern GUIDE = Pattern.compile("Fairy Souls: (\\d+)\\s*/\\s*(\\d+)");

	private static Map<String, Set<Long>> found = new HashMap<>();
	private static Path file;
	private static boolean guiding;
	private static int ticks;

	/** The route: the souls left in the order to go, for this island and level. */
	private static List<BlockPos> route;
	private static String routeIsland;
	private static Object routeLevel;
	/** Reached (within 3 blocks) but no message yet: led back to it when you walk off more than 5 blocks. */
	private static BlockPos pending;
	/** 6.2 (asked for): the soul the guide is heading to right now - always the nearest unfound one, kept until clearly beaten (no flip-flop). */
	private static BlockPos aim;
	private static String label = "";

	public static void init() {
		file = GlassConfig.dir().resolve("fairysouls.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(FairySouls::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay) return;
			String t = dev.skyglass.util.Rx.noCodes(msg.getString()).strip();
			if (NEW.matcher(t).matches() || AGAIN.matcher(t).matches()) foundNearby();
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs) || !screen.getTitle().getString().contains("Fairy Souls Guide")) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (mc.player != null && mc.player.tickCount % 20 == 0) readGuide(mc, cs);
			});
		});
	}

	public static String texture(ItemStack head) {
		ResolvableProfile p = (ResolvableProfile) head.get(DataComponents.PROFILE);
		if (p == null) return "";
		for (Property prop : p.partialProfile().properties().get("textures")) {
			try {
				JsonObject o = JsonParser.parseString(new String(Base64.getDecoder().decode(prop.value()))).getAsJsonObject();
				String url = o.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
				return url.substring(url.lastIndexOf('/') + 1);
			} catch (RuntimeException ignored) {
			}
		}
		return "";
	}

	// ------------------------------------------------------------------------------------------------ souls ---

	/** Every fairy soul of each island: the NotEnoughUpdates-REPO's list (MIT, fairy_souls.json), by island name, as blocks. */
	private static Map<String, List<BlockPos>> known;

	static List<BlockPos> souls(String island) {
		if (known == null) {
			known = new HashMap<>();
			try (var in = FairySouls.class.getResourceAsStream("/assets/skyglass/data/fairy_souls.json")) {
				if (in != null) {
					JsonObject o = JsonParser.parseReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
					for (var e : o.entrySet()) {
						List<BlockPos> l = new ArrayList<>();
						for (var p : e.getValue().getAsJsonArray()) {
							var a = p.getAsJsonArray();
							l.add(new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
						}
						known.put(e.getKey(), List.copyOf(l));
					}
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Fairy soul list could not be read: {}", e.toString());
			}
		}
		return known.getOrDefault(island, List.of());
	}

	private static Set<Long> foundOn(String island) {
		return found.computeIfAbsent(island, k -> new HashSet<>());
	}

	/** Found: the very block, or one within 3 blocks (older SkyGlass versions remembered where a soul was seen live). */
	static boolean isFound(Set<Long> f, BlockPos s) {
		if (f.contains(s.asLong())) return true;
		for (long l : f) {
			int dx = BlockPos.getX(l) - s.getX(), dy = BlockPos.getY(l) - s.getY(), dz = BlockPos.getZ(l) - s.getZ();
			if (dx * dx + dy * dy + dz * dz <= 9) return true;
		}
		return false;
	}

	/** The soul a "SOUL!" message is about: the nearest of all the island's souls within 10 blocks of {@code me} (or of {@code alt}). */
	static BlockPos nearest(List<BlockPos> souls, Vec3 me, Vec3 alt) {
		for (Vec3 p : alt == null ? List.of(me) : List.of(me, alt)) {
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos s : souls) {
				double d = Vec3.atCenterOf(s).distanceToSqr(p);
				if (d < bd) {
					bd = d;
					best = s;
				}
			}
			if (best != null && bd < 100) return best;
		}
		return null;
	}

	/**
	 * 6.2 (asked for): the nearest unfound soul to where you stand now. The one already aimed at is kept while nothing is clearly closer
	 * (within 30% farther), so the guide does not flip-flop between two souls of almost the same distance. The path to it stays walkable
	 * (the navigator leads along the island's graph), only the choice of which soul is "always the nearest".
	 */
	static BlockPos nearestLeft(List<BlockPos> left, Vec3 me) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos s : left) {
			double d = Vec3.atCenterOf(s).distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		if (aim != null && left.contains(aim) && Vec3.atCenterOf(aim).distanceToSqr(me) <= bd * 1.3 * 1.3) return aim;
		return aim = best;
	}

	// ------------------------------------------------------------------------------------------------ route ---

	/**
	 * The order to go: nearest next from the start ({@code start[i]}: the way from where you are to soul i), then 2-opt - parts of the
	 * order are turned round while that makes it shorter (at most 300 rounds, each part at most 50 long), as SkyHanni's NavigationUtils.
	 */
	static int[] order(double[] start, double[][] d) {
		int n = start.length;
		int[] o = new int[n];
		boolean[] used = new boolean[n];
		int cur = -1;
		for (int k = 0; k < n; k++) {
			int best = -1;
			double bd = Double.MAX_VALUE;
			for (int i = 0; i < n; i++) {
				if (used[i]) continue;
				double v = cur < 0 ? start[i] : d[cur][i];
				if (best < 0 || v < bd) {
					bd = v;
					best = i;
				}
			}
			used[best] = true;
			o[k] = cur = best;
		}
		for (int round = 0; round < 300; round++) {
			boolean better = false;
			for (int i = 0; i < n - 1; i++) {
				for (int j = i + 1; j < Math.min(n, i + 50); j++) {
					double before = (i == 0 ? start[o[i]] : d[o[i - 1]][o[i]]) + (j + 1 < n ? d[o[j]][o[j + 1]] : 0);
					double after = (i == 0 ? start[o[j]] : d[o[i - 1]][o[j]]) + (j + 1 < n ? d[o[i]][o[j + 1]] : 0);
					if (after < before - 1e-9) {
						for (int a = i, b = j; a < b; a++, b--) {
							int t = o[a];
							o[a] = o[b];
							o[b] = t;
						}
						better = true;
					}
				}
			}
			if (!better) break;
		}
		return o;
	}

	/** The total walk of an order, for the tests. */
	static double length(int[] o, double[] start, double[][] d) {
		double s = o.length == 0 ? 0 : start[o[0]];
		for (int k = 1; k < o.length; k++) s += d[o[k - 1]][o[k]];
		return s;
	}

	/** Works the route out for this island: the souls not found, by their way along the graph (straight lines where it has no way). */
	private static void plan(Minecraft mc, String island) {
		routeIsland = island;
		routeLevel = mc.level;
		pending = null;
		aim = null;
		List<BlockPos> all = souls(island);
		Set<Long> f = foundOn(island);
		List<BlockPos> left = new ArrayList<>();
		for (BlockPos s : all) if (!isFound(f, s)) left.add(s);
		route = left;
		if (left.size() < 2) return;
		long t0 = System.nanoTime();
		IslandGraph.Graph g = IslandGraph.here(mc);
		Vec3 me = mc.player.position();
		int n = left.size();
		double[] start = new double[n];
		double[][] d = new double[n][n];
		if (g == null) { // no paths known here: as the crow flies
			for (int i = 0; i < n; i++) {
				start[i] = Vec3.atCenterOf(left.get(i)).distanceTo(me);
				for (int j = 0; j < n; j++) d[i][j] = Math.sqrt(left.get(i).distSqr(left.get(j)));
			}
		} else {
			int[] node = new int[n];
			for (int i = 0; i < n; i++) node[i] = IslandGraph.nearest(g, Vec3.atCenterOf(spot(g, left.get(i))));
			double[] fromMe = IslandGraph.walk(g, IslandGraph.nearest(g, me));
			for (int i = 0; i < n; i++) {
				start[i] = way(fromMe[node[i]], Vec3.atCenterOf(left.get(i)).distanceTo(me));
				double[] w = IslandGraph.walk(g, node[i]);
				for (int j = 0; j < n; j++) d[i][j] = way(w[node[j]], Math.sqrt(left.get(i).distSqr(left.get(j))));
			}
		}
		int[] o = order(start, d);
		List<BlockPos> r = new ArrayList<>();
		for (int i : o) r.add(left.get(i));
		route = r;
		say("Fairy soul route: " + n + " left on " + island + ", worked out in " + (System.nanoTime() - t0) / 1_000_000 + " ms.");
	}

	/**
	 * Where SkyHanni puts a soul: its soul node in the island graph - the dead end within 3.5 blocks of the NEU position (checked against
	 * SkyHanni's own data: 26 of 27), else the nearest node that close; without one the NEU position itself. The block of the box.
	 */
	static BlockPos spot(IslandGraph.Graph g, BlockPos soul) {
		if (g == null) return soul;
		int best = -1, bestLeaf = -1;
		double bd = Double.MAX_VALUE, bl = Double.MAX_VALUE;
		for (int i = 0; i < g.nodes().length; i++) {
			int[] n = g.nodes()[i];
			double dx = n[0] - soul.getX(), dy = n[1] - soul.getY(), dz = n[2] - soul.getZ(), d = dx * dx + dy * dy + dz * dz;
			if (d > 3.5 * 3.5) continue;
			if (d < bd) {
				bd = d;
				best = i;
			}
			if (g.edges()[i].length == 1 && d < bl) {
				bl = d;
				bestLeaf = i;
			}
		}
		int i = bestLeaf >= 0 ? bestLeaf : best;
		return i < 0 ? soul : new BlockPos(g.nodes()[i][0], g.nodes()[i][1], g.nodes()[i][2]);
	}

	/** A way along the graph; where it has none, three times the straight line (so such a soul comes last). */
	private static double way(double graph, double straight) {
		return graph == Double.MAX_VALUE ? straight * 3 : graph;
	}

	// ------------------------------------------------------------------------------------------------- tick ---

	private static void tick(Minecraft mc) {
		if (!guiding || mc.level == null || mc.player == null || ++ticks % 10 != 0) return;
		if (!GlassConfig.get().fairySouls) {
			stop();
			return;
		}
		String island = Waypoints.island();
		if (island.isEmpty()) return;
		if (route == null || !island.equals(routeIsland) || mc.level != routeLevel) {
			if (souls(island).isEmpty()) {
				leave();
				return;
			}
			plan(mc, island);
			if (route.isEmpty()) {
				say("All " + souls(island).size() + " Fairy Souls on " + island + " are found.");
				leave();
				return;
			}
		}
		if (route.isEmpty()) return;
		BlockPos next = nearestLeft(route, mc.player.position()); // always the nearest unfound soul (asked for), not a fixed tour order
		BlockPos at = spot(IslandGraph.here(mc), next);
		Vec3 soul = new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		double dist = soul.distanceTo(mc.player.position());
		if (dist < 3) pending = next;
		int total = souls(island).size(), have = total - route.size();
		label = have + "/" + total + " Fairy Souls (" + String.format(Locale.ROOT, "%.1f", 100.0 * have / total) + "%)";
		Navigator.Target cur = Navigator.target();
		if (cur != null && !cur.name().contains("Fairy Souls (")) return; // a way you chose yourself stays
		if (pending != null && dist < 5) return; // at it: click it
		if (cur == null || !cur.name().equals(label)) {
			if (!IslandGraph.goPoint(label, soul, PURPLE, 2)) Navigator.go(new Navigator.Target(label, soul, PURPLE, 2, true));
		}
	}

	/** "SOUL!" or "already found": the soul nearest to you counts as found, and the route goes on. */
	private static void foundNearby() {
		Minecraft mc = Minecraft.getInstance();
		String island = Waypoints.island();
		if (mc.player == null || island.isEmpty()) return;
		Vec3 me = mc.player.position();
		BlockPos s = nearest(souls(island), me, mc.player.onGround() ? null : me.add(0, 10, 0));
		if (s == null) return;
		if (foundOn(island).add(s.asLong())) save();
		pending = null;
		if (route != null && island.equals(routeIsland)) {
			route.remove(s);
			if (guiding && route.isEmpty()) {
				say("Found all " + souls(island).size() + " Fairy Souls on " + island + "!");
				leave();
			}
		}
	}

	/** The "Fairy Souls Guide" menu: an island whose souls it says are all found ("Fairy Souls: 12/12") is marked so. */
	private static void readGuide(Minecraft mc, AbstractContainerScreen<?> cs) {
		boolean changed = false;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			String island = dev.skyglass.util.Rx.noCodes(slot.getItem().getHoverName().getString()).strip();
			List<BlockPos> all = souls(island);
			ItemLore lore = slot.getItem().get(DataComponents.LORE);
			if (all.isEmpty() || lore == null) continue;
			for (Component l : lore.lines()) {
				Matcher m = GUIDE.matcher(dev.skyglass.util.Rx.noCodes(l.getString()));
				if (!m.find()) continue;
				int have = Integer.parseInt(m.group(1)), total = Integer.parseInt(m.group(2));
				if (total > 0 && have >= total) {
					Set<Long> f = foundOn(island);
					for (BlockPos s : all) changed |= f.add(s.asLong());
				}
				break;
			}
		}
		if (changed) {
			save();
			route = null; // worked out again
		}
	}

	// --------------------------------------------------------------------------------------------- commands ---

	/** Whether the guide is on (switched with /sg souls). */
	public static boolean active() {
		return guiding;
	}

	/** /sg souls: the route through this island's souls - or, the second time, off again. */
	public static String toggle() {
		if (guiding) {
			stop();
			return "Fairy soul guide off.";
		}
		String island = Waypoints.island();
		if (souls(island).isEmpty()) return "No fairy souls are known on " + (island.isEmpty() ? "this island" : island) + ".";
		guiding = true;
		route = null;
		long left = souls(island).stream().filter(s -> !isFound(foundOn(island), s)).count();
		return left == 0 ? "All fairy souls on " + island + " are found already (/sg souls reset to start over)."
				: "Fairy soul guide on: " + left + " of " + souls(island).size() + " left on " + island + ".";
	}

	/** /sg souls reset (SkyHanni's /shsoulsreset): this island's souls count as not found. */
	public static String reset() {
		String island = Waypoints.island();
		if (island.isEmpty()) return "Not on an island.";
		foundOn(island).clear();
		save();
		route = null;
		return "Reset found Fairy Souls on " + island + ".";
	}

	/** /sg souls foundall (SkyHanni's /shsoulsfoundall): every soul of this island counts as found. */
	public static String foundAll() {
		String island = Waypoints.island();
		if (souls(island).isEmpty()) return "No fairy souls are known here.";
		Set<Long> f = foundOn(island);
		for (BlockPos s : souls(island)) f.add(s.asLong());
		save();
		route = null;
		return "Marked all " + souls(island).size() + " Fairy Souls as found on " + island + ".";
	}

	private static void stop() {
		guiding = false;
		leave();
	}

	/** The way goes; the guide stays on (on another island it plans anew). */
	private static void leave() {
		Navigator.Target t = Navigator.target();
		if (t != null && t.name().contains("Fairy Souls (")) Navigator.stop();
		pending = null;
		aim = null;
	}

	private static void say(String text) {
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal("[SkyGlass] " + text));
	}

	/** Nothing of its own to draw: the navigator draws the path and the soul's box (as SkyHanni, only the next soul is marked). */
	public static void emit() {
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Map<String, Set<Long>> m = new Gson().fromJson(r, new TypeToken<Map<String, Set<Long>>>() { }.getType());
			if (m != null) found = new HashMap<>(m);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read fairysouls.json: {}", e.toString());
		}
	}

	private static void save() {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(found, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save fairysouls.json: {}", e.toString());
		}
	}
}
