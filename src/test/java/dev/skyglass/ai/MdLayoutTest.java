package dev.skyglass.ai;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 14: where the lines, boxes and links of a formatted answer go. Letters are 6 px here, bold ones 7. */
class MdLayoutTest {
	private static final MdLayout.Measure M = (text, bold) -> text.length() * (bold ? 7 : 6);

	private static MdLayout.Laid lay(String md, int width) {
		return MdLayout.layout(Markdown.parse(md), width, M);
	}

	private static String text(MdLayout.Line l) {
		StringBuilder b = new StringBuilder();
		for (MdLayout.Seg s : l.segs()) b.append(s.text());
		return b.toString();
	}

	private static List<String> texts(MdLayout.Laid laid) {
		List<String> out = new ArrayList<>();
		for (MdLayout.Line l : laid.lines()) out.add(text(l));
		return out;
	}

	@Test
	void wrapsAtSpaces() {
		List<List<MdLayout.Seg>> lines = MdLayout.wrap(Markdown.inline("one two three four five"), 60, M);
		assertEquals(3, lines.size());
		assertEquals("one two", lines.get(0).get(0).text());
		assertEquals("three four", lines.get(1).get(0).text());
		assertEquals("five", lines.get(2).get(0).text());
		for (List<MdLayout.Seg> l : lines) assertTrue(l.getLast().x() + l.getLast().w() <= 60);
	}

	@Test
	void piecesFollowEachOther() {
		List<List<MdLayout.Seg>> lines = MdLayout.wrap(Markdown.inline("You need **Refined Titanium** and `/warp forge` now"), 400, M);
		assertEquals(1, lines.size());
		List<MdLayout.Seg> l = lines.get(0);
		assertEquals(List.of("You need ", "Refined Titanium ", "and ", "/warp forge", " now"), l.stream().map(MdLayout.Seg::text).toList());
		int x = 0;
		for (MdLayout.Seg s : l) { // every piece starts where the one before ends, and is as wide as its own text
			assertEquals(x, s.x());
			assertEquals(M.width(s.text(), s.bold()), s.w());
			x += s.w();
		}
		assertTrue(l.get(1).bold());
		assertTrue(l.get(3).code());
		assertFalse(l.get(3).text().startsWith(" ") || l.get(3).text().endsWith(" "), "no space inside the box behind code");
	}

	@Test
	void longWordsAreCut() {
		List<List<MdLayout.Seg>> lines = MdLayout.wrap(List.of(Markdown.Span.of("aaaaaaaaaaaaaaaaaaaaaaaaa b")), 60, M);
		assertEquals(3, lines.size());
		assertEquals("aaaaaaaaaa", lines.get(0).get(0).text());
		assertEquals("aaaaaaaaaa", lines.get(1).get(0).text());
		assertEquals("aaaaa b", lines.get(2).get(0).text());
		assertTrue(MdLayout.wrap(List.of(), 60, M).isEmpty());
		assertTrue(MdLayout.wrap(List.of(Markdown.Span.of("   ")), 60, M).isEmpty());
	}

	@Test
	void paragraphsHeadingsAndLists() {
		MdLayout.Laid laid = lay("First line.\n\n## Title\n- one\n- two\n1. step", 300);
		assertEquals(List.of("First line.", "Title", "one", "two", "1.", "step"), texts(laid));
		MdLayout.Line title = laid.lines().get(1);
		assertEquals(MdLayout.Role.HEADING, title.role());
		assertTrue(title.segs().get(0).bold());
		assertEquals(MdLayout.LINE + 7, title.y(), "room above a heading");
		MdLayout.Line one = laid.lines().get(2), two = laid.lines().get(3);
		assertEquals(9, one.x());
		assertEquals(MdLayout.LINE, two.y() - one.y());
		assertEquals(2, laid.boxes().stream().filter(b -> b.kind() == MdLayout.BoxKind.DOT).count());
		MdLayout.Line marker = laid.lines().get(4), step = laid.lines().get(5);
		assertEquals(marker.y(), step.y(), "the number stands in front of its step");
		assertTrue(step.x() > marker.x());
		assertEquals(step.y() + MdLayout.LINE, laid.height());
		assertTrue(laid.width() >= 11 * 6 && laid.width() <= 300);
	}

	@Test
	void nothingIsWiderThanAllowed() {
		String md = "A long paragraph with **bold words** and `code` that has to wrap several times over the narrow width it gets here.\n\n"
				+ "| Item | What it costs right now | Where you find it |\n|---|---|---|\n| Titanium Drill DR-X655 | 12,345,678 coins | Dwarven Mines forge, Gwendolyn |\n\n"
				+ "- a bullet with enough words to wrap around at least once in this little box\n\n```\nsome code that is far too long to fit on one single line of this box\n```";
		for (int width : new int[]{120, 200, 360}) {
			MdLayout.Laid laid = lay(md, width);
			assertTrue(laid.width() <= width, "width " + laid.width() + " > " + width);
			for (MdLayout.Line l : laid.lines()) assertTrue(l.x() + l.width() <= width, text(l) + " at " + width);
			for (MdLayout.Box b : laid.boxes()) assertTrue(b.w() < 0 || b.x() + b.w() <= width + 3, b + " at " + width);
			int last = -1;
			for (MdLayout.Line l : laid.lines()) assertTrue(l.y() + MdLayout.LINE <= laid.height());
			assertTrue(laid.height() > last);
		}
	}

	@Test
	void tables() {
		MdLayout.Laid laid = lay("| Gem | Money |\n|---|---|\n| Ruby | 1.2M |\n| Jade | 900k |", 300);
		assertEquals(List.of("Gem", "Money", "Ruby", "1.2M", "Jade", "900k"), texts(laid));
		assertTrue(laid.lines().get(0).segs().get(0).bold(), "the head is bold");
		assertFalse(laid.lines().get(2).segs().get(0).bold());
		// columns line up
		assertEquals(laid.lines().get(0).x(), laid.lines().get(2).x());
		assertEquals(laid.lines().get(1).x(), laid.lines().get(3).x());
		assertEquals(laid.lines().get(1).x(), laid.lines().get(5).x());
		assertTrue(laid.lines().get(1).x() > laid.lines().get(0).x());
		assertEquals(laid.lines().get(2).y(), laid.lines().get(3).y());
		assertTrue(laid.lines().get(4).y() > laid.lines().get(2).y());
		assertEquals(1, laid.boxes().stream().filter(b -> b.kind() == MdLayout.BoxKind.TABLE_HEAD).count());
		assertEquals(2, laid.boxes().stream().filter(b -> b.kind() == MdLayout.BoxKind.TABLE_LINE).count());
		// a table that is too wide wraps inside its cells
		MdLayout.Laid tight = lay("| Item | Note |\n|---|---|\n| Drill | a very long note that cannot fit in one line of this narrow table |", 160);
		assertTrue(tight.width() <= 160);
		assertTrue(tight.lines().size() > 4);
	}

	@Test
	void codeBlocks() {
		MdLayout.Laid laid = lay("Before\n```route crystal_hollows\n[{\"x\":513,\"y\":106,\"z\":524},{\"x\":520,\"y\":110,\"z\":530},{\"x\":530,\"y\":112,\"z\":540},{\"x\":540,\"y\":115,\"z\":550},{\"x\":550,\"y\":118,\"z\":560}]\n```\nAfter", 220);
		assertEquals(1, laid.codes().size());
		MdLayout.Code c = laid.codes().get(0);
		assertEquals("route", c.lang());
		assertEquals("crystal_hollows", c.info());
		assertTrue(c.code().startsWith("[{\"x\":513"));
		long shown = laid.lines().stream().filter(l -> l.role() == MdLayout.Role.CODE).count();
		assertEquals(MdLayout.MAX_ROUTE_LINES, shown, "a route shows its first lines only");
		assertTrue(texts(laid).contains("…"));
		MdLayout.Line first = laid.lines().stream().filter(l -> l.role() == MdLayout.Role.CODE).findFirst().orElseThrow();
		assertEquals(c.y() + MdLayout.CODE_HEAD, first.y(), "room for the head with its buttons");
		MdLayout.Line after = laid.lines().getLast();
		assertEquals("After", text(after));
		assertTrue(after.y() >= c.y() + c.h());
		assertTrue(laid.width() >= 200, "wide enough for the buttons in the head");
		assertEquals(0, laid.boxes().stream().filter(b -> b.kind() == MdLayout.BoxKind.INLINE_CODE).count(), "no boxes behind the lines of a code block");
		// short code is shown whole, with its indentation
		MdLayout.Laid small = lay("```\na\n  b\n```", 300);
		assertEquals(List.of("a", "  b"), texts(small));
	}

	@Test
	void linksAndCodeBoxes() {
		MdLayout.Laid laid = lay("Read [the wiki](https://example.com/wiki) and type `/hub`.", 400);
		assertEquals(1, laid.links().size());
		MdLayout.Link link = laid.links().get(0);
		assertEquals("https://example.com/wiki", link.url());
		assertEquals(5 * 6, link.x());
		assertEquals(8 * 6, link.w());
		MdLayout.Box box = laid.boxes().stream().filter(b -> b.kind() == MdLayout.BoxKind.INLINE_CODE).findFirst().orElseThrow();
		assertEquals(4 * 6 + 4, box.w());
	}

	@Test
	void emptyAndOdd() {
		assertEquals(0, lay("", 200).height());
		assertEquals(0, MdLayout.layout(List.of(), 200, M).lines().size());
		assertNotNull(lay("|||\n|-|-|\n|||", 200));
		assertNotNull(lay("```\n```", 200));
		assertNotNull(lay("---", 10));
		assertTrue(lay("x", 5).width() > 0, "a silly width still lays out");
	}
}
