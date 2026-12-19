package dev.skyglass.roles;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

class DisplayNameTest {
	private final DisplayName name = new DisplayName("Alex_7", "Sorrow", null);

	@Test void mentionsAndTreeGifts() {
		assertEquals("Bob: @Sorrow, Sorrow!", name.replace("Bob: @aLeX_7, ALEX_7!"));
		assertEquals("TREE GIFT\nYou helped cut Sorrow's tree", name.replace("TREE GIFT\nYou helped cut Alex_7's tree"));
		assertEquals("Alex_77 xAlex_7 _Alex_7 Alex_7_", name.replace("Alex_77 xAlex_7 _Alex_7 Alex_7_"));
	}

	@Test void legacyColors() {
		assertEquals("§aSorrow§b → §dSorrow", name.replace("§aAl§bex_7 → §dAlex_7"));
	}

	@Test void repeatedRendering() {
		assertEquals("Al", new DisplayName("Alex", "Al", null).replace("Alex"));
		var d = new DisplayName("Alex", "Cool Alex", null);
		assertEquals("Cool Alex + Cool Alex", d.replace(d.replace("Alex + Alex")));
	}

	@Test void separateGlyphRuns() {
		var a = Style.EMPTY.withColor(0x123456).withInsertion("original")
				.withClickEvent(new ClickEvent.RunCommand("/msg Alex_7"))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("TREE GIFT")));
		var b = Style.EMPTY.withBold(true);
		var text = FormattedCharSequence.composite(FormattedCharSequence.forward("🎁 Al", a),
				FormattedCharSequence.forward("ex_7, Alex_7!", b));
		var result = name.rewrite(text);
		assertEquals("🎁 Sorrow, Sorrow!", result.getString());
		assertEquals(a, result.getSiblings().get(1).getStyle());
		assertEquals(b, result.getSiblings().get(2).getStyle());
		assertNull(name.rewrite(FormattedCharSequence.forward("Alex_77", b)));
	}
}
