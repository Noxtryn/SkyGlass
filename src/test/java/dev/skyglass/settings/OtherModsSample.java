package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.settings.OtherMods.Mod;
import dev.skyglass.settings.OtherMods.Twice;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.screens.Screen;

/** The window about other SkyBlock mods as a new player sees it, for the pictures of the themes (look/LookTest). */
public final class OtherModsSample {
	private OtherModsSample() {
	}

	/** Beside these mods as they start: the question that comes by itself ({@code first}) or the window from the settings, or its {@code list} with two switched on. */
	public static Screen of(GlassConfig c, boolean first, boolean list, String... ids) {
		back(c);
		List<Mod> mods = new ArrayList<>();
		for (String id : ids) for (Mod m : OtherMods.table().mods()) if (m.id().equals(id)) mods.add(m);
		List<Twice> twice = OtherMods.twice(OtherMods.table(), c, mods, f -> null);
		OtherModsScreen s = new OtherModsScreen(null, mods, twice, first);
		if (list) s.choose();
		else if (!first) for (Twice t : twice) OtherMods.leave(c, t);
		if (list || !first) for (int i = 0; i < 2 && i < twice.size(); i++) OtherMods.take(c, twice.get(i));
		return s;
	}

	/** Every setting as it was. */
	public static void back(GlassConfig c) {
		OtherMods.comeBack(c, Set.of());
	}
}
