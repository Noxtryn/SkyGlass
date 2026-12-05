package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.mining.TreePipes;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Progress menus as a pipe (5.2, asked for, like the Heart of the Mountain): where Hypixel lays out levels as a path of coloured
 * panes - Bestiary Milestones, SkyBlock Leveling, a skill's or a collection's levels - every step is a pipe tile, joined to the step
 * before and after it. Reached (a green pane): green liquid; not yet (yellow or red): red liquid. The level number stays on top.
 * <p>
 * A menu counts when at least four named panes in green, yellow or red carry the same name with a level after it ("Level 290",
 * "Farming XX", "Bestiary Milestone 7"), and at least two of them stand next to each other. Read once per change of the menu.
 */
public final class ProgressPipes {
	private ProgressPipes() {
	}

	static final byte NONE = 0, LOCKED = 1, OPEN = 2;
	private static final int GREEN = 0xFF45DC7A, RED = 0xFFE5483E;
	private static final Pattern STEP = Pattern.compile("^(.+?) ([0-9]{1,4}|[IVXLC]{1,7})$");

	private static int lastScreen, lastState = Integer.MIN_VALUE;
	private static boolean on;
	private static final byte[] state = new byte[54];
	private static final int[] level = new int[54];
	private static final boolean[] LINK = new boolean[4];
	private static final int[] ARM = new int[4];

	/** A pane's state by its colour: green reached, yellow (the next one) and red not yet; any other pane is none. */
	static byte state(String paneId) {
		return switch (paneId) {
			case "lime_stained_glass_pane", "green_stained_glass_pane" -> OPEN;
			case "yellow_stained_glass_pane", "orange_stained_glass_pane", "red_stained_glass_pane" -> LOCKED;
			default -> NONE;
		};
	}

	/** "Farming XX" -> {"Farming", "20"}; null when the name has no level at its end. */
	static String[] step(String name) {
		Matcher m = STEP.matcher(name.strip());
		if (!m.matches()) return null;
		String lvl = m.group(2);
		int n = Character.isDigit(lvl.charAt(0)) ? Integer.parseInt(lvl) : dev.skyglass.data.EnchantColors.level(lvl);
		return n <= 0 ? null : new String[] {m.group(1).toLowerCase(Locale.ROOT), String.valueOf(n)};
	}

	/** Whether this stack is a step of a progress path (for the icons: such a pane keeps no icon of its own). */
	public static boolean isStep(ItemStack s) {
		return state(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()) != NONE && step(dev.skyglass.util.Rx.noCodes(s.getHoverName().getString())) != null;
	}

	/** Paints the pipe tile of this slot over its item, in a progress menu. After the item, before its number. */
	public static void paint(GuiGraphicsExtractor g, Screen screen, Slot slot) {
		if (!GlassConfig.get().progressPipes || !(screen instanceof ContainerScreen cs) || slot.container instanceof Inventory) return;
		try {
			if (!sync(cs)) return;
			int i = slot.index;
			if (i < 0 || i >= 54 || state[i] == NONE) return;
			int row = i / 9, col = i % 9;
			link(0, i, row > 0 ? i - 9 : -1);
			link(1, i, col < 8 ? i + 1 : -1);
			link(2, i, i + 9 < 54 ? i + 9 : -1);
			link(3, i, col > 0 ? i - 1 : -1);
			TreePipes.pipe(g, slot.x - 1, slot.y - 1, LINK, ARM, state[i] == OPEN ? GREEN : RED, 0);
		} catch (RuntimeException e) {
			dev.skyglass.gui.Glass.abort();
			dev.skyglass.debug.DebugLog.error("inventory.ProgressPipes", e);
		}
	}

	/** An arm toward the next or the previous level only (a snake's neighbouring column is no step of it); green between two reached. */
	private static void link(int d, int i, int j) {
		LINK[d] = j >= 0 && state[j] != NONE && Math.abs(level[j] - level[i]) == 1;
		ARM[d] = !LINK[d] ? 0 : state[i] == OPEN && state[j] == OPEN ? GREEN : RED;
	}

	private static boolean sync(ContainerScreen cs) {
		int id = System.identityHashCode(cs);
		int st = cs.getMenu().getStateId();
		if (id != lastScreen || st != lastState) {
			lastScreen = id;
			lastState = st;
			on = read(cs);
		}
		return on;
	}

	private static boolean read(ContainerScreen cs) {
		java.util.Arrays.fill(state, NONE);
		String t = cs.getTitle().getString().strip().toLowerCase(Locale.ROOT);
		if (t.equals("heart of the mountain") || t.equals("heart of the forest")) return false; // their own pipes
		var slots = cs.getMenu().slots;
		int n = Math.min(54, cs.getMenu().getRowCount() * 9);
		String name = null;
		int steps = 0;
		for (int i = 0; i < n && i < slots.size(); i++) {
			if (!slots.get(i).hasItem()) continue;
			ItemStack s = slots.get(i).getItem();
			byte st = state(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
			if (st == NONE) continue;
			String[] step = step(dev.skyglass.util.Rx.noCodes(ItemUtil.name(s)));
			if (step == null) continue;
			if (name == null) name = step[0];
			else if (!name.equals(step[0])) return clear(); // two kinds of named panes: not one path
			state[i] = st;
			level[i] = Integer.parseInt(step[1]);
			steps++;
		}
		if (steps < 4) return clear();
		for (int i = 0; i < n; i++) {
			if (state[i] == NONE) continue;
			if (i % 9 < 8 && state[i + 1] != NONE && Math.abs(level[i + 1] - level[i]) == 1) return true;
			if (i + 9 < n && state[i + 9] != NONE && Math.abs(level[i + 9] - level[i]) == 1) return true;
		}
		return clear();
	}

	private static boolean clear() {
		java.util.Arrays.fill(state, NONE);
		return false;
	}
}
