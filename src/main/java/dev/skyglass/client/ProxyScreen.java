package dev.skyglass.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.client.GlassButton.Look;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.MenuBackdrop;
import dev.skyglass.net.Proxies;
import dev.skyglass.net.ProxyEntry;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * The window behind the title screen's Proxy button (22.12.2026, asked for): your SOCKS5 proxies at the left, the chosen one at the right - address,
 * name and password -, a switch for using it and a test that shows how long the way to Hypixel takes. What it does is in {@link Proxies}.
 */
public final class ProxyScreen extends Screen {
	private static final int W = 404, LIST = 126, HEAD = 46;
	/** Its height: less on a screen with a very large GUI scale, then without the small print. */
	private int H = 262;
	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private EditBox name, address, user, password;
	private GlassButton remove;
	private int x, y, index, scroll;
	private boolean open, filling;
	private String before = "", note = "";
	private int noteColor = Ui.SECONDARY;
	private int asked;

	public ProxyScreen(Screen parent) {
		super(Component.literal("Proxy"));
		this.parent = parent;
		index = Proxies.chosen() >= 0 ? Proxies.chosen() : Proxies.all().isEmpty() ? -1 : 0;
	}

	@Override
	protected void init() {
		String[] kept = name == null ? null : new String[] {name.getValue(), address.getValue(), user.getValue(), password.getValue()};
		H = Math.min(262, height - 6);
		x = (width - W) / 2;
		y = Math.max(2, (height - H) / 2);
		int fx = x + LIST + 26, fw = W - LIST - 40;
		name = field(fx, y + HEAD + 22, fw, "Name", "My proxy", 40);
		address = field(fx, y + HEAD + 58, fw, "IP and port", "123.45.67.89:1080", 300);
		int half = (fw - 8) / 2;
		user = field(fx, y + HEAD + 94, half, "Username", "optional", 255);
		password = field(fx + half + 8, y + HEAD + 94, half - 16, "Password", "optional", 255);
		password.addFormatter((s, at) -> open ? null : FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
		address.setResponder(this::typed);
		if (kept == null) fill();
		else {
			filling = true;
			name.setValue(kept[0]);
			address.setValue(kept[1]);
			user.setValue(kept[2]);
			password.setValue(kept[3]);
			filling = false;
		}
		addRenderableWidget(GlassButton.of(Look.QUIET, Icon.EYE, "", () -> open = !open).spoken("Show or hide the password")).at(fx + fw - 20, y + HEAD + 90, 18, 18);
		list();
		int by = y + H - 32, bw = (fw - 16) / 3;
		remove = addRenderableWidget(GlassButton.of(Look.DANGER, null, "Delete", this::delete).at(fx, by, bw, 20));
		addRenderableWidget(GlassButton.of(Look.GLASS, null, "Test", this::test).at(fx + bw + 8, by, bw, 20));
		addRenderableWidget(GlassButton.of(Look.MAIN, null, "Save", this::save).at(fx + 2 * bw + 16, by, fw - 2 * bw - 16, 20));
		remove.active = index >= 0;
	}

	private EditBox field(int fx, int fy, int fw, String what, String hint, int most) {
		EditBox b = new EditBox(font, fx + 7, fy, fw - 14, 10, Component.literal(what));
		b.setBordered(false);
		b.setMaxLength(most);
		b.setTextColor(Ui.LABEL);
		b.setTextShadow(false);
		b.setHint(Component.literal(hint).withStyle(s -> s.withColor(Ui.TERTIARY & 0xFFFFFF)));
		return addRenderableWidget(b);
	}

	private void list() {
		List<ProxyEntry> all = Proxies.all();
		int room = (H - HEAD - 44) / 30;
		scroll = Math.max(0, Math.min(scroll, all.size() - room));
		for (int i = scroll; i < Math.min(all.size(), scroll + room); i++) {
			int at = i;
			ProxyEntry e = all.get(i);
			GlassButton b = GlassButton.of(Look.ROW, null, e.label(), () -> choose(at)).second(e.name().isEmpty() ? e.hasLogin() ? "with login" : "no login" : e.address()).on(() -> index == at);
			if (Proxies.on() && Proxies.chosen() == i) b.dot(Ui.GREEN);
			addRenderableWidget(b).at(x + 12, y + HEAD + 8 + (i - scroll) * 30, LIST - 8, 27);
		}
		addRenderableWidget(GlassButton.of(Look.GLASS, Icon.PLUS, "New", () -> choose(-1)).at(x + 12, y + H - 32, LIST - 8, 20));
	}

	/** Another proxy (or -1, a new one) into the fields. */
	private void choose(int i) {
		index = i;
		note("", Ui.SECONDARY);
		fill();
		if (i < 0) setFocused(address);
		again();
	}

	private void again() {
		rebuildWidgets();
	}

	private void fill() {
		List<ProxyEntry> all = Proxies.all();
		if (index >= all.size()) index = -1;
		ProxyEntry e = index < 0 ? new ProxyEntry("", "", 0, "", "") : all.get(index);
		put(e.name(), index < 0 ? "" : e.address(), e.user(), e.password());
	}

	private void put(String n, String a, String u, String p) {
		filling = true;
		name.setValue(n);
		address.setValue(a);
		user.setValue(u);
		password.setValue(p);
		filling = false;
		before = a;
	}

	/** A whole line pasted into the address (ip:port:user:password) fills the other fields, too. */
	private void typed(String s) {
		boolean pasted = s.length() - before.length() >= 6;
		before = s;
		if (filling || !pasted) return;
		ProxyEntry e = ProxyEntry.parse(s);
		if (e == null || !e.hasLogin()) return;
		put(name.getValue(), e.address(), e.user(), e.password());
		note("Address, name and password filled in", Ui.SECONDARY);
	}

	private ProxyEntry entry() {
		String[] a = ProxyEntry.split(address.getValue());
		return new ProxyEntry(name.getValue(), a[0], ProxyEntry.port(a[1]), user.getValue(), password.getValue());
	}

	private void note(String s, int color) {
		asked++; // a test still under way has nothing to say any more
		note = s;
		noteColor = color;
	}

	/** Keeps what the fields say. False when it cannot be used; the line above the buttons says why. */
	private boolean keep() {
		ProxyEntry e = entry();
		String wrong = e.problem();
		if (!wrong.isEmpty()) {
			note(wrong, 0xFF000000 | Ui.ORANGE);
			return false;
		}
		int at = Proxies.put(index, e);
		if (at < 0) {
			note("That is the most there can be: delete one first", 0xFF000000 | Ui.ORANGE);
			return false;
		}
		index = at;
		return true;
	}

	private void save() {
		if (!keep()) return;
		note("Saved", 0xFF000000 | Ui.GREEN);
		again();
	}

	private void delete() {
		Proxies.remove(index);
		index = Proxies.all().isEmpty() ? -1 : Math.max(0, index - 1);
		note("", Ui.SECONDARY);
		fill();
		again();
	}

	private boolean used() {
		return Proxies.on() && Proxies.chosen() == index;
	}

	private void flip() {
		boolean to = !used();
		if (to && !keep()) return;
		Proxies.set(index, to);
		note(to ? "On: servers are reached through this proxy from now on" : "Off: servers are reached directly", to ? 0xFF000000 | Ui.GREEN : Ui.SECONDARY);
		again();
	}

	private void test() {
		ProxyEntry e = entry();
		String wrong = e.problem();
		if (!wrong.isEmpty()) {
			note(wrong, 0xFF000000 | Ui.ORANGE);
			return;
		}
		note("Asking the proxy for the way to Hypixel ...", Ui.SECONDARY);
		int mine = asked;
		Proxies.test(e).whenComplete((ms, why) -> minecraft.execute(() -> {
			if (mine != asked) return;
			if (why == null) note("It works: Hypixel answers in " + ms + " ms", 0xFF000000 | Ui.GREEN);
			else note(reason(why), 0xFF000000 | Ui.RED);
		}));
	}

	private static String reason(Throwable t) {
		while (t instanceof java.util.concurrent.CompletionException && t.getCause() != null) t = t.getCause();
		return t.getMessage() == null ? "The proxy does not answer" : t.getMessage();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (minecraft.level == null) {
			if (MenuBackdrop.on()) MenuBackdrop.draw(g, width, height);
			else extractPanorama(g, partial);
		}
	}

	private int sx() {
		return x + W - 14 - Controls.SWITCH_W;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		int fx = x + LIST + 26, fw = W - LIST - 40, half = (fw - 8) / 2;
		boolean used = used();
		Glass.begin();
		try {
			Glass.window(g, x, y, W, H);
			Icon.SHIELD.draw(g, x + 13, y + 12, 22, 0xFF000000 | Ui.accent());
			Controls.separator(g, x + 12, x + W - 12, y + HEAD, 1f);
			Glass.quad(g, x + LIST + 14, y + HEAD + 8, Ui.SEPARATOR, x + LIST + 14, y + H - 12, Ui.SEPARATOR, x + LIST + 14 + Ui.hair(), y + H - 12, Ui.SEPARATOR, x + LIST + 14 + Ui.hair(), y + HEAD + 8, Ui.SEPARATOR);
			Controls.toggle(g, sx(), y + 16, motion.fade("on", used, 8f), 1f);
			box(g, name, fx, fw);
			box(g, address, fx, fw);
			box(g, user, fx, half);
			box(g, password, fx + half + 8, half);
		} finally {
			Glass.end(g);
		}
		texts.add(used ? "In use" : "Off", sx() - 8 - font.width(used ? "In use" : "Off"), y + 20, used ? 0xFF000000 | Ui.GREEN : Ui.SECONDARY);
		texts.add("SOCKS5, for the way to servers", x + 42, y + 26, Ui.SECONDARY);
		label("Name", name);
		label("IP : Port", address);
		label("Username", user);
		label("Password", password);
		if (Proxies.all().isEmpty()) texts.add("No proxy yet", x + 18, y + HEAD + 18, Ui.TERTIARY);
		int ty = y + HEAD + 114;
		if (!note.isEmpty()) for (String l : Texts.wrap(font, note, fw)) {
			texts.add(l, fx, ty, noteColor);
			ty += 10;
		}
		texts.flush(g, font);
		Glass.textScaled(g, font, "Proxy", x + 42, y + 11, 1.3f, Ui.LABEL);
		int iy = y + H - 71;
		if (H >= 250) for (String l : Texts.wrap(font, "Paste ip:port:user:password into IP : Port to fill in everything. Sign-in and skins do not use the proxy, and it does not protect from bans. The password is kept in a file on this computer, not encrypted.", Math.round(fw / 0.75f))) {
			Glass.textScaled(g, font, l, fx, iy, 0.75f, Ui.SECONDARY);
			iy += 8;
		}
		for (var c : children()) {
			if (!(c instanceof AbstractWidget b)) continue;
			b.extractRenderState(g, mx, my, partial); // #mc<26.4
			//#mc26.4 b.extractRenderState(g);
		}
	}

	private void box(GuiGraphicsExtractor g, EditBox b, int bx, int bw) {
		Controls.input(g, bx, b.getY() - 5, bw, 18, b.isFocused(), 0f, 1f);
	}

	private void label(String s, EditBox b) {
		texts.add(s, b.getX() - 6, b.getY() - 16, Ui.SECONDARY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (e.x() >= sx() - 46 && e.x() < x + W - 8 && e.y() >= y + 10 && e.y() < y + 36) {
			flip();
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		if (mx >= x + LIST + 14) return super.mouseScrolled(mx, my, dx, dy);
		scroll -= (int) Math.signum(dy);
		again();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (getFocused() instanceof EditBox && (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER)) {
			save();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void onClose() {
		asked++;
		minecraft.gui.setScreen(parent);
	}
}
