package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The ESPs of a Glacite Mineshaft (everything is off elsewhere): mobs glow pink, frozen corpses glow in their type's colour (Lapis blue,
 * Tungsten grey, Umber orange, Vanguard gold) with their kind and key over them, the "Entrance" hologram gets a slim green beam, and the
 * fossils (quartz) are light blue blocks. The glows are the game's own outline; beam, labels and blocks are drawn through walls with
 * vanilla's gizmos, from the interpolated positions of the current frame, out to 100 blocks from the player in every direction. The
 * fossils' border is a little darker and stronger than their fill.
 */
public final class MineshaftEsp {
	private MineshaftEsp() {
	}

	public static final int RANGE = 100;

	/** How far it looks and draws: your ESP range, at most {@link #RANGE}. */
	private static int range() {
		return Math.min(RANGE, dev.skyglass.config.GlassConfig.get().espRange);
	}
	static final int MOB = 0xFF5CC8; // pink
	static final int ENTRANCE = 0x3CFF6B; // green
	private static final int STROKE_ALPHA = 0xF2;

	private static boolean inShaft;
	private static int ticks;

	/** Armor stands found by the last scan: corpses with their colour, and the entrance holograms. */
	private record Target(Entity entity, int rgb) {
	}

	private static final List<Target> CORPSES = new ArrayList<>();
	private static final List<Target> ENTRANCES = new ArrayList<>();

	/** Corpses you opened: their highlight is gone from the click on (until you leave the mineshaft). */
	private static final java.util.Set<Integer> LOOTED = new java.util.HashSet<>();

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MineshaftEsp::tick);
		// a right click opens a corpse only when it needs no key (Lapis) or you have its key - otherwise nothing happened, and the loot
		// message below marks it once it really was looted (1.56.29: any click, a left one too, hid a corpse that was never opened)
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && inShaft && entity instanceof ArmorStand a) {
				int c = corpseColor(a.getItemBySlot(EquipmentSlot.HEAD));
				if (c >= 0 && canOpen(c)) markLooted(a);
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			// the loot message, in case the click was not seen: the corpse you stand at is done
			if (overlay || !inShaft || !msg.getString().toUpperCase(Locale.ROOT).contains("CORPSE LOOT")) return;
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			Target best = null;
			for (Target t : CORPSES) if (best == null || t.entity().distanceToSqr(mc.player) < best.entity().distanceToSqr(mc.player)) best = t;
			if (best != null && best.entity().distanceToSqr(mc.player) < 36) markLooted(best.entity());
		});
	}

	private static void markLooted(Entity e) {
		LOOTED.add(e.getId());
		ShaftGuide.looted(e.getId());
		CORPSES.removeIf(t -> t.entity() == e);
	}

	/** The key a corpse of this kind (its colour) needs, by its SkyBlock id; null for a Lapis corpse, which needs none. */
	private static String keyOf(int rgb) {
		return switch (rgb) {
			case 0x3F6BFF -> null;
			case 0xB4B8BF -> "TUNGSTEN_KEY";
			case 0xFF8A1F -> "UMBER_KEY";
			default -> "SKELETON_KEY";
		};
	}

	/** Whether a click opens a corpse of this kind: it needs no key, or you have its key (inventory, sacks, storage as SkyGlass saw them). */
	private static boolean canOpen(int rgb) {
		String key = keyOf(rgb);
		return key == null || dev.skyglass.planner.Stock.seen(key) > 0;
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		boolean any = dev.skyglass.world.Soft.on() && (cfg.mineEspMobs || cfg.mineEspFossils || cfg.mineEspCorpses || cfg.mineEspEntrance); // 2.0: nothing while the soft cheats are locked
		if (!any || mc.level == null || mc.player == null) {
			off();
			return;
		}
		if (ticks++ % 10 == 0) inShaft = BoardReader.island() == Island.MINESHAFT;
		if (!inShaft) {
			off();
			return;
		}
		if (cfg.mineEspFossils) BlockEsp.tick(mc);
		else BlockEsp.clear();
		if (ticks % 5 == 0) look(mc, cfg); // four times a second (15.12.2026: ten - corpses do not walk); a corpse or mob that is gone loses its outline at once anyway (see glowColor)
	}

	/** The look around, and the way that follows from it. */
	private static void look(Minecraft mc, GlassConfig cfg) {
		scanStands(mc.level, mc.player, cfg);
		java.util.Map<Integer, ShaftGuide.Corpse> seen = new java.util.HashMap<>();
		for (Target t : CORPSES) {
			String kind = switch (t.rgb()) {
				case 0x3F6BFF -> "LAPIS";
				case 0xB4B8BF -> "TUNGSTEN";
				case 0xFF8A1F -> "UMBER";
				default -> "VANGUARD";
			};
			seen.put(t.entity().getId(), new ShaftGuide.Corpse(kind, t.entity().position(), t.rgb(), keyOf(t.rgb())));
		}
		ShaftGuide.tick(mc, seen, ENTRANCES.isEmpty() ? null : ENTRANCES.get(0).entity().position());
	}

	private static dev.skyglass.board.TabInfo lootedTab;
	private static java.util.Set<Integer> looted = java.util.Set.of();

	private static void off() {
		inShaft = false;
		ShaftGuide.off();
		LOOTED.clear();
		BlockEsp.clear();
		CORPSES.clear();
		ENTRANCES.clear();
	}

	// ----------------------------------------------------------------------------------------------- targets ---

	private static void scanStands(ClientLevel level, Player self, GlassConfig cfg) {
		CORPSES.clear();
		ENTRANCES.clear();
		java.util.Set<Integer> done = lootedKinds();
		for (Entity e : level.entitiesForRendering()) {
			if (Math.abs(e.getX() - self.getX()) > range() || Math.abs(e.getY() - self.getY()) > range() || Math.abs(e.getZ() - self.getZ()) > range()) continue;
			if (e instanceof ArmorStand a) {
				if (cfg.mineEspCorpses) {
					int c = corpseColor(a.getItemBySlot(EquipmentSlot.HEAD));
					if (c >= 0) {
						if (!LOOTED.contains(a.getId()) && !done.contains(c)) CORPSES.add(new Target(a, c));
						continue;
					}
				}
				if (cfg.mineEspEntrance && a.hasCustomName() && dev.skyglass.world.NameCache.plain(a).toLowerCase(Locale.ROOT).contains("entrance")) ENTRANCES.add(new Target(a, ENTRANCE));
			}
		}
	}

	/**
	 * The kinds of corpse (by their colour) the tab list calls looted: its "Frozen Corpses" widget has one line per corpse, "Lapis: LOOTED" or
	 * "Tungsten: NOT LOOTED". A kind is done when none of its lines says NOT LOOTED.
	 */
	private static java.util.Set<Integer> lootedKinds() {
		if (BoardReader.tab() == lootedTab) return looted; // read again only when the tab list changed
		java.util.Set<Integer> done = new java.util.HashSet<>();
		lootedTab = BoardReader.tab();
		looted = done;
		try {
			dev.skyglass.board.TabInfo tab = lootedTab;
			dev.skyglass.board.TabInfo.Widget w = tab == null ? null : tab.widgets.get("frozen corpses");
			if (w == null) return done;
			java.util.Map<String, boolean[]> seen = new java.util.HashMap<>(); // kind -> {any looted, any open}
			for (String line : w.lines()) {
				String t = line.trim().toUpperCase(Locale.ROOT);
				int colon = t.indexOf(':');
				if (colon <= 0 || !t.contains("LOOTED")) continue;
				boolean[] st = seen.computeIfAbsent(t.substring(0, colon).trim(), k -> new boolean[2]);
				if (t.contains("NOT LOOTED")) st[1] = true;
				else st[0] = true;
			}
			for (java.util.Map.Entry<String, boolean[]> e : seen.entrySet()) {
				if (!e.getValue()[0] || e.getValue()[1]) continue;
				switch (e.getKey()) {
					case "LAPIS" -> done.add(0x3F6BFF);
					case "TUNGSTEN" -> done.add(0xB4B8BF);
					case "UMBER" -> done.add(0xFF8A1F);
					case "VANGUARD" -> done.add(0xFFD21F);
					default -> {
					}
				}
			}
		} catch (RuntimeException dbgEx) {
			dev.skyglass.debug.DebugLog.error("mining.MineshaftEsp:170", dbgEx);
			// an odd tab list must not stop the scan
		}
		return done;
	}

	/**
	 * Over each frozen corpse not looted yet (1.56.0): its kind and the key it needs - green with how many you have (inventory, sacks,
	 * storage as SkyGlass saw them), red when you have none. A Lapis corpse needs no key.
	 */
	private static void corpseLabels(Vec3 cam, float pt) {
		for (Target t : CORPSES) {
			Entity e = t.entity();
			if (e.isRemoved() || far(e, cam)) continue;
			String kind, keyName;
			switch (t.rgb()) {
				case 0x3F6BFF -> { kind = "Lapis Corpse"; keyName = null; }
				case 0xB4B8BF -> { kind = "Tungsten Corpse"; keyName = "Tungsten Key"; }
				case 0xFF8A1F -> { kind = "Umber Corpse"; keyName = "Umber Key"; }
				default -> { kind = "Vanguard Corpse"; keyName = "Skeleton Key"; }
			}
			String key = keyOf(t.rgb());
			Vec3 at = e.getPosition(pt).add(0, 2.4, 0);
			Gizmos.billboardText(kind, at, net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(0xFF000000 | t.rgb()).withScale(0.5f)).setAlwaysOnTop();
			String line;
			int c;
			if (key == null) {
				line = "no key needed";
				c = 0xFF6BE68A;
			} else {
				long have = dev.skyglass.planner.Stock.seen(key);
				line = have > 0 ? keyName + " ✔ " + have : "needs a " + keyName;
				c = have > 0 ? 0xFF6BE68A : 0xFFFF6B6B;
			}
			Gizmos.billboardText(line, at.add(0, -0.32, 0), net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(c).withScale(0.38f)).setAlwaysOnTop();
		}
	}

	/**
	 * Frozen corpses wear the helmet of their kind: Lapis, Tungsten (miner's), Umber (Yog) and Vanguard. -1 = not a corpse. The id is read
	 * once per item data (1.56.29: the whole item data was copied for every corpse, twice a frame, for the glow).
	 */
	static int corpseColor(ItemStack head) {
		return switch (dev.skyglass.data.SbKey.idOf(head)) {
			case "LAPIS_ARMOR_HELMET" -> 0x3F6BFF; // blue
			case "MINERAL_HELMET" -> 0xB4B8BF; // grey
			case "ARMOR_OF_YOG_HELMET", "YOG_HELMET" -> 0xFF8A1F; // orange
			case "VANGUARD_HELMET" -> 0xFFD21F; // gold
			default -> -1;
		};
	}

	// ----------------------------------------------------------------------------------------------- glow ---

	/** Mobs: any living thing that is not a real player, an armor stand or you. Skinned "players" without a tab list entry are mobs here. */
	private static boolean isMob(Entity e, Minecraft mc) {
		if (!(e instanceof LivingEntity le) || e instanceof ArmorStand || e == mc.player || !le.isAlive() || le.isRemoved() || le.getHealth() <= 0f || le.deathTime > 0 || le.isInvisible()) return false; // gone or dying: no outline
		if (e instanceof Player p) {
			var conn = mc.getConnection();
			return conn != null && conn.getPlayerInfo(p.getUUID()) == null;
		}
		return true;
	}

	/** 0xRRGGBB of the outline glow of this entity (the pink of the mobs), or -1. */
	public static int glowColor(Entity e) {
		if (!inShaft) return -1;
		if (e instanceof ArmorStand) { // frozen corpses glow in their kind's colour
			if (e.isRemoved() || LOOTED.contains(e.getId())) return -1;
			for (Target t : CORPSES) {
				// still a corpse right now: once its head is gone (looted, despawned) the outline goes with it
				if (t.entity() == e) return corpseColor(((ArmorStand) e).getItemBySlot(EquipmentSlot.HEAD)) >= 0 ? t.rgb() : -1;
			}
			return -1;
		}
		if (!GlassConfig.get().mineEspMobs) return -1;
		return isMob(e, Minecraft.getInstance()) ? MOB : -1;
	}

	// ----------------------------------------------------------------------------------------------- drawing ---

	/** Called once per frame before the gizmos are collected: adds the beams, labels and blocks of this frame. */
	public static void emit() {
		if (!inShaft) return;
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		try {
			GlassConfig cfg = GlassConfig.get();
			float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			Vec3 cam = mc.player.getEyePosition(pt);
			// mobs and corpses: only the glow outline around the model (see glowColor), no boxes.
			// The entrance is a name without a body, so nothing could glow: a slim green beam marks it instead.
			for (Target t : ENTRANCES) {
				if (!t.entity().isAlive() || far(t.entity(), cam)) continue;
				Vec3 p = t.entity().getPosition(pt);
				Gizmos.line(p.add(0, -1, 0), p.add(0, 5, 0), Colors.argb(STROKE_ALPHA, t.rgb()), 3.2f).setAlwaysOnTop();
			}
			if (cfg.mineEspFossils) BlockEsp.emit(cam, Colors.argb(0x26, BlockEsp.FILL), Colors.argb(STROKE_ALPHA, Colors.border(BlockEsp.FILL)), 3.2f);
			if (cfg.corpseKeys) corpseLabels(cam, pt);
		} catch (RuntimeException dbgEx) {
			dev.skyglass.debug.DebugLog.error("mining.MineshaftEsp:270", dbgEx);
			// a strange entity must never break the frame
		}
	}

	private static boolean far(Entity e, Vec3 cam) {
		return Math.abs(e.getX() - cam.x) > range() || Math.abs(e.getY() - cam.y) > range() || Math.abs(e.getZ() - cam.z) > range();
	}
}
