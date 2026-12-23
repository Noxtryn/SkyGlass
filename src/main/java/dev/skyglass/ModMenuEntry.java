package dev.skyglass;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * SkyGlass in Mod Menu (2.0, asked for): the button beside SkyGlass in Mod Menu's list opens the settings app - the same one as
 * {@code /sg}. Mod Menu finds this class through the "modmenu" entry of fabric.mod.json and only when it is installed; without Mod Menu
 * the class is never loaded.
 */
public final class ModMenuEntry implements ModMenuApi {
	/** Mod Menu's list, for the button in the pause menu; only call it when Mod Menu is installed. */
	public static net.minecraft.client.gui.screens.Screen list(net.minecraft.client.gui.screens.Screen back) {
		return ModMenuApi.createModsScreen(back);
	}

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return dev.skyglass.settings.SettingsScreen::new;
	}
}
