package dev.skyglass.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AI 6: the "TODOS:" block of an answer becomes proposed todos; the words around it stay. */
class AiTodosTest {
	@Test
	void splitsTheLastBlock() {
		AiTodos.Split s = AiTodos.split("""
				Erst Mithril, dann Titanium.

				TODOS:
				- 20 Mithril-Kommissionen machen
				- Commissions in den Dwarven Mines (daily)
				2. Titanium für den Drill sammeln (täglich)
				kein Punkt davor
				""");
		assertEquals("Erst Mithril, dann Titanium.", s.text());
		assertEquals(List.of(new AiTodos.Proposed("20 Mithril-Kommissionen machen", false),
				new AiTodos.Proposed("Commissions in den Dwarven Mines", true),
				new AiTodos.Proposed("Titanium für den Drill sammeln", true)), s.todos());
	}

	@Test
	void noBlockNoTodos() {
		AiTodos.Split s = AiTodos.split("Just an answer.\n- with a list\n- that stays");
		assertEquals("Just an answer.\n- with a list\n- that stays", s.text());
		assertTrue(s.todos().isEmpty());
	}

	@Test
	void capsAndBold() {
		StringBuilder b = new StringBuilder("Plan.\n**TODOS:**\n");
		for (int i = 0; i < 12; i++) b.append("- task ").append(i).append(' ').append("x".repeat(i == 0 ? 120 : 1)).append('\n');
		AiTodos.Split s = AiTodos.split(b.toString());
		assertEquals(AiTodos.MAX, s.todos().size());
		assertTrue(s.todos().getFirst().text().length() <= AiTodos.MAX_TEXT);
		assertEquals("Plan.", s.text());
	}
}
