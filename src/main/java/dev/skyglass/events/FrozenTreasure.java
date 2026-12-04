package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Frozen treasures in the Glacial Cave on Jerry's Workshop (1.59.34, asked for). Every ten seconds one to four treasures freeze into the
 * ice at fixed places - gifts, Frozen Bait, Ice Bait, Glacial Fragments, the Glacial Talisman and more - and breaking the ice around one
 * gives it. SkyGlass outlines each through the walls (the game's own glow, plus a slim box at the item) in the colour of what it is, with
 * its name over it, out to the ESP range. The highlight goes the moment the treasure does.
 * <p>
 * A treasure is an armor stand with the item on its head, at one of the 47 places the wiki lists (game facts) or with its head in ice,
 * so a moved place is still found; penguins and the NPCs are neither. Gold: the rare ones (Red Gift, Glacial Talisman, Frozen Bait,
 * Glowy Chum Bait, Enchanted Packed Ice, Einary's Red Hoodie); green and white: the gifts; aqua: Glacial Fragments; light blue: the rest.
 */
public final class FrozenTreasure {
	private FrozenTreasure() {
	}

	/** Where treasures freeze in: the block of ice (x, y, z), from the wiki's Glacial Cave page. */
	private static final int[][] SPOTS = {{32, 80, 74}, {35, 80, 71}, {36, 80, 80}, {39, 80, 73}, {41, 79, 81}, {42, 77, 58}, {43, 77, 50},
			{43, 79, 73}, {45, 79, 49}, {45, 79, 70}, {46, 80, 84}, {47, 77, 65}, {50, 76, 52}, {50, 79, 34}, {50, 80, 88}, {52, 75, 45},
			{55, 79, 34}, {55, 80, 38}, {58, 79, 89}, {60, 76, 51}, {61, 78, 92}, {63, 76, 52}, {63, 76, 95}, {64, 78, 28}, {66, 81, 28},
			{73, 76, 31}, {73, 79, 52}, {75, 82, 20}, {76, 76, 55}, {78, 74, 99}, {78, 77, 40}, {79, 80, 73}, {82, 78, 26}, {89, 77, 84},
			{90, 77, 38}, {90, 77, 46}, {91, 76, 38}, {91, 77, 27}, {92, 74, 108}, {94, 77, 42}, {95, 76, 58}, {97, 75, 70}, {97, 81, 77},
			{98, 77, 76}, {98, 78, 75}, {103, 74, 98}, {104, 78, 68}};
	/** The middle of the cave, and how far from it the scan runs (the cave plus a walk up to it). */
	private static final Vec3 CAVE = new Vec3(68, 78, 64);
	private static final double NEAR_CAVE = 110;

	private static final int RARE = 0xFFAA00, GREEN = 0x55FF55, WHITE = 0xFFFFFF, FRAGMENT = 0x55FFFF, OTHER = 0x9FD8FF;

	private record Treasure(ArmorStand stand, String name, int rgb) {
	}

	private static final List<Treasure> FOUND = new ArrayList<>();
	private static boolean here;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(FrozenTreasure::tick);
	}

	private static void tick(Minecraft mc) {
		if (!GlassConfig.get().frozenTreasureEsp || !dev.skyglass.world.Soft.on() || mc.level == null || mc.player == null) {
			off();
			return;
		}
		if (ticks++ % 10 == 0) here = BoardReader.island() == Island.WINTER && mc.player.position().distanceTo(CAVE) < NEAR_CAVE;
		if (!here) {
			off();
			return;
		}
		if (ticks % 4 == 0) scan(mc.level, mc.player); // five times a second: new treasures come every ten seconds
	}

	private static void off() {
		here = false;
		FOUND.clear();
	}

	private static void scan(ClientLevel level, Player self) {
		FOUND.clear();
		double range = Math.max(8, GlassConfig.get().espRange);
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand a) || a.distanceToSqr(self) > range * range) continue;
			ItemStack head = a.getItemBySlot(EquipmentSlot.HEAD);
			if (head.isEmpty() || !(atSpot(a) || headInIce(level, a))) continue;
			String name = nameOf(head);
			FOUND.add(new Treasure(a, name, colorOf(name)));
		}
	}

	/** Standing at one of the 47 places: the item (on the head) in that block of ice, give or take a block. */
	private static boolean atSpot(ArmorStand a) {
		for (int[] s : SPOTS) {
			double dy = s[1] - a.getY();
			if (Math.abs(a.getX() - (s[0] + 0.5)) <= 1.2 && Math.abs(a.getZ() - (s[2] + 0.5)) <= 1.2 && dy >= -1.0 && dy <= 2.5) return true;
		}
		return false;
	}

	/** Its head in a block of ice (for a place the list does not have). */
	private static boolean headInIce(ClientLevel level, ArmorStand a) {
		for (double up : new double[] {a.isSmall() ? 0.75 : 1.6, 0.9}) {
			BlockState b = level.getBlockState(BlockPos.containing(a.getX(), a.getY() + up, a.getZ()));
			if (b.is(Blocks.ICE) || b.is(Blocks.PACKED_ICE) || b.is(Blocks.BLUE_ICE)) return true;
		}
		return false;
	}

	/** The treasure's name: the item's own, or from its SkyBlock id when it only says "Head". */
	private static String nameOf(ItemStack head) {
		String n = dev.skyglass.util.Rx.noCodes(dev.skyglass.data.ItemUtil.name(head)).trim();
		if (!n.isEmpty() && !n.endsWith("Head") && !n.equals("Air")) return n;
		String id = dev.skyglass.data.SbKey.idOf(head);
		if (id == null || id.isEmpty()) return "Treasure";
		StringBuilder b = new StringBuilder();
		for (String w : id.toLowerCase(Locale.ROOT).split("_")) if (!w.isEmpty()) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		return b.toString();
	}

	private static int colorOf(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.contains("red gift") || n.contains("talisman") || n.contains("frozen bait") || n.contains("glowy chum") || n.contains("enchanted packed")
				|| n.contains("hoodie")) return RARE;
		if (n.contains("green gift")) return GREEN;
		if (n.contains("white gift")) return WHITE;
		if (n.contains("fragment")) return FRAGMENT;
		return OTHER;
	}

	/** 0xRRGGBB of a treasure's outline glow, or -1. */
	public static int glowColor(Entity e) {
		if (!here || !(e instanceof ArmorStand a)) return -1;
		for (Treasure t : FOUND) if (t.stand() == e) return a.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ? -1 : t.rgb();
		return -1;
	}

	/** Once per frame: a slim box at each treasure's item and its name over it, through the walls. */
	public static void emit() {
		if (!here || FOUND.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		try {
			float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			for (Treasure t : FOUND) {
				ArmorStand a = t.stand();
				if (dev.skyglass.world.EspLive.gone(a) || a.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) continue;
				Vec3 p = a.getPosition(pt);
				double up = a.isSmall() ? 0.75 : 1.6;
				Vec3 item = p.add(0, up, 0);
				Gizmos.cuboid(new AABB(item.x - 0.32, item.y - 0.32, item.z - 0.32, item.x + 0.32, item.y + 0.32, item.z + 0.32),
						GizmoStyle.strokeAndFill(0xF2000000 | t.rgb(), 2.4f, 0x30000000 | t.rgb())).setAlwaysOnTop();
				Gizmos.billboardText(t.name(), item.add(0, 0.62, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | t.rgb()).withScale(0.42f)).setAlwaysOnTop();
			}
		} catch (RuntimeException dbgEx) {
			dev.skyglass.debug.DebugLog.error("events.FrozenTreasure", dbgEx);
			// a strange entity must never break the frame
		}
	}
}
