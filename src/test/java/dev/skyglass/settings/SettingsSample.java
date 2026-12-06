package dev.skyglass.settings;

/** Opens the settings' windows for the pictures of the themes (look/LookTest). */
public final class SettingsSample {
	private SettingsSample() {
	}

	public static void open(SettingsScreen s, String page) {
		s.show(Catalog.page(page));
	}

	/** The small window where one writes a shortcut. */
	public static net.minecraft.client.gui.screens.Screen shortcut() {
		return new ShortcutScreen(null, ShortcutScreen.Mode.SHORTCUT, null);
	}
}
