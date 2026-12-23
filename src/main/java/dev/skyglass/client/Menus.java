package dev.skyglass.client;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.Tone;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * SkyGlass's menus in place of the game's title and pause screen (22.12.2026, asked for). They are those screens - other mods still find what they look
 * for - and let the game build its buttons first; only then every button gets its place and its glass. So each does exactly what the game's does,
 * in every version, and what another mod or a server adds is there, too. When something goes wrong the game's own screen comes back.
 */
public final class Menus {
	private Menus() {
	}

	private static boolean broken;

	/** The screen to open for the one asked for (mixin/GuiMixin). */
	public static Screen own(Screen s) {
		if (s == null || broken || !GlassConfig.get().ownMenus) return s;
		try {
			if (s.getClass() == TitleScreen.class) return new HomeScreen();
			if (s.getClass() == PauseScreen.class && ((PauseScreen) s).showsPauseMenu()) return new PauseMenu();
		} catch (RuntimeException | LinkageError e) {
			fail(e);
		}
		return s;
	}

	static void fail(Throwable e) {
		broken = true;
		SkyGlass.LOGGER.error("SkyGlass's menus are off until the next start, Minecraft's own are back", e);
	}

	/** What the game (and other mods) put on the screen, by what it is. */
	static final class Parts {
		/** Buttons with words, in their order. */
		final List<AbstractButton> words = new ArrayList<>();
		/** Small ones with only a picture, and anything that is no button: they stay as they are and only move. */
		final List<AbstractWidget> small = new ArrayList<>();

		Parts(List<? extends GuiEventListener> from) {
			for (GuiEventListener l : from) {
				if (!(l instanceof AbstractWidget w) || l instanceof GlassButton) continue;
				if (w instanceof AbstractButton b && b.getWidth() > 24 && !b.getMessage().getString().isBlank()) words.add(b);
				else small.add(w);
			}
		}

		/** Takes the button whose words have this key out of the list; null when there is none. */
		AbstractButton take(String... keys) {
			for (String k : keys) {
				for (int i = 0; i < words.size(); i++) if (k.equals(key(words.get(i)))) return words.remove(i);
				for (int i = 0; i < small.size(); i++) if (small.get(i) instanceof AbstractButton b && k.equals(key(b))) {
					small.remove(i);
					return b;
				}
			}
			return null;
		}
	}

	static String key(AbstractWidget w) {
		return w.getMessage().getContents() instanceof TranslatableContents t ? t.getKey() : "";
	}

	/** The sign for a button of the game, null for one we do not know. */
	static Icon icon(AbstractWidget w) {
		return switch (key(w)) {
			case "menu.online" -> Icon.REALM;
			case "menu.options" -> Icon.SLIDERS;
			case "gui.advancements" -> Icon.TROPHY;
			case "gui.stats" -> Icon.CHART;
			case "menu.shareToLan", "menu.multiplayerOptions.button", "options.worldOptions.button", "menu.server_links" -> Icon.GLOBE;
			case "menu.playerReporting" -> Icon.PEOPLE;
			case "modmenu.title" -> Icon.GRID;
			default -> null;
		};
	}

	/** The pane the buttons lie on: clear enough to see the stones or the world through it, dense enough to read on. */
	static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (Theme.classic()) {
			Glass.window(g, x, y, w, h);
			return;
		}
		int tint = Theme.tint();
		Glass.glass(g, x, y, w, h, 14, 1f, 0, Tone.light() ? 0.80f : 0.64f, Glass.lerp(0xFF000000 | tint, 0xFF1C2233, 0.6f) & 0xFFFFFF, Glass.lerp(0xFF000000 | tint, 0xFF0A0D18, 0.6f) & 0xFFFFFF);
	}

	/** Dark to light and back: the button of both menus. */
	static GlassButton mode() {
		GlassButton[] b = new GlassButton[1];
		b[0] = GlassButton.of(GlassButton.Look.PILL, GlassConfig.get().lightMode ? Icon.MOON : Icon.SUN, "", () -> {
			GlassConfig c = GlassConfig.get();
			c.lightMode = !c.lightMode;
			b[0].icon(c.lightMode ? Icon.MOON : Icon.SUN);
			GlassConfig.save();
		});
		b[0].spoken("Dark or light mode");
		return b[0];
	}

	/** Lays rows of buttons out, each row as wide as the pane and its buttons equally wide. */
	static int rows(List<GlassButton> all, int x, int y, int w, int h, int gap, int perRow) {
		for (int i = 0; i < all.size(); i += perRow) {
			int n = Math.min(perRow, all.size() - i);
			for (int k = 0; k < n; k++) {
				int x0 = x + (w + gap) * k / n, x1 = x + (w + gap) * (k + 1) / n - gap;
				all.get(i + k).at(x0, y, x1 - x0, h);
			}
			y += h + gap;
		}
		return y;
	}
}
