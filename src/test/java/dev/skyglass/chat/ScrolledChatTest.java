package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 23.12.2026: a repeated line goes and comes back with its counter - whoever has scrolled up to read keeps the rows in front of them. */
class ScrolledChatTest {
	/** Minecraft's chat as far as it matters here: rows newest first, a long message takes two, and a scrolled up chat moves along with new rows. */
	private static final class Chat implements ChatPipeline.Access {
		final List<GuiMessage> all = new ArrayList<>();
		final List<GuiMessage.Line> rows = new ArrayList<>();
		int scroll;

		@Override
		public void skyglass$add(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag) {
			GuiMessage m = new GuiMessage(0, c, sig, src, tag);
			int n = c.getString().length() > 30 ? 2 : 1;
			for (int i = 0; i < n; i++) {
				if (scroll > 0) scroll++;
				rows.add(0, new GuiMessage.Line(m, FormattedCharSequence.EMPTY, i == n - 1));
			}
			all.add(0, m);
		}

		@Override
		public List<GuiMessage> skyglass$all() {
			return all;
		}

		@Override
		public void skyglass$gone(GuiMessage msg) {
			int to = ChatPipeline.takeRows(rows, msg, scroll);
			assertTrue(to >= 0, "its rows were there");
			scroll = to;
		}

		void comes(String text) {
			Component c = Component.literal(text);
			if (ChatPipeline.onAdd(this, c, null, null, null)) return;
			skyglass$add(c, null, null, null);
			ChatPipeline.afterAdd(this, c);
		}

		/** The rows are those of the messages, in their order, two for a long one. */
		void whole() {
			List<GuiMessage> want = new ArrayList<>(), have = new ArrayList<>();
			for (GuiMessage m : all) for (int i = m.content().getString().length() > 30 ? 2 : 1; i > 0; i--) want.add(m);
			for (GuiMessage.Line l : rows) have.add(l.parent());
			assertEquals(want.size(), have.size());
			for (int i = 0; i < want.size(); i++) assertSame(want.get(i), have.get(i), "row " + i);
		}
	}

	private static final String AGAIN = "A long line that needs two rows, and that comes again.";
	private final Chat chat = new Chat();

	@BeforeEach
	void lines() {
		ChatFilterTest.at("Village"); // rules and deaths ask for the island
		ChatPipeline.reset();
		ChatRules.set(List.of());
		GlassConfig.get().chatCompact = true;
		for (int i = 0; i < 12; i++) chat.comes("Line number " + i + (i % 3 == 0 ? " which is so long that it takes two rows" : ""));
		chat.comes(AGAIN);
		for (int i = 12; i < 18; i++) chat.comes("Line number " + i);
		chat.whole();
	}

	@AfterEach
	void gone() {
		dev.skyglass.board.BoardReader.setDemo(null, true);
		ChatPipeline.reset();
	}

	private int at(String start) {
		for (int i = 0; i < chat.rows.size(); i++) if (chat.rows.get(i).parent().content().getString().startsWith(start)) return i;
		throw new AssertionError(start);
	}

	/** The line comes a second time while the chat is scrolled to {@code scroll}; the row that is the lowest one shown afterwards. */
	private GuiMessage.Line again(int scroll) {
		chat.scroll = scroll;
		int messages = chat.all.size();
		chat.comes(AGAIN);
		assertEquals(AGAIN + " (2)", chat.all.get(0).content().getString());
		assertEquals(messages, chat.all.size(), "it took the place of the first one");
		chat.whole();
		return chat.rows.get(chat.scroll);
	}

	@Test void theFirstOneWasBelowWhatIsRead() {
		int read = at("Line number 9") + 1; // the second row of a long line
		GuiMessage.Line row = chat.rows.get(read);
		assertSame(row, again(read));
	}

	@Test void theFirstOneWasAboveWhatIsRead() {
		int read = at("Line number 15");
		GuiMessage.Line row = chat.rows.get(read);
		assertSame(row, again(read));
	}

	@Test void theFirstOneWasTheLowestRowShown() {
		int read = at(AGAIN);
		GuiMessage.Line above = chat.rows.get(read + 2);
		assertSame(above, again(read), "the next older line takes its place");
	}

	@Test void theNewestLinesStayTheNewest() {
		again(0);
		assertEquals(0, chat.scroll);
	}

	@Test void aMessageWithoutRows() {
		GuiMessage other = new GuiMessage(0, Component.literal("in another tab"), null, null, null);
		int rows = chat.rows.size();
		assertEquals(-1, ChatPipeline.takeRows(chat.rows, other, 5));
		assertEquals(rows, chat.rows.size());
	}
}
