package dev.skyglass.party;

import com.google.gson.JsonElement;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.party.PartyList.Defs;
import dev.skyglass.party.PartyList.Kind;
import dev.skyglass.party.PartyList.Member;
import dev.skyglass.party.PartyList.Need;
import dev.skyglass.party.PartyList.Party;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * SBO's party finder as a window of SkyGlass ({@code /sg party}, 6.4): the kinds of parties with their numbers at the left, the parties as cards at the right -
 * who leads it, how many are in, what is asked for (green: you have it, red: you do not) - and a click asks for a place. A click on a card shows who is in.
 * {@link PartyBoard} does the talking.
 */
public final class PartyScreen extends Screen {
	private static final int HEAD = 46, SIDE = 118, GAP = 5;
	private static final int H_DONE = 1, H_AGAIN = 2, H_FITS = 3, H_KIND = 4, H_PART = 5, H_CARD = 6, H_JOIN = 7, H_ACCEPT = 8;
	/** Where you left off: the kind ("" = all), its part, only what fits you. */
	private static String kind = "", part = "";
	private static boolean fits;

	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts(), rows = new Texts();
	private final Hits hits = new Hits();
	private float scroll, scrollTarget;
	private String open = "";
	private boolean byYou = true;

	/** The cards as laid out for one list, one width and one choice - made anew only when one of these changes. */
	private static final class Card {
		Party p;
		String label;
		int color, top, h, fit;
		final List<Need> needs = new ArrayList<>();
		final List<int[]> chips = new ArrayList<>();
		final List<String> roles = new ArrayList<>();
		int rolesY, membersY;
		final List<String[]> members = new ArrayList<>();
	}

	private final List<Card> cards = new ArrayList<>();
	private String laidFor = "", places = "";
	private int hidden;
	/** When the list came anew and its cards moved by themselves: a click right after was meant for what stood there before. */
	private long movedAt;
	private final Map<String, Integer> count = new HashMap<>();
	private List<Party> counted;

	public PartyScreen(Screen parent) {
		super(Component.literal("SBO Party Finder"));
		this.parent = parent;
	}

	private static int color(String kind) {
		return switch (kind) {
			case "diana" -> Ui.ORANGE & 0xFFFFFF;
			case "fishing" -> Ui.TEAL;
			case "mining" -> Hues.MINING;
			case "kuudra" -> Ui.RED & 0xFFFFFF;
			case "bestiary" -> Hues.COMBAT;
			case "rift" -> Ui.PURPLE;
			case "safari" -> Ui.GREEN;
			case "slayer" -> Hues.SLAYER;
			default -> Ui.accent() & 0xFFFFFF;
		};
	}

	// ------------------------------------------------------------------------------------------------ laying out

	private void lay(int w) {
		List<Party> all = PartyBoard.parties();
		Defs defs = PartyBoard.defs();
		if (all != counted) {
			counted = all;
			count.clear();
			for (Party p : all) {
				count.merge(p.type(), 1, Integer::sum);
				if (!p.sub().isEmpty()) count.merge(p.type() + "/" + p.sub(), 1, Integer::sum);
			}
		}
		String now = System.identityHashCode(all) + "|" + System.identityHashCode(PartyBoard.mine()) + "|" + kind + "|" + part + "|" + fits + "|" + open + "|" + w + "|" + GlassConfig.get().theme;
		if (now.equals(laidFor) || defs == null) return;
		laidFor = now;
		cards.clear();
		hidden = 0;
		for (Party p : all) {
			if (!kind.isEmpty() && !p.type().equals(kind) || !part.isEmpty() && !p.sub().equals(part)) continue;
			Map<String, JsonElement> mine = PartyList.mine(PartyBoard.mine(), p);
			Card c = new Card();
			c.p = p;
			c.color = color(p.type());
			c.label = kind.isEmpty() || part.isEmpty() && !p.sub().isEmpty() ? defs.label(p) : "";
			c.needs.addAll(PartyList.needs(defs, p, mine));
			c.fit = mine == null ? 0 : c.needs.stream().anyMatch(n -> n.have() < 0) ? -1 : 1;
			if (fits && c.fit < 0) {
				hidden++;
				continue;
			}
			card(c, defs, w);
			cards.add(c);
		}
		int y = 0;
		StringBuilder at = new StringBuilder();
		for (Card c : cards) {
			c.top = y;
			y += c.h + GAP;
			at.append(c.p.id()).append(c.top).append(' ');
		}
		if (!places.contentEquals(at) && !byYou) movedAt = System.currentTimeMillis();
		places = at.toString();
		byYou = false;
	}

	private void card(Card c, Defs defs, int w) {
		int room = w - 12 - (c.p.wantsRoles() ? 8 : 76), x = 0, y = c.p.note().isEmpty() ? 21 : 33;
		for (Need n : c.needs) {
			int cw = Math.min(room, font.width(n.text()) + 10);
			if (x > 0 && x + cw > room) {
				x = 0;
				y += 16;
			}
			c.chips.add(new int[] {x, y, cw});
			x += cw + 4;
		}
		y += c.needs.isEmpty() ? 12 : 17;
		if (c.p.wantsRoles()) {
			Kind k = defs.of(c.p);
			for (String r : c.p.openRoles()) if (!c.roles.contains(r)) c.roles.add(r);
			c.rolesY = y + 1;
			y += 20;
			if (k == null) c.roles.removeIf(r -> !r.matches("[a-z0-9_]{1,32}"));
		}
		if (c.p.id().equals(open)) {
			c.membersY = y + 4;
			Kind k = defs.of(c.p);
			for (Member m : c.p.members()) {
				String role = m.role().isEmpty() || k == null ? "" : k.roles().getOrDefault(m.role(), m.role());
				c.members.add(new String[] {m.name(), role, PartyList.about(defs, c.p, m)});
			}
			y += 8 + 12 * c.members.size();
		}
		c.h = Math.max(38, y + 3);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur && !Theme.classic()) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	private int button(GuiGraphicsExtractor g, Texts t, String s, int x, int y, int w, Controls.Style style, boolean hot, Object key, float alpha) {
		Controls.button(g, font, t, x, y, w, Controls.CONTROL_H, s, style, motion.fade(key, hot, 12f), alpha);
		return x;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		long now = System.currentTimeMillis();
		PartyBoard.look(now);
		int ww = Math.min(600, width - 20), wh = Math.min(372, height - 12), wx = (width - ww) / 2, wy = (height - wh) / 2;
		int lx = wx + SIDE + 22, lw = ww - SIDE - 34, top = wy + HEAD + 8, bottom = wy + wh - 22;
		lay(lw);
		Defs defs = PartyBoard.defs();
		Kind k = defs == null ? null : defs.kinds().get(kind);
		boolean parts = k != null && k.parts().size() > 1;
		int listTop = parts ? top + 21 : top;

		Glass.begin();
		try {
			Glass.window(g, wx, wy, ww, wh);
			int bx = wx + ww - 14;
			for (int i = 0; i < 3; i++) {
				String s = i == 0 ? "Done" : i == 1 ? "Refresh" : "Fits me";
				int bw = font.width(s) + 18, by = wy + 15;
				bx -= bw;
				boolean hot = inside(mx, my, bx, by, bw, Controls.CONTROL_H);
				if (i == 2) {
					Controls.tab(g, bx, by, bw, Controls.CONTROL_H, fits, motion.fade("fits", hot, 12f), Ui.GREEN);
					texts.add(s, bx + 9, by + 4, Controls.tabText(fits, hot ? 1f : 0f));
				} else button(g, texts, s, bx, by, bw, i == 0 ? Controls.Style.TINTED : Controls.Style.GRAY, hot, s, 1f);
				hits.add(bx, by, bw, Controls.CONTROL_H, i == 0 ? H_DONE : i == 1 ? H_AGAIN : H_FITS, 0, null);
				bx -= 6;
			}
			Controls.separator(g, wx + 12, wx + ww - 12, wy + HEAD, 1f);
			if (defs != null) side(g, mx, my, defs, wx + 12, top, bottom);
			if (parts) parts(g, mx, my, k, lx, top, lw);
		} finally {
			Glass.end(g);
		}
		String sub = defs == null || PartyBoard.loadedAt() == 0 ? "Parties of SkyblockOverhaul players" : PartyBoard.parties().size() + (PartyBoard.parties().size() == 1 ? " party" : " parties") + " of SBO players  ·  " + since(now - PartyBoard.loadedAt());
		texts.add(Texts.fit(font, sub, ww - 200), wx + 16, wy + 28, Ui.SECONDARY);
		String note = PartyBoard.note(now), hint = note.isEmpty() ? "Asking shows the leader your name. Parties are made in the SBO mod." : note;
		texts.add(Texts.fit(font, hint, ww - 32), wx + 16, wy + wh - 15, note.isEmpty() ? Ui.TERTIARY : PartyBoard.noteBad() ? 0xFF000000 | Ui.ORANGE : 0xFF000000 | Ui.GREEN);
		if (cards.isEmpty()) empty(defs, lx, listTop, lw, now);
		texts.flush(g, font);
		Glass.textScaled(g, font, "SBO Party Finder", wx + 16, wy + 11, 1.3f, Ui.LABEL);

		int all = cards.isEmpty() ? 0 : cards.getLast().top + cards.getLast().h;
		scrollTarget = Math.clamp(scrollTarget, 0, Math.max(0, all - (bottom - listTop)));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		if (Math.abs(scrollTarget - scroll) < 0.4f) scroll = scrollTarget;
		g.enableScissor(lx - 2, listTop, lx + lw + 6, bottom);
		try {
			Glass.begin();
			try {
				for (Card c : cards) {
					int y = listTop + c.top - Math.round(scroll);
					if (y + c.h > listTop && y < bottom) draw(g, c, mx, my, lx, y, lw, listTop, bottom, now);
				}
				if (all > bottom - listTop) {
					float h = (bottom - listTop) * (bottom - listTop) / (float) all, at = listTop + scroll / all * (bottom - listTop);
					Glass.round(g, lx + lw + 3, Math.round(at), 2, Math.max(8, Math.round(h)), 1, 0x40FFFFFF);
				}
			} finally {
				Glass.end(g);
			}
			rows.flush(g, font);
		} finally {
			g.disableScissor();
		}
	}

	private void side(GuiGraphicsExtractor g, int mx, int my, Defs defs, int x, int y, int bottom) {
		int n = defs.kinds().size() + 1, h = Math.min(21, (bottom - y) / n), i = 0;
		for (String id : ids(defs)) {
			boolean on = id.equals(kind), hot = inside(mx, my, x, y, SIDE, h - 2);
			int rgb = id.isEmpty() ? Ui.accent() & 0xFFFFFF : color(id), many = id.isEmpty() ? PartyBoard.parties().size() : count.getOrDefault(id, 0);
			float hover = motion.fade("k" + id, hot, 12f);
			if (on || hover > 0.01f) Controls.tab(g, x, y, SIDE, h - 2, on, hover, rgb);
			Glass.round(g, x + 8, y + (h - 2) / 2 - 3, 6, 6, 3, Ui.argb(many > 0 || on ? 0xFF : 0x60, rgb));
			String s = String.valueOf(many);
			texts.add(Texts.fit(font, id.isEmpty() ? "All" : defs.kinds().get(id).label(), SIDE - 34 - font.width(s)), x + 20, y + (h - 2) / 2 - 4, on ? Ui.LABEL : many > 0 ? Ui.FIELD : Ui.TERTIARY);
			texts.add(s, x + SIDE - 8 - font.width(s), y + (h - 2) / 2 - 4, on ? Ui.LABEL : many > 0 ? Ui.SECONDARY : Ui.TERTIARY);
			hits.add(x, y, SIDE, h - 2, H_KIND, i++, id);
			y += h;
		}
	}

	private static List<String> ids(Defs defs) {
		List<String> l = new ArrayList<>();
		l.add("");
		l.addAll(defs.kinds().keySet());
		return l;
	}

	/** The parts of a kind (Fishing: Water, Lava ...): those with parties, and the chosen one. */
	private void parts(GuiGraphicsExtractor g, int mx, int my, Kind k, int x, int y, int w) {
		int px = x;
		for (int i = -1; i < k.parts().size(); i++) {
			String id = i < 0 ? "" : k.parts().get(i).id();
			int many = i < 0 ? count.getOrDefault(k.id(), 0) : count.getOrDefault(k.id() + "/" + id, 0);
			if (i >= 0 && many == 0 && !id.equals(part)) continue;
			String s = (i < 0 ? "All" : k.parts().get(i).label()) + " " + many;
			int pw = font.width(s) + 14;
			if (px + pw > x + w) break;
			boolean on = id.equals(part), hot = inside(mx, my, px, y, pw, 15);
			Controls.tab(g, px, y, pw, 15, on, hot ? 1f : 0f, color(k.id()));
			texts.add(s, px + 7, y + 4, Controls.tabText(on, hot ? 1f : 0f));
			hits.add(px, y, pw, 15, H_PART, i, id);
			px += pw + 4;
		}
	}

	private void empty(Defs defs, int x, int y, int w, long now) {
		String a, b = "";
		if (!PartyBoard.error().isEmpty() && PartyBoard.loadedAt() == 0) {
			a = PartyBoard.error();
			b = "It is tried again by itself.";
		} else if (defs == null || PartyBoard.loadedAt() == 0) a = "Loading" + ".".repeat((int) (now / 350 % 4));
		else if (hidden > 0) {
			a = "None of the " + hidden + " fits you right now.";
			b = "Click \"Fits me\" to see them all.";
		} else {
			Kind k = defs.kinds().get(kind);
			a = k == null ? "No parties right now." : "No " + k.label() + " party right now.";
			b = "The list looks for new ones by itself.";
		}
		texts.add(Texts.fit(font, a, w), x + 4, y + 8, Ui.LABEL);
		texts.add(Texts.fit(font, b, w), x + 4, y + 21, Ui.SECONDARY);
	}

	/** A place that can be clicked, as far as it is in sight. */
	private void hit(int x, int y, int w, int h, int top, int bottom, int kind, int index, Object ref) {
		int a = Math.max(y, top), b = Math.min(y + h, bottom);
		if (b > a) hits.add(x, a, w, b - a, kind, index, ref);
	}

	private void draw(GuiGraphicsExtractor g, Card c, int mx, int my, int x, int y, int w, int top, int bottom, long now) {
		boolean seen = my >= top && my < bottom, hot = seen && inside(mx, my, x, y, w, c.h);
		Party p = c.p;
		Controls.group(g, x, y, w, c.h, 1f);
		float hover = motion.fade(p.id(), hot, 12f);
		if (hover > 0.01f) Glass.round(g, x, y, w, c.h, Ui.R_GROUP, Ui.fade(Ui.HOVER, hover));
		int edge = c.fit > 0 ? Ui.GREEN : c.fit < 0 ? 0x7A5148 : c.color;
		Glass.round(g, x + 4, y + 7, 2, c.h - 14, 1, Ui.argb(0xE0, edge));
		hit(x, y, w, c.h, top, bottom, H_CARD, 0, p);

		// who, how many, since when
		int right = p.wantsRoles() ? x + w - 8 : x + w - 76, tx = x + 12;
		String age = PartyList.ago(now - p.since());
		int pips = p.size() * 7 - 2, px = right - pips;
		for (int i = 0; i < p.size(); i++) {
			if (i < p.count()) Glass.round(g, px + i * 7, y + 8, 5, 5, 2, Ui.argb(0xF0, c.color));
			else Glass.round(g, px + i * 7, y + 8, 5, 5, 2, 0x30FFFFFF);
		}
		String many = p.count() + "/" + p.size();
		rows.add(many, px - 5 - font.width(many), y + 7, Ui.FIELD);
		int room = px - 12 - font.width(many) - tx;
		String who = Texts.fit(font, p.leader(), room);
		rows.add(who, tx, y + 7, Ui.LABEL);
		int after = tx + font.width(who) + 7, left = room - font.width(who) - 7;
		String more = (c.label.isEmpty() ? "" : c.label + "  ·  ") + age;
		if (left > 24) rows.add(Texts.fit(font, more, left), after, y + 7, Ui.SECONDARY);
		if (!p.note().isEmpty()) rows.add(Texts.fit(font, p.note(), right - tx), tx, y + 19, Ui.FIELD);

		// what is asked for
		if (c.needs.isEmpty()) rows.add("Everyone can join", tx, y + (p.note().isEmpty() ? 21 : 33), Ui.TERTIARY);
		for (int i = 0; i < c.needs.size(); i++) {
			Need n = c.needs.get(i);
			int[] b = c.chips.get(i);
			int ink = n.have() > 0 ? 0xFF000000 | Ui.GREEN : n.have() < 0 ? 0xFFFF8A80 : Ui.FIELD;
			Glass.round(g, tx + b[0], y + b[1], b[2], 13, 4, n.have() > 0 ? Ui.argb(0x24, Ui.GREEN) : n.have() < 0 ? Ui.argb(0x28, Ui.RED) : 0x14FFFFFF);
			rows.add(Texts.fit(font, n.text(), b[2] - 8), tx + b[0] + 5, y + b[1] + 3, ink);
		}

		// in you go
		int wait = PartyBoard.wait(p, now);
		boolean invited = PartyBoard.invited(p);
		if (invited) {
			int bx = x + w - 66, by = y + (p.wantsRoles() ? c.rolesY - 1 : Math.min(c.h, 46) / 2 - 8);
			button(g, rows, "Accept", bx, by, 58, Controls.Style.FILLED, seen && inside(mx, my, bx, by, 58, Controls.CONTROL_H), "a" + p.id(), 1f);
			hit(bx, by, 58, Controls.CONTROL_H, top, bottom, H_ACCEPT, 0, p);
		} else if (!p.wantsRoles()) {
			int bx = x + w - 66, by = y + Math.min(c.h, 46) / 2 - 8;
			boolean over = seen && inside(mx, my, bx, by, 58, Controls.CONTROL_H);
			button(g, rows, wait > 0 ? wait + " s" : PartyBoard.asked(p, now) ? "Ask again" : "Join", bx, by, 58, wait > 0 || c.fit < 0 ? Controls.Style.GRAY : Controls.Style.TINTED, over && wait == 0, "j" + p.id(), 1f);
			hit(bx, by, 58, Controls.CONTROL_H, top, bottom, H_JOIN, -1, p);
		} else {
			int bx = tx + font.width("Join as") + 8;
			rows.add("Join as", tx, y + c.rolesY + 4, Ui.SECONDARY);
			Kind k = PartyBoard.defs() == null ? null : PartyBoard.defs().of(p);
			for (int i = 0; i < c.roles.size(); i++) {
				String s = wait > 0 ? wait + " s" : k == null ? c.roles.get(i) : k.roles().getOrDefault(c.roles.get(i), c.roles.get(i));
				int bw = font.width(s) + 14;
				if (bx + bw > x + w - 6) break;
				boolean over = seen && inside(mx, my, bx, y + c.rolesY, bw, Controls.CONTROL_H);
				button(g, rows, s, bx, y + c.rolesY, bw, wait > 0 ? Controls.Style.GRAY : Controls.Style.TINTED, over && wait == 0, "r" + i + p.id(), 1f);
				hit(bx, y + c.rolesY, bw, Controls.CONTROL_H, top, bottom, H_JOIN, i, p);
				bx += bw + 5;
				if (wait > 0) break;
			}
		}

		// who is in
		if (c.members.isEmpty()) return;
		Controls.separator(g, tx, x + w - 8, y + c.membersY - 3, 1f);
		for (int i = 0; i < c.members.size(); i++) {
			String[] m = c.members.get(i);
			int ry = y + c.membersY + 2 + i * 12, nx = tx;
			rows.add(m[0], nx, ry, i == 0 ? 0xFF000000 | c.color : Ui.LABEL);
			nx += font.width(m[0]) + 7;
			if (!m[1].isEmpty()) {
				rows.add(m[1], nx, ry, Ui.FIELD);
				nx += font.width(m[1]) + 7;
			}
			if (x + w - 8 - nx > 30) rows.add(Texts.fit(font, m[2], x + w - 8 - nx), nx, ry, Ui.SECONDARY);
		}
	}

	private static String since(long ms) {
		return ms < 2000 ? "just now" : ms < 60_000 ? ms / 1000 + " s ago" : ms / 60_000 + " min ago";
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i < 0 || hits.kind(i) >= H_CARD && System.currentTimeMillis() - movedAt < 350) return true;
		byYou = hits.kind(i) >= H_FITS && hits.kind(i) <= H_CARD;
		switch (hits.kind(i)) {
			case H_DONE -> onClose();
			case H_AGAIN -> PartyBoard.again(System.currentTimeMillis());
			case H_FITS -> {
				fits = !fits;
				scrollTarget = 0;
				if (fits) PartyBoard.fits();
			}
			case H_KIND -> {
				kind = (String) hits.ref(i);
				part = "";
				scroll = scrollTarget = 0;
			}
			case H_PART -> {
				part = (String) hits.ref(i);
				scroll = scrollTarget = 0;
			}
			case H_CARD -> {
				String id = ((Party) hits.ref(i)).id();
				open = open.equals(id) ? "" : id;
			}
			case H_JOIN -> {
				Party p = (Party) hits.ref(i);
				String role = "";
				if (hits.index(i) >= 0) for (Card c : cards) if (c.p == p && hits.index(i) < c.roles.size()) role = c.roles.get(hits.index(i));
				PartyBoard.join(p, role);
			}
			case H_ACCEPT -> PartyBoard.accept((Party) hits.ref(i));
			default -> {
			}
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scrollTarget -= (float) sy * 34f;
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
