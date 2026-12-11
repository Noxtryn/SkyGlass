package dev.skyglass.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Texts;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Search in any menu (1.53): Ctrl+F opens a small search field under the menu; while it holds words, every item whose name and lore do
 * not contain them is dimmed - the ones you look for stand out. Esc clears it, a second Esc closes it (and only the third the menu).
 * Not over SkyGlass's own full-screen overlays (they have their own search).
 */
public final class MenuSearch {
	private MenuSearch() {
	}

	private static Screen owner;
	private static String query = "";
	private static boolean focused;
	private static final Texts TEXTS = new Texts();
	/** Whether a stack matches the current words (cleared when they change). */
	private static final Map<ItemStack, Boolean> MATCH = new IdentityHashMap<>();
	private static int fx, fy, fw;

	/** AI 10.4: words the Agent Pet asked for; the next menu that opens within {@link #presetUntil} starts with them (the item marked). */
	private static String preset = "";
	private static long presetUntil;

	/** The Agent Pet found an item and opens its page: that menu starts searching for {@code words} (nothing is clicked). */
	public static void preset(String words) {
		preset = words == null ? "" : words.strip();
		presetUntil = System.currentTimeMillis() + 6000;
	}

	public static void init() {
		dev.skyglass.util.Typing.field(s -> s == owner && focused);
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) return;
			if (!preset.isEmpty() && System.currentTimeMillis() < presetUntil && dev.skyglass.overlay.OverlayManager.get(screen) == null) {
				owner = screen;
				focused = false;
				set(preset.toLowerCase(Locale.ROOT));
				preset = "";
			}
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (s == owner) draw(g, s, mx, my);
			});
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !key(s, e.key(), e.hasControlDown()));
			ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> {
				if (s != owner || !focused) return true;
				if (e.isAllowedChatCharacter() && query.length() < 24) set(query + e.codepointAsString());
				return false;
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
				if (s != owner) return true;
				boolean in = e.x() >= fx && e.x() < fx + fw && e.y() >= fy && e.y() < fy + 18;
				focused = in;
				return !in;
			});
			ScreenEvents.remove(screen).register(s -> {
				if (s == owner) close();
			});
		});
	}

	private static void set(String q) {
		query = q;
		MATCH.clear();
	}

	private static void close() {
		owner = null;
		focused = false;
		set("");
	}

	/** True when the key was for the search (Ctrl+F opens it; while it has the focus every key is for it). */
	private static boolean key(Screen s, int key, boolean ctrl) {
		if (key == InputConstants.KEY_F && ctrl && GlassConfig.get().menuSearch && dev.skyglass.overlay.OverlayManager.get(s) == null) {
			owner = s;
			focused = true;
			return true;
		}
		if (s != owner) return false;
		if (key == InputConstants.KEY_ESCAPE) {
			if (!query.isEmpty()) set("");
			else close();
			return true;
		}
		if (!focused) return false;
		if (key == InputConstants.KEY_BACKSPACE && !query.isEmpty()) set(query.substring(0, query.length() - 1));
		else if (key == InputConstants.KEY_RETURN) focused = false; // the filter stays, the keys go back to the menu
		return true; // E or a number must not close the menu or move an item while you type
	}

	private static void draw(GuiGraphicsExtractor g, Screen s, int mx, int my) {
		int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 166) / 2, 176, 166};
		fw = box[2];
		fx = box[0];
		fy = box[1] + box[3] + 6;
		if (fy + 18 > s.height - 2) fy = Math.max(2, box[1] - 24 - 26); // no room under it: above the shortcuts
		Glass.begin();
		try {
			Controls.search(g, net.minecraft.client.Minecraft.getInstance().font, TEXTS, fx, fy, fw, 18, query, "Search this menu", focused,
					focused && (System.currentTimeMillis() / 530) % 2 == 0, mx >= fx && mx < fx + fw && my >= fy && my < fy + 18 ? 1f : 0f);
		} finally {
			Glass.end(g);
		}
		TEXTS.flush(g, net.minecraft.client.Minecraft.getInstance().font);
	}

	/** Over a slot of the open menu: dims an item that does not match (drawn after the item). */
	static void dim(GuiGraphicsExtractor g, Screen s, Slot slot) {
		if (s != owner || query.isEmpty() || !slot.hasItem()) return;
		ItemStack st = slot.getItem();
		Boolean ok = MATCH.get(st);
		if (ok == null) {
			String q = query.toLowerCase(Locale.ROOT);
			ok = st.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q) || String.join(" ", ItemUtil.lore(st)).toLowerCase(Locale.ROOT).contains(q);
			MATCH.put(st, ok);
		}
		if (!ok) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xC0101016);
	}
}
