package dev.skyglass.dungeon;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The terminals of Floor 7 / Master Mode 7 (1.56.5, asked for): in the terminal's menu the items still to click are framed green and the
 * rest is dimmed - you click yourself, each click as always.
 * <ul>
 * <li>"Correct all the panes!" - every pane that is not green yet.</li>
 * <li>"Click in order!" - the next number bright, the one after it lighter.</li>
 * <li>"What starts with: 'A'?" - every item whose name starts with the letter and is not clicked (no glint) yet.</li>
 * <li>"Select all the RED items!" - every item of the colour (glass, wool, dye, terracotta, concrete ...) not clicked yet.</li>
 * </ul>
 */
public final class Terminals {
	private Terminals() {
	}

	private enum Kind { NONE, PANES, ORDER, LETTER, COLOR }

	private static final Pattern LETTER = Pattern.compile("^What starts with: '(\\w)'\\?");
	private static final Pattern COLOR = Pattern.compile("^Select all the ([\\w ]+?) items!?");
	private static Screen screen;
	private static Kind kind = Kind.NONE;
	private static String arg = "";
	private static int stateId = Integer.MIN_VALUE;
	private static int next = -1, after = -1;

	private static void detect(Screen s) {
		if (s == screen) return;
		screen = s;
		stateId = Integer.MIN_VALUE;
		String t = dev.skyglass.util.Rx.noCodes(s.getTitle().getString()).strip();
		Matcher m;
		if (t.startsWith("Correct all the panes")) kind = Kind.PANES;
		else if (t.startsWith("Click in order")) kind = Kind.ORDER;
		else if ((m = LETTER.matcher(t)).find()) {
			kind = Kind.LETTER;
			arg = m.group(1).toLowerCase(Locale.ROOT);
		} else if ((m = COLOR.matcher(t)).find()) {
			kind = Kind.COLOR;
			arg = m.group(1).toLowerCase(Locale.ROOT).replace("silver", "light gray").replace(' ', '_');
		} else kind = Kind.NONE;
	}

	private static String id(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
	}

	/** "Click in order!": the lowest number that is still red, and the one after it (worked out once per menu state). */
	private static void order(AbstractContainerScreen<?> cs) {
		int st = cs.getMenu().getStateId();
		if (st == stateId) return;
		stateId = st;
		int lo = Integer.MAX_VALUE, lo2 = Integer.MAX_VALUE;
		next = after = -1;
		for (Slot sl : cs.getMenu().slots) {
			if (sl.container instanceof net.minecraft.world.entity.player.Inventory || !sl.hasItem()) continue;
			ItemStack s = sl.getItem();
			if (!id(s).equals("red_stained_glass_pane")) continue;
			int n = s.getCount();
			if (n < lo) {
				lo2 = lo;
				after = next;
				lo = n;
				next = sl.index;
			} else if (n < lo2) {
				lo2 = n;
				after = sl.index;
			}
		}
	}

	/** The colour an item stands for in "Select all the ... items!" ("red", "light_blue"), by its id. */
	private static String colorOf(String id) {
		return switch (id) {
			case "lapis_lazuli" -> "blue";
			case "cocoa_beans" -> "brown";
			case "ink_sac" -> "black";
			case "bone_meal" -> "white";
			default -> id;
		};
	}

	private static boolean wanted(ItemStack s) {
		if (s.isEmpty() || s.hasFoil()) return false; // a clicked one glints
		String id = id(s);
		return switch (kind) {
			case PANES -> id.equals("red_stained_glass_pane");
			case LETTER -> {
				String name = dev.skyglass.util.Rx.noCodes(s.getHoverName().getString()).strip().toLowerCase(Locale.ROOT);
				yield !id.equals("black_stained_glass_pane") && name.startsWith(arg); // black panes are the filler
			}
			case COLOR -> {
				String c = colorOf(id);
				yield !id.equals("black_stained_glass_pane") && (c.equals(arg) || c.startsWith(arg + "_")) && !(arg.equals("blue") && c.startsWith("light_blue"))
						&& !(arg.equals("gray") && c.startsWith("light_gray"));
			}
			default -> false;
		};
	}

	/** Over a slot of a terminal: green for what to click, dark for the rest. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().terminalSolver || slot.container instanceof net.minecraft.world.entity.player.Inventory) return;
		detect(s);
		if (kind == Kind.NONE || !(s instanceof AbstractContainerScreen<?> cs)) return;
		int x = slot.x, y = slot.y;
		if (kind == Kind.ORDER) {
			order(cs);
			if (slot.index == next) frame(g, x, y, 0xFF6BE68A, 0x806BE68A);
			else if (slot.index == after) frame(g, x, y, 0x906BE68A, 0x306BE68A);
			else if (slot.hasItem() && id(slot.getItem()).equals("red_stained_glass_pane")) g.fill(x, y, x + 16, y + 16, 0x90000000);
			return;
		}
		if (!slot.hasItem()) return;
		if (wanted(slot.getItem())) frame(g, x, y, 0xFF6BE68A, 0x706BE68A);
		else if (!id(slot.getItem()).equals("black_stained_glass_pane")) g.fill(x, y, x + 16, y + 16, 0xA0000000); // not this one: dimmed
	}

	private static void frame(GuiGraphicsExtractor g, int x, int y, int border, int fill) {
		g.fill(x, y, x + 16, y + 16, fill);
		g.fill(x - 1, y - 1, x + 17, y, border);
		g.fill(x - 1, y + 16, x + 17, y + 17, border);
		g.fill(x - 1, y, x, y + 16, border);
		g.fill(x + 16, y, x + 17, y + 16, border);
	}

	/** The screen closed (or another one opened): forget it. */
	static void reset() {
		screen = null;
		kind = Kind.NONE;
	}

	static Minecraft mc() {
		return Minecraft.getInstance();
	}
}
