package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import org.junit.jupiter.api.Test;

/** 4.28: which chat lines are hidden - and which must stay. */
class ChatFilterTest {
	@Test void spamGoesAndPlayersStay() {
		GlassConfig c = GlassConfig.get();
		c.chatHideLobby = true;
		c.chatHideAds = true;
		c.chatHideDeaths = true;
		c.chatHideFriendGuild = true;
		assertTrue(ChatFilter.hidden("[MVP+] Steve joined the lobby!"));
		assertTrue(ChatFilter.hidden(">>> [MVP++] Alex slid into the lobby! <<<"));
		assertTrue(ChatFilter.hidden("[312] [MVP+] Steve: selling hyperion, visit me"));
		assertFalse(ChatFilter.hidden("[312] [MVP+] Steve: where do i buy a drill?"), "asking how is no ad");
		assertFalse(ChatFilter.hidden("[NPC] Farm Merchant: You can buy and sell items here."));
		assertFalse(ChatFilter.hidden("Party > [MVP+] Steve: selling this one to you"), "party lines never count as ads");
		assertTrue(ChatFilter.hidden("☠ Steve was killed by a Zombie."));
		assertFalse(ChatFilter.hidden("☠ You were killed by a Zombie."), "your own death stays");
		assertTrue(ChatFilter.hidden("Friend > Steve joined."));
		assertFalse(ChatFilter.hidden("RARE DROP! (Enchanted Book) (+212% Magic Find)"));
		assertFalse(ChatFilter.hidden(""));
		c.chatHideLobby = false;
		assertFalse(ChatFilter.hidden("[MVP+] Steve joined the lobby!"), "each kind has its own switch");
	}
}
