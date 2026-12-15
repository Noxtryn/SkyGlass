package dev.skyglass.debug;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Mayor;
import dev.skyglass.board.TabInfo;
import dev.skyglass.data.Prices;
import dev.skyglass.planner.ForgeData;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /sg status}: what SkyGlass reads right now, one short line per source. An answer to the player's own command, built only when
 * asked - nothing here runs per tick.
 */
public final class Status {
	private Status() {
	}

	public static List<String> lines() {
		List<String> out = new ArrayList<>();
		out.add("Hypixel: " + yes(BoardReader.onHypixel()));
		out.add("Hypixel Mod API: " + dev.skyglass.board.ModApi.status());
		out.add("Hypixel API: " + dev.skyglass.data.HypixelApi.status());
		BoardState st = BoardReader.state();
		if (st == null || !st.skyblock) {
			out.add("Scoreboard: no SkyBlock board");
		} else {
			out.add("Scoreboard: SkyBlock, island " + BoardReader.island() + ", place " + (st.location == null || st.location.isEmpty() ? "?" : st.location));
			out.add("Slayer quest: " + (st.hasSlayer() ? st.slayerBoss + " (" + st.slayerStatus + ")" : "none"));
		}
		TabInfo tab = BoardReader.tab();
		int rows = BoardReader.tabLines().size();
		if (tab == null || tab.widgets.isEmpty()) out.add("Tab list: " + rows + " lines, no widgets (turn them on with /widgets)");
		else out.add("Tab widgets (" + tab.widgets.size() + "): " + String.join(", ", tab.widgets.keySet()));
		out.add("Prices: " + Prices.status());
		out.add("Item list: " + Prices.names().size() + " names, " + ForgeData.targets().size() + " recipes");
		Mayor.Info m = Mayor.get(false);
		out.add("Mayor: " + (m == null ? "not loaded" : m.name() + (m.minister() == null || m.minister().isEmpty() ? "" : ", minister " + m.minister())));
		if (BoardReader.island() == dev.skyglass.board.Island.FARMING) { // 1.59.39: the Mushroom Desert's helpers say what they see
			out.add("Trevor's hunt: " + dev.skyglass.desert.PeltGuide.status());
			out.add("Glowing mushrooms outlined: " + dev.skyglass.desert.GlowingMushrooms.count());
		out.add("Endermite nests outlined: " + dev.skyglass.mining.EnderNodes.count());
		}
		out.add("Debug: " + DebugLog.status());
		return out;
	}

	private static String yes(boolean b) {
		return b ? "yes" : "no";
	}
}
