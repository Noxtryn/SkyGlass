package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChatSuggestTest {
	@Test
	void guildNames() {
		assertEquals(List.of("Steve", "Alex_2", "Notch"), ChatSuggest.guildNames("[MVP+] Steve ●  [VIP] Alex_2 ●  Notch ●"));
		assertEquals(List.of(), ChatSuggest.guildNames("-- Guild Master --"));
	}
}
