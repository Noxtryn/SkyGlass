package dev.skyglass.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 10.4: "hol meinen Figstone Splitter aus der Storage" - the sentence, and finding the item by name (typos forgiven). */
class PetFindTest {
	private static PetCommands.Find find(String s) {
		PetCommands.Command c = PetCommands.parse(s);
		return c == null ? null : c.find();
	}

	@Test
	void sentences() {
		PetCommands.Find f = find("lege mir mein figstone splitter aus der storage ins inventar");
		assertNotNull(f);
		assertEquals("figstone splitter", f.item());
		assertEquals("storage", f.from());
		assertTrue(f.fetch());

		f = find("Hol mir 32 Enchanted Diamonds aus den Sacks!");
		assertEquals("enchanted diamonds", f.item());
		assertEquals(32, f.amount());
		assertEquals("sacks", f.from());

		f = find("wo ist mein Aspect of the Dragons?");
		assertEquals("aspect of the dragons", f.item());
		assertEquals("", f.from());
		assertFalse(f.fetch());

		f = find("get my figstone splitter from my backpack");
		assertEquals("figstone splitter", f.item());
		assertEquals("storage", f.from());
	}

	@Test
	void notFindSentences() {
		// warps and menus stay what they were
		assertNull(find("bring mich zum hub"));
		assertEquals("/warp hub", "/" + PetCommands.parse("bring mich zum hub").command());
		assertEquals("ec 2", PetCommands.parse("öffne storage 2").command());
		assertNull(PetCommands.parse("was ist der beste money maker"));
	}

	@Test
	void names() {
		assertEquals("figstone splitter", PetFind.norm("§6Figstone Splitter"));
		assertEquals("gluhwurmchen", PetFind.norm("Glühwürmchen"));
		assertEquals(3, PetFind.match("figstone splitter", "figstone splitter"));
		assertEquals(2, PetFind.match("figstone splitter", "heroic figstone splitter"));
		assertEquals(1, PetFind.match("figstone spliter", "figstone splitter"));
		assertEquals(2, PetFind.match("figston splitter", "heroic figstone splitter")); // a word start counts
		assertEquals(0, PetFind.match("figstone splitter", "aspect of the dragons"));
		assertEquals(0, PetFind.match("splitter figs", "aspect of the void"));
	}
}
