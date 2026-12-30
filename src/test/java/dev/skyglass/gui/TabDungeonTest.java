package dev.skyglass.gui;

import com.mojang.authlib.GameProfile;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** The tab list in a dungeon: 80 lines of SkyBlock's under "Party", then the bodies of its mobs (invented names and numbers). */
class TabDungeonTest {
	private static Component title(String s, ChatFormatting c) {
		return Component.literal("       " + s).withStyle(c, ChatFormatting.BOLD);
	}

	private static Component line(String key, String value, ChatFormatting c) {
		return Component.literal(key).append(Component.literal(value).withStyle(c));
	}

	private static void column(List<Component> to, Component... lines) {
		for (int i = 0; i < 20; i++) to.add(i < lines.length ? lines[i] : Component.literal(" "));
	}

	private static List<Component> dungeon() {
		List<Component> l = new ArrayList<>();
		Component gap = Component.literal(" ");
		column(l, title("Party (2)", ChatFormatting.AQUA), line("[212] ", "Steve (Healer XXXVIII)", ChatFormatting.LIGHT_PURPLE), line("Ultimate: ", "Ready", ChatFormatting.GREEN), line("Revive Stones: ", "0", ChatFormatting.RED), gap,
				line("[180] ", "Alex (DEAD)", ChatFormatting.RED), line("Ultimate: ", "18s", ChatFormatting.YELLOW), line("Revive Stones: ", "2", ChatFormatting.RED));
		column(l, title("Player Stats", ChatFormatting.DARK_GREEN), line("Downed: ", "NONE", ChatFormatting.GRAY), line("Time: ", "N/A", ChatFormatting.YELLOW), gap, line("Team Deaths: ", "0", ChatFormatting.WHITE),
				line(" Team Damage Dealt: ", "25.4M", ChatFormatting.RED), line(" Team Healing Done: ", "33.0k", ChatFormatting.RED));
		column(l, title("Dungeon Stats", ChatFormatting.DARK_AQUA), line("Dungeon: ", "Catacombs", ChatFormatting.GRAY), line(" Opened Rooms: ", "30", ChatFormatting.DARK_PURPLE), line(" Completed Rooms: ", "28", ChatFormatting.LIGHT_PURPLE),
				line(" Secrets Found: ", "97.8%", ChatFormatting.YELLOW), gap, line("Puzzles: ", "(1)", ChatFormatting.WHITE), line(" Creeper Beams: ", "[✔]", ChatFormatting.GREEN));
		column(l, title("Account Info", ChatFormatting.GOLD), line("Profile: ", "Kiwi", ChatFormatting.GREEN), line(" Bank: ", "2M/0", ChatFormatting.GOLD), gap, line("Skills: ", "Combat 48: 17%", ChatFormatting.GREEN), line(" Speed: ", "400", ChatFormatting.WHITE));
		for (String mob : new String[] {"Giant", "Tentaclees", "[212] Steve", "Crypt Undead", "Terracotta", "Terracotta"}) l.add(Component.literal(mob));
		return l;
	}

	@Test
	void knowsTheDungeonsList() {
		assertTrue(GlassTab.widgets(dungeon()));
		List<Component> lobby = new ArrayList<>();
		for (int i = 0; i < 90; i++) lobby.add(Component.literal("Player" + i));
		assertFalse(GlassTab.widgets(lobby), "a lobby is all players");
		assertFalse(GlassTab.widgets(dungeon().subList(0, 40)));
		assertTrue(GlassTab.member("[212] Steve (Healer XXXVIII)"));
		assertFalse(GlassTab.member("Ultimate: Ready"));
		assertFalse(GlassTab.member(" Creeper Beams: [✔]"));
	}

	@Test
	void showsFourColumnsWithoutMobs() throws Exception {
		GlassConfig cfg = GlassConfig.get();
		String theme = cfg.theme;
		boolean ping = cfg.tabPing;
		int[] pings = {0};
		try {
			cfg.theme = "glassy";
			cfg.tabPing = true;
			List<Component> names = dungeon();
			Easel full = paint(names, pings);
			assertEquals(2, pings[0], "a ping for the two of the party only");
			full.save("tab-dungeon");
			assertEquals(0, full.differs(paint(names.subList(0, 80), pings)), "the mobs change nothing");
		} finally {
			cfg.theme = theme;
			cfg.tabPing = ping;
		}
	}

	@Test
	void shortListsAndKuudraStyleColumns() throws Exception {
		GlassConfig cfg = GlassConfig.get();
		boolean ping = cfg.tabPing;
		String theme = cfg.theme;
		try {
			cfg.tabPing = true;
			cfg.theme = "glassy";
			List<Component> names = new ArrayList<>();
			column(names, title("Party (2)", ChatFormatting.AQUA), Component.literal("[23] Alex"), Component.literal("[42] Steve"));
			column(names, title("Kuudra Stats", ChatFormatting.GOLD), Component.literal("Phase: 2"));
			column(names, title("Team", ChatFormatting.GREEN), Component.literal("Supplies: 3"));
			column(names, title("Account Info", ChatFormatting.WHITE));
			names.add(Component.literal("Tentacle"));
			int[] pings = {0};
			Easel full = paint(names, pings);
			assertEquals(2, pings[0]);
			assertEquals(0, full.differs(paint(names.subList(0, 80), new int[1])));
			full.save("tab-kuudra-sample");
			for (int count : new int[] {0, 1, 3, 21}) {
				List<Component> players = new ArrayList<>();
				for (int i = 0; i < count; i++) players.add(Component.literal("Player" + i));
				pings[0] = 0;
				paint(players, pings);
				assertEquals(count, pings[0]);
			}
		} finally {
			cfg.tabPing = ping;
			cfg.theme = theme;
			Easel.leave();
		}
	}

	private static Easel paint(List<Component> names, int[] pings) throws Exception {
		List<PlayerInfo> infos = new ArrayList<>();
		for (int i = 0; i < names.size(); i++) {
			PlayerInfo p = new PlayerInfo(new GameProfile(new UUID(7, i), "e" + i), false);
			var set = PlayerInfo.class.getDeclaredMethod("setLatency", int.class);
			set.setAccessible(true);
			set.invoke(p, 40);
			infos.add(p);
		}
		Easel e = Easel.of(640, 300);
		e.world();
		boolean hud = Theme.hud;
		Theme.hud = true;
		try {
			GlassTab.renderAt(e, 640, 0, e.font(), null, false, new GlassTab.Access() {
				@Override
				public List<PlayerInfo> skyglass$infos() {
					return infos;
				}

				@Override
				public Component skyglass$name(PlayerInfo info) {
					return names.get(infos.indexOf(info));
				}

				@Override
				public void skyglass$ping(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info) {
					pings[0]++;
				}
			}, null, null, null, null);
		} finally {
			Theme.hud = hud;
		}
		return e;
	}
}
