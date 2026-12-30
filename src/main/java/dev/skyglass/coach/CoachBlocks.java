package dev.skyglass.coach;

import dev.skyglass.ai.Markdown;
import dev.skyglass.ai.MdLayout;
import dev.skyglass.data.Icons;
import dev.skyglass.events.SbEvents;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * The pieces the coach's pages are made of: a heading, a step, an area's tile, a line of today, an event, a goal, a ladder of gear, a guide.
 * Each one works out once, for its width, where its words go ({@link Block#lay}) and from then on only draws. What a click does it brings
 * along; {@link CoachPages} puts them together.
 */
final class CoachBlocks {
	private CoachBlocks() {
	}

	private static final int DONE = 0xFF000000 | Ui.GREEN, SOON = 0xFF000000 | Ui.ORANGE;

	/** One piece of a page. */
	abstract static class Block {
		/** Its height, and the room above it when something stands there. */
		int h, gap = 4;

		/** Works out where everything goes for this width; returns the height. */
		abstract int lay(Font f, int w);

		abstract void draw(CoachPen p, int x, int y, int w);

		final Block gap(int px) {
			gap = px;
			return this;
		}
	}

	private static int accent() {
		return 0xFF000000 | Glass.lighten(Ui.accent(), 0.25f);
	}

	private static int ink(Area a) {
		return 0xFF000000 | a.color;
	}

	// ------------------------------------------------------------------------------------------------ putting together

	/** Pieces side by side, all as wide as each other. */
	static final class Side extends Block {
		private final Block[] parts;
		private final int space;

		Side(int space, Block... parts) {
			this.space = space;
			this.parts = parts;
		}

		private int width(int w) {
			return (w - space * (parts.length - 1)) / parts.length;
		}

		@Override
		int lay(Font f, int w) {
			int most = 0;
			for (Block b : parts) if (b != null) most = Math.max(most, b.h = b.lay(f, width(w)));
			for (Block b : parts) if (b != null) b.h = most;
			return most;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			int each = width(w);
			for (int i = 0; i < parts.length; i++) if (parts[i] != null) parts[i].draw(p, x + i * (each + space), y, each);
		}
	}

	/** Lines on one field, under each other. */
	static final class Panel extends Block {
		private static final int PAD = 3;
		private final List<Block> rows;

		Panel(List<Block> rows) {
			this.rows = rows;
		}

		@Override
		int lay(Font f, int w) {
			int y = PAD;
			for (int i = 0; i < rows.size(); i++) {
				Block b = rows.get(i);
				if (i > 0) y += b.gap;
				b.h = b.lay(f, w - 2 * PAD);
				y += b.h;
			}
			return y + PAD;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			Controls.group(p.g, x, y, w, h, 1f);
			int at = y + PAD;
			for (int i = 0; i < rows.size(); i++) {
				Block b = rows.get(i);
				if (i > 0) at += b.gap;
				if (at + b.h > p.top && at < p.bottom) b.draw(p, x + PAD, at, w - 2 * PAD);
				at += b.h;
			}
		}
	}

	/** A group's name, quiet and in capitals; at the right a link to more of it. */
	static final class Head extends Block {
		private final String text, trail, link;
		private final Runnable go;
		private int textW, linkW;

		Head(String text, String trail, String link, Runnable go) {
			this.text = text.toUpperCase(Locale.ROOT);
			this.trail = trail;
			this.link = link;
			this.go = go;
			gap = 9;
		}

		Head(String text) {
			this(text, "", "", null);
		}

		@Override
		int lay(Font f, int w) {
			textW = f.width(text);
			linkW = f.width(link);
			return 11;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			p.text(text, x + 2, y + 1, Ui.SECONDARY);
			p.text(trail, x + textW + 9, y + 1, Ui.TERTIARY);
			if (go == null) return;
			int lx = x + w - linkW - 9;
			boolean hot = p.hot(lx - 4, y - 2, linkW + 13, 14);
			p.text(link, lx, y + 1, hot ? Ui.LABEL : accent());
			if (y > p.top - 10 && y < p.bottom) Symbols.draw(p.g, Symbols.CHEVRON_RIGHT, x + w - 5, y + 3, hot ? Ui.LABEL : accent());
			p.hit(lx - 4, y - 2, linkW + 13, 14, go);
		}
	}

	/** Some words over the whole width. */
	static final class Say extends Block {
		private final String text;
		private final int color;
		private List<String> lines = List.of();

		Say(String text, int color) {
			this.text = text;
			this.color = color;
		}

		@Override
		int lay(Font f, int w) {
			lines = Texts.wrap(f, text, w - 4);
			return lines.size() * 10 + 1;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			for (int i = 0; i < lines.size(); i++) p.text(lines.get(i), x + 2, y + 1 + i * 10, color);
		}
	}

	/** Something to know first: a card with a sign, a line that says it and what to do about it. */
	static final class Note extends Block {
		private final int sign, rgb;
		private final String title, text;
		private List<String> lines = List.of();

		Note(int sign, int rgb, String title, String text) {
			this.sign = sign;
			this.rgb = rgb;
			this.title = title;
			this.text = text;
		}

		@Override
		int lay(Font f, int w) {
			lines = Texts.wrap(f, text, w - 34);
			return 22 + lines.size() * 10;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			Controls.group(p.g, x, y, w, h, 1f);
			Glass.round(p.g, x + 4, y + 7, 2, h - 14, 1, Ui.argb(0xE0, rgb));
			p.sign(sign, x + 11, y + 5, 10, 0xFF000000 | rgb);
			p.text(title, x + 26, y + 6, Ui.LABEL);
			for (int i = 0; i < lines.size(); i++) p.text(lines.get(i), x + 26, y + 18 + i * 10, Ui.SECONDARY);
		}
	}

	/** One button in a row of them. */
	record Press(String label, Controls.Style style, Runnable does, String hint) {
	}

	static final class Buttons extends Block {
		private final List<Press> all;

		Buttons(List<Press> all) {
			this.all = all;
		}

		@Override
		int lay(Font f, int w) {
			int rows = 1, x = 0;
			for (Press b : all) {
				int bw = f.width(b.label()) + 12;
				if (x > 0 && x + bw > w) {
					rows++;
					x = 0;
				}
				x += bw + 4;
			}
			return rows * (CoachPen.BUTTON_H + 4) - 4;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			int at = 0;
			for (Press b : all) {
				int bw = p.width(b.label());
				if (at > 0 && at + bw > w) {
					at = 0;
					y += CoachPen.BUTTON_H + 4;
				}
				p.button(b.label(), x + at, y, b.style(), b, b.does(), b.hint());
				at += bw + 4;
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the dashboard

	/** What a step's buttons do; a null one is not there. */
	record Does(Runnable toggle, String go, Runnable goes, Runnable guide, Runnable done, Runnable later) {
	}

	/** Something to do: its area, how long it takes, why, what it gives - and the way there. Folded it is two lines, a click opens it. */
	static final class StepCard extends Block {
		private final CoachPlan.Advice a;
		private final boolean open;
		private final Does d;
		private String title = "", gain = "", note = "";
		private List<String> why = List.of();
		private int gainW;

		StepCard(CoachPlan.Advice a, boolean open, Does d) {
			this.a = a;
			this.open = open;
			this.d = d;
		}

		@Override
		int lay(Font f, int w) {
			title = Texts.fit(f, a.title(), w - 26 - 14 - f.width(a.time().title));
			if (!open) {
				String line = a.note().isEmpty() ? a.why() : a.note() + "  ·  " + a.why();
				why = List.of(Texts.fit(f, line, w - 34));
				return 30;
			}
			why = Texts.wrap(f, a.why(), w - 34);
			int room = w - 26 - 12;
			if (d.goes() != null) room -= f.width(d.go()) + 16;
			if (d.guide() != null) room -= f.width("Guide") + 16;
			if (d.done() != null) room -= CoachPen.BUTTON_H + 4;
			if (d.later() != null) room -= CoachPen.BUTTON_H + 4;
			gain = Texts.fit(f, first(a.gain()), room);
			gainW = gain.isEmpty() ? 0 : f.width(gain) + 10;
			note = a.note().isEmpty() || room - gainW < 30 ? "" : Texts.fit(f, a.note(), room - gainW);
			if (!a.note().isEmpty() && !note.equals(a.note())) { // the reason it stands here matters more than what it gives
				note = Texts.fit(f, a.note(), room);
				gain = "";
				gainW = 0;
			}
			return 19 + why.size() * 10 + 21;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h);
			p.card(x, y, w, h, this, hot && d.toggle() != null);
			p.hit(x, y, w, h, d.toggle());
			Glass.round(p.g, x + 4, y + 7, 2, h - 14, 1, Ui.argb(0xE0, a.area().color));
			p.sign(a.area().sign, x + 11, y + 4, 10, ink(a.area()));
			p.text(title, x + 26, y + 6, Ui.LABEL);
			p.right(a.time().title, x + w - 8, y + 6, Ui.TERTIARY);
			for (int i = 0; i < why.size(); i++) p.text(why.get(i), x + 26, y + 18 + i * 10, Ui.SECONDARY);
			if (!open) return;
			int by = y + h - 19, bx = x + w - 6;
			if (d.later() != null) {
				bx -= CoachPen.BUTTON_H;
				p.icon(Symbols.XMARK, bx, by, d.later(), d.later(), "Not now: out of sight until tomorrow");
				bx -= 4;
			}
			if (d.done() != null) {
				bx -= CoachPen.BUTTON_H;
				p.icon(Symbols.CHECK, bx, by, d.done(), d.done(), "I have done this");
				bx -= 4;
			}
			if (d.guide() != null) {
				bx -= p.width("Guide");
				p.button("Guide", bx, by, Controls.Style.GRAY, d.guide(), d.guide(), "How it is done, step by step");
				bx -= 4;
			}
			if (d.goes() != null) {
				bx -= p.width(d.go());
				p.button(d.go(), bx, by, Controls.Style.TINTED, d.goes(), d.goes(), CoachPages.goHint(a.go()));
			}
			p.text(gain, x + 26, by + 3, a.gain().startsWith("+") ? DONE : Ui.FIELD);
			p.text(note, x + 26 + gainW, by + 3, a.note().startsWith("Needs") ? SOON : accent());
		}
	}

	/** With a capital letter in front. */
	private static String first(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	/** The SkyBlock level, large, and the way to the next stage. */
	static final class LevelCard extends Block {
		private final double level;
		private final Stage stage;
		private final Runnable open;
		private String number = "", what = "";

		LevelCard(double level, Stage stage, Runnable open) {
			this.level = level;
			this.stage = stage;
			this.open = open;
		}

		@Override
		int lay(Font f, int w) {
			boolean known = !Double.isNaN(level);
			number = known ? String.valueOf((int) level) : "?";
			Stage next = stage.next();
			int left = next == null ? 0 : next.from - (int) level;
			what = !known ? "Open the SkyBlock Menu once" : next == null ? "The last stage" : left + (left == 1 ? " level to " : " levels to ") + next.title;
			return 43;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h);
			p.card(x, y, w, h, this, hot);
			p.hit(x, y, w, h, open);
			if (hot) p.hint = "Where SkyBlock XP is left";
			int tx = x + 10 + p.font.width(number) * 2 + 9;
			if (y + 24 > p.top && y < p.bottom) p.texts.add(number, x + 10, y + 9, Ui.LABEL, 2);
			p.text(Double.isNaN(level) ? "SkyBlock Level" : "SkyBlock Level  ·  " + stage.title, tx, y + 8, Ui.LABEL);
			p.text(what, tx, y + 19, Ui.SECONDARY);
			Symbols.draw(p.g, Symbols.CHEVRON_RIGHT, x + w - 11, y + 14, hot ? Ui.LABEL : Ui.TERTIARY);
			double from = stage.from, to = stage.next() == null ? 500 : stage.next().from;
			Glass.meter(p.g, x + 10, y + 34, w - 20, 3, Double.isNaN(level) ? 0 : (float) Math.min(1, (level - from) / (to - from)), Area.LEVEL.color, 1f);
		}
	}

	/** An area on the dashboard: its sign, its number and a bar. */
	static final class Tile extends Block {
		private final Area a;
		private final CoachAreas.Status s;
		private final Runnable open;
		private String value = "", name = "";

		Tile(Area a, CoachAreas.Status s, Runnable open) {
			this.a = a;
			this.s = s;
			this.open = open;
		}

		@Override
		int lay(Font f, int w) {
			value = s.known() ? s.text() : "?";
			int room = w - 20 - 6 - 6;
			if (f.width(a.title) + f.width(value) > room && value.indexOf(' ') > 0 && !value.contains("/")) value = value.substring(value.indexOf(' ') + 1); // the number alone
			name = Texts.fit(f, a.title, room - f.width(value));
			return 21;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h);
			p.card(x, y, w, h, this, hot);
			p.hit(x, y, w, h, open);
			p.sign(a.sign, x + 6, y + 3, 10, ink(a));
			p.text(name, x + 20, y + 4, Ui.LABEL);
			p.right(value, x + w - 6, y + 4, s.known() ? Ui.SECONDARY : Ui.TERTIARY);
			Glass.meter(p.g, x + 6, y + 16, w - 12, 2, (float) s.progress(), a.color, 1f);
		}
	}

	/** One line of today: tick it, or go there. */
	static final class TodayRow extends Block {
		private final CoachToday.Item i;
		private final Runnable tick, go;
		private String title = "", why = "";
		private int titleW;

		TodayRow(CoachToday.Item i, Runnable tick, Runnable go) {
			this.i = i;
			this.tick = tick;
			this.go = go;
			gap = 0;
		}

		@Override
		int lay(Font f, int w) {
			title = Texts.fit(f, i.title(), w - 34);
			titleW = f.width(title);
			int left = w - 34 - titleW - 8;
			why = left < 40 ? "" : Texts.fit(f, i.why(), left);
			return 15;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h), arrow = go != null && p.hot(x + w - 18, y, 18, h);
			p.glow(x, y, w, h, this, hot);
			p.hit(x, y, w - (go == null ? 0 : 18), h, tick != null ? tick : go);
			p.hit(x + w - 18, y, 18, h, go);
			if (hot) p.hint = arrow || tick == null ? CoachPages.goHint(i.go()) : i.done() ? "Not done after all" : "Done for today";
			if (y + h > p.top && y < p.bottom) {
				if (i.own()) p.box(x + 4, y + 3, i.done(), hot && !arrow, Ui.GREEN);
				else if (i.done()) p.box(x + 4, y + 3, true, false, Ui.GREEN);
				else Glass.round(p.g, x + 6, y + 5, 5, 5, 2, ink(i.area()));
				if (go != null) Symbols.draw(p.g, Symbols.CHEVRON_RIGHT, x + w - 9, y + 5, arrow ? Ui.LABEL : Ui.TERTIARY);
			}
			p.text(title, x + 18, y + 4, i.done() ? Ui.TERTIARY : Ui.LABEL);
			p.text(why, x + 18 + titleW + 8, y + 4, Ui.TERTIARY);
		}
	}

	/** "12m", "1h 5m", "2d 4h". */
	static String span(long ms) {
		long m = Math.max(0, ms) / 60_000, h = m / 60, d = h / 24;
		return d > 0 ? d + "d" + (h % 24 > 0 ? " " + h % 24 + "h" : "") : h > 0 ? h + "h" + (m % 60 > 0 ? " " + m % 60 + "m" : "") : m > 0 ? m + "m" : "a moment";
	}

	/** An event: when it begins, or how long it still runs. */
	static final class SoonRow extends Block {
		private final SbEvents.Event e;
		private final SbEvents.Slot s;
		private final Runnable guide;
		private ItemStack icon;
		private String when = "";
		private long minute = -1;

		SoonRow(SbEvents.Event e, SbEvents.Slot s, Runnable guide) {
			this.e = e;
			this.s = s;
			this.guide = guide;
			gap = 0;
		}

		@Override
		int lay(Font f, int w) {
			return 14;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			long now = System.currentTimeMillis();
			boolean hot = p.hot(x, y, w, h), on = s.running(now);
			p.glow(x, y, w, h, this, hot);
			p.hit(x, y, w, h, guide);
			if (hot && guide != null) p.hint = "What it is worth";
			if (now / 10_000 != minute) {
				minute = now / 10_000;
				when = on ? "now, " + span(s.end() - now) + " left" : "in " + span(s.start() - now);
			}
			if (icon == null) icon = new ItemStack(e.icon());
			p.item(icon, x + 4, y + 1, 12, false, false);
			p.text(e.name(), x + 20, y + 3, Ui.FIELD);
			p.right(when, x + w - 5, y + 3, on ? DONE : Ui.SECONDARY);
		}
	}

	/** A line with a sign, a word and what it is right now ("Mayor Paul"). */
	static final class Line extends Block {
		private final int sign, rgb;
		private final String text, value, hint;
		private final Runnable go;
		private String shown = "";

		Line(int sign, int rgb, String text, String value, Runnable go, String hint) {
			this.sign = sign;
			this.rgb = rgb;
			this.text = text;
			this.value = value;
			this.go = go;
			this.hint = hint;
			gap = 0;
		}

		@Override
		int lay(Font f, int w) {
			shown = Texts.fit(f, value, w - 34 - f.width(text));
			return 14;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = go != null && p.hot(x, y, w, h);
			p.glow(x, y, w, h, this, hot);
			p.hit(x, y, w, h, go);
			if (hot) p.hint = hint;
			p.sign(sign, x + 5, y + 2, 10, 0xFF000000 | rgb);
			p.text(text, x + 20, y + 3, Ui.FIELD);
			p.right(shown, x + w - 5, y + 3, Ui.SECONDARY);
		}
	}

	// ------------------------------------------------------------------------------------------------ goals

	/** The picture of an id of the coach's files: an item, or "PET:SCATHA". */
	static ItemStack picture(String id) {
		if (id.startsWith("PET:")) return Icons.pet(id.substring(4).replace('_', ' '), "LEGENDARY");
		return Icons.of(id);
	}

	/** A goal in the list: how far it is, and the star that follows it. */
	static final class GoalCard extends Block {
		private final CoachData.Goal g;
		private final int done;
		private final float progress;
		private final boolean followed;
		private final Runnable open, follow;
		private String title = "", count = "";
		private ItemStack icon;

		GoalCard(CoachData.Goal g, int done, double progress, boolean followed, Runnable open, Runnable follow) {
			this.g = g;
			this.done = done;
			this.progress = (float) progress;
			this.followed = followed;
			this.open = open;
			this.follow = follow;
		}

		@Override
		int lay(Font f, int w) {
			title = Texts.fit(f, g.title(), w - 30 - 24);
			count = progress >= 1 ? "Done" : done + " / " + g.parts().size();
			return 30;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean star = p.hot(x + w - 22, y, 22, h), hot = p.hot(x, y, w, h);
			p.card(x, y, w, h, this, hot);
			p.hit(x, y, w, h, open);
			p.hit(x + w - 22, y, 22, h, follow);
			if (star) p.hint = followed ? "Do not follow it any more" : "Follow it: its next part goes to the front of \"What now?\"";
			if (icon == null) icon = picture(g.icon());
			if (icon == null) p.sign(g.area().sign, x + 9, y + 9, 12, ink(g.area()));
			else p.item(icon, x + 7, y + 7, 16, false, false);
			p.text(title, x + 30, y + 5, Ui.LABEL);
			p.sign(Signs.STAR, x + w - 17, y + 4, 11, followed ? 0xFF000000 | Ui.accent() : star ? 0xB0FFFFFF : 0x38FFFFFF);
			int cw = p.font.width(count);
			p.text(count, x + w - 7 - cw, y + 18, progress >= 1 ? DONE : Ui.SECONDARY);
			Glass.meter(p.g, x + 30, y + 21, w - 30 - 14 - cw, 3, progress, progress >= 1 ? Ui.GREEN : g.area().color, 1f);
		}
	}

	/** The goal itself, at the top of its page: large picture, why it is worth it, how far you are. */
	static final class Hero extends Block {
		private final CoachData.Goal g;
		private final float progress;
		private final String percent;
		private List<String> why = List.of();
		private ItemStack icon;

		Hero(CoachData.Goal g, float progress) {
			this.g = g;
			this.progress = progress;
			this.percent = progress >= 1 ? "Done" : Math.round(progress * 100) + "%";
		}

		@Override
		int lay(Font f, int w) {
			why = Texts.wrap(f, g.why(), w - 58);
			return Math.max(48, 14 + why.size() * 10) + 14;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			Controls.group(p.g, x, y, w, h, 1f);
			if (icon == null) icon = picture(g.icon());
			if (icon == null) p.sign(g.area().sign, x + 14, y + 13, 22, ink(g.area()));
			else p.item(icon, x + 9, y + 8, 32, false, false);
			for (int i = 0; i < why.size(); i++) p.text(why.get(i), x + 50, y + 9 + i * 10, Ui.FIELD);
			int pw = p.font.width(percent);
			p.text(percent, x + w - 8 - pw, y + h - 14, progress >= 1 ? DONE : Ui.LABEL);
			Glass.meter(p.g, x + 9, y + h - 12, w - 25 - pw, 4, progress, progress >= 1 ? Ui.GREEN : g.area().color, 1f);
		}
	}

	/** One part of a goal: met, missing (with how much), or not known. */
	static final class PartRow extends Block {
		private final CoachData.Part part;
		private final Need.State state;
		private final Area area;
		private final boolean own, ticked;
		private final Runnable tick, guide, plan;
		private final String hint;
		private List<String> text = List.of(), how = List.of();
		private String label = "";

		PartRow(CoachData.Part part, Need.State state, Area area, boolean ticked, String hint, Runnable tick, Runnable guide, Runnable plan) {
			this.part = part;
			this.state = state;
			this.area = area;
			this.ticked = ticked;
			this.own = ticked || state.answer() == Need.Answer.UNKNOWN;
			this.hint = hint;
			this.tick = tick;
			this.guide = guide;
			this.plan = plan;
		}

		@Override
		int lay(Font f, int w) {
			label = state.yes() ? "" : state.label();
			text = Texts.wrap(f, part.text(), w - 24 - (label.isEmpty() ? 8 : f.width(label) + 16));
			String more = part.how();
			if (!state.yes() && !hint.isEmpty()) more = more.isEmpty() ? hint : more + (more.endsWith(".") ? " " : ". ") + hint;
			how = state.yes() && !ticked || more.isEmpty() ? List.of() : Texts.wrap(f, more, w - 32);
			boolean buttons = !state.yes() && (guide != null || plan != null), bar = !state.yes() && state.progress() > 0;
			return 7 + text.size() * 10 + (how.isEmpty() ? 0 : 2 + how.size() * 10) + (bar ? 7 : 0) + (buttons ? CoachPen.BUTTON_H + 5 : 0) + 5;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean box = own && p.hot(x, y, 22, 22);
			Controls.group(p.g, x, y, w, h, 1f);
			if (y + 20 > p.top && y < p.bottom) {
				if (own || state.yes()) p.box(x + 8, y + 7, state.yes(), box, Ui.GREEN);
				else Glass.ring(p.g, x + 12.5f, y + 11.5f, 2.6f, 3.8f, 0xFF000000 | area.color);
			}
			if (own) {
				p.hit(x, y, 22, 22, tick);
				if (box) p.hint = ticked ? "Not done after all" : "I have this already";
			}
			int ty = y + 7;
			for (String s : text) {
				p.text(s, x + 24, ty, state.yes() ? Ui.SECONDARY : Ui.LABEL);
				ty += 10;
			}
			if (!label.isEmpty()) p.right(label, x + w - 8, y + 7, Ui.SECONDARY);
			if (!how.isEmpty()) ty += 2;
			for (String s : how) {
				p.text(s, x + 24, ty, Ui.SECONDARY);
				ty += 10;
			}
			if (!state.yes() && state.progress() > 0) {
				Glass.meter(p.g, x + 24, ty + 2, w - 34, 3, (float) state.progress(), area.color, 1f);
				ty += 7;
			}
			if (state.yes()) return;
			int bx = x + 24;
			if (plan != null) bx += p.button("Plan", bx, ty + 3, Controls.Style.TINTED, plan, plan, "What it takes, in the forge planner") + 4;
			if (guide != null) p.button("Guide", bx, ty + 3, Controls.Style.GRAY, guide, guide, "How it is done, step by step");
		}
	}

	// ------------------------------------------------------------------------------------------------ gear

	/** A ladder of gear: every rung as its picture, yours with a tick, the next one framed; a click on one says what it takes. */
	static final class Ladder extends Block {
		private static final int CELL = 23;
		private final CoachData.Line l;
		private final CoachFacts f;
		private final int next, chosen;
		private final Runnable[] pick;
		private final boolean[] own;
		/** What stands on each rung: the piece, or the one of yours that is as good. */
		private final String[] shows, names;
		private final Runnable plan, tick, guide;
		private final String name;
		private ItemStack[] icons;
		private String count = "", title = "", needs = "";
		private List<String> how = List.of();
		private int have;

		/** {@code chosen}: the rung whose words are shown, -1: the next one in one line. */
		Ladder(CoachData.Line l, CoachFacts f, int chosen, String name, Runnable[] pick, Runnable plan, Runnable tick, Runnable guide) {
			this.l = l;
			this.f = f;
			this.name = name;
			this.next = l.set() ? -1 : CoachPlan.next(l, f);
			this.chosen = chosen;
			this.pick = pick;
			this.plan = plan;
			this.tick = tick;
			this.guide = guide;
			int n = l.tiers().size();
			own = new boolean[n];
			shows = new String[n];
			names = new String[n];
			for (int i = 0; i < n; i++) {
				CoachData.Tier t = l.tiers().get(i);
				String mine = CoachPlan.mine(t, f);
				if (own[i] = mine != null) have = i + 1;
				boolean other = mine != null && !mine.equals(t.id()) && !mine.startsWith("PET:");
				shows[i] = other ? mine : t.id();
				names[i] = other ? ForgeData.name(mine) : t.name();
			}
		}

		private int perRow(int w) {
			return Math.max(1, (w - 12) / CELL);
		}

		@Override
		int lay(Font font, int w) {
			int n = own.length, mine = 0;
			for (boolean b : own) if (b) mine++;
			count = l.set() ? mine + " / " + n : have == n ? "Complete" : have + " / " + n;
			int rows = (n + perRow(w) - 1) / perRow(w), top = 18 + rows * CELL;
			int i = chosen;
			if (i < 0) {
				String line = next >= 0 ? "Next: " + l.tiers().get(next).name() + "  ·  " + first(l.tiers().get(next).how()) : l.set() ? "Every one of them helps" : "You own the best there is";
				how = List.of(Texts.fit(font, line, w - 16));
				title = needs = "";
				return top + 14;
			}
			CoachData.Tier t = l.tiers().get(i);
			title = Texts.fit(font, names[i], w - 16);
			needs = t.need() == null || t.need().words().isEmpty() ? "" : "Needs " + t.need().words();
			how = Texts.wrap(font, first(t.how()) + ".", w - 16);
			return top + 12 + (needs.isEmpty() ? 0 : 10) + how.size() * 10 + 3 + CoachPen.BUTTON_H + 5;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			Controls.group(p.g, x, y, w, h, 1f);
			p.text(name, x + 8, y + 5, Ui.LABEL);
			p.right(count, x + w - 8, y + 5, have == own.length ? DONE : Ui.SECONDARY);
			if (icons == null) icons = new ItemStack[own.length];
			int per = perRow(w), rows = (own.length + per - 1) / per;
			for (int i = 0; i < own.length; i++) {
				int cx = x + 7 + i % per * CELL, cy = y + 17 + i / per * CELL;
				if (cy + 20 <= p.top || cy >= p.bottom) continue;
				boolean hot = p.hot(cx, cy, 20, 20);
				if (i == chosen) Glass.round(p.g, cx, cy, 20, 20, 5, Ui.argb(0x50, Ui.accent()));
				else if (hot) Glass.round(p.g, cx, cy, 20, 20, 5, 0x20FFFFFF);
				if (i == next) Glass.outline(p.g, cx, cy, 20, 20, 5, Ui.argb(0xD0, l.area().color));
				if (icons[i] == null) icons[i] = picture(shows[i]);
				if (icons[i] == null) p.sign(l.area().sign, cx + 4, cy + 4, 12, ink(l.area()));
				p.item(icons[i], cx + 2, cy + 2, 16, !own[i] && i != next && i != chosen && !hot, own[i]);
				if (hot) p.hint = names[i];
				p.hit(cx, cy, 20, 20, pick[i]);
			}
			int ty = y + 18 + rows * CELL;
			if (chosen < 0) {
				p.text(how.get(0), x + 8, ty, Ui.SECONDARY);
				return;
			}
			p.text(title, x + 8, ty, Ui.LABEL);
			ty += 11;
			if (!needs.isEmpty()) {
				Need.Answer a = l.tiers().get(chosen).need().test(f).answer();
				p.text(needs, x + 8, ty, a == Need.Answer.YES ? DONE : a == Need.Answer.NO ? SOON : Ui.FIELD);
				ty += 10;
			}
			for (String s : how) {
				p.text(s, x + 8, ty, Ui.SECONDARY);
				ty += 10;
			}
			int bx = x + 8;
			if (plan != null) bx += p.button("Plan", bx, ty + 3, Controls.Style.TINTED, plan, plan, "What it takes, in the forge planner") + 4;
			if (tick != null) bx += p.button(own[chosen] ? "Not mine" : "I have it", bx, ty + 3, Controls.Style.GRAY, tick, tick, "Tick it yourself when SkyGlass has not seen it") + 4;
			if (guide != null) p.button("Guide", bx, ty + 3, Controls.Style.GRAY, guide, guide, "Which one is worth it, and when");
		}
	}

	// ------------------------------------------------------------------------------------------------ numbers

	/** One number of yours: what it is, or what to open once - and a click to type it in. */
	static final class NumberRow extends Block {
		private final CoachScreen screen;
		private final String key, name, value, hint;
		private final boolean known, typed;
		private final Runnable type;
		private String shown = "";

		NumberRow(CoachScreen screen, String key, CoachFacts f, Runnable type) {
			this.screen = screen;
			this.key = key;
			this.type = type;
			name = CoachKeys.name(key);
			value = CoachAreas.value(key, f);
			known = f.knows(key);
			typed = f.typed.contains(key);
			hint = known ? "" : CoachKeys.hint(key);
			gap = 0;
		}

		@Override
		int lay(Font f, int w) {
			shown = Texts.fit(f, hint, w - 16);
			return known ? 16 : 27;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean mine = !known || typed, hot = mine && p.hot(x, y, w, h), typing = key.equals(screen.editing());
			p.glow(x, y, w, h, this, hot);
			if (mine) p.hit(x, y, w, h, type);
			if (hot) p.hint = "Click to type it in";
			p.text(name, x + 8, y + 4, Ui.FIELD);
			if (typing) {
				String s = screen.edited();
				int fw = Math.max(44, p.font.width(s) + 14);
				Controls.input(p.g, x + w - 6 - fw, y + 1, fw, 14, true, 0, 1f);
				p.right(s, x + w - 13, y + 4, Ui.LABEL);
				if (System.currentTimeMillis() / 500 % 2 == 0) Glass.rect(p.g, x + w - 12, y + 4, x + w - 11, y + 12, Ui.argb(0xD0, Ui.accent()));
			} else p.right(typed ? value + " (typed)" : value, x + w - 8, y + 4, known ? Ui.LABEL : Ui.TERTIARY);
			if (!known) p.text(shown, x + 8, y + 15, Ui.TERTIARY);
		}
	}

	/** A source of SkyBlock XP: what you have of it and all there is. */
	static final class SourceRow extends Block {
		private final CoachLevel.Source s;
		private final Runnable guide;
		private String value = "", step = "";

		SourceRow(CoachLevel.Source s, Runnable guide) {
			this.s = s;
			this.guide = guide;
			gap = 3;
		}

		@Override
		int lay(Font f, int w) {
			value = Need.number(Math.floor(s.have())) + " / " + Need.number(s.all());
			int left = w - 24 - f.width(s.name()) - f.width(value) - 22;
			step = left < 30 ? "" : Texts.fit(f, s.step(), left);
			return 26;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h);
			p.card(x, y, w, h, this, hot);
			p.hit(x, y, w, h, guide);
			if (hot) p.hint = "The guide about it";
			p.sign(s.area().sign, x + 8, y + 5, 10, ink(s.area()));
			p.text(s.name(), x + 24, y + 5, Ui.LABEL);
			p.right(value, x + w - 8, y + 5, Ui.FIELD);
			p.text(step, x + 24 + p.font.width(s.name()) + 8, y + 5, Ui.TERTIARY);
			Glass.meter(p.g, x + 24, y + 18, w - 32, 3, (float) (s.have() / s.all()), s.left() <= 0 ? Ui.GREEN : s.area().color, 1f);
		}
	}

	// ------------------------------------------------------------------------------------------------ guides

	/** A guide in a list; {@code about}: a line of it under its name (a search shows where the words are). */
	static final class GuideRow extends Block {
		private final CoachData.Guide g;
		private final String about;
		private final Runnable open;
		private String title = "", line = "";

		GuideRow(CoachData.Guide g, String about, Runnable open) {
			this.g = g;
			this.about = about;
			this.open = open;
			gap = 2;
		}

		@Override
		int lay(Font f, int w) {
			title = Texts.fit(f, g.title(), w - 38);
			line = about.isEmpty() ? "" : Texts.fit(f, about, w - 38);
			return line.isEmpty() ? 18 : 29;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h);
			p.card(x, y, w, h, this, hot);
			p.hit(x, y, w, h, open);
			p.sign(g.area().sign, x + 7, y + 4, 10, ink(g.area()));
			p.text(title, x + 23, y + 5, hot ? Ui.LABEL : 0xFFE4E8EF);
			p.text(line, x + 23, y + 16, Ui.SECONDARY);
			if (y + h > p.top && y < p.bottom) Symbols.draw(p.g, Symbols.CHEVRON_RIGHT, x + w - 10, y + h / 2 - 2, hot ? Ui.LABEL : Ui.TERTIARY);
		}
	}

	/** The text of a guide: Markdown laid out once, headings in the accent, tables and lists as shapes. */
	static final class Doc extends Block {
		private static final Style BOLD = Style.EMPTY.withBold(true);
		private final List<Markdown.Block> blocks;
		private MdLayout.Laid laid;
		private final List<FormattedCharSequence> rows = new ArrayList<>();
		/** The headings: their words and how far down they stand. */
		final List<String> heads = new ArrayList<>();
		final List<Integer> places = new ArrayList<>();

		Doc(String text) {
			blocks = Markdown.parse(text);
		}

		@Override
		int lay(Font f, int w) {
			laid = MdLayout.layout(blocks, w - 6, (text, bold) -> bold ? f.width(Component.literal(text).withStyle(BOLD)) : f.width(text));
			rows.clear();
			heads.clear();
			places.clear();
			for (MdLayout.Line l : laid.lines()) {
				MutableComponent c = Component.empty();
				StringBuilder plain = new StringBuilder();
				for (MdLayout.Seg s : l.segs()) {
					Style st = Style.EMPTY;
					if (s.bold()) st = st.withBold(true);
					if (s.italic()) st = st.withItalic(true);
					if (s.code() && l.role() != MdLayout.Role.CODE) st = st.withColor(Glass.lighten(Ui.accent(), 0.6f) & 0xFFFFFF);
					c.append(Component.literal(s.text()).withStyle(st));
					plain.append(s.text());
				}
				rows.add(c.getVisualOrderText());
				if (l.role() == MdLayout.Role.HEADING) {
					heads.add(plain.toString());
					places.add(l.y());
				}
			}
			return laid.height() + 4;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			int tx = x + 3;
			for (MdLayout.Box b : laid.boxes()) {
				int yy = y + b.y();
				if (yy > p.bottom || yy + b.h() < p.top) continue;
				int bw = b.w() < 0 ? w - 6 - b.x() : b.w();
				switch (b.kind()) {
					case CODE -> Glass.round(p.g, tx - 3, yy, w, b.h(), 6, 0x42000000);
					case INLINE_CODE -> Glass.round(p.g, tx + b.x(), yy, bw, b.h(), 3, 0x26FFFFFF);
					case DOT -> Glass.round(p.g, tx + b.x(), yy, 3, 3, 1, Ui.argb(0xFF, Ui.accent()));
					case QUOTE -> Glass.round(p.g, tx + b.x(), yy, 2, b.h(), 1, Ui.argb(0xC0, Ui.accent()));
					case RULE -> Glass.rect(p.g, tx, yy, tx + w - 6, yy + 1, 0x24FFFFFF);
					case TABLE_HEAD -> Glass.round(p.g, tx + b.x(), yy, bw, b.h(), 4, 0x20FFFFFF);
					case TABLE_LINE -> Glass.rect(p.g, tx + b.x(), yy, tx + b.x() + bw, yy + 1, 0x16FFFFFF);
				}
			}
		}

		/** The words, after the shapes. */
		void words(CoachPen p, int x, int y) {
			List<MdLayout.Line> lines = laid.lines();
			for (int i = 0; i < lines.size(); i++) {
				MdLayout.Line l = lines.get(i);
				int ly = y + l.y();
				if (ly > p.bottom || ly + MdLayout.LINE < p.top) continue;
				int c = switch (l.role()) {
					case HEADING -> 0xFF000000 | Glass.lighten(Ui.accent(), 0.45f);
					case SUBHEADING -> Ui.LABEL;
					case MUTED -> Ui.SECONDARY;
					default -> 0xFFDDE2EA;
				};
				p.g.text(p.font, rows.get(i), x + 3 + l.x(), ly, c, false);
			}
		}
	}

	/** A quiet line that can be clicked: a heading of the page, a source. */
	static final class Link extends Block {
		private final String text, hint;
		private final Runnable go;
		private String shown = "";

		Link(String text, Runnable go, String hint) {
			this.text = text;
			this.go = go;
			this.hint = hint;
			gap = 0;
		}

		@Override
		int lay(Font f, int w) {
			shown = Texts.fit(f, text, w - 8);
			return 13;
		}

		@Override
		void draw(CoachPen p, int x, int y, int w) {
			boolean hot = p.hot(x, y, w, h);
			p.glow(x, y, w, h, this, hot);
			p.hit(x, y, w, h, go);
			if (hot) p.hint = hint;
			p.text(shown, x + 4, y + 3, hot ? Ui.LABEL : Ui.SECONDARY);
		}
	}
}
