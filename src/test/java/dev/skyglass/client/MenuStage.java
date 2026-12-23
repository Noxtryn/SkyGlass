package dev.skyglass.client;

import dev.skyglass.look.Easel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Puts the menus on the easel with the buttons the game would have given them. */
public final class MenuStage {
	private MenuStage() {
	}

	public interface Open {
		void open(Easel e, Screen s) throws InterruptedException;
	}

	private static List<AbstractWidget> given(String... keys) {
		List<AbstractWidget> l = new ArrayList<>();
		for (String k : keys) l.add(Button.builder(Component.translatable(k), b -> { }).size(k.startsWith("options.") ? 20 : 98, 20).build());
		return l;
	}

	public static void paint(int w, int h, String as, Open open) throws Exception {
		Easel e = Easel.of(w, h);
		HomeScreen home = new HomeScreen();
		size(home, w, h);
		home.arrange(given("menu.singleplayer", "menu.multiplayer", "menu.online", "modmenu.title", "options.language", "menu.options", "menu.quit", "options.accessibility", "title.credits"));
		open.open(e, home);
		e.save("menu-home-" + as);

		e = Easel.of(w, h);
		PauseMenu pause = new PauseMenu() { // the game's own darkening needs a running game
			@Override
			public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float partial) { // #mc<26.4
			//#mc26.4 public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g) {
				g.fillGradient(0, 0, width, height, 0x50000000, 0x80000000);
			}
		};
		size(pause, w, h);
		pause.arrange(given("menu.returnToGame", "gui.advancements", "gui.stats", "menu.sendFeedback", "menu.reportBugs", "menu.options", "menu.playerReporting", "modmenu.title", "menu.disconnect"));
		open.open(e, pause);
		e.save("menu-pause-" + as);
		if (dev.skyglass.net.Proxies.here()) // the legit edition has no such window and is tested without this class
			Class.forName("dev.skyglass.client.ProxyStage").getMethod("paint", int.class, int.class, String.class, Open.class).invoke(null, w, h, as, open);
	}

	static void size(Screen s, int w, int h) {
		s.width = w;
		s.height = h;
	}
}
