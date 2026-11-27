package dev.skyglass.combat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The End: a small card with the exact kill count of your Final Destination armour (the number the pieces carry themselves), read anew
 * every three seconds, with the kills of this session and per hour.
 */
public final class EndHud {
	private EndHud() {
	}

	private static long kills = -1, startKills = -1, startedAt, readAt;
	private static int pieces;
	private static int nodes;
	private static long nodesSince;

	/** An Ender Node was mined (its chat line came). */
	public static void node() {
		if (nodes++ == 0) nodesSince = System.currentTimeMillis();
	}

	private static void read(Minecraft mc) {
		long best = -1;
		int n = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack s = mc.player.getItemBySlot(slot);
			CompoundTag t = SbKey.data(s);
			if (t == null || !t.getStringOr("id", "").startsWith("FINAL_DESTINATION")) continue;
			n++;
			long k = t.contains("eman_kills") ? t.getLongOr("eman_kills", (long) t.getIntOr("eman_kills", 0)) : 0;
			best = Math.max(best, k);
		}
		pieces = n;
		if (best >= 0 && (startKills < 0 || best < startKills)) {
			startKills = best;
			startedAt = System.currentTimeMillis();
		}
		kills = best;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.endKillsHud || mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.END) return;
		long now = System.currentTimeMillis();
		if (now - readAt >= 3000) {
			readAt = now;
			read(mc);
		}
		if (kills < 0 && Alerts.zealotKills == 0 && Alerts.specials == 0 && nodes == 0) return;
		Font font = mc.font;
		long gained = Math.max(0, kills - startKills);
		double hours = (now - startedAt) / 3_600_000.0;
		java.util.List<String[]> list = new java.util.ArrayList<>();
		list.add(new String[] {"Zealots", String.format(Locale.ROOT, "%,d", Alerts.zealotKills), "FFFFFF"});
		list.add(new String[] {"Since special", String.valueOf(Alerts.sinceSpecial), Alerts.sinceSpecial >= 420 ? "FF6A5C" : "FFC94A"});
		list.add(new String[] {"Specials", Alerts.specials + (Alerts.specials > 0 ? "  (1 in " + Math.max(1, (Alerts.zealotKills - Alerts.sinceSpecial) / Alerts.specials) + ")" : ""), "C792EA"});
		if (kills >= 0) {
			list.add(new String[] {"Armour kills", String.format(Locale.ROOT, "%,d", kills), "FFFFFF"});
			list.add(new String[] {"This session", "+" + String.format(Locale.ROOT, "%,d", gained), "6BE68A"});
			list.add(new String[] {"Per hour", hours > 0.01 && gained > 0 ? String.format(Locale.ROOT, "%,d", Math.round(gained / hours)) : "-", "FFC94A"});
		}
		if (nodes > 0) {
			double nh = (now - nodesSince) / 3_600_000.0;
			list.add(new String[] {"Ender Nodes", nodes + (nh > 0.01 ? String.format(Locale.ROOT, "  (%,d/h)", Math.round(nodes / nh)) : ""), "E08CFF"});
		}
		String[][] rows = list.toArray(new String[0][]);
		int w = 132, h = 18 + rows.length * 10 + 3;
		int x = 6, y = Math.round(g.guiHeight() * 0.36f);
		HudLayout.begin(g, "end", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
			Glass.text(g, font, "The End", x + 6, y + 5, 0xFFC792EA);
			String p = kills >= 0 ? "FD " + pieces + "/4" : "";
			Glass.text(g, font, p, x + w - 6 - font.width(p), y + 5, 0xFF8A94A6);
			g.fill(x + 6, y + 15, x + w - 6, y + 16, 0x30FFFFFF);
			for (int i = 0; i < rows.length; i++) {
				int ry = y + 19 + i * 10;
				g.text(font, rows[i][0], x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, rows[i][1], x + w - 6 - font.width(rows[i][1]), ry, 0xFF000000 | Integer.parseInt(rows[i][2], 16), true);
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
