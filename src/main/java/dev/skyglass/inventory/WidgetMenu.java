package dev.skyglass.inventory;

import dev.skyglass.board.BoardReader;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The settings of the tab list's widgets ({@code /widget}: "(1/2) Widgets in Dwarven Mines", recorded 6.12.2026; docs/PHASES-53.md
 * phase 1): a widget that is on ("Currently: ENABLED", "ALWAYS ENABLED") gets a green frame, one that is off ("Currently: DISABLED")
 * a red one. A widget SkyGlass reads gets a small dot in the accent colour and a line in its tooltip - so it is not switched off by
 * mistake, and one that is off can be switched on. What SkyGlass reads is what its modules asked the tab list for this session
 * ({@link BoardReader#asked()}): nothing guessed. Worked out once per item while the menu is open.
 */
public final class WidgetMenu {
	private WidgetMenu() {
	}

	static final int NONE = 0, ON = 1, OFF = 2;

	private static final Pattern TITLE = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Widgets in .+$");
	private static final Pattern CURRENTLY = Pattern.compile("^Currently: (ALWAYS ENABLED|ENABLED|DISABLED)$");
	/**
	 * What a widget shows under titles of other names - from the preview in the recorded menu: General Info is the "Area", "Server",
	 * "Gems", "Fairy Souls" lines, the Profile widget holds "SB Level", "Bank" and "Interest"; the Effects widget is "Active Effects".
	 */
	private static final Map<String, List<String>> SHOWS = Map.of("general info", List.of("area", "server", "gem", "fairy soul"), "profile",
			List.of("profile", "sb level", "bank", "interest"), "effect", List.of("active effect"));

	// ------------------------------------------------------------------------------------------------ deciding (no game needed)

	/** The widget settings of an island ("Widgets in Dwarven Mines", with or without its page "(1/2) "). */
	static boolean menu(String title) {
		return TITLE.matcher(title.strip()).matches();
	}

	/** {@link #ON}, {@link #OFF}, or {@link #NONE} for an item that is no widget (the preview, the priority changer, a pane). */
	static int state(List<String> lore) {
		for (String raw : lore) {
			Matcher m = CURRENTLY.matcher(raw.strip());
			if (m.matches()) return m.group(1).equals("DISABLED") ? OFF : ON;
		}
		return NONE;
	}

	/** "✔ Forge Widget" -> "forge", "Powders" -> "powder": lower case, without the mark, " Widget" and a plural s. */
	static String base(String name) {
		String n = name.strip().toLowerCase(Locale.ROOT);
		if (n.startsWith("✔") || n.startsWith("✖")) n = n.substring(1).strip();
		if (n.endsWith(" widget")) n = n.substring(0, n.length() - 7).strip();
		if (n.length() > 3 && n.endsWith("s")) n = n.substring(0, n.length() - 1);
		return n;
	}

	/** Whether SkyGlass reads the widget named {@code name}: one of the tab titles its modules asked for ({@code asked}) is this widget's. */
	static boolean read(String name, Set<String> asked) {
		String b = base(name);
		List<String> shows = SHOWS.getOrDefault(b, List.of(b));
		for (String a : asked) if (shows.contains(base(a))) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ in the menu

	private static Screen screen;
	private static boolean inMenu;
	/** Per item: {state, read by SkyGlass}. */
	private static final Map<ItemStack, int[]> CACHE = new WeakHashMap<>();

	private static boolean open(Screen s) {
		if (s != screen) { // asked once per screen
			screen = s;
			inMenu = s != null && menu(Rx.noCodes(s.getTitle().getString()));
			CACHE.clear();
		}
		return inMenu;
	}

	private static int[] info(ItemStack st) {
		int[] i = CACHE.get(st);
		if (i == null) {
			int state = state(ItemUtil.lore(st));
			boolean read = state != NONE && read(Rx.noCodes(ItemUtil.name(st)), BoardReader.asked());
			i = new int[] {state, read ? 1 : 0};
			CACHE.put(st, i);
		}
		return i;
	}

	/** Over a widget of the menu: its frame (on green, off red) and, when SkyGlass reads it, the dot in the top left corner. */
	public static void paint(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (!GlassConfig.get().widgetMenu || slot.container instanceof Inventory || !slot.hasItem() || !open(s)) return;
		int[] i = info(slot.getItem());
		if (i[0] == NONE) return;
		Glass.begin(); // frame and dot as one element
		try {
			SlotMarks.frame(g, slot.x - 1, slot.y - 1, i[0] == ON ? 0xFF6BE68A : 0xFFFF5A4E);
			if (i[1] == 1) Glass.round(g, slot.x, slot.y, 4, 4, 2, 0xFF000000 | dev.skyglass.ui.Ui.accent());
		} finally {
			Glass.end(g);
		}
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (!GlassConfig.get().widgetMenu || !open(Minecraft.getInstance().gui.screen())) return;
				int[] i = info(stack);
				if (i[0] == NONE || i[1] == 0) return;
				lines.add(Component.empty());
				lines.add(Component.literal(i[0] == OFF ? "SkyGlass reads this widget - switch it on" : "SkyGlass reads this widget")
						.withStyle(s -> s.withColor(dev.skyglass.ui.Ui.accent())));
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("inventory.WidgetMenu:tooltip", e);
				// an odd item never breaks its tooltip
			}
		});
	}
}
