package dev.skyglass.client;

import dev.skyglass.SkyGlass;
import dev.skyglass.client.GlassButton.Look;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.UpdateCheck;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Logo;
import dev.skyglass.gui.MenuBackdrop;
import dev.skyglass.gui.Tone;
import dev.skyglass.net.Proxies;
import dev.skyglass.settings.SettingsScreen;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.entity.player.PlayerSkin;

/** The title screen in SkyGlass's glass: one pane with what one starts, the player, the proxy and dark or light at the top. How it takes over: {@link Menus}. */
public final class HomeScreen extends TitleScreen {
	private static final String HYPIXEL = "mc.hypixel.net";
	private final List<AbstractWidget> shown = new ArrayList<>();
	private boolean arranged;
	private int px, py, pw, ph, logo, playerX, playerW;
	private GlassButton proxy;
	private AbstractButton multiplayer;
	private Supplier<PlayerSkin> skin;

	public HomeScreen() {
		super(false);
	}

	@Override
	protected void init() {
		arranged = false;
		super.init();
	}

	/** Every button gets its place: the first time the screen is drawn, when other mods have added theirs. */
	void arrange(List<? extends GuiEventListener> from) {
		arranged = true;
		Menus.Parts parts = new Menus.Parts(List.copyOf(from));
		clearWidgets();
		shown.clear();
		boolean low = height < 300;
		int h = low ? 20 : 24, main = low ? 28 : 36, gap = low ? 4 : 6, pad = low ? 12 : 18;
		pw = Math.min(width - 24, low ? 248 : 300);
		logo = low ? 24 : 40;

		AbstractButton single = parts.take("menu.singleplayer"), options = parts.take("menu.options"), quit = parts.take("menu.quit"), credits = parts.take("title.credits");
		multiplayer = parts.take("menu.multiplayer");
		AbstractButton language = parts.take("options.language"), access = parts.take("options.accessibility", "accessibility.onboarding.accessibility.button");

		List<GlassButton> pair = new ArrayList<>(), rest = new ArrayList<>();
		GlassButton hypixel = null;
		if (multiplayer != null) hypixel = add(GlassButton.of(Look.MAIN, Icon.PLAY, "Play Hypixel", this::hypixel).second(HYPIXEL));
		if (single != null) pair.add(add(GlassButton.of(Look.GLASS, Icon.PERSON, single)));
		if (multiplayer != null) pair.add(add(GlassButton.of(Look.GLASS, Icon.PEOPLE, multiplayer)));
		pair.add(add(GlassButton.of(Look.GLASS, Icon.GEM, "SkyGlass", () -> minecraft.gui.setScreen(new SettingsScreen(this)))));
		if (options != null) pair.add(add(GlassButton.of(Look.GLASS, Icon.SLIDERS, options)));
		for (AbstractButton b : parts.words) rest.add(add(GlassButton.of(Look.GLASS, Menus.icon(b), b)));
		if (quit != null) rest.add(add(GlassButton.of(Look.DANGER, Icon.POWER, quit)));

		int head = pad + logo + (low ? 8 : 14), rows = (pair.size() + 1) / 2 + (rest.size() + 2) / 3;
		ph = head + (hypixel == null ? 0 : main + gap + 2) + rows * (h + gap) - gap + pad;
		px = (width - pw) / 2;
		py = Math.max(26, (height - ph) / 2);
		int x = px + pad, w = pw - 2 * pad, y = py + head;
		if (hypixel != null) {
			hypixel.at(x, y, w, main);
			y += main + gap + 2;
		}
		y = Menus.rows(pair, x, y, w, h, gap, 2);
		Menus.rows(rest, x, y, w, h, gap, 3);

		// at the top right: the player, the proxy, dark or light
		int tx = width - 8 - 20;
		add(Menus.mode()).at(tx, 8, 20, 20);
		if (Proxies.here()) {
			proxy = add(GlassButton.of(Look.PILL, Icon.SHIELD, "Proxy", this::proxy));
			proxy.dot(1);
			int wide = proxy.wide();
			tx -= wide + 6;
			proxy.at(tx, 8, wide, 20);
		}
		playerW = font.width(minecraft.getUser().getName()) + 32;
		playerX = tx - 6 - playerW;
		if (minecraft.getSkinManager() != null) skin = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false);

		// at the top left: the small ones
		int sx = 8;
		if (language != null) sx = small(GlassButton.of(Look.PILL, Icon.GLOBE, language).spoken(language.getMessage().getString()), sx);
		if (access != null) sx = small(GlassButton.of(Look.PILL, Icon.ACCESS, access).spoken(access.getMessage().getString()), sx);
		for (AbstractWidget s : parts.small) {
			s.setPosition(sx, 8);
			shown.add(addRenderableWidget(s));
			sx += s.getWidth() + 6;
		}
		if (credits != null) {
			GlassButton c = add(GlassButton.of(Look.QUIET, null, credits));
			int wide = font.width(credits.getMessage().getString()) + 16;
			c.at(width - wide, height - 18, wide, 14);
		}
	}

	private int small(GlassButton b, int x) {
		add(b).at(x, 8, 20, 20);
		return x + 26;
	}

	private GlassButton add(GlassButton b) {
		shown.add(addRenderableWidget(b));
		return b;
	}

	/** Straight to Hypixel - with what the server list knows about it. Whoever has not seen the game's warning about online play yet goes past it first. */
	private void hypixel() {
		if (!minecraft.options.skipMultiplayerWarning) {
			multiplayer.onPress(new net.minecraft.client.input.MouseButtonInfo(0, 0));
			return;
		}
		ServerData to = null;
		ServerList list = new ServerList(minecraft);
		list.load();
		for (int i = 0; i < list.size() && to == null; i++) {
			String ip = list.get(i).ip.toLowerCase(Locale.ROOT);
			if (ip.equals("hypixel.net") || ip.endsWith(".hypixel.net")) to = list.get(i);
		}
		if (to == null) to = new ServerData("Hypixel", HYPIXEL, ServerData.Type.OTHER);
		ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(to.ip), to, false, null);
	}

	private void proxy() {
		// #full
		minecraft.gui.setScreen(new ProxyScreen(this));
		// #end
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (MenuBackdrop.on()) MenuBackdrop.draw(g, width, height);
		else extractPanorama(g, partial);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		try {
			if (!arranged) arrange(children());
			paint(g);
		} catch (RuntimeException e) {
			Glass.abort();
			Menus.fail(e);
			minecraft.gui.setScreen(new TitleScreen());
			return;
		}
		for (AbstractWidget b : shown) {
			b.extractRenderState(g, mx, my, partial); // #mc<26.4
			//#mc26.4 b.extractRenderState(g);
		}
	}

	private void paint(GuiGraphicsExtractor g) {
		if (proxy != null) proxy.dot(Proxies.on() ? Ui.GREEN : 0x7C8494);
		String name = minecraft.getUser().getName();
		float big = logo * 0.052f;
		Glass.begin();
		try {
			Menus.pane(g, px, py, pw, ph);
			GlassButton.pill(g, playerX, 8, playerW, 20);
			if (skin == null) Glass.ring(g, playerX + 12, 18, 0, 6, Ui.argb(0xFF, Ui.accent()));
		} finally {
			Glass.end(g);
		}
		if (skin != null) PlayerFaceExtractor.extractRenderState(g, skin.get().body().texturePath(), playerX + 6, 12, 12, true, false, 0xFFFFFFFF);
		g.text(font, name, playerX + 24, 14, Ui.LABEL, false);

		// the mark: the stone and the name beside it
		String word = "SkyGlass";
		float ww = font.width(word) * big, left = px + (pw - (logo + 8 + ww)) / 2f;
		int top = py + (height < 300 ? 11 : 17);
		Logo.draw(g, Math.round(left), top, logo);
		Glass.textScaled(g, font, word, left + logo + 8, top + (logo - 8 * big) / 2f, big, Ui.LABEL);

		String version = "SkyGlass " + SkyGlass.version() + "  ·  Minecraft " + SharedConstants.getCurrentVersion().name();
		if (UpdateCheck.available()) version += "  ·  " + UpdateCheck.latest() + " is out";
		boolean picture = MenuBackdrop.picture() || !MenuBackdrop.on();
		if (picture) Tone.pause(); // on a picture the words stay white, with a shadow
		g.text(font, version, 9, height - 15, picture ? 0xFFFFFFFF : Ui.SECONDARY, picture);
		if (picture) Tone.resume();
	}
}
