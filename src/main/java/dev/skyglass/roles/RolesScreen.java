package dev.skyglass.roles;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Roles and Chroma (3.4, docs/PARTY-ROLES-PLAN.md R3, R4, C1, C2): one window with three views.
 * <ul>
 * <li><b>Role</b>: your role, how far the next one is (days since you joined and hours played - both count), your achievements.</li>
 * <li><b>Name</b> (Chroma): how your name looks to you and to everyone who uses SkyGlass - colours, a gradient, motion, a sign before
 * and after it, bold, a text of your own. What is not open to your role yet says from which role it is.</li>
 * <li><b>Users</b> (the owner only): everyone who uses SkyGlass with role, play time and last visit; a click gives a role.</li>
 * </ul>
 * Drawn with the settings' own parts (Glass, Controls, Texts, Hits); nothing is laid out before it is needed.
 */
public final class RolesScreen extends Screen {
	public static final int ROLE = 0, NAME = 1, USERS = 2;
	private static final int H_NONE = 0, H_TAB = 1, H_DONE = 2, H_SLOT = 3, H_COLOR = 4, H_MOTION = 5, H_BOLD = 6, H_ITALIC = 7, H_SIGN = 8, H_TEXT = 9, H_SPEED = 10, H_USER = 11,
			H_MENU_ITEM = 12, H_DISMISS = 13, H_CLEAR = 14, H_RETRY = 15;
	private static final int[] PALETTE = {0xFF3B3B, 0xFF8A3D, 0xFFC93A, 0xFFF36B, 0xB6F36B, 0x5BEA6A, 0x35E0A0, 0x35E0FF, 0x4DA3FF, 0x6B7CFF, 0xA06BFF, 0xD26BFF, 0xFF5FC8,
			0xFF69B4, 0xFF9EC4, 0xFFFFFF, 0xC9D3E3, 0x9AA5B1, 0x5A6470, 0x8B5A2B, 0x00A86B, 0x0068FB, 0x7A1FA2, 0x101014};
	private static final String[] SIGNS = {"", "★", "✦", "❖", "♛", "⚡", "♥", "✿", "☄", "❄", "☯", "⚔", "✪", "♪", "☀", "☾"};
	private static final String[] MOTIONS = {"Still", "Flow", "Pulse", "Rainbow"}, SPEEDS = {"Slow", "Normal", "Fast"};
	private static final String[] GIVE = {"", "NEW", "MEMBER", "REGULAR", "VETERAN", "ELITE", "LEGEND", "MYTHIC", "FRIEND"};

	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private int view, slot;
	/** The text field: whether it has the keys, where the caret stands, whether all of it is selected, where its text is drawn. */
	private boolean typing, allSelected;
	private int caret, fieldX;
	private float scroll, scrollTarget;
	private CompletableFuture<RolesCloud.Answer> pending;
	private List<RolesCloud.Listed> users = List.of();
	private String usersError = "";
	private RolesCloud.Listed menuFor;
	private int menuX, menuY;
	/** Components are drawn after the glass and the plain words: text, x, y, scale. */
	private final List<Object[]> rich = new ArrayList<>();

	public RolesScreen(Screen parent, int view) {
		super(Component.literal("SkyGlass Roles"));
		this.parent = parent;
		this.view = view == USERS && !RolesCloud.owner() ? ROLE : view;
		dev.skyglass.ai.AiCloud.refreshLeft(); // the AI questions of your role
		if (this.view == USERS) load();
	}

	private void load() {
		usersError = "";
		pending = RolesCloud.adminList();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		rich.clear();
		if (pending != null && pending.isDone()) {
			RolesCloud.Answer a = pending.getNow(new RolesCloud.Answer(null, "Something went wrong."));
			pending = null;
			if (a.error() != null) usersError = a.error();
			else {
				// 6.2 (asked for): active users first by default - most recently seen, then most time played, so those who started once sink down
				users = new java.util.ArrayList<>(RolesCloud.listed(a.json()));
				users.sort(java.util.Comparator.comparingLong(RolesCloud.Listed::seen).reversed()
						.thenComparing(java.util.Comparator.comparingLong(RolesCloud.Listed::play).reversed()));
			}
		}
		long now = System.currentTimeMillis();
		int ww = Math.min(560, width - 24), wh = Math.min(400, height - 24), wx = (width - ww) / 2, wy = (height - wh) / 2;
		int top = wy + 44, bottom = wy + wh - 12, x = wx + 18, w = ww - 36;
		String[] tabs = RolesCloud.owner() ? new String[] {"Role", "Name", "Users"} : new String[] {"Role", "Name"};
		int tabW = Controls.segmentedWidth(font, tabs);
		Glass.begin();
		try {
			Glass.window(g, wx, wy, ww, wh);
			Controls.segmented(g, font, texts, wx + (ww - tabW) / 2, wy + 14, tabW, tabs, view, view, -1, 1f);
			float seg = (tabW - 4) / (float) tabs.length;
			for (int i = 0; i < tabs.length; i++) hits.add(Math.round(wx + (ww - tabW) / 2f + 2 + i * seg), wy + 14, Math.round(seg), Controls.CONTROL_H, H_TAB, i, null);
			int dw = font.width("Done") + 18;
			Controls.button(g, font, texts, wx + ww - dw - 14, wy + 14, dw, Controls.CONTROL_H, "Done", Controls.Style.TINTED, motion.fade("done", inside(mx, my, wx + ww - dw - 14, wy + 14, dw, Controls.CONTROL_H), 12f), 1f);
			hits.add(wx + ww - dw - 14, wy + 14, dw, Controls.CONTROL_H, H_DONE, 0, null);
			texts.add("Roles", wx + 18, wy + 18, Ui.LABEL);
			if (!RolesCloud.on()) texts.add("Roles are switched off (Settings > Roles).", x, top + 4, Ui.argb(0xFF, Ui.ORANGE));
			else if (!RolesCloud.signedIn()) {
				String why = RolesCloud.problem();
				if (why.isEmpty()) texts.add("Signing in" + ".".repeat((int) (now / 350 % 4)), x, top + 4, Ui.SECONDARY);
				else {
					texts.add("Not signed in.", x, top + 4, Ui.argb(0xFF, Ui.ORANGE));
					texts.add(Texts.fit(font, why, w), x, top + 18, Ui.SECONDARY);
					int rw = font.width("Try again") + 18;
					Controls.button(g, font, texts, x, top + 36, rw, Controls.CONTROL_H, "Try again", Controls.Style.TINTED, motion.fade("retry", inside(mx, my, x, top + 36, rw, Controls.CONTROL_H), 12f), 1f);
					hits.add(x, top + 36, rw, Controls.CONTROL_H, H_RETRY, 0, null);
				}
			}
			else if (view == ROLE) role(g, x, top, w, bottom, now);
			else if (view == NAME) name(g, mx, my, x, top, w, now);
			else users(g, mx, my, x, top, w, bottom, now);
			if (menuFor != null) menu(g, mx, my, wx, wy, ww, wh);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		for (Object[] r : rich) {
			float s = (Float) r[3];
			g.pose().pushMatrix();
			g.pose().translate((Integer) r[1], (Integer) r[2]);
			g.pose().scale(s, s);
			g.text(font, (Component) r[0], 0, 0, 0xFFFFFFFF, false);
			g.pose().popMatrix();
		}
	}

	private void rich(Component c, int x, int y, float scale) {
		rich.add(new Object[] {c, x, y, scale});
	}

	private RolesCloud.Entry me() {
		NameStyle s = RolesCloud.nameStyle().allowed(RolesCloud.myRole());
		return new RolesCloud.Entry(minecraft.getUser().getProfileId(), minecraft.getUser().getName(), RolesCloud.myRole(), s);
	}

	// ------------------------------------------------------------------------------------------------ the role

	private void role(GuiGraphicsExtractor g, int x, int y, int w, int bottom, long now) {
		Role r = RolesCloud.myRole(), next = r.next();
		long days = RolesCloud.first() > 0 ? (now - RolesCloud.first()) / 86_400_000L : 0;
		double hours = RolesCloud.play() / 3_600_000.0;
		int points = RolesCloud.achievements().size();
		rich(Badges.styled(me(), minecraft.getUser().getName(), now), x, y + 2, 2f);
		rich(Component.literal(r.title).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(r.colorAt(0.5f, now)).withBold(r.bold)), x, y + 26, 1f);
		texts.add(days + " days with SkyGlass  ·  " + String.format(Locale.ROOT, "%.1f", hours) + " h played  ·  " + points + " achievements", x + font.width(r.title) + 10, y + 26, Ui.SECONDARY);
		int by = y + 44;
		Controls.group(g, x, by, w, 46, 1f);
		if (next == null) texts.add(r.earned() ? "The highest role." : "Given by the owner.", x + 12, by + 18, Ui.SECONDARY);
		else {
			float frac = Role.progress(r, days, hours, points);
			texts.add("Next: " + next.title, x + 12, by + 8, Ui.LABEL);
			String need = Math.min(days + points, next.days) + " / " + next.days + " days  ·  " + String.format(Locale.ROOT, "%.0f", Math.min(hours + points * 2, next.hours)) + " / " + next.hours + " h";
			texts.add(need, x + w - 12 - font.width(need), by + 8, Ui.SECONDARY);
			GlassKit.bar(g, x + 12, by + 24, w - 24, 4, frac, next.color());
			texts.add("Both count: days since you joined and hours played. An achievement is one more day and two more hours.", x + 12, by + 33, Ui.TERTIARY);
		}
		int ay = by + 60;
		String ai = dev.skyglass.ai.AiCloud.quota().forRole(r); // 4.21: what the role gives the AI
		if (!ai.isEmpty()) {
			texts.add(ai, x + 12, by + 51, Ui.SECONDARY);
			ay += 6;
		}
		texts.add("ACHIEVEMENTS", x + 6, ay, Ui.SECONDARY);
		ay += 13;
		int colW = w / 2;
		for (int i = 0; i < Achievements.ALL.size(); i++) {
			Achievements.One a = Achievements.ALL.get(i);
			int ax = x + (i % 2) * colW, yy = ay + (i / 2) * 22;
			if (yy + 20 > bottom) break;
			boolean has = RolesCloud.achievements().contains(a.id());
			Controls.group(g, ax, yy, colW - 6, 19, 1f);
			if (has) Symbols.draw(g, Symbols.CHECK, ax + 7, yy + 6, Ui.argb(0xFF, Ui.GREEN));
			texts.add(a.title(), ax + 20, yy + 5, has ? Ui.LABEL : Ui.SECONDARY);
			texts.add(a.how(), ax + colW - 14 - font.width(a.how()), yy + 5, Ui.TERTIARY);
		}
	}

	// ------------------------------------------------------------------------------------------------ the name (Chroma)

	private void changed(NameStyle style) {
		RolesCloud.styleChanged(style);
	}

	private String from(Role.Right right) {
		for (Role r : Role.values()) if (r.earned() && r.may(right)) return "from " + r.title;
		return "";
	}

	private void name(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, long now) {
		Role role = RolesCloud.myRole();
		NameStyle s = RolesCloud.nameStyle();
		rich(Badges.styled(me(), minecraft.getUser().getName(), now), x, y + 2, 2f);
		texts.add("How you and everyone with SkyGlass see your name. More opens with your role (" + role.title + ").", x, y + 24, Ui.SECONDARY);
		int ry = y + 42;
		// the colours: up to four places, filled from the palette
		int places = role.may(Role.Right.GRADIENT) ? 4 : role.may(Role.Right.TWO_COLORS) ? 2 : role.may(Role.Right.COLOR) ? 1 : 0;
		texts.add("Colours", x, ry + 3, Ui.LABEL);
		for (int i = 0; i < 4; i++) {
			int cx = x + 70 + i * 24, cy = ry + 7;
			boolean open = i < places, set = i < s.colors.size();
			if (set && open) Controls.swatch(g, cx, cy, s.colors.get(i), slot == i ? 1f : 0f, 0f, 1f);
			else Glass.outline(g, cx - 6, cy - 6, 12, 12, 6, open ? (slot == i ? 0xE6FFFFFF : 0x50FFFFFF) : 0x20FFFFFF);
			if (open) hits.add(cx - 9, cy - 9, 18, 18, H_SLOT, i, null);
		}
		if (places < 4) texts.add(places == 0 ? "your own colour " + from(Role.Right.COLOR) : places == 1 ? "a second " + from(Role.Right.TWO_COLORS) : "up to four " + from(Role.Right.GRADIENT), x + 172, ry + 3, Ui.TERTIARY);
		else {
			int cw = font.width("Clear") + 14;
			Controls.button(g, font, texts, x + w - cw, ry - 1, cw, Controls.CONTROL_H, "Clear", Controls.Style.GRAY, 0f, 1f);
			hits.add(x + w - cw, ry - 1, cw, Controls.CONTROL_H, H_CLEAR, 0, null);
		}
		ry += 22;
		for (int i = 0; i < PALETTE.length; i++) {
			int cx = x + 76 + (i % 12) * 20, cy = ry + 7 + (i / 12) * 20;
			Controls.swatch(g, cx, cy, PALETTE[i], 0f, inside(mx, my, cx - 8, cy - 8, 16, 16) ? 2f : 0f, places > 0 ? 1f : 0.35f);
			if (places > 0) hits.add(cx - 9, cy - 9, 18, 18, H_COLOR, i, null);
		}
		ry += 46;
		// motion
		boolean moving = role.may(Role.Right.MOVING);
		texts.add("Motion", x, ry + 4, Ui.LABEL);
		int mw = Controls.segmentedWidth(font, MOTIONS);
		Controls.segmented(g, font, texts, x + 70, ry, mw, MOTIONS, s.motion, s.motion, -1, moving ? 1f : 0.4f);
		if (moving) {
			float seg = (mw - 4) / 4f;
			for (int i = 0; i < 4; i++) hits.add(Math.round(x + 72 + i * seg), ry, Math.round(seg), Controls.CONTROL_H, H_MOTION, i, null);
			int sp = s.speed < 0.8f ? 0 : s.speed > 1.4f ? 2 : 1, sw = Controls.segmentedWidth(font, SPEEDS);
			Controls.segmented(g, font, texts, x + 78 + mw, ry, sw, SPEEDS, sp, sp, -1, 1f);
			float sg = (sw - 4) / 3f;
			for (int i = 0; i < 3; i++) hits.add(Math.round(x + 80 + mw + i * sg), ry, Math.round(sg), Controls.CONTROL_H, H_SPEED, i, null);
		} else texts.add(from(Role.Right.MOVING), x + 78 + mw, ry + 4, Ui.TERTIARY);
		ry += 26;
		// signs before and after
		boolean signs = role.may(Role.Right.SYMBOLS);
		texts.add("Signs", x, ry + 4, Ui.LABEL);
		for (int i = 0; i < SIGNS.length; i++) {
			int sx = x + 70 + i * 18;
			boolean pre = s.prefix.equals(SIGNS[i]) && i > 0, suf = s.suffix.equals(SIGNS[i]) && i > 0;
			if (pre || suf) Glass.round(g, sx - 2, ry - 1, 16, 16, 5, Ui.argb(0x60, pre ? Ui.accent() : Ui.PINK));
			texts.add(i == 0 ? "–" : SIGNS[i], sx + 3, ry + 4, signs ? Ui.LABEL : Ui.TERTIARY);
			if (signs) hits.add(sx - 2, ry - 1, 16, 16, H_SIGN, i, null);
		}
		texts.add(signs ? "click: before  ·  right click: after" : from(Role.Right.SYMBOLS), x + 70, ry + 20, Ui.TERTIARY);
		ry += 38;
		// bold, italic, a text of your own
		boolean bold = role.may(Role.Right.BOLD), text = role.may(Role.Right.TEXT);
		texts.add("Style", x, ry + 4, Ui.LABEL);
		Controls.button(g, font, texts, x + 70, ry, 44, Controls.CONTROL_H, "Bold", s.bold && bold ? Controls.Style.FILLED : Controls.Style.GRAY, 0f, bold ? 1f : 0.4f);
		Controls.button(g, font, texts, x + 118, ry, 44, Controls.CONTROL_H, "Italic", s.italic && bold ? Controls.Style.FILLED : Controls.Style.GRAY, 0f, bold ? 1f : 0.4f);
		if (bold) {
			hits.add(x + 70, ry, 44, Controls.CONTROL_H, H_BOLD, 0, null);
			hits.add(x + 118, ry, 44, Controls.CONTROL_H, H_ITALIC, 0, null);
		} else texts.add(from(Role.Right.BOLD), x + 170, ry + 4, Ui.TERTIARY);
		ry += 26;
		texts.add("Text", x, ry + 4, Ui.LABEL);
		int fw = Math.min(220, w - 70);
		Controls.input(g, x + 70, ry, fw, Controls.CONTROL_H, typing, 0f, 1f);
		fieldX = x + 76;
		caret = Math.max(0, Math.min(s.text.length(), caret));
		if (s.text.isEmpty() && !typing) texts.add(Texts.fit(font, text ? "your name (click to write another)" : from(Role.Right.TEXT), fw - 12), fieldX, ry + 4, Ui.TERTIARY);
		else {
			if (typing && allSelected && !s.text.isEmpty()) Glass.round(g, fieldX - 1, ry + 2, font.width(s.text) + 2, Controls.CONTROL_H - 4, 2, Ui.argb(0x70, Ui.accent()));
			texts.add(s.text, fieldX, ry + 4, Ui.LABEL);
			if (typing && !allSelected && now / 500 % 2 == 0) Glass.rect(g, fieldX + font.width(s.text.substring(0, caret)), ry + 3, fieldX + font.width(s.text.substring(0, caret)) + 1, ry + Controls.CONTROL_H - 3, Ui.LABEL);
		}
		if (text) hits.add(x + 70, ry, fw, Controls.CONTROL_H, H_TEXT, 0, null);
		String count = s.text.codePointCount(0, s.text.length()) + "/" + NameStyle.MAX_TEXT;
		if (text) texts.add(count, x + 76 + fw, ry + 4, Ui.TERTIARY);
		texts.add(typing ? "Ctrl+V pastes  ·  Ctrl+C copies  ·  Ctrl+A selects all  ·  click a sign above to put it in" : "Only SkyGlass users see it. Your real name, rank and account never change.",
				x, ry + 24, Ui.TERTIARY);
	}

	// ------------------------------------------------------------------------------------------------ the users (owner)

	private void users(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		if (pending != null) {
			texts.add("Loading" + ".".repeat((int) (now / 350 % 4)), x, top + 4, Ui.SECONDARY);
			return;
		}
		if (!usersError.isEmpty()) {
			texts.add(usersError, x, top + 4, Ui.argb(0xFF, Ui.ORANGE));
			return;
		}
		texts.add(users.size() + " USERS  ·  click one to give a role", x + 6, top, Ui.SECONDARY);
		int listTop = top + 14, row = 22;
		float max = Math.max(0, users.size() * row + 32 - (bottom - listTop));
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		int first = Math.max(0, (int) (scroll / row)), last = Math.min(users.size(), first + (bottom - listTop) / row + 1);
		for (int i = first; i < last; i++) {
			RolesCloud.Listed u = users.get(i);
			int ry = listTop + i * row - Math.round(scroll);
			if (ry < listTop - 2 || ry + row > bottom + 2) continue;
			boolean hov = menuFor == null && inside(mx, my, x, ry, w, row - 2);
			Glass.round(g, x, ry, w, row - 2, Ui.R_HOVER, hov ? Ui.HOVER : Ui.GROUP);
			texts.add(u.name(), x + 8, ry + 6, Ui.LABEL);
			texts.add(u.role().title + (u.given().isEmpty() ? "" : " (given)"), x + 130, ry + 6, 0xFF000000 | u.role().colorAt(0.5f, now));
			String info = String.format(Locale.ROOT, "%.1f h", u.play() / 3_600_000.0) + "  ·  " + (now - u.first()) / 86_400_000L + " d  ·  seen " + ago(now - u.seen()) + "  ·  " + u.mod();
			texts.add(info, x + w - 10 - font.width(info), ry + 6, Ui.SECONDARY);
			hits.add(x, ry, w, row - 2, H_USER, i, u);
		}
		// 6.12.2026: why someone is missing (the owner asked) - the list is everyone the service has ever seen, nobody is cut off
		int under = listTop + users.size() * row - Math.round(scroll) + 6;
		String[] why = {"Everyone who has signed in is listed. Missing: players who turned \"Show me to other SkyGlass users\" off,",
				"answered \"Keep them off\" in the CurseForge / Modrinth edition, use a version before 3.4, or play without a Minecraft account."};
		for (int i = 0; i < why.length; i++) if (under + i * 11 + 9 <= bottom) texts.add(why[i], x + 6, under + i * 11, Ui.TERTIARY);
	}

	private static String ago(long ms) {
		long m = ms / 60_000;
		return m < 60 ? m + " min ago" : m < 48 * 60 ? m / 60 + " h ago" : m / 1440 + " d ago";
	}

	private void menu(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh) {
		int ih = 16, h = GIVE.length * ih + 8, w = 110;
		int x = Math.min(menuX, wx + ww - w - 6), y = Math.min(menuY, wy + wh - h - 6);
		hits.add(0, 0, width, height, H_DISMISS, 0, null);
		Glass.window(g, x, y, w, h);
		for (int i = 0; i < GIVE.length; i++) {
			int iy = y + 4 + i * ih;
			if (inside(mx, my, x + 4, iy, w - 8, ih)) Glass.round(g, x + 4, iy, w - 8, ih, 5, Ui.argb(0xE0, Ui.accent()));
			if (GIVE[i].equals(menuFor.given())) Symbols.draw(g, Symbols.CHECK, x + 9, iy + 5, Ui.LABEL);
			Role r = Role.of(GIVE[i]);
			texts.add(r == null ? "Earned (automatic)" : r.title, x + 20, iy + 4, Ui.LABEL);
			hits.add(x + 4, iy, w - 8, ih, H_MENU_ITEM, i, null);
		}
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		boolean wasTyping = typing;
		typing = false;
		if (i < 0) return true;
		NameStyle s = RolesCloud.nameStyle();
		int idx = hits.index(i);
		switch (hits.kind(i)) {
			case H_DONE -> onClose();
			case H_RETRY -> RolesCloud.retry();
			case H_TAB -> {
				view = idx;
				scroll = scrollTarget = 0;
				if (view == USERS) load();
			}
			case H_SLOT -> slot = Math.min(idx, s.colors.size());
			case H_COLOR -> {
				if (slot < s.colors.size()) s.colors.set(slot, PALETTE[idx]);
				else {
					s.colors.add(PALETTE[idx]);
					slot = s.colors.size() - 1;
				}
				changed(s);
			}
			case H_CLEAR -> {
				s.colors.clear();
				slot = 0;
				changed(s);
			}
			case H_MOTION -> {
				s.motion = idx;
				changed(s);
			}
			case H_SPEED -> {
				s.speed = idx == 0 ? 0.5f : idx == 2 ? 2f : 1f;
				changed(s);
			}
			case H_BOLD -> {
				s.bold = !s.bold;
				changed(s);
			}
			case H_ITALIC -> {
				s.italic = !s.italic;
				changed(s);
			}
			case H_SIGN -> {
				if (wasTyping && idx > 0) { // the text field has the keys: the sign goes into the text, where the caret stands
					put(s, SIGNS[idx]);
					typing = true;
				} else {
					if (dev.skyglass.util.Mc.button(e) == 1) s.suffix = SIGNS[idx];
					else s.prefix = SIGNS[idx];
					changed(s);
				}
			}
			case H_TEXT -> {
				typing = true;
				allSelected = false;
				// the caret goes where you clicked: before the letter whose middle lies right of the click
				int px = (int) e.x() - fieldX;
				caret = s.text.length();
				int was = dev.skyglass.gui.Letters.begin(); // measured in the letters the field is drawn in
				for (int c = 0, i2 = 0; i2 < s.text.length(); ) {
					int n = i2 + Character.charCount(s.text.codePointAt(i2));
					int w2 = font.width(s.text.substring(0, n));
					if (px < (c + w2) / 2) {
						caret = i2;
						break;
					}
					c = w2;
					i2 = n;
				}
				dev.skyglass.gui.Letters.end(was);
			}
			case H_USER -> {
				menuFor = (RolesCloud.Listed) hits.ref(i);
				menuX = (int) e.x();
				menuY = (int) e.y();
			}
			case H_MENU_ITEM -> {
				pending = RolesCloud.adminRole(menuFor.uuid(), GIVE[idx]);
				menuFor = null;
			}
			case H_DISMISS -> menuFor = null;
			default -> typing = wasTyping && hits.kind(i) == H_NONE;
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (view == USERS && menuFor == null) scrollTarget -= (float) sy * 34f;
		return true;
	}

	/** Puts something into the text at the caret (typed, pasted, a sign from the row above). */
	private void put(NameStyle s, String add) {
		NameStyle.Edit ed = NameStyle.insert(s.text, caret, add, NameStyle.MAX_TEXT, allSelected);
		allSelected = false;
		caret = ed.caret();
		if (ed.text().equals(s.text)) return;
		s.text = ed.text();
		changed(s);
	}

	/** The text field's keys: the caret (arrows, Home, End), Backspace and Delete, and copy, cut, paste, select all. */
	private void fieldKey(KeyEvent e) {
		NameStyle s = RolesCloud.nameStyle();
		int k = e.key();
		caret = Math.max(0, Math.min(s.text.length(), caret));
		if (e.isEscape() || e.isConfirmation()) typing = false;
		else if (e.isSelectAll()) allSelected = !s.text.isEmpty();
		else if (e.isCopy()) minecraft.keyboardHandler.setClipboard(s.text);
		else if (e.isCut()) {
			minecraft.keyboardHandler.setClipboard(s.text);
			set(s, "", 0);
		} else if (e.isPaste()) put(s, minecraft.keyboardHandler.getClipboard());
		else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE || k == com.mojang.blaze3d.platform.InputConstants.KEY_DELETE) {
			if (allSelected || e.hasControlDown()) set(s, "", 0);
			else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE && caret > 0) {
				int from = s.text.offsetByCodePoints(caret, -1);
				set(s, s.text.substring(0, from) + s.text.substring(caret), from);
			} else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_DELETE && caret < s.text.length())
				set(s, s.text.substring(0, caret) + s.text.substring(s.text.offsetByCodePoints(caret, 1)), caret);
		} else if (e.isLeft()) {
			caret = allSelected ? 0 : caret > 0 ? s.text.offsetByCodePoints(caret, -1) : 0;
			allSelected = false;
		} else if (e.isRight()) {
			caret = allSelected ? s.text.length() : caret < s.text.length() ? s.text.offsetByCodePoints(caret, 1) : caret;
			allSelected = false;
		} else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_HOME) {
			caret = 0;
			allSelected = false;
		} else if (k == com.mojang.blaze3d.platform.InputConstants.KEY_END) {
			caret = s.text.length();
			allSelected = false;
		}
	}

	private void set(NameStyle s, String text, int at) {
		allSelected = false;
		caret = at;
		if (text.equals(s.text)) return;
		s.text = text;
		changed(s);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (typing) {
			fieldKey(e);
			return true;
		}
		if (e.isEscape() && menuFor != null) {
			menuFor = null;
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!typing || !e.isAllowedChatCharacter()) return false;
		put(RolesCloud.nameStyle(), e.codepointAsString());
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
