package dev.skyglass.settings;

import java.lang.reflect.Field;

/** Opens the settings' windows, and the window in one of its states, for the pictures of the themes (look/LookTest). */
public final class SettingsSample {
	private SettingsSample() {
	}

	private static void set(SettingsScreen s, String field, Object value) {
		try {
			Field f = SettingsScreen.class.getDeclaredField(field);
			f.setAccessible(true);
			f.set(s, value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Opt wanted;

	/** A page by its name; "search:words", "profiles", "menu" (one is there to {@link #press}), "dialog" (it asks before it does something). */
	public static void open(SettingsScreen s, String what) {
		if (what.startsWith("search:")) {
			set(s, "query", what.substring(7));
			set(s, "searchFocus", true);
		} else if (what.equals("profiles")) {
			for (App a : Catalog.apps()) if (a.profiles()) set(s, "app", a);
			set(s, "page", null);
		} else if (what.equals("menu") || what.equals("dialog")) {
			for (Opt o : Catalog.all()) {
				boolean menu = what.equals("menu");
				if (!o.visible() || o.locked() || (menu ? o.kind != Opt.Kind.MENU || o.options().length < 4 || o.options().length > 9 : o.confirm() == null || o.confirm().isEmpty())) continue;
				s.show(o.owner());
				if (menu) wanted = o;
				else set(s, "sheetOpt", o);
				return;
			}
			throw new IllegalStateException("nothing to show: " + what);
		} else s.show(Catalog.page(what));
	}

	/** Clicks the button of the menu, once the window was painted: the list hangs where it does in the game. */
	public static void press(SettingsScreen s) {
		dev.skyglass.ui.Hits hits;
		try {
			Field f = SettingsScreen.class.getDeclaredField("hits");
			f.setAccessible(true);
			hits = (dev.skyglass.ui.Hits) f.get(s);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		int button = -1; // its row is one too, and wider
		for (int y = 0; y < s.height; y += 4) {
			for (int x = 0; x < s.width; x += 4) {
				int i = hits.find(x, y);
				if (i >= 0 && hits.ref(i) == wanted && (button < 0 || hits.w(i) < hits.w(button))) button = i;
			}
		}
		if (button < 0) throw new IllegalStateException("no button for " + wanted.title);
		var left = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
		s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(hits.x(button) + 3, hits.y(button) + 3, left), false);
	}

	/** The small window where one writes a shortcut. */
	public static net.minecraft.client.gui.screens.Screen shortcut() {
		return new ShortcutScreen(null, ShortcutScreen.Mode.SHORTCUT, null);
	}
}
