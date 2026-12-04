package dev.skyglass.dungeon;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;

/**
 * Spirit Leap (1.56.6): in the leap menu (Spirit Leap, Infinileap) every player's head gets their class - its colour as a band and its
 * letter in the corner - and a dead player's head is darkened, so the right one is found at a glance. The classes come from the tab
 * list's party lines ("Name (Mage XXV)", "Name (DEAD)").
 */
public final class LeapOverlay {
	private LeapOverlay() {
	}

	private static final Pattern CLASS = Pattern.compile("(\\w{1,16})\\s*\\((Archer|Berserk|Healer|Mage|Tank)\\b");
	private static final Pattern DEAD = Pattern.compile("(\\w{1,16})\\s*\\(DEAD\\)");
	private static Screen screen;
	private static boolean leap;
	private static final Map<String, String> CLASSES = new HashMap<>();
	private static final List<String> DEADS = new ArrayList<>();

	private static void detect(Screen s) {
		if (s == screen) return;
		screen = s;
		String t = s.getTitle().getString();
		leap = t.contains("Spirit Leap") || t.contains("Infinileap");
		if (!leap) return;
		CLASSES.clear();
		DEADS.clear();
		TabInfo tab = BoardReader.tab();
		if (tab == null) return;
		List<String> all = new ArrayList<>();
		for (List<String> l : tab.sections.values()) all.addAll(l);
		for (TabInfo.Widget w : tab.widgets.values()) all.addAll(w.lines());
		for (String line : all) {
			String t2 = dev.skyglass.util.Rx.noCodes(line);
			Matcher m = CLASS.matcher(t2);
			if (m.find()) CLASSES.put(m.group(1), m.group(2));
			Matcher d = DEAD.matcher(t2);
			if (d.find()) DEADS.add(d.group(1));
		}
	}

	private static int color(String cls) {
		return switch (cls) {
			case "Mage" -> 0x55FFFF;
			case "Archer" -> 0xFFAA00;
			case "Berserk" -> 0xFF5555;
			case "Healer" -> 0xFF55FF;
			case "Tank" -> 0x55FF55;
			default -> 0xAAAAAA;
		};
	}

	/** Over a head in the leap menu: the class band and letter, or darkened when the player is dead. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().leapOverlay || slot.container instanceof net.minecraft.world.entity.player.Inventory || !slot.hasItem()) return;
		detect(s);
		if (!leap || !BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).getPath().equals("player_head")) return;
		String name = dev.skyglass.util.Rx.noCodes(slot.getItem().getHoverName().getString()).strip();
		int x = slot.x, y = slot.y;
		if (DEADS.contains(name)) {
			g.fill(x, y, x + 16, y + 16, 0xB0000000);
			g.text(Minecraft.getInstance().font, "✖", x + 4, y + 4, 0xFFFF5555, true);
			return;
		}
		String cls = CLASSES.get(name);
		if (cls == null) return;
		int c = color(cls);
		g.fill(x, y + 13, x + 16, y + 16, 0xE0000000 | c);
		g.text(Minecraft.getInstance().font, cls.substring(0, 1), x + 1, y + 1, 0xFF000000 | c, true);
	}
}
