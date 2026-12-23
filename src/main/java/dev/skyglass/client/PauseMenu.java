package dev.skyglass.client;

import dev.skyglass.client.GlassButton.Look;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Logo;
import dev.skyglass.settings.SettingsScreen;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;

/** The pause menu in SkyGlass's glass (how it takes over: {@link Menus}): back to the game first, leaving last, everything else between. */
public class PauseMenu extends PauseScreen {
	private final List<AbstractWidget> shown = new ArrayList<>();
	private boolean arranged;
	private int px, py, pw, ph;

	public PauseMenu() {
		super(true);
	}

	@Override
	protected void init() {
		arranged = false;
		super.init();
	}

	void arrange(List<? extends GuiEventListener> from) {
		arranged = true;
		Menus.Parts parts = new Menus.Parts(List.copyOf(from));
		parts.small.removeIf(w -> w instanceof StringWidget); // the game's heading
		clearWidgets();
		shown.clear();
		boolean low = height < 300;
		int h = low ? 20 : 24, main = low ? 24 : 30, gap = low ? 4 : 6, pad = low ? 12 : 16, head = low ? 32 : 42;
		pw = Math.min(width - 24, low ? 236 : 264);

		AbstractButton back = parts.take("menu.returnToGame"), options = parts.take("menu.options"), leave = parts.take("menu.disconnect", "menu.returnToMenu");
		GlassButton first = back == null ? null : add(GlassButton.of(Look.MAIN, Icon.PLAY, back));
		List<GlassButton> mid = new ArrayList<>();
		mid.add(add(GlassButton.of(Look.GLASS, Icon.GEM, "SkyGlass", () -> minecraft.gui.setScreen(new SettingsScreen(this)))));
		if (options != null) mid.add(add(GlassButton.of(Look.GLASS, Icon.SLIDERS, options)));
		// where the game has its advancements and statistics: the resource packs and the mods (asked for; SkyBlock has neither of the two)
		AbstractButton stats = parts.take("gui.stats"), mods = parts.take("modmenu.title");
		parts.take("gui.advancements");
		mid.add(add(GlassButton.of(Look.GLASS, Icon.LAYERS, "Resource Packs", this::packs)));
		if (FabricLoader.getInstance().isModLoaded("modmenu")) mid.add(add(GlassButton.of(Look.GLASS, Icon.GRID, "Mods", () -> minecraft.gui.setScreen(dev.skyglass.ModMenuEntry.list(this)))));
		else if (mods != null) mid.add(add(GlassButton.of(Look.GLASS, Icon.GRID, mods)));
		else if (stats != null) mid.add(add(GlassButton.of(Look.GLASS, Icon.CHART, stats)));
		for (AbstractButton b : parts.words) mid.add(add(GlassButton.of(Look.GLASS, Menus.icon(b), b)));
		GlassButton last = leave == null ? null : add(GlassButton.of(Look.DANGER, Icon.DOOR, leave));

		int small = parts.small.isEmpty() ? 0 : 20 + gap;
		ph = head + (first == null ? 0 : main + gap + 2) + (mid.size() + 1) / 2 * (h + gap) + small + (last == null ? -gap : h + 2) + pad;
		px = (width - pw) / 2;
		py = Math.max(4, (height - ph) / 2);
		int x = px + pad, w = pw - 2 * pad, y = py + head;
		if (first != null) {
			first.at(x, y, w, main);
			y += main + gap + 2;
		}
		y = Menus.rows(mid, x, y, w, h, gap, 2);
		if (small > 0) {
			int all = -gap;
			for (AbstractWidget s : parts.small) all += s.getWidth() + gap;
			int sx = x + (w - all) / 2;
			for (AbstractWidget s : parts.small) {
				s.setPosition(sx, y);
				shown.add(addRenderableWidget(s));
				sx += s.getWidth() + gap;
			}
			y += small;
		}
		if (last != null) last.at(x, y + 2, w, h);
		add(Menus.mode()).at(px + pw - pad - 20, py + (head - 20) / 2, 20, 20);
	}

	/** The game's own list of resource packs; back here when it closes, or a loading screen first when the choice changed. */
	private void packs() {
		minecraft.gui.setScreen(new PackSelectionScreen(minecraft.getResourcePackRepository(), r -> {
			minecraft.options.updateResourcePacks(r);
			minecraft.gui.setScreen(this);
		}, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
	}

	private GlassButton add(GlassButton b) {
		shown.add(addRenderableWidget(b));
		return b;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		try {
			if (!arranged) arrange(children());
			Menus.pane(g, px, py, pw, ph);
			int head = height < 300 ? 32 : 42, pad = height < 300 ? 12 : 16;
			Logo.draw(g, px + pad, py + (head - 20) / 2, 20);
			Glass.textScaled(g, font, "SkyGlass", px + pad + 27, py + (head - 10) / 2f, 1.25f, Ui.LABEL);
		} catch (RuntimeException e) {
			Glass.abort();
			Menus.fail(e);
			minecraft.gui.setScreen(new PauseScreen(true));
			return;
		}
		for (AbstractWidget b : shown) {
			b.extractRenderState(g, mx, my, partial); // #mc<26.4
			//#mc26.4 b.extractRenderState(g);
		}
	}
}
