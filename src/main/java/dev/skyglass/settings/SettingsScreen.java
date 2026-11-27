package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * SkyGlass's settings (/sg): a window with a sidebar (search, the pages under small headings) and the chosen page on the right - a
 * large title, groups of rows with switches, segments, sliders, steppers, pop-up menus and colour dots, sub pages one level deeper.
 * Everything comes from the {@link Catalog}; this class only lays it out and draws it with the design system ({@code dev.skyglass.ui}).
 * <p>
 * Keys: typing searches; Esc closes a menu, then clears the search, then goes back, then closes; up / down change the page;
 * left / right move the slider, stepper or segments under the mouse.
 */
public final class SettingsScreen extends Screen {
	private static final int H_PAGE = 1, H_PROFILE = 2, H_CLEAR = 3, H_DONE = 4, H_BACK = 5, H_ROW = 10, H_SEGMENT = 11, H_MENU = 12,
			H_SLIDER = 13, H_STEP = 14, H_SWATCH = 15, H_KEY = 16, H_MENU_ITEM = 20, H_DISMISS = 21, H_CANCEL = 22, H_CONFIRM = 23, H_NONE = 24,
			H_W_AREA = 30, H_W_IRON = 31, H_W_DONE = 32;
	private static final Object OPEN = new Object(), PAGE = new Object(), SCROLLBAR = new Object(), W_DONE = new Object(), W_IRON = new Object(),
			W_IRON_KNOB = new Object();
	private static final int HEADER_H = 34;

	/** The page shown last (the settings open there again). */
	private static Page remembered;
	/** "What do you play?" was asked for from the General page (the sheet opens in the next frame). */
	private static boolean welcomeAsked;
	private final Object[] welcomeKeys = new Object[16];

	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();

	private Page page;
	private float pageDir = 1;
	private String query = "";
	private float scroll, scrollTarget, sideScroll, sideScrollTarget;
	private long scrolledAt, savedAt;

	private Opt menuOpt, sheetOpt, listening, dragging, hoverOpt;
	private int menuX, menuY, menuW, menuHover = -1;
	private int dragX, dragW;
	/** The "What do you play?" sheet is open (the first time the settings open, or asked for). */
	private boolean welcome;

	/** One group as laid out: positions relative to the top of the scrolling content. */
	private static final class Block {
		String header = "";
		final List<Opt> rows = new ArrayList<>();
		int[] rowY, rowH;
		List<String> footer = List.of();
		int headerY, y, h, footerY;
	}

	private final List<Block> blocks = new ArrayList<>();
	private List<String> blurb = List.of();
	private Page laidPage;
	private String laidQuery = "";
	private int laidW = -1, laidVis, contentH;
	private List<Opt> results = List.of();
	private String resultsFor;
	/** The line under the search's title and the small title in the header strip (built when the query changes, not every frame). */
	private String searchLine = "", searchSmall = "Search";

	public SettingsScreen(Screen parent) {
		super(Component.literal("SkyGlass Settings"));
		this.parent = parent;
		if (Catalog.stale()) { // a list grew while playing (the hunting ESP's mobs): the pages are built anew
			String last = remembered == null ? null : remembered.title;
			Catalog.rebuild();
			remembered = last == null ? null : Catalog.page(last);
		}
		List<Catalog.Entry> side = Catalog.sidebar();
		this.page = remembered != null ? remembered : side.get(0).page();
		this.welcome = GlassConfig.get().welcomed < 1;
		motion.snap(OPEN, 0f);
	}

	/** Opens "What do you play?" over the settings (the General page's button). */
	static void askWhatYouPlay() {
		welcomeAsked = true;
	}

	// ================================================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		hoverOpt = null;
		long now = System.currentTimeMillis();
		if (Opt.dirty && now - savedAt > 700) { // a moment after a change, not on every slider step
			GlassConfig.save();
			Opt.dirty = false;
			savedAt = now;
		}
		int ww = Math.min(720, width - 24), wh = Math.min(460, height - 24);
		int wx = (width - ww) / 2, wy = (height - wh) / 2;
		int sw = Math.max(122, Math.min(170, Math.round(ww * 0.26f)));
		float open = motion.spring(OPEN, 1f);
		float s = 0.965f + 0.035f * open;
		g.pose().pushMatrix();
		g.pose().translate(width / 2f, height / 2f);
		g.pose().scale(s, s);
		g.pose().translate(-width / 2f, -height / 2f);
		window(g, wx, wy, ww, wh, sw);
		sidebar(g, mx, my, wx, wy, sw, wh, now);
		content(g, mx, my, wx + sw + 1, wy, ww - sw - 1, wh, now);
		if (menuOpt != null) menu(g, mx, my, wx, wy, ww, wh);
		if (sheetOpt != null) sheet(g, mx, my, wx, wy, ww, wh);
		if (welcomeAsked) {
			welcomeAsked = false;
			welcome = true;
		}
		if (welcome) welcome(g, mx, my, wx, wy, ww, wh);
		g.pose().popMatrix();
	}

	/** The window itself: a dense dark field in the theme's tint (or the theme's own shape), the sidebar a shade lighter. */
	private void window(GuiGraphicsExtractor g, int x, int y, int w, int h, int sw) {
		int tint = Theme.tint() & 0xFFFFFF;
		int top = Glass.lerp(0xFF000000 | tint, 0xFF26262A, 0.6f), bottom = Glass.lerp(0xFF000000 | tint, 0xFF1C1C1F, 0.6f);
		Glass.begin();
		try {
			Glass.shadow(g, x, y, w, h, Ui.R_WINDOW, 10, 0x90);
			if (Theme.shaped()) Theme.surface(g, x, y, w, h, Ui.R_WINDOW, 1f, true);
			else {
				Glass.round(g, x, y, w, h, Ui.R_WINDOW, Ui.fade(top, 0.97f), Ui.fade(bottom, 0.98f));
				Glass.outline(g, x, y, w, h, Ui.R_WINDOW, 0x24FFFFFF);
			}
			float hh = Ui.hair();
			int line = 0x1EFFFFFF;
			Glass.quad(g, x + sw, y + 1, line, x + sw, y + h - 1, line, x + sw + hh, y + h - 1, line, x + sw + hh, y + 1, line);
		} finally {
			Glass.end(g);
		}
		g.enableScissor(x, y, x + sw, y + h); // the sidebar's lighter field, square on the right
		Glass.begin();
		try {
			Glass.round(g, x + 1, y + 1, sw + Ui.R_WINDOW, h - 2, Ui.R_WINDOW - 1, 0x0BFFFFFF);
		} finally {
			Glass.end(g);
		}
		g.disableScissor();
	}

	// ------------------------------------------------------------------------------------------------ sidebar

	private void sidebar(GuiGraphicsExtractor g, int mx, int my, int x, int y, int sw, int h, long now) {
		// search field and the "SkyGlass" card under it
		int fx = x + 10, fy = y + 12, fw = sw - 20, fh = 18;
		int py = fy + fh + 8, ph = 30;
		boolean searching = !query.isEmpty();
		Glass.begin();
		int clear;
		try {
			clear = Controls.search(g, font, texts, fx, fy, fw, fh, query, "Search", searching, (now / 530) % 2 == 0,
					motion.fade("search", inside(mx, my, fx, fy, fw, fh), 10f));
			boolean aboutHere = !searching && page == aboutPage();
			float hv = motion.fade("profile", inside(mx, my, fx - 2, py, fw + 4, ph), 10f);
			if (aboutHere) Glass.round(g, fx - 2, py, fw + 4, ph, Ui.R_HOVER, Ui.argb(0xD0, Ui.accent()));
			else if (hv > 0.01f) Glass.round(g, fx - 2, py, fw + 4, ph, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
		} finally {
			Glass.end(g);
		}
		texts.add("SkyGlass", fx + 26, py + 6, Ui.LABEL);
		texts.add("Version " + dev.skyglass.SkyGlass.version(), fx + 26, py + 17, page == aboutPage() && !searching ? 0xD0FFFFFF : Ui.SECONDARY);
		texts.flush(g, font);
		dev.skyglass.gui.Logo.draw(g, fx + 2, py + 5, 20);
		if (clear >= 0) hits.add(clear - 2, fy, 14, fh, H_CLEAR, 0, null);
		hits.add(fx - 2, py, fw + 4, ph, H_PROFILE, 0, null);

		// the pages
		int top = py + ph + 6, bottom = y + h - 8;
		int total = sideHeight();
		float max = Math.max(0, total - (bottom - top));
		sideScrollTarget = Math.max(0, Math.min(max, sideScrollTarget));
		sideScroll += (sideScrollTarget - sideScroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		g.enableScissor(x, top, x + sw, bottom);
		Glass.begin();
		try {
			int ly = top - Math.round(sideScroll);
			Page current = rootOf(page);
			for (Catalog.Entry e : Catalog.sidebar()) {
				if (e.section() != null) {
					if (e.section().isEmpty()) ly += 8;
					else {
						ly += 7;
						texts.add(e.section(), fx + 2, ly, Ui.TERTIARY);
						ly += 13;
					}
				}
				Page p = e.page();
				int rh = 20;
				if (ly + rh > top && ly < bottom) {
					boolean sel = !searching && p == current;
					boolean hov = inside(mx, my, fx - 2, ly, fw + 4, rh) && my >= top && my < bottom;
					float hv = motion.fade(p, hov, 10f);
					if (sel) Glass.round(g, fx - 2, ly, fw + 4, rh, Ui.R_HOVER, Ui.argb(0xD0, Ui.accent()));
					else if (hv > 0.01f) Glass.round(g, fx - 2, ly, fw + 4, rh, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
					Symbols.tile(g, p.symbol, fx + 2, ly + 3, 14, p.color, 1f);
					boolean off = p.master() != null && !p.master().on(); // an island or skill that is switched off says so, like a system setting
					int offW = off ? font.width("Off") + 6 : 0;
					texts.add(Texts.fit(font, p.title, fw - 26 - offW), fx + 22, ly + 6, sel ? Ui.LABEL : 0xFFE5E5EA);
					if (off) texts.add("Off", fx + fw - 2 - font.width("Off"), ly + 6, sel ? 0xC0FFFFFF : Ui.TERTIARY);
					hits.add(fx - 2, Math.max(ly, top), fw + 4, Math.min(ly + rh, bottom) - Math.max(ly, top), H_PAGE, 0, p);
				}
				ly += rh + 1;
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();
	}

	private int sideHeight() {
		int hgt = 0;
		for (Catalog.Entry e : Catalog.sidebar()) {
			if (e.section() != null) hgt += e.section().isEmpty() ? 8 : 20;
			hgt += 21;
		}
		return hgt + 4;
	}

	// ------------------------------------------------------------------------------------------------ content

	private void content(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, long now) {
		boolean searching = !query.isEmpty();
		int pad = Math.max(14, Math.min(26, Math.round(w * 0.05f)));
		int iw = w - 2 * pad;
		if (searching) find();
		relayout(iw, searching);
		float pt = motion.spring(PAGE, 1f);
		int slide = Math.round((1f - pt) * 18f * pageDir);
		float pa = 0.15f + 0.85f * pt;

		int top = y + HEADER_H, bottom = y + h - 6;
		float max = Math.max(0, contentH - (bottom - top) + 10);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		if (Math.abs(scrollTarget - scroll) < 0.3f) scroll = scrollTarget;
		int ix = x + pad + slide;
		int oy = top - Math.round(scroll);

		g.enableScissor(x, top, x + w, bottom);
		Glass.begin();
		try {
			if (searching && results.isEmpty()) empty(g, x, top, w, bottom - top);
			else {
				if (!searching) {
					texts.add(page.title, ix, oy + 4, Ui.fade(Ui.LABEL, pa), 2);
					for (int i = 0; i < blurb.size(); i++) texts.add(blurb.get(i), ix, oy + 24 + i * 10, Ui.fade(Ui.SECONDARY, pa));
				} else { // the search is a page of its own: its title, and what it is showing (1.56.7)
					texts.add("Search", ix, oy + 4, Ui.fade(Ui.LABEL, pa), 2);
					texts.add(searchLine, ix, oy + 24, Ui.fade(Ui.SECONDARY, pa));
				}
				for (Block b : blocks) block(g, b, mx, my, ix, oy, iw, top, bottom, pa, searching);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();

		header(g, mx, my, x, y, w, pad, now);
		scrollbar(g, x + w - 6, top, bottom, max);
	}

	/** The fixed strip on top: back to the parent page, the small title once the large one has scrolled away, Done. */
	private void header(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int pad, long now) {
		boolean searching = !query.isEmpty();
		int by = y + 10;
		Glass.begin();
		try {
			if (searching || page.parent() != null) {
				String back = searching ? page.title : page.parent().title; // out of the search: back to the page you were on
				int bw = font.width(back) + 14;
				int bx = x + pad - 4;
				float hv = motion.fade("back", inside(mx, my, bx, by - 2, bw + 4, 18), 10f);
				if (hv > 0.01f) Glass.round(g, bx, by - 2, bw + 4, 18, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
				Symbols.draw(g, Symbols.CHEVRON_LEFT, bx + 4, by + 2, Ui.argb(0xFF, Ui.accent()));
				texts.add(back, bx + 12, by + 2, 0xFF000000 | Glass.lighten(Ui.accent(), 0.15f));
				hits.add(bx, by - 2, bw + 4, 18, searching ? H_CLEAR : H_BACK, 0, null);
			}
			float st = Ui.clamp01((scroll - 18f) / 14f);
			String small = searching ? searchSmall : page.title;
			if (st > 0.02f) texts.add(small, x + (w - font.width(small)) / 2, by + 2, Ui.fade(Ui.LABEL, st));
			String done = "Done";
			int dw = font.width(done) + 20, dx = x + w - pad - dw;
			Controls.button(g, font, texts, dx, by - 2, dw, 17, done, Controls.Style.FILLED, motion.fade("done", inside(mx, my, dx, by - 2, dw, 17), 10f), 1f);
			hits.add(dx, by - 2, dw, 17, H_DONE, 0, null);
			if (st > 0.02f) Controls.separator(g, x, x + w, y + HEADER_H - 1, st);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	/** One group: its heading, the rounded field with the rows, the sentence under it. */
	private void block(GuiGraphicsExtractor g, Block b, int mx, int my, int ix, int oy, int iw, int top, int bottom, float pa, boolean searching) {
		if (!b.header.isEmpty()) texts.add(searching ? b.header : b.header.toUpperCase(Locale.ROOT), ix + 6, oy + b.headerY, Ui.fade(Ui.SECONDARY, pa));
		int gy = oy + b.y;
		if (!b.rows.isEmpty() && gy + b.h > top && gy < bottom) {
			Controls.group(g, ix, gy, iw, b.h, pa);
			for (int i = 0; i < b.rows.size(); i++) {
				int ry = oy + b.rowY[i], rh = b.rowH[i];
				if (ry + rh <= top || ry >= bottom) continue;
				Opt o = b.rows.get(i);
				float a = searching && !o.visible() ? pa * 0.45f : pa; // in the search: a setting whose main switch is off, dimmed
				row(g, o, mx, my, ix, ry, iw, rh, top, bottom, a);
				if (i < b.rows.size() - 1) Controls.separator(g, ix + 12, ix + iw, ry + rh, pa);
			}
		}
		for (int i = 0; i < b.footer.size(); i++) texts.add(b.footer.get(i), ix + 6, oy + b.footerY + i * 10, Ui.fade(Ui.SECONDARY, pa));
	}

	/** One row: title (and its grey note) on the left, its control on the right. */
	private void row(GuiGraphicsExtractor g, Opt o, int mx, int my, int x, int y, int w, int h, int top, int bottom, float a) {
		boolean inRow = inside(mx, my, x, y, w, h) && my >= top && my < bottom && menuOpt == null && sheetOpt == null;
		if (inRow) hoverOpt = o;
		int right = x + w - 12;
		int ty = o.note().isEmpty() ? y + (h - 8) / 2 : y + 7;
		boolean clickRow = o.kind == Opt.Kind.SWITCH || o.kind == Opt.Kind.BUTTON || o.kind == Opt.Kind.LINK || o.kind == Opt.Kind.SCREEN;
		if (clickRow) {
			float hv = motion.fade(o, inRow, 12f);
			if (hv > 0.01f) Glass.round(g, x + 2, y + 2, w - 4, h - 4, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv * a));
			clipHit(x, y, w, h, top, bottom, H_ROW, 0, o);
		}
		int titleColor = o.kind == Opt.Kind.BUTTON ? 0xFF000000 | (o.destructive() ? Ui.RED : Glass.lighten(Ui.accent(), 0.15f)) : Ui.LABEL;
		int titleMax = w - 24 - controlWidth(o);
		if (o.kind != Opt.Kind.PREVIEW) texts.add(Texts.fit(font, o.title, titleMax), x + 12, ty, Ui.fade(titleColor, a));
		if (!o.note().isEmpty()) texts.add(Texts.fit(font, o.note(), titleMax), x + 12, ty + 11, Ui.fade(Ui.SECONDARY, a));
		int cy = y + (h - Controls.CONTROL_H) / 2;
		switch (o.kind) {
			case SWITCH -> Controls.toggle(g, right - Controls.SWITCH_W, y + (h - Controls.SWITCH_H) / 2, motion.spring(o, o.on() ? 1f : 0f), a);
			case SEGMENTED -> {
				String[] items = o.options();
				int sw = Controls.segmentedWidth(font, items), sx = right - sw;
				int chosen = o.index();
				int hov = -1;
				float seg = (sw - 4) / (float) items.length;
				if (inside(mx, my, sx, cy, sw, Controls.CONTROL_H) && inRow) hov = Math.min(items.length - 1, (int) ((mx - sx - 2) / seg));
				Controls.segmented(g, font, texts, sx, cy, sw, items, motion.spring(o, chosen), chosen, hov, a);
				for (int i = 0; i < items.length; i++) clipHit(Math.round(sx + 2 + i * seg), cy, Math.round(seg), Controls.CONTROL_H, top, bottom, H_SEGMENT, i, o);
			}
			case MENU -> {
				int pw = popupWidth(o), px = right - pw;
				Controls.popup(g, font, texts, px, cy, pw, o.valueText(), motion.fade(o, inRow, 12f), a);
				clipHit(px, cy, pw, Controls.CONTROL_H, top, bottom, H_MENU, 0, o);
			}
			case SLIDER -> {
				int sx = right - Controls.SLIDER_W - 6;
				boolean hot = dragging == o || inside(mx, my, sx - 6, y, Controls.SLIDER_W + 12, h) && inRow;
				Controls.slider(g, sx, cy, Controls.SLIDER_W, o.frac(), motion.fade(o, hot, 12f), a);
				String v = o.valueText();
				texts.add(v, sx - 10 - font.width(v), y + (h - 8) / 2, Ui.fade(Ui.SECONDARY, a));
				clipHit(sx - 6, y, Controls.SLIDER_W + 12, h, top, bottom, H_SLIDER, sx, o);
			}
			case STEPPER -> {
				int sx = right - Controls.STEPPER_W;
				int hot = -1;
				if (inside(mx, my, sx, cy, Controls.STEPPER_W, Controls.CONTROL_H) && inRow) hot = mx < sx + Controls.STEPPER_W / 2 ? 0 : 1;
				Controls.stepper(g, sx, cy, hot, a);
				String v = o.valueText();
				texts.add(v, sx - 10 - font.width(v), y + (h - 8) / 2, Ui.fade(Ui.SECONDARY, a));
				clipHit(sx, cy, Controls.STEPPER_W / 2, Controls.CONTROL_H, top, bottom, H_STEP, -1, o);
				clipHit(sx + Controls.STEPPER_W / 2, cy, Controls.STEPPER_W - Controls.STEPPER_W / 2, Controls.CONTROL_H, top, bottom, H_STEP, 1, o);
			}
			case SWATCHES -> {
				int[] cols = o.colors();
				int chosen = o.index();
				for (int i = 0; i < cols.length; i++) {
					int cx = right - 7 - (cols.length - 1 - i) * 19, ccy = y + h / 2;
					boolean hov = inside(mx, my, cx - 8, ccy - 8, 16, 16) && inRow;
					Controls.swatch(g, cx, ccy, cols[i], i == chosen ? 1f : 0f, hov ? 1f : 0f, a);
					clipHit(cx - 8, ccy - 8, 17, 16, top, bottom, H_SWATCH, i, o);
				}
			}
			case KEY -> {
				boolean wait = listening == o;
				String v = wait ? "Press a key…" : o.valueText();
				int kw = Math.max(64, font.width(v) + 18), kx = right - kw;
				Glass.round(g, kx, cy, kw, Controls.CONTROL_H, Ui.R_CONTROL, wait ? Ui.argb(Math.round(0x40 * a), Ui.accent()) : Glass.lerp(Ui.fade(Ui.CONTROL, a), Ui.fade(Ui.CONTROL_HOT, a), motion.fade(o, inRow, 12f)));
				if (wait) Glass.outline(g, kx, cy, kw, Controls.CONTROL_H, Ui.R_CONTROL, Ui.argb(Math.round(0xC0 * a), Ui.accent()));
				texts.add(v, kx + (kw - font.width(v)) / 2, cy + 4, Ui.fade(wait ? 0xFF000000 | Glass.lighten(Ui.accent(), 0.3f) : Ui.LABEL, a));
				clipHit(kx, cy, kw, Controls.CONTROL_H, top, bottom, H_KEY, 0, o);
			}
			case LINK, SCREEN, INFO -> {
				String v = o.valueText();
				int vx = right - (o.kind == Opt.Kind.INFO ? 0 : 9) - font.width(v);
				texts.add(v, vx, y + (h - 8) / 2, Ui.fade(Ui.SECONDARY, a));
				if (o.kind != Opt.Kind.INFO) Symbols.draw(g, Symbols.CHEVRON_RIGHT, right - 3, y + (h - 5) / 2, Ui.fade(Ui.TERTIARY, a));
			}
			case PREVIEW -> preview(g, x, y, w, h, a);
			default -> {
			}
		}
	}

	/** How much room the control of a row takes (so a long title is cut before it). */
	private int controlWidth(Opt o) {
		return switch (o.kind) {
			case SWITCH -> Controls.SWITCH_W + 8;
			case SEGMENTED -> Controls.segmentedWidth(font, o.options()) + 8;
			case MENU -> popupWidth(o) + 8;
			case SLIDER -> Controls.SLIDER_W + 60;
			case STEPPER -> Controls.STEPPER_W + 56;
			case SWATCHES -> o.colors().length * 19 + 8;
			case KEY -> 90;
			case LINK, SCREEN, INFO -> font.width(o.valueText()) + 20;
			default -> 0;
		};
	}

	private int popupWidth(Opt o) {
		return Math.min(150, Controls.popupWidth(font, o.options()));
	}

	/** Appearance: two small cards in the current look - a HUD card and a scoreboard card. */
	private void preview(GuiGraphicsExtractor g, int x, int y, int w, int h, float a) {
		int cw = Math.min(150, (w - 36) / 2), ch = 58;
		int x1 = x + (w - 2 * cw - 12) / 2, x2 = x1 + cw + 12, py = y + (h - ch) / 2;
		GlassKit.pane(g, x1, py, cw, ch, 7);
		texts.add("Commissions", x1 + 8, py + 7, Ui.fade(0xFF000000 | Glass.lighten(Ui.accent(), 0.3f), a));
		texts.add("Mithril Miner", x1 + 8, py + 21, Ui.fade(Ui.LABEL, a));
		texts.add("45%", x1 + cw - 8 - font.width("45%"), py + 21, Ui.fade(Ui.SECONDARY, a));
		GlassKit.bar(g, x1 + 8, py + 31, cw - 16, 2, 0.45f, Ui.accent());
		texts.add("Umber Collector", x1 + 8, py + 38, Ui.fade(Ui.LABEL, a));
		texts.add("DONE", x1 + cw - 8 - font.width("DONE"), py + 38, Ui.fade(0xFF000000 | Ui.GREEN, a));
		GlassKit.bar(g, x1 + 8, py + 48, cw - 16, 2, 1f, Ui.GREEN);
		int rgb = 0xFFB454;
		Theme.colorCard(g, x2, py, cw, ch, 7, rgb, 1f, Math.round(0xC0 * a));
		int tw = font.width("Wallet");
		Theme.titlePill(g, x2 + 6, py + 6, tw + 10, 11, rgb, 1f);
		texts.add("Wallet", x2 + 11, py + 8, Ui.fade(0xFF000000 | Theme.titleColor(rgb), a));
		texts.add("Purse", x2 + 8, py + 23, Ui.fade(Ui.SECONDARY, a));
		texts.add("3,402,520", x2 + cw - 8 - font.width("3,402,520"), py + 23, Ui.fade(0xFFFFD27A, a));
		texts.add("Bits", x2 + 8, py + 34, Ui.fade(Ui.SECONDARY, a));
		texts.add("5,000", x2 + cw - 8 - font.width("5,000"), py + 34, Ui.fade(0xFF8FD8FF, a));
		texts.add("Gems", x2 + 8, py + 45, Ui.fade(Ui.SECONDARY, a));
		texts.add("1,200", x2 + cw - 8 - font.width("1,200"), py + 45, Ui.fade(0xFF7BE3A3, a));
	}

	/** The search found nothing. */
	private void empty(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int cy = y + h / 2 - 30;
		Symbols.draw(g, Symbols.SEARCH, x + w / 2 - 13, cy, Ui.TERTIARY, 3);
		String t = "No Results for “" + query + "”";
		texts.add(Texts.fit(font, t, w - 40), x + (w - Math.min(w - 40, font.width(t))) / 2, cy + 34, Ui.LABEL);
		String s = "Check the spelling or try a new search.";
		texts.add(s, x + (w - font.width(s)) / 2, cy + 46, Ui.SECONDARY);
	}

	/** A thin bar on the right while you scroll (it fades a moment after). */
	private void scrollbar(GuiGraphicsExtractor g, int x, int top, int bottom, float max) {
		if (max <= 0) return;
		boolean recent = System.currentTimeMillis() - scrolledAt < 900 || dragging != null;
		float a = motion.fade(SCROLLBAR, recent, 6f);
		if (a < 0.02f) return;
		int track = bottom - top - 8;
		int thumb = Math.max(20, Math.round(track * track / (float) (track + max)));
		int ty = top + 4 + Math.round((track - thumb) * (scroll / max));
		Glass.begin();
		try {
			Glass.round(g, x, ty, 3, thumb, 1, Ui.fade(0x66FFFFFF, a));
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ menu and dialog

	private void menu(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh) {
		String[] items = menuOpt.options();
		int ih = 16, h = items.length * ih + 8, w = menuW;
		int x = Math.min(menuX, wx + ww - w - 6), y = menuY;
		if (y + h > wy + wh - 6) y = Math.max(wy + 6, menuY - h - 22); // no room below: above the button
		hits.add(0, 0, width, height, H_DISMISS, 0, null);
		int chosen = menuOpt.index();
		Glass.begin();
		try {
			Glass.shadow(g, x, y, w, h, 8, 6, 0x70);
			Glass.round(g, x, y, w, h, 8, 0xF4303034, 0xF62A2A2E);
			Glass.outline(g, x, y, w, h, 8, 0x26FFFFFF);
			for (int i = 0; i < items.length; i++) {
				int iy = y + 4 + i * ih;
				boolean hov = inside(mx, my, x + 4, iy, w - 8, ih);
				if (hov) menuHover = i;
				if (i == menuHover) Glass.round(g, x + 4, iy, w - 8, ih, 5, Ui.argb(0xE0, Ui.accent()));
				if (i == chosen) Symbols.draw(g, Symbols.CHECK, x + 9, iy + 5, Ui.LABEL);
				texts.add(items[i], x + 20, iy + 4, Ui.LABEL);
				hits.add(x + 4, iy, w - 8, ih, H_MENU_ITEM, i, menuOpt);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	/**
	 * "What do you play?": the islands and skills as tiles - a chosen one turns its recommended features on (they show only there),
	 * another tap turns it off again. Ironman below, Done at the bottom. Opens the first time the settings open.
	 */
	private void welcome(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh) {
		List<Page> areas = Catalog.areas();
		int cols = 4, gap = 8, th = 50;
		int w = Math.min(ww - 40, 372);
		int tw = (w - 28 - gap * (cols - 1)) / cols;
		int rows = (areas.size() + cols - 1) / cols;
		List<String> sub = Texts.wrap(font, "SkyGlass turns on what helps there, and shows it only there. You can change it any time.", w - 40);
		int gridY = 42 + sub.size() * 10 + 12;
		int ironY = gridY + rows * th + (rows - 1) * gap + 12;
		int doneY = ironY + Ui.ROW_H2 + 14;
		int h = doneY + 20 + 14;
		int x = wx + (ww - w) / 2, y = wy + Math.max(8, (wh - h) / 2);
		int accent = Ui.accent();
		Opt iron = Catalog.ironman();
		hits.add(wx, wy, ww, wh, H_NONE, 0, null);
		Glass.begin();
		try {
			Glass.round(g, wx, wy, ww, wh, Ui.R_WINDOW, 0x80000000);
			Glass.shadow(g, x, y, w, h, 14, 10, 0x90);
			Glass.round(g, x, y, w, h, 14, 0xFA2C2C30, 0xFC242428);
			Glass.outline(g, x, y, w, h, 14, 0x26FFFFFF);
			String t = "What do you play?";
			texts.add(t, x + (w - font.width(t) * 2) / 2, y + 16, Ui.LABEL, 2);
			for (int i = 0; i < sub.size(); i++) texts.add(sub.get(i), x + (w - font.width(sub.get(i))) / 2, y + 40 + i * 10, Ui.SECONDARY);
			for (int i = 0; i < areas.size(); i++) {
				Page p = areas.get(i);
				int tx = x + 14 + (i % cols) * (tw + gap), ty = y + gridY + (i / cols) * (th + gap);
				boolean on = p.master().on();
				if (welcomeKeys[i] == null) welcomeKeys[i] = new Object();
				float hv = motion.fade(welcomeKeys[i], inside(mx, my, tx, ty, tw, th), 10f);
				Glass.round(g, tx, ty, tw, th, Ui.R_GROUP, on ? Ui.argb(0x44, accent) : 0x14FFFFFF);
				if (hv > 0.01f) Glass.round(g, tx, ty, tw, th, Ui.R_GROUP, Ui.fade(Ui.HOVER, hv));
				Glass.outline(g, tx, ty, tw, th, Ui.R_GROUP, on ? Ui.argb(0xD0, accent) : 0x1CFFFFFF);
				Symbols.tile(g, p.symbol, tx + (tw - 20) / 2, ty + 8, 20, p.color, on ? 1f : 0.5f);
				if (on) Symbols.draw(g, Symbols.CHECK, tx + tw - 13, ty + 5, Ui.argb(0xFF, Glass.lighten(accent, 0.2f)));
				String name = Texts.fit(font, p.tile(), tw - 8);
				texts.add(name, tx + (tw - font.width(name)) / 2, ty + 35, on ? Ui.LABEL : Ui.SECONDARY);
				hits.add(tx, ty, tw, th, H_W_AREA, i, p);
			}
			int rx = x + 14, rw = w - 28;
			Controls.group(g, rx, y + ironY, rw, Ui.ROW_H2, 1f);
			float ih = motion.fade(W_IRON, inside(mx, my, rx, y + ironY, rw, Ui.ROW_H2), 10f);
			if (ih > 0.01f) Glass.round(g, rx, y + ironY, rw, Ui.ROW_H2, Ui.R_GROUP, Ui.fade(Ui.HOVER, ih));
			texts.add("Ironman profile", rx + 12, y + ironY + 7, Ui.LABEL);
			texts.add("Only NPC prices: no Bazaar or auctions", rx + 12, y + ironY + 18, Ui.SECONDARY);
			Controls.toggle(g, rx + rw - 12 - Controls.SWITCH_W, y + ironY + (Ui.ROW_H2 - Controls.SWITCH_H) / 2, motion.spring(W_IRON_KNOB, iron.on() ? 1f : 0f), 1f);
			hits.add(rx, y + ironY, rw, Ui.ROW_H2, H_W_IRON, 0, iron);
			Controls.button(g, font, texts, rx, y + doneY, rw, 20, "Done", Controls.Style.FILLED, motion.fade(W_DONE, inside(mx, my, rx, y + doneY, rw, 20), 10f), 1f);
			hits.add(rx, y + doneY, rw, 20, H_W_DONE, 0, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	/** The sheet is done: it does not open by itself again (General › What do you play? brings it back). */
	private void finishWelcome() {
		welcome = false;
		GlassConfig.get().welcomed = 1;
		GlassConfig.save();
		Opt.dirty = false;
	}

	private void sheet(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh) {
		int w = 250;
		List<String> lines = Texts.wrap(font, sheetOpt.confirmText(), w - 32);
		int h = 46 + lines.size() * 10 + 30;
		int x = wx + (ww - w) / 2, y = wy + (wh - h) / 2 - 10;
		hits.add(wx, wy, ww, wh, H_NONE, 0, null);
		int bw = (w - 30) / 2, by = y + h - 28;
		Glass.begin();
		try {
			Glass.round(g, wx, wy, ww, wh, Ui.R_WINDOW, 0x66000000);
			Glass.shadow(g, x, y, w, h, 12, 8, 0x90);
			Glass.round(g, x, y, w, h, 12, 0xFA2C2C30, 0xFC242428);
			Glass.outline(g, x, y, w, h, 12, 0x26FFFFFF);
			String t = sheetOpt.confirm();
			texts.add(t, x + (w - font.width(t)) / 2, y + 16, Ui.LABEL);
			for (int i = 0; i < lines.size(); i++) texts.add(lines.get(i), x + (w - font.width(lines.get(i))) / 2, y + 32 + i * 10, Ui.SECONDARY);
			Controls.button(g, font, texts, x + 12, by, bw, 18, "Cancel", Controls.Style.GRAY, motion.fade("cancel", inside(mx, my, x + 12, by, bw, 18), 10f), 1f);
			Controls.button(g, font, texts, x + w - 12 - bw, by, bw, 18, sheetOpt.confirmButton(), Controls.Style.DESTRUCTIVE, motion.fade("confirm", inside(mx, my, x + w - 12 - bw, by, bw, 18), 10f), 1f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		hits.add(x + 12, by, bw, 18, H_CANCEL, 0, null);
		hits.add(x + w - 12 - bw, by, bw, 18, H_CONFIRM, 0, null);
	}

	// ================================================================================================ layout

	/** Lays the page (or the search results) out again when it, the width or what is visible has changed. */
	private void relayout(int iw, boolean searching) {
		int vis = 1;
		if (searching) for (Opt o : results) vis = vis * 31 + o.kind.ordinal();
		else for (Group gr : page.groups) for (Opt o : gr.opts()) vis = vis * 31 + (o.visible() ? 1 : 0);
		if (iw == laidW && vis == laidVis && page == laidPage && query.equals(laidQuery)) return;
		laidW = iw;
		laidVis = vis;
		laidPage = page;
		laidQuery = query;
		blocks.clear();
		int y;
		if (!searching) {
			blurb = page.blurb.isEmpty() ? List.of() : Texts.wrap(font, page.blurb, iw);
			y = 26 + blurb.size() * 10 + 10;
			for (Group gr : page.groups) y = add(iw, y, gr.header(), gr.footer(), gr.opts(), false);
		} else {
			blurb = List.of();
			y = 26 + 10 + 10; // under the "Search" title and its line, like a page's blurb
			int i = 0;
			while (i < results.size()) { // one block per place: "Mining › Commissions"
				Opt first = results.get(i);
				List<Opt> same = new ArrayList<>();
				while (i < results.size() && results.get(i).owner() == first.owner() && results.get(i).group() == first.group()) same.add(results.get(i++));
				y = add(iw, y, place(first), "", same, true);
			}
		}
		contentH = y;
	}

	private int add(int iw, int y, String header, String footer, List<Opt> opts, boolean all) {
		List<Opt> shown = new ArrayList<>();
		for (Opt o : opts) if (all || o.visible()) shown.add(o);
		if (shown.isEmpty()) return y;
		Block b = new Block();
		b.header = header == null ? "" : header;
		if (!b.header.isEmpty()) {
			b.headerY = y;
			y += 13;
		}
		b.y = y;
		b.rowY = new int[shown.size()];
		b.rowH = new int[shown.size()];
		for (int i = 0; i < shown.size(); i++) {
			Opt o = shown.get(i);
			b.rows.add(o);
			b.rowY[i] = y;
			b.rowH[i] = o.kind == Opt.Kind.PREVIEW ? 76 : o.note().isEmpty() ? Ui.ROW_H : Ui.ROW_H2;
			y += b.rowH[i];
		}
		b.h = y - b.y;
		if (footer != null && !footer.isEmpty()) {
			b.footer = Texts.wrap(font, footer, iw - 12);
			b.footerY = y + 6;
			y += 6 + b.footer.size() * 10;
		}
		blocks.add(b);
		return y + 16;
	}

	/** Where a setting lives, for the search ("Scoreboard › Lines › Mining"). */
	private static String place(Opt o) {
		StringBuilder s = new StringBuilder();
		Page p = o.owner();
		if (p != null && p.parent() != null) s.append(p.parent().title).append(" › ");
		if (p != null) s.append(p.title);
		if (o.group() != null && !o.group().header().isEmpty()) s.append(" › ").append(o.group().header());
		return s.toString();
	}

	private void find() {
		if (query.equals(resultsFor)) return;
		resultsFor = query;
		String q = query.strip().toLowerCase(Locale.ROOT);
		List<Opt> r = new ArrayList<>();
		if (!q.isEmpty()) for (Opt o : Catalog.all()) if (o.matches(q)) r.add(o);
		results = r;
		searchLine = r.size() + (r.size() == 1 ? " result" : " results") + " for “" + query.strip() + "”  ·  Esc or the arrow leaves the search";
		searchSmall = "Search: " + query.strip();
	}

	// ================================================================================================ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i < 0) return super.mouseClicked(e, doubleClick);
		int kind = hits.kind(i), idx = hits.index(i);
		Opt o = hits.ref(i) instanceof Opt op ? op : null;
		switch (kind) {
			case H_PAGE -> {
				query = "";
				go((Page) hits.ref(i), 0);
			}
			case H_PROFILE -> {
				query = "";
				go(aboutPage(), 0);
			}
			case H_CLEAR -> query = "";
			case H_DONE -> onClose();
			case H_BACK -> back();
			case H_DISMISS -> menuOpt = null;
			case H_MENU_ITEM -> {
				menuOpt.pick(idx);
				menuOpt = null;
				click(1.1f);
			}
			case H_CANCEL -> sheetOpt = null;
			case H_CONFIRM -> {
				Opt s = sheetOpt;
				sheetOpt = null;
				s.run();
				GlassConfig.save();
				click(0.8f);
			}
			case H_NONE -> {
			}
			case H_W_AREA -> {
				Page p = (Page) hits.ref(i);
				Catalog.setArea(p, GlassConfig.get(), !p.master().on());
				Opt.dirty = true;
				click(p.master().on() ? 1.15f : 0.9f);
			}
			case H_W_IRON -> {
				o.toggle();
				click(o.on() ? 1.15f : 0.9f);
			}
			case H_W_DONE -> {
				finishWelcome();
				click(1f);
			}
			case H_ROW -> activate(o);
			case H_SEGMENT, H_SWATCH -> {
				o.pick(idx);
				click(1.1f);
			}
			case H_MENU -> {
				menuOpt = o;
				menuW = Math.max(hits.w(i), Controls.popupWidth(font, o.options()) + 12);
				menuX = hits.x(i);
				menuY = hits.y(i) + hits.h(i) + 3;
				menuHover = o.index();
			}
			case H_SLIDER -> {
				dragging = o;
				dragX = idx;
				dragW = Controls.SLIDER_W;
				o.setFrac((float) ((e.x() - dragX) / dragW));
			}
			case H_STEP -> {
				o.stepBy(idx);
				click(idx < 0 ? 0.9f : 1.15f);
			}
			case H_KEY -> listening = listening == o ? null : o;
			default -> {
				return false;
			}
		}
		return true;
	}

	/** A click on a whole row: a switch flips, a button runs (or asks first), a link opens its page or screen. */
	private void activate(Opt o) {
		switch (o.kind) {
			case SWITCH -> {
				o.toggle();
				click(o.on() ? 1.15f : 0.9f);
			}
			case BUTTON -> {
				if (o.confirm() != null) sheetOpt = o;
				else {
					o.run();
					click(1f);
				}
			}
			case LINK -> {
				query = "";
				go(o.page(), 1);
			}
			case SCREEN -> {
				GlassConfig.save();
				remembered = page;
				minecraft.gui.setScreen(o.open(this));
			}
			default -> {
			}
		}
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging != null) {
			dragging.setFrac((float) ((e.x() - dragX) / dragW));
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (menuOpt != null || sheetOpt != null || welcome) return true;
		int ww = Math.min(720, width - 24);
		int wx = (width - ww) / 2;
		int sw = Math.max(122, Math.min(170, Math.round(ww * 0.26f)));
		if (mx < wx + sw) sideScrollTarget -= (float) sy * 30f;
		else {
			scrollTarget -= (float) sy * 34f;
			scrolledAt = System.currentTimeMillis();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (listening != null) {
			listening.bindKey(k == InputConstants.KEY_ESCAPE ? -1 : k);
			listening = null;
			GlassConfig.save();
			return true;
		}
		if (sheetOpt != null) {
			if (k == InputConstants.KEY_ESCAPE) sheetOpt = null;
			return true;
		}
		if (welcome) {
			if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_RETURN) finishWelcome();
			return true;
		}
		if (menuOpt != null) {
			int n = menuOpt.options().length;
			if (k == InputConstants.KEY_ESCAPE) menuOpt = null;
			else if (k == InputConstants.KEY_DOWN) menuHover = (menuHover + 1) % n;
			else if (k == InputConstants.KEY_UP) menuHover = (menuHover - 1 + n) % n;
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_SPACE) {
				if (menuHover >= 0) menuOpt.pick(menuHover);
				menuOpt = null;
			}
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE) {
			if (!query.isEmpty()) query = "";
			else if (page.parent() != null) back();
			else onClose();
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE && !query.isEmpty()) {
			query = query.substring(0, query.length() - 1);
			scrollTarget = scroll = 0;
			return true;
		}
		if ((k == InputConstants.KEY_LEFT || k == InputConstants.KEY_RIGHT) && hoverOpt != null) {
			int dir = k == InputConstants.KEY_LEFT ? -1 : 1;
			switch (hoverOpt.kind) {
				case SLIDER, STEPPER -> hoverOpt.stepBy(dir);
				case SEGMENTED -> hoverOpt.pick(hoverOpt.index() + dir);
				case SWATCHES -> hoverOpt.pick(Math.max(0, hoverOpt.index()) + dir);
				default -> {
				}
			}
			return true;
		}
		if ((k == InputConstants.KEY_UP || k == InputConstants.KEY_DOWN) && query.isEmpty()) {
			List<Catalog.Entry> side = Catalog.sidebar();
			Page cur = rootOf(page);
			int at = 0;
			for (int i = 0; i < side.size(); i++) if (side.get(i).page() == cur) at = i;
			int next = Math.max(0, Math.min(side.size() - 1, at + (k == InputConstants.KEY_UP ? -1 : 1)));
			if (next != at) go(side.get(next).page(), k == InputConstants.KEY_UP ? -1 : 1);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (listening != null || sheetOpt != null || menuOpt != null || welcome) return true;
		if (!e.isAllowedChatCharacter()) return false;
		if (query.length() < 32) {
			query += e.codepointAsString();
			scrollTarget = scroll = 0;
		}
		return true;
	}

	@Override
	public void onClose() {
		if (welcome) GlassConfig.get().welcomed = 1; // closed with the sheet open: asked once is enough
		GlassConfig.save();
		Opt.dirty = false;
		remembered = page;
		minecraft.gui.setScreen(parent);
	}

	// ================================================================================================ helpers

	private void go(Page p, int dir) {
		if (p == null) return;
		if (p != page) {
			pageDir = dir == 0 ? 1 : dir;
			motion.snap(PAGE, dir == 0 ? 0.55f : 0f);
		}
		page = p;
		remembered = p;
		menuOpt = null;
		listening = null;
		scroll = scrollTarget = 0;
	}

	private void back() {
		if (page.parent() != null) go(page.parent(), -1);
	}

	private static Page rootOf(Page p) {
		while (p != null && p.parent() != null) p = p.parent();
		return p;
	}

	private static Page aboutPage() {
		List<Catalog.Entry> side = Catalog.sidebar();
		return side.get(side.size() - 1).page();
	}

	/** A hit for a part of a row, cut to the visible content. */
	private void clipHit(int x, int y, int w, int h, int top, int bottom, int kind, int index, Object ref) {
		int y0 = Math.max(y, top), y1 = Math.min(y + h, bottom);
		if (y1 > y0) hits.add(x, y0, w, y1 - y0, kind, index, ref);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	private void click(float pitch) {
		if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.22f, pitch);
	}
}
