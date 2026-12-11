package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Logo;
import dev.skyglass.gui.Theme;
import dev.skyglass.settings.OtherMods.Mod;
import dev.skyglass.settings.OtherMods.Twice;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The window of {@link OtherMods} (8.12.2026): other SkyBlock mods are there, too - who shows what both of them can? Three answers: only what is
 * missing, everything from SkyGlass, or a list with one switch each. It comes by itself once, when something would be there twice, and stands in the
 * settings under General. A switch counts at once; Esc at the question leaves everything as it was.
 */
final class OtherModsScreen extends Screen {
	private static final int H_MISSING = 1, H_ALL = 2, H_LIST = 3, H_ROW = 4, H_DONE = 5, H_BACK = 6;
	private static final int CHOICE_H = 34, ROW_H = 30, HEAD_H = 18;
	private static final String[] NOTE = {"On: SkyGlass shows it. Then turn it off in the other mod.", "Off: the other mod shows it."};

	private final Screen parent;
	/** Who it is about: at the first start only the mods that show something twice. */
	private final List<Mod> mods;
	private final List<Twice> twice;
	/** It came by itself: everything in the list is on in SkyGlass and there twice. */
	private final boolean first;
	private final Map<String, List<Twice>> groups = new LinkedHashMap<>();
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private boolean list, chosen;
	private float scroll, scrollTarget;
	private long scrolledAt;

	OtherModsScreen(Screen parent, List<Mod> mods, List<Twice> twice, boolean first) {
		super(Component.literal("Other SkyBlock mods"));
		this.parent = parent;
		Set<Mod> by = new HashSet<>();
		for (Twice t : twice) by.addAll(t.by());
		this.mods = first ? mods.stream().filter(by::contains).toList() : mods;
		this.twice = twice;
		this.first = first;
		for (Twice t : twice) groups.computeIfAbsent(t.topic().group(), k -> new ArrayList<>()).add(t);
	}

	// ================================================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (parent instanceof TitleScreen) extractPanorama(g, partial); // no world behind it: the menu's own picture
		if (Theme.classic()) {
			g.fill(0, 0, width, height, 0x94000000);
			return;
		}
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		if (list) list(g, mx, my);
		else question(g, mx, my);
	}

	private void question(GuiGraphicsExtractor g, int mx, int my) {
		int w = Math.min(316, width - 12), x = (width - w) / 2, inner = w - 32, n = twice.size(), logo = 28;
		boolean one = mods.size() == 1;
		List<String> head = Texts.wrap(font, (first ? "You already use " : "SkyGlass beside ") + OtherMods.names(mods), inner - logo);
		List<String> body = Texts.wrap(font, sentence(n, one), inner - logo);
		List<String> some = first ? some(inner) : List.of();
		List<String> foot = Texts.wrap(font, "Change it any time: /sg, General. SkyGlass only reads " + (one ? mods.get(0).name() + "'s" : "their") + " settings.", inner);
		int h = 15 + head.size() * 11 + 2 + body.size() * 10 + (some.isEmpty() ? 0 : 7 + some.size() * 11) + 10 + (n == 0 ? 18 : 3 * CHOICE_H + 10) + 9 + foot.size() * 10 + 8;
		int y = Math.max(4, (height - h) / 2), ty = y + 15;
		int on = 0;
		GlassConfig c = GlassConfig.get();
		for (Twice t : twice) if (t.on(c)) on++;
		Glass.begin();
		try {
			Glass.window(g, x, y, w, h);
			for (String l : head) {
				texts.add(l, x + 16 + logo, ty, Ui.LABEL);
				ty += 11;
			}
			ty += 2;
			for (String l : body) {
				texts.add(l, x + 16 + logo, ty, Ui.FIELD);
				ty += 10;
			}
			if (!some.isEmpty()) ty += 7;
			for (String l : some) {
				texts.add(l, x + 16, ty, Ui.SECONDARY);
				ty += 11;
			}
			ty += 10;
			if (n == 0) {
				button(g, mx, my, x + w - 16 - 60, ty, 60, "Done", H_DONE);
				ty += 18;
			} else {
				choice(g, mx, my, x + 12, ty, w - 24, H_MISSING, first || on == 0, !first && on == 0, "Only what you are missing", "Nothing twice - SkyGlass shows the rest");
				ty += CHOICE_H + 5;
				choice(g, mx, my, x + 12, ty, w - 24, H_ALL, !first && on == n, !first && on == n, "Everything from SkyGlass", "Twice until you turn " + (n == 1 ? "it" : "them") + " off over there");
				ty += CHOICE_H + 5;
				boolean mixed = !first && on > 0 && on < n;
				choice(g, mx, my, x + 12, ty, w - 24, H_LIST, mixed, false, "Let me choose", mixed ? "SkyGlass shows " + on + " of " + n : "One switch for each of them");
				ty += CHOICE_H;
			}
			ty += 9;
			for (String l : foot) {
				texts.add(l, x + 16, ty, Ui.fade(Ui.SECONDARY, 0.8f));
				ty += 10;
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		Logo.draw(g, x + 16, y + 15, 20);
	}

	private String sentence(int n, boolean one) {
		if (n == 0) return (one ? "It shows" : "They show") + " nothing that SkyGlass shows, too.";
		if (first) return n == 1 ? "One thing would be there twice:" : n + " things would be there twice:";
		return (one ? "It shows " : "They show ") + (n == 1 ? "one thing" : n + " things") + " that SkyGlass can show, too.";
	}

	/** What it is about, in two lines: the short names, as many as fit. */
	private List<String> some(int max) {
		List<Twice> order = new ArrayList<>(twice);
		String screen = twice.get(0).topic().group(); // what stands on the screen all the time (the first group of the list) goes first
		order.sort(java.util.Comparator.comparingInt(t -> t.topic().what().length() + (t.topic().group().equals(screen) && t.topic().what().length() < 16 ? 0 : 100)));
		List<String> names = new ArrayList<>();
		for (Twice t : order) names.add(t.topic().what());
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (int i = 0; i < names.size(); i++) {
			String next = line.isEmpty() ? names.get(i) : line + "  ·  " + names.get(i);
			int room = out.isEmpty() || i == names.size() - 1 ? max : max - font.width("  …"); // the second line may end with "…"
			if (!line.isEmpty() && font.width(next) > room) {
				if (out.size() == 1) return List.of(out.get(0), line + "  …");
				out.add(line.toString());
				line = new StringBuilder(names.get(i));
			} else line = new StringBuilder(next);
		}
		out.add(line.toString());
		return out;
	}

	/** One answer: what it is called, what it does; {@code lit}: the one to take (or the one that is so now, with a tick). */
	private void choice(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int kind, boolean lit, boolean tick, String title, String sub) {
		float hover = motion.fade(title, inside(mx, my, x, y, w, CHOICE_H), 10f);
		Controls.tab(g, x, y, w, CHOICE_H, lit, hover, Ui.accent());
		texts.add(Texts.fit(font, title, w - 34), x + 12, y + 7, Ui.LABEL);
		texts.add(Texts.fit(font, sub, w - 34), x + 12, y + 19, lit ? Ui.FIELD : Ui.SECONDARY);
		Symbols.draw(g, tick ? Symbols.CHECK : Symbols.CHEVRON_RIGHT, x + w - (tick ? 19 : 15), y + (CHOICE_H - 6) / 2, lit ? Ui.LABEL : Glass.lerp(Ui.SECONDARY, Ui.LABEL, hover));
		hits.add(x, y, w, CHOICE_H, kind, 0, null);
	}

	private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, int kind) {
		Controls.button(g, font, texts, x, y, w, 17, label, Controls.Style.FILLED, motion.fade(label, inside(mx, my, x, y, w, 17), 10f), 1f);
		hits.add(x, y, w, 17, kind, 0, null);
	}

	private void list(GuiGraphicsExtractor g, int mx, int my) {
		int w = Math.min(336, width - 12), h = Math.min(height - 12, 380), x = (width - w) / 2, y = (height - h) / 2;
		List<String> note = new ArrayList<>();
		for (String s : NOTE) note.addAll(Texts.wrap(font, s, w - 28));
		int top = y + 33 + note.size() * 10 + 4, bottom = y + h - 7;
		GlassConfig c = GlassConfig.get();
		Glass.begin();
		try {
			Glass.window(g, x, y, w, h);
			int bw = font.width("Back") + 18;
			float hv = motion.fade("back", inside(mx, my, x + 10, y + 9, bw, 18), 10f);
			if (hv > 0.01f) Glass.round(g, x + 10, y + 9, bw, 18, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
			Symbols.draw(g, Symbols.CHEVRON_LEFT, x + 14, y + 15, Ui.argb(0xFF, Ui.accent()));
			texts.add("Back", x + 22, y + 14, 0xFF000000 | Glass.lighten(Ui.accent(), 0.15f));
			hits.add(x + 10, y + 9, bw, 18, H_BACK, 0, null);
			texts.add("Who shows what", x + (w - font.width("Who shows what")) / 2, y + 14, Ui.LABEL);
			int dw = font.width("Done") + 20;
			button(g, mx, my, x + w - 12 - dw, y + 9, dw, "Done", H_DONE);
			for (int i = 0; i < note.size(); i++) texts.add(note.get(i), x + 14, y + 33 + i * 10, Ui.SECONDARY);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);

		int all = 4;
		for (List<Twice> rows : groups.values()) all += HEAD_H + rows.size() * ROW_H + 8;
		float max = Math.max(0, all - (bottom - top));
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		if (Math.abs(scrollTarget - scroll) < 0.3f) scroll = scrollTarget;
		int ix = x + 14, iw = w - 28, ry = top - Math.round(scroll);
		g.enableScissor(x, top, x + w, bottom);
		Glass.begin();
		try {
			for (Map.Entry<String, List<Twice>> e : groups.entrySet()) {
				int gh = e.getValue().size() * ROW_H;
				if (ry + HEAD_H + gh > top && ry < bottom) {
					head(g, e.getKey(), ix, ry + 6);
					Controls.group(g, ix, ry + HEAD_H, iw, gh, 1f);
					for (int i = 0; i < e.getValue().size(); i++) row(g, mx, my, c, e.getValue().get(i), ix, ry + HEAD_H + i * ROW_H, iw, top, bottom, i < e.getValue().size() - 1);
				}
				ry += HEAD_H + gh + 8;
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();
		scrollbar(g, x + w - 7, top, bottom, max);
	}

	/** The heading of a group, as in the settings. */
	private void head(GuiGraphicsExtractor g, String name, int x, int y) {
		if (Theme.classic()) {
			texts.add(name, x + 2, y, 0xFFC6CBD4);
			return;
		}
		int rail = Ui.argb(0xFF, Ui.accent());
		Glass.shape(g, x + 1, y, 1.5f, 8, 0.7f, (px, py) -> rail);
		texts.add(name.toUpperCase(Locale.ROOT), x + 8, y, 0xFFD9DEE8);
	}

	private void row(GuiGraphicsExtractor g, int mx, int my, GlassConfig c, Twice t, int x, int y, int w, int top, int bottom, boolean line) {
		if (y + ROW_H <= top || y >= bottom) return;
		float hv = motion.fade(t.topic(), inside(mx, my, x, y, w, ROW_H) && my >= top && my < bottom, 12f);
		if (hv > 0.01f) {
			if (Theme.classic()) Glass.flat(g, x + 2, y + 2, w - 4, ROW_H - 4, Ui.R_HOVER, Theme.F_HOT, 0, hv);
			else Glass.round(g, x + 2, y + 2, w - 4, ROW_H - 4, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
		}
		int room = w - 24 - Controls.SWITCH_W - 8;
		texts.add(Texts.fit(font, t.topic().what(), room), x + 12, y + 5, Ui.LABEL);
		texts.add(Texts.fit(font, OtherMods.names(t.by()), room), x + 12, y + 17, Ui.SECONDARY);
		Controls.toggle(g, x + w - 12 - Controls.SWITCH_W, y + (ROW_H - Controls.SWITCH_H) / 2, motion.spring(t, t.on(c) ? 1f : 0f), 1f);
		if (line) Controls.separator(g, x + 12, x + w - 12, y + ROW_H, 1f);
		int y0 = Math.max(y, top), y1 = Math.min(y + ROW_H, bottom);
		if (y1 > y0) hits.add(x, y0, w, y1 - y0, H_ROW, 0, t);
	}

	/** A thin bar on the right while you scroll (it fades a moment after). */
	private void scrollbar(GuiGraphicsExtractor g, int x, int top, int bottom, float max) {
		if (max <= 0) return;
		float a = motion.fade("bar", System.currentTimeMillis() - scrolledAt < 900, 6f);
		if (a < 0.02f) return;
		int track = bottom - top - 8, thumb = Math.max(20, Math.round(track * track / (track + max)));
		Glass.begin();
		try {
			Glass.round(g, x, top + 4 + Math.round((track - thumb) * (scroll / max)), 3, thumb, 1, Ui.fade(0x66FFFFFF, a));
		} finally {
			Glass.end(g);
		}
	}

	// ================================================================================================ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i < 0 || dev.skyglass.util.Mc.button(e) != 0) return super.mouseClicked(e, doubleClick);
		GlassConfig c = GlassConfig.get();
		switch (hits.kind(i)) {
			case H_MISSING -> {
				for (Twice t : twice) OtherMods.leave(c, t);
				finish();
			}
			case H_ALL -> {
				for (Twice t : twice) OtherMods.take(c, t);
				finish();
			}
			case H_LIST -> choose();
			case H_ROW -> {
				if (hits.ref(i) instanceof Twice t) {
					if (t.on(c)) OtherMods.leave(c, t);
					else OtherMods.take(c, t);
				}
			}
			case H_BACK -> list = false;
			default -> finish();
		}
		return true;
	}

	/** The list. After the question it starts with everything left to the others: what SkyGlass should show is switched on. */
	void choose() {
		if (first && !chosen) for (Twice t : twice) OtherMods.leave(GlassConfig.get(), t);
		chosen = true;
		list = true;
		scroll = scrollTarget = 0;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (!list) return true;
		scrollTarget -= (float) sy * 34f;
		scrolledAt = System.currentTimeMillis();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_ESCAPE) onClose();
		return true;
	}

	/** Esc: at the question everything stays as it was, in the list the switches count. */
	@Override
	public void onClose() {
		if (first && !list) for (Twice t : twice) OtherMods.take(GlassConfig.get(), t);
		finish();
	}

	private void finish() {
		for (Mod m : mods) GlassConfig.get().otherModsAsked.add(m.id());
		GlassConfig.save();
		minecraft.gui.setScreen(parent instanceof SettingsScreen s ? s.reopened() : parent);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
