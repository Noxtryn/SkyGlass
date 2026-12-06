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

	public static void paint(GuiGraphicsExtractor g, Font font, GlassConfig cfg, boolean anew) {
		List<BoardLayout.Row> rows = new ArrayList<>();
		rows.add(row(BoardLayout.Kind.HEAD, "SKYBLOCK", "m12a"));
		rows.add(row(BoardLayout.Kind.DATE, "Early Autumn 6th", "6:30am"));
		rows.add(row(BoardLayout.Kind.LOC, "The Garden", ""));
		rows.add(BoardLayout.sep("Wallet"));
		rows.add(BoardLayout.kv("a", "Purse", "59,439,100", 0xFFC857, "+2.55M/h"));
		rows.add(BoardLayout.kv("b", "Bits", "2,557", 0x5AD1E6, ""));
		rows.add(BoardLayout.kv("c", "Copper", "1,204", 0xF0A070, ""));
		rows.add(BoardLayout.sep("Garden"));
		rows.add(BoardLayout.bar("d", "Level XII", "51%", 0.51f, 0x6BE68A));
		rows.add(BoardLayout.kv("e", "Visitors", "4 / 5", 0x6BE68A, ""));
		rows.add(BoardLayout.kv("f", "Next visitor", "6m 12s", 0xFFFFFF, ""));
		rows.add(BoardLayout.sep("Perks"));
		rows.add(BoardLayout.kv("g", "Power", "Bizarre", 0xFFD76B, "1,795 AP"));
		rows.add(BoardLayout.kv("h", "Cookie", "3d 4h", 0xF08AD0, ""));
		rows.add(BoardLayout.sep("Mayor"));
		rows.add(BoardLayout.kv("i", "Mayor", "Diana", 0xFFD76B, "in 3d 17h"));
		if (anew) BoardOverlay.reset();
		BoardOverlay.paint(g, font, cfg, rows);
	}
}
