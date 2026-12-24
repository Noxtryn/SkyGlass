package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 4.28: which chat lines are hidden - and which must stay. */
class ChatFilterTest {
	/** The sidebar as it is there: deaths are asked for the island. */
	static void at(String place) {
		BoardReader.setDemo(new BoardReader.Demo("SKYBLOCK", List.of("12/23/26 m1", " ⏣ " + place, "Purse: 1"), List.of(), null), true);
		try {
			Thread.sleep(110); // the board is read at most ten times a second
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	@BeforeEach void hub() {
		at("Village");
	}

	@AfterEach void gone() {
		BoardReader.setDemo(null, true);
	}

	@Test void theTeamsDeathsStay() {
		GlassConfig c = GlassConfig.get();
		c.chatHideDeaths = true;
		assertFalse(ChatFilter.hidden("☠ Steve was killed by Undead Skeleton and became a ghost."), "only a dungeon says so, wherever the board thinks you are");
		assertFalse(ChatFilter.hidden("☠ Steve disconnected and became a ghost."));
		assertFalse(ChatFilter.hidden("☠ Steve reconnected."));
		assertTrue(ChatFilter.hidden("☠ Steve was killed by Ghost."), "a stranger's in the Hub or the mines");
		at("The Catacombs (F7)");
		assertTrue(BoardReader.island() == Island.CATACOMBS, "the board of a dungeon: " + BoardReader.island());
		assertFalse(ChatFilter.hidden("☠ Steve was crushed by a wall."), "in a dungeon everybody is your team");
	}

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
