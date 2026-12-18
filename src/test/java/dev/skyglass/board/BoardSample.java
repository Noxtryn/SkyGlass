package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A scoreboard as one sees it on the Garden, for the pictures of the themes (look/LookTest). The numbers are made up. */
public final class BoardSample {
	private BoardSample() {
	}

	private static BoardLayout.Row row(BoardLayout.Kind kind, String a, String b) {
		return new BoardLayout.Row(kind, a, a, b, 0xFFFFFF, 0f, Double.NaN, "");
	}

	/** The boards that are painted beside each other: what a player sees on the islands (board/BoardDemo, a minute in). */
	public static final String[] SCENES = {"hub", "slayer", "mines", "hollows", "mineshaft", "garden", "foraging", "fishing", "end", "crimson", "rift", "island"};

	/** The board of a scene, ready to be painted frame by frame. */
	public static Runnable scene(GuiGraphicsExtractor g, Font font, GlassConfig cfg, String kind) throws Exception {
		BoardDemo.set(kind);
		var t0 = BoardDemo.class.getDeclaredField("t0");
		t0.setAccessible(true);
		for (int i = 0; i <= 60; i += 20) { // the numbers of a minute, so that there are rates
			t0.setLong(null, Rates.now() - 1000L * i);
			BoardReader.state();
			BoardReader.tab();
			Thread.sleep(110);
		}
		List<BoardLayout.Row> rows = BoardLayout.build(BoardReader.state(), BoardReader.tab(), Mayor.get(false), cfg);
		BoardOverlay.reset();
		return () -> BoardOverlay.paint(g, font, cfg, rows);
	}

	public static void off() {
		BoardDemo.set("off");
		BoardOverlay.reset();
	}

	public static void paint(GuiGraphicsExtractor g, Font font, GlassConfig cfg, boolean anew) {
		List<BoardLayout.Row> rows = new ArrayList<>();
		rows.add(row(BoardLayout.Kind.HEAD, "SKYBLOCK", "m12a"));
		rows.add(row(BoardLayout.Kind.DATE, "Early Autumn 6th", "6:30am"));
		rows.add(row(BoardLayout.Kind.LOC, "The Garden", "The Garden"));
		rows.add(BoardLayout.sep("Wallet"));
		rows.add(BoardLayout.kv("stat:PURSE", "Purse", "59,439,100", 0xFFC857, ""));
		rows.add(BoardLayout.kv("stat:BITS", "Bits", "2,557", 0x5AD1E6, ""));
		rows.add(BoardLayout.kv("stat:COPPER", "Copper", "1,204", 0xF0A070, ""));
		rows.add(BoardLayout.sep("Garden"));
		rows.add(BoardLayout.bar("g:lvl", "Level XII", "51%", 0.51f, 0x6BE68A));
		rows.add(BoardLayout.kv("g:vis", "Visitors", "4 / 5", 0x6BE68A, ""));
		rows.add(BoardLayout.kv("g:next", "Next visitor", "6m 12s", 0xFFFFFF, ""));
		rows.add(BoardLayout.sep("Perks"));
		rows.add(BoardLayout.kv("power", "Power", "Bizarre", 0xFFD76B, "1,795 AP"));
		rows.add(BoardLayout.kv("tab:cookie", "Cookie", "3d 4h", 0xF08AD0, ""));
		rows.add(BoardLayout.sep("Mayor"));
		rows.add(BoardLayout.kv("mayor:name", "Mayor", "Diana", 0xFFD76B, "in 3d 17h"));
		if (anew) BoardOverlay.reset();
		BoardOverlay.paint(g, font, cfg, rows);
	}

	public static Runnable mining(GuiGraphicsExtractor g, Font font, GlassConfig cfg) {
		List<BoardLayout.Row> rows = List.of(
				row(BoardLayout.Kind.HEAD, "SKYBLOCK ☃", ""),
				BoardLayout.sep("Wallet"),
				BoardLayout.kv("stat:PURSE", "Purse", "11,276,925", 0xFFC857, "+30k/h"),
				BoardLayout.kv("stat:BITS", "Bits", "8,988", 0x5AD1E6, "+528/h"),
				BoardLayout.kv("bank", "Bank", "1.7B / 0", 0xFFCC55, ""),
				BoardLayout.sep("Perks"),
				BoardLayout.kv("available", "Bits available", "38,820", 0x5AD1E6, ""),
				BoardLayout.kv("power", "Power", "Sighted", 0xFFD76B, "1,211 AP"),
				BoardLayout.sep("Tuning"),
				BoardLayout.kv("int", "Intelligence", "+288", 0x76D8FF, "144 pts"),
				BoardLayout.sep("Mining"),
				BoardLayout.kv("mithril", "Mithril", "16,089", 0x3FD08A, "+10.3k/h"),
				BoardLayout.kv("gem", "Gemstone", "63,121", 0xFF7AD9, "+85.9k/h"),
				BoardLayout.kv("glacite", "Glacite", "891,353", 0x76D8FF, "+4.72M/h"),
				BoardLayout.bar("hotm:bar", "HotM VII → VIII", "80%", .8f, 0xB48EFF),
				BoardLayout.kv("hotm:next", "To tier VIII", "49.6k XP", 0xFFFFFF, "≈ 125 comm."),
				BoardLayout.kv("hotm:max", "To tier X", "700k XP", 0xFFFFFF, "≈ 1,750 comm."),
				BoardLayout.bar("pity", "Pity", "0/2,000 · ≈ 40 min", 0, 0x76D8FF),
				BoardLayout.sep("Mayor"),
				BoardLayout.kv("mayor:name", "Mayor", "Cole", 0xFFD76B, "in 4d 0h"),
				BoardLayout.kv("minister", "Minister", "Aatrox", 0xC9D3E3, ""),
				BoardLayout.text("footer", "www.hypixel.net", 0x8A94A6));
		BoardOverlay.reset();
		return () -> BoardOverlay.paint(g, font, cfg, rows);
	}
}
