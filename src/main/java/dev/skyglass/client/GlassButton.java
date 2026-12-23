package dev.skyglass.client;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.Tone;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * A button of the menus in SkyGlass's glass. It is one of the game's own widgets, so the keyboard, a controller mod and the narrator work with it.
 * It either does something of its own or stands in for one of the game's buttons ({@link #of}): then it does what that one does and is off when that one is.
 */
public final class GlassButton extends AbstractButton {
	/** MAIN: what one mostly comes for. GLASS: the others. QUIET: only words. DANGER: leaves. PILL: the small ones at the top. ROW: an entry of a list. */
	public enum Look { MAIN, GLASS, QUIET, DANGER, PILL, ROW }

	private final Look look;
	private Icon icon;
	private String spoken;
	private final AbstractButton source;
	private final Runnable action;
	private final Motion motion = new Motion();
	private String second = "";
	private BooleanSupplier on = () -> false;
	private int dot;

	private GlassButton(Look look, Icon icon, Component label, AbstractButton source, Runnable action) {
		super(0, 0, 20, 20, label);
		this.look = look;
		this.icon = icon;
		this.source = source;
		this.action = action;
	}

	/** Stands in for a button of the game. */
	public static GlassButton of(Look look, Icon icon, AbstractButton source) {
		return new GlassButton(look, icon, source.getMessage(), source, null);
	}

	public static GlassButton of(Look look, Icon icon, String label, Runnable action) {
		return new GlassButton(look, icon, Component.literal(label), null, action);
	}

	/** A smaller line under the words. */
	public GlassButton second(String s) {
		second = s;
		return this;
	}

	public void icon(Icon i) {
		icon = i;
	}

	/** What the narrator says and the tooltip shows for a button that is only a sign. */
	public GlassButton spoken(String s) {
		spoken = s;
		setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(s)));
		return this;
	}

	@Override
	protected net.minecraft.network.chat.MutableComponent createNarrationMessage() {
		return spoken == null ? super.createNarrationMessage() : wrapDefaultNarrationMessage(Component.literal(spoken));
	}

	/** Shown as chosen while this is so. */
	public GlassButton on(BooleanSupplier s) {
		on = s;
		return this;
	}

	/** A small lamp at its end, 0: none. */
	public void dot(int rgb) {
		dot = rgb;
	}

	public GlassButton at(int x, int y, int w, int h) {
		setRectangle(w, h, x, y);
		return this;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		if (source != null) source.onPress(input);
		else action.run();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) { // #mc<26.4
	//#mc26.4 protected void extractContents(GuiGraphicsExtractor g) {
		if (source != null) {
			active = source.active;
			setMessage(source.getMessage());
		}
		motion.frame();
		float hover = motion.fade("hover", active && (isHovered() || isFocused()), 9f);
		boolean chosen = on.getAsBoolean();
		Font font = Minecraft.getInstance().font;
		int x = getX(), y = getY(), w = getWidth(), h = getHeight(), accent = GlassConfig.get().accent & 0xFFFFFF;
		Glass.begin();
		try {
			ground(g, x, y, w, h, hover, chosen, accent);
			if (isFocused()) Glass.stroke(g, x - 1.5f, y - 1.5f, w + 3, h + 3, radius(h) + 1.5f, 2f, (px, py) -> Ui.argb(0xD0, accent)); // reached with the keyboard
			words(g, font, x, y, w, h, hover, chosen, accent, true);
		} finally {
			Glass.end(g);
		}
		words(g, font, x, y, w, h, hover, chosen, accent, false);
	}

	private int radius(int h) {
		return look == Look.PILL ? h / 2 : look == Look.MAIN ? 8 : 6;
	}

	private void ground(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, boolean chosen, int accent) {
		int r = radius(h);
		float dim = active ? 1f : 0.45f;
		if (look == Look.QUIET) return;
		if (Theme.classic()) {
			int plate = look == Look.MAIN || chosen && look != Look.ROW ? Ui.argb(0xFF, accent) : look == Look.ROW ? chosen ? Theme.F_CTRL : Theme.F_CARD : Theme.F_CTRL;
			Controls.plate(g, x, y, w, h, plate, hover, dim);
			return;
		}
		if (look == Look.MAIN) {
			Glass.shadow(g, x, y + 3, w, h, r, 7, Math.round(70 * dim));
			Glass.round(g, x, y, w, h, r, Ui.argb(Math.round(248 * dim), Glass.lighten(accent, 0.20f + 0.14f * hover)), Ui.argb(Math.round(248 * dim), Glass.lerp(0xFF000000 | accent, 0xFF000000, 0.13f * (1 - hover)) & 0xFFFFFF));
			Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> Ui.argb(Math.round((0xC0 - 0x80 * (py - y) / h) * dim), Tone.WHITE));
			Glass.sheenLine(g, x, y, w, r, Ui.argb(Math.round(0xA0 * dim), Tone.WHITE));
			return;
		}
		boolean danger = look == Look.DANGER;
		int tone = danger ? Ui.RED : accent;
		int top = Glass.lerp(danger ? Ui.argb(0x20, tone) : 0x1EFFFFFF, Ui.argb(danger ? 0x58 : 0x44, tone), hover), low = Glass.lerp(danger ? Ui.argb(0x14, tone) : 0x0EFFFFFF, Ui.argb(danger ? 0x3C : 0x26, tone), hover);
		if (chosen) {
			top = Ui.argb(0x4C, accent);
			low = Ui.argb(0x2C, accent);
		}
		if (look == Look.PILL) { // stands on the picture itself: a ground of its own
			under(g, x, y, w, h, r);
		}
		Glass.round(g, x, y, w, h, r, Ui.fade(top, dim), Ui.fade(low, dim));
		int edge = danger ? Ui.argb(0x60, tone) : chosen ? Ui.argb(0xB0, accent) : Glass.lerp(0x40FFFFFF, Ui.argb(0xD0, accent), hover);
		Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> Ui.fade(edge, dim * (1f - 0.55f * (py - y) / h)));
		Glass.sheenLine(g, x, y, w, r, Ui.argb(Math.round((0x38 + 0x40 * hover) * dim), Tone.WHITE));
	}

	private static void under(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		int tint = Theme.tint();
		Glass.shadow(g, x, y + 2, w, h, r, 5, 56);
		Glass.round(g, x, y, w, h, r, Ui.argb(Tone.light() ? 0xD8 : 0x9C, Glass.lighten(tint, 0.05f)), Ui.argb(Tone.light() ? 0xD8 : 0xB0, tint));
	}

	/** The ground of a small field at the top that is no button: the player's name. */
	static void pill(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (Theme.classic()) {
			Glass.flat(g, x, y, w, h, 5, Theme.F_GROUND, Theme.F_LINE, 1f);
			return;
		}
		under(g, x, y, w, h, h / 2);
		Glass.round(g, x, y, w, h, h / 2, 0x18FFFFFF, 0x0CFFFFFF);
		Glass.stroke(g, x, y, w, h, h / 2f, 1f, (px, py) -> Ui.argb(Math.round(0x34 - 0x1C * (py - y) / h), 0xFFFFFF));
		Glass.sheenLine(g, x, y, w, h / 2, Ui.argb(0x30, Tone.WHITE));
	}

	/** Sign, words and lamp: once for what goes into the shapes' batch, once for the words after it. */
	private void words(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, float hover, boolean chosen, int accent, boolean shapes) {
		float dim = active ? 1f : 0.45f;
		int ink = switch (look) {
			case MAIN -> Tone.on(accent, 0xFF000000 | Theme.ink(accent));
			case QUIET -> Glass.lerp(Ui.SECONDARY, Ui.LABEL, hover);
			case DANGER -> Tone.light() ? 0xFF000000 | Ui.RED : Glass.lerp(0xFFFFB3AD, 0xFFFFFFFF, hover);
			default -> Theme.classic() && chosen && look != Look.ROW ? Tone.on(accent, 0xFF000000 | Theme.ink(accent)) : Glass.lerp(0xFFDDE3EE, Ui.LABEL, hover);
		};
		ink = Ui.fade(ink, dim);
		String label = spoken != null ? "" : label();
		int is = icon == null ? 0 : look == Look.MAIN ? 14 : 11, gap = is == 0 || label.isEmpty() ? 0 : look == Look.MAIN ? 8 : 6, lamp = dot != 0 ? 10 : 0;
		if (look == Look.ROW) {
			if (shapes) {
				if (icon != null) icon.draw(g, x + 8, y + (h - is) / 2f, is, ink);
				if (dot != 0) lamp(g, x + w - 9, y + h / 2f);
				return;
			}
			int tx = x + 8 + is + gap, room = w - 14 - is - gap - lamp;
			boolean two = !second.isEmpty();
			g.text(font, Texts.fit(font, label, room), tx, y + (two ? 5 : (h - 8) / 2), ink, Theme.textShadow());
			if (two) Glass.textScaled(g, font, Texts.fit(font, second, Math.round(room / 0.8f)), tx, y + 16, 0.8f, Ui.fade(Ui.SECONDARY, dim));
			return;
		}
		boolean two = look == Look.MAIN && !second.isEmpty();
		float scale = look == Look.MAIN ? 1.2f : 1f;
		int room = w - 12 - is - gap - lamp, full = font.width(label);
		if (full * scale > room) scale = Math.max(0.8f, room / (float) Math.max(1, full)); // long in another language: a little smaller first
		if (!label.isEmpty()) label = Texts.fit(font, label, Math.round(room / scale) + 1);
		float tw = Math.max(font.width(label) * scale, two ? font.width(second) * 0.8f : 0), left = x + (w - (is + gap + tw + lamp)) / 2f;
		if (shapes) {
			if (icon != null) icon.draw(g, left, y + (h - is) / 2f, is, ink);
			if (dot != 0) lamp(g, left + is + gap + tw + 7, y + h / 2f);
			return;
		}
		if (label.isEmpty()) return;
		float tx = left + is + gap;
		if (scale == 1f) g.text(font, label, Math.round(tx), y + (h - 8) / 2, ink, Theme.textShadow() && look != Look.MAIN);
		else {
			Glass.textScaled(g, font, label, tx, y + (two ? h / 2f - 9.5f : (h - 8 * scale) / 2f), scale, ink);
			if (two) Glass.textScaled(g, font, second, tx, y + h / 2f + 2.5f, 0.8f, Ui.fade(ink, 0.78f));
		}
	}

	private void lamp(GuiGraphicsExtractor g, float cx, float cy) {
		Glass.ring(g, cx, cy, 0, 3.6f, Ui.argb(0x40, dot));
		Glass.ring(g, cx, cy, 0, 2f, Ui.argb(0xFF, dot));
	}

	/** The words without the dots the game puts behind them ("Options..."). */
	private String label() {
		String s = getMessage().getString();
		if (source != null && "menu.online".equals(Menus.key(source))) return "Realms";
		return s.endsWith("...") ? s.substring(0, s.length() - 3) : s.endsWith("…") ? s.substring(0, s.length() - 1) : s;
	}

	/** How wide it has to be for its words. */
	public int wide() {
		int label = spoken != null ? 0 : Minecraft.getInstance().font.width(label());
		return label + (icon == null ? 0 : 11 + (label == 0 ? 0 : 6)) + (dot != 0 ? 10 : 0) + (label == 0 ? 9 : 18);
	}
}
