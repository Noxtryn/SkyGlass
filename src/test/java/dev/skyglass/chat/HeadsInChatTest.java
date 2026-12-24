package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 23.12.2026: Chat Heads puts a player's head into the line, right in front of the name. That is a picture, and Minecraft reads a picture out as
 * a text of its own ("[Alex head]"): no step knew such a line any more - the rank stayed, other players' deaths and ads were shown, the tabs
 * missed it, and a dug out mob that is a player to the game (Minos Inquisitor, Minos Champion, Stranded Nymph) kept Hypixel's line. The lines
 * are built like the ones in the owner's logs, the names are made up.
 */
class HeadsInChatTest {
	private static final Object HEAD = new Object();

	/** A line out of pieces; HEAD is the picture of the player named next. */
	private static Component line(Object... pieces) {
		MutableComponent out = Component.empty();
		for (Object p : pieces) {
			if (p == HEAD) out.append(Component.object(new PlayerSprite(ResolvableProfile.createUnresolved("Alex"), true)));
			else out.append(Component.literal((String) p).withStyle(Style.EMPTY.withColor(0x55FFFF)));
		}
		return out;
	}

	/** How many heads are in a line - as pictures, the way Chat Heads finds them again. */
	private static int heads(Component c) {
		int n = c.getContents() instanceof ObjectContents ? 1 : 0;
		for (Component s : c.getSiblings()) n += heads(s);
		return n;
	}

	/** The game's chat as the pipeline sees it, the newest line first. */
	private static final class Chat implements ChatPipeline.Access {
		final List<GuiMessage> all = new ArrayList<>();

		@Override
		public void skyglass$add(Component c, MessageSignature sig, GuiMessageSource src, GuiMessageTag tag) {
			all.add(0, new GuiMessage(0, c, sig, src, tag));
		}

		@Override
		public List<GuiMessage> skyglass$all() {
			return all;
		}

		@Override
		public void skyglass$gone(GuiMessage msg) {
		}

		void comes(Component c) {
			if (ChatPipeline.onAdd(this, c, null, null, null)) return;
			skyglass$add(c, null, null, null);
			ChatPipeline.afterAdd(this, c);
		}

		Component newest() {
			return all.get(0).content();
		}
	}

	private final Chat chat = new Chat();

	@AfterEach
	void gone() {
		dev.skyglass.board.BoardReader.setDemo(null, true);
	}

	@BeforeEach
	void settings() {
		ChatFilterTest.at("Village"); // rules and deaths ask for the island
		ChatPipeline.reset();
		ChatRules.set(List.of()); // other tests leave theirs behind
		GlassConfig c = GlassConfig.get();
		c.chatCompact = c.chatCleanNames = c.chatHideDeaths = c.chatHideAds = c.chatShortCoins = c.chatCoords = c.diana = c.dianaChat = true;
		c.chatModeIcons = false; // the sign comes from the tab list: no game here
	}

	@Test
	void theRankGoesAndTheHeadStays() {
		chat.comes(line("Party > ", "[MVP+] ", HEAD, "Alex", ": hi"));
		assertEquals("Party > Alex: hi", ChatPipeline.plain(chat.newest()));
		assertEquals("Party > [Alex head]Alex: hi", chat.newest().getString(), "the head is still in it, once");
		chat.comes(line("[312] ", "⚔ ", "[VIP] ", HEAD, "Alex", ": hello"));
		assertEquals("312 ⚔ Alex: hello", ChatPipeline.plain(chat.newest()));
		assertEquals(1, heads(chat.newest()));
		chat.comes(line("From ", "[MVP++] ", HEAD, "Alex", ": are you there?"));
		assertEquals("From Alex: are you there?", ChatPipeline.plain(chat.newest()));
	}

	@Test
	void whatIsHiddenIsHiddenWithAHeadToo() {
		chat.comes(line(" ☠ ", HEAD, "Alex", " was slain by Zombie."));
		assertEquals(0, chat.all.size(), "someone else's death");
		chat.comes(line("[12] ", HEAD, "Alex", ": selling hyperion, visit me"));
		assertEquals(0, chat.all.size(), "an ad");
		chat.comes(line(" ☠ ", "You", " were slain by Zombie."));
		assertEquals(1, chat.all.size(), "your own stays");
	}

	@Test
	void aDugOutMobThatIsAPlayerToTheGame() {
		for (String mob : List.of("Stranded Nymph", "Minos Champion", "Minos Inquisitor")) {
			chat.comes(line("Oi! ", "You dug out a ", HEAD, mob, "!"));
			assertEquals("◆ Diana  Spawned " + mob, ChatPipeline.plain(chat.newest()));
		}
	}

	@Test
	void everyLineStandsInItsTab() {
		assertEquals(ChatChannel.PUBLIC, GlassChat.channelOf(line("[312] ", "[MVP+] ", HEAD, "Alex", ": hi")));
		assertEquals(ChatChannel.PARTY, GlassChat.channelOf(line(HEAD, "Party > ", "Alex", ": hi")), "the head in front of the whole line");
		// the way Hypixel writes them: the colours as old codes inside the text
		assertEquals(ChatChannel.GUILD, GlassChat.channelOf(Component.literal("§2Guild > §b[MVP§8+§b] Alex §2[Tag]§f: hi")));
		assertEquals(ChatChannel.PARTY, GlassChat.channelOf(Component.literal("§9Party §8> §b§0§bAlex§f: hi")));
		assertEquals(ChatChannel.COOP, GlassChat.channelOf(Component.literal("§bCo-op > §b§0§bAlex§f: hi")));
		assertEquals(ChatChannel.PUBLIC, GlassChat.channelOf(Component.literal("§8[§b312§8] §b[MVP§8+§b] Alex§f: hi")));
		assertNull(GlassChat.channelOf(Component.literal("§7Reward: §a5 Bits")), "no player's line");
	}

	@Test
	void longCoinsBehindAHead() {
		chat.comes(line("Party > ", HEAD, "Alex", ": I have ", "1,234,567", " coins left"));
		assertEquals("Party > Alex: I have 1.23M coins left", ChatPipeline.plain(chat.newest()));
		assertEquals(1, heads(chat.newest()));
	}

	@Test
	void theCounterKnowsALineWithColourCodesAgain() {
		chat.comes(Component.literal("§aYour §ckey §ais ready!"));
		chat.comes(Component.literal("§aYour §ckey §ais ready!"));
		chat.comes(Component.literal("§aYour §ckey §ais ready!"));
		assertEquals(1, chat.all.size());
		assertEquals("Your key is ready! (3)", ChatPipeline.plain(chat.newest()));
	}

	@Test
	void theWayToAPlaceOutOfALineWithAHead() {
		chat.comes(line("Party > ", HEAD, "Alex", ": x: -12, y: 70, z: 145"));
		assertTrue(ChatPipeline.plain(chat.newest()).endsWith("z: 145 [Go]"), ChatPipeline.plain(chat.newest()));
		assertEquals(1, heads(chat.newest()));
	}

	@Test
	void theHeadStaysInALineOfAMessage() {
		chat.comes(line("[VIP] ", HEAD, "Alex", " has invited you to join their party!\nYou have 60 seconds to accept."));
		assertEquals(2, chat.all.size());
		assertEquals("[VIP] [Alex head]Alex has invited you to join their party!", chat.all.get(1).content().getString());
	}

	@Test
	void theHeadStaysInALineOfARule() {
		ChatRules.set(List.of(new ChatRules.Rule("pesky", ChatRules.Action.GRAY, "")));
		try {
			chat.comes(line("Party > ", HEAD, "Alex", ": a pesky line"));
		} finally {
			ChatRules.set(List.of());
		}
		assertEquals("Party > [Alex head]Alex: a pesky line", chat.newest().getString());
		assertEquals(0x555555, chat.newest().getSiblings().get(0).getStyle().getColor().getValue(), "gray");
	}
}
