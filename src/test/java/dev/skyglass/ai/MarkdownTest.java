package dev.skyglass.ai;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 14: the Markdown of an answer becomes blocks and styled runs; anything odd stays readable text. */
class MarkdownTest {
	private static String styles(List<Markdown.Span> spans) {
		StringBuilder b = new StringBuilder();
		for (Markdown.Span s : spans) {
			b.append('[');
			if (s.bold()) b.append('b');
			if (s.italic()) b.append('i');
			if (s.code()) b.append('c');
			if (s.link() != null) b.append('l');
			b.append(':').append(s.text()).append(']');
		}
		return b.toString();
	}

	@Test
	void inlineStyles() {
		assertEquals("[:You need ][b:Refined Titanium][: and ][i:time][:.]", styles(Markdown.inline("You need **Refined Titanium** and *time*.")));
		assertEquals("[:Type ][c:/warp forge][: now]", styles(Markdown.inline("Type `/warp forge` now")));
		assertEquals("[b:Step 1:][: go]", styles(Markdown.inline("__Step 1:__ go")));
		assertEquals("[bi:both]", styles(Markdown.inline("***both***")));
		assertEquals("[b:bold ][bi:it]", styles(Markdown.inline("**bold *it***")));
		assertEquals("[i:it ][bi:bold][i: more]", styles(Markdown.inline("*it **bold** more*")));
		assertEquals("[b:with ][bc:code][b: inside]", styles(Markdown.inline("**with `code` inside**")));
	}

	@Test
	void signsThatAreNoStyle() {
		assertEquals("[:5 * 3 * 2 = 30]", styles(Markdown.inline("5 * 3 * 2 = 30")));
		assertEquals("[:DIVAN_DRILL and ENCHANTED_MITHRIL_BLOCK]", styles(Markdown.inline("DIVAN_DRILL and ENCHANTED_MITHRIL_BLOCK")));
		assertEquals("[:a ** b]", styles(Markdown.inline("a ** b")));
		assertEquals("[:open *never closed]", styles(Markdown.inline("open *never closed")));
		assertEquals("[:a * b and ][c:x*y][: stay]", styles(Markdown.inline("a * b and `x*y` stay")));
		assertEquals("[:stars *like this* stay]", styles(Markdown.inline("stars \\*like this\\* stay")));
		assertEquals("[:lonely ` tick]", styles(Markdown.inline("lonely ` tick")));
		assertEquals("[:gone words]", styles(Markdown.inline("~~gone~~ words")));
	}

	@Test
	void links() {
		assertEquals("[:See ][l:the wiki][: for more]", styles(Markdown.inline("See [the wiki](https://hypixelskyblock.minecraft.wiki/w/Forge) for more")));
		assertEquals("https://hypixelskyblock.minecraft.wiki/w/Forge", Markdown.inline("See [the wiki](https://hypixelskyblock.minecraft.wiki/w/Forge)").get(1).link());
		List<Markdown.Span> bare = Markdown.inline("Get it at https://modrinth.com/mod/sodium.");
		assertEquals("[:Get it at ][l:https://modrinth.com/mod/sodium][:.]", styles(bare));
		assertEquals("[:a [x](javascript:alert) b]", styles(Markdown.inline("a [x](javascript:alert) b")), "only http(s) links");
		assertEquals("[bl:bold link]", styles(Markdown.inline("[**bold link**](https://example.com/page)")));
	}

	@Test
	void blocks() {
		List<Markdown.Block> b = Markdown.parse("""
				Short answer first.

				## What you need
				- **Mithril**: 5,000
				- Titanium
				  more about titanium
				    - nested

				1. Go to the forge
				2) Start it
				> a note
				---
				Done.
				""");
		assertEquals(List.of(Markdown.Kind.PARAGRAPH, Markdown.Kind.HEADING, Markdown.Kind.BULLET, Markdown.Kind.BULLET, Markdown.Kind.BULLET, Markdown.Kind.NUMBER,
				Markdown.Kind.NUMBER, Markdown.Kind.QUOTE, Markdown.Kind.RULE, Markdown.Kind.PARAGRAPH), b.stream().map(Markdown.Block::kind).toList());
		assertFalse(b.get(0).gap());
		assertTrue(b.get(1).gap());
		assertEquals(2, b.get(1).level());
		assertEquals("What you need", Markdown.plain(b.get(1).spans()));
		assertEquals("[b:Mithril][:: 5,000]", styles(b.get(2).spans()));
		assertEquals("Titanium more about titanium", Markdown.plain(b.get(3).spans()));
		assertEquals(1, b.get(4).level());
		assertEquals("1.", b.get(5).marker());
		assertTrue(b.get(5).gap());
		assertEquals("2.", b.get(6).marker());
		assertEquals("a note", Markdown.plain(b.get(7).spans()));
	}

	@Test
	void boldLineIsNoBullet() {
		List<Markdown.Block> b = Markdown.parse("**Important:** read this\n* a real bullet");
		assertEquals(Markdown.Kind.PARAGRAPH, b.get(0).kind());
		assertEquals(Markdown.Kind.BULLET, b.get(1).kind());
	}

	@Test
	void codeBlocks() {
		List<Markdown.Block> b = Markdown.parse("Here:\n```route crystal_hollows\n[{\"x\":1,\"y\":2,\"z\":3}]\n```\nafter\n```\n  indented\nplain\n```");
		assertEquals(4, b.size());
		assertEquals(Markdown.Kind.CODE, b.get(1).kind());
		assertEquals("route", b.get(1).lang());
		assertEquals("crystal_hollows", b.get(1).marker());
		assertEquals("[{\"x\":1,\"y\":2,\"z\":3}]", b.get(1).code());
		assertEquals("after", Markdown.plain(b.get(2).spans()));
		assertEquals("", b.get(3).lang());
		assertEquals("  indented\nplain", b.get(3).code());
		// an answer that was cut inside a block still shows the block
		List<Markdown.Block> cut = Markdown.parse("```json\n{\"a\":1}");
		assertEquals(1, cut.size());
		assertEquals("{\"a\":1}", cut.get(0).code());
		// Markdown inside code stays as it is
		assertEquals("**not bold** | no table", Markdown.parse("```\n**not bold** | no table\n```").get(0).code());
	}

	@Test
	void tables() {
		List<Markdown.Block> b = Markdown.parse("""
				| Item | Cost | Where |
				|---|---:|:--|
				| **Mithril** | 5,000 | Dwarven Mines |
				| Titanium | 16 |
				| a \\| b | `x|y` | c | too | many | cells | here |
				text after
				""");
		assertEquals(2, b.size());
		Markdown.Block t = b.get(0);
		assertEquals(Markdown.Kind.TABLE, t.kind());
		assertEquals(4, t.rows().size());
		assertEquals(Markdown.MAX_COLUMNS, t.rows().get(0).size(), "every row as wide as the widest (capped)");
		assertEquals("Item", Markdown.plain(t.rows().get(0).get(0)));
		assertEquals("[b:Mithril]", styles(t.rows().get(1).get(0)));
		assertEquals("", Markdown.plain(t.rows().get(2).get(2)), "missing cells are empty");
		assertEquals("a | b", Markdown.plain(t.rows().get(3).get(0)));
		assertEquals("[c:x|y]", styles(t.rows().get(3).get(1)));
		// a line with a bar but no rule under it is text
		assertEquals(Markdown.Kind.PARAGRAPH, Markdown.parse("a | b\nc | d").get(0).kind());
	}

	@Test
	void plainWords() {
		String plain = Markdown.plain("""
				You need **two** things.

				## Steps
				1. Mine `Mithril`
				- [the wiki](https://example.com/a)

				| Gem | Money |
				|---|---|
				| Ruby | 1.2M |

				```route
				[{"x":1,"y":2,"z":3}]
				```
				""");
		assertEquals("You need two things.\n\nSteps:\n1. Mine Mithril\n- the wiki\n\nGem - Money\nRuby: 1.2M\n\n(route)", plain);
		assertFalse(plain.contains("*"));
		assertEquals("", Markdown.plain(""));
		assertEquals("", Markdown.plain((String) null));
	}

	@Test
	void questionsAreNotMarkdown() {
		List<Markdown.Block> b = Markdown.literal("wie viel *kostet* das\n\n# kein titel");
		assertEquals(2, b.size());
		assertEquals("wie viel *kostet* das", b.get(0).spans().get(0).text());
		assertEquals(Markdown.Kind.PARAGRAPH, b.get(1).kind());
		assertTrue(b.get(1).gap());
	}

	@Test
	void routesStayOutOfTheHistory() {
		String a = "Here is the route.\n\n**Ruby route**\n```route\n[{\"x\":1,\"y\":2,\"z\":3}]\n```\nHave fun.";
		assertEquals("Here is the route.\n\n**Ruby route**\n(a route was attached here)\nHave fun.", Markdown.forHistory(a));
		assertEquals("no route ```js\nx\n```", Markdown.forHistory("no route ```js\nx\n```"));
		assertEquals("", Markdown.forHistory(null));
	}

	@Test
	void neverFails() {
		for (String s : new String[]{"*", "**", "***", "`", "```", "[", "[]()", "[a](", "|", "|-|", "#", "> ", "- ", "1. ", "~~", "\\", "_", "__", "a\n\n\n\nb",
				"**a*", "*a**", "[a](https://x)", "|||\n|-|-|\n|||", "```\n```", "\t- x"}) {
			assertNotNull(Markdown.parse(s), s);
			assertNotNull(Markdown.plain(s), s);
		}
	}
}
