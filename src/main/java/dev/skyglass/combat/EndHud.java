package dev.skyglass.combat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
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
		if (dev.skyglass.mmm.MoneyHud.running("zealots")) return; // the Zealot money card says it with the profit
		if (kills < 0 && Alerts.zealotKills == 0 && Alerts.specials == 0 && nodes == 0) return;
		if (card == null || now - cardAt > 500) {
			cardAt = now;
			card = build(mc.font, now);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
	}

	/** Armour kills and Ender Nodes for the Zealot money card, as far as this card has read them. */
	public static void rows(dev.skyglass.ui.Widget w) {
		if (kills >= 0) w.row("Armour kills", String.format(Locale.ROOT, "%,d", kills), "+" + String.format(Locale.ROOT, "%,d", Math.max(0, kills - startKills))).sign(dev.skyglass.ui.Signs.SHIELD);
		if (nodes > 0) w.row("Ender Nodes", String.valueOf(nodes)).sign(dev.skyglass.ui.Signs.GEM);
	}

	private static dev.skyglass.ui.Widget card;
	private static long cardAt;

	/** Zealots big, a bar from the last special towards the usual 1 in 420, then the armour kills and nodes. */
	private static dev.skyglass.ui.Widget build(Font font, long now) {
		long gained = Math.max(0, kills - startKills);
		double hours = (now - startedAt) / 3_600_000.0;
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("end", Signs.ZEALOT, Hues.END, "The End", 156)
				.trailing(kills >= 0 ? "FD " + pieces + "/4" : "")
				.hero(String.format(Locale.ROOT, "%,d", Alerts.zealotKills), "zealots").heroColor(0xFF000000 | Hues.END);
		int c = Alerts.sinceSpecial >= 420 ? Hues.BAD : Hues.END;
		w.bar(null, "Since special", dev.skyglass.ui.Ui.FIELD, String.valueOf(Alerts.sinceSpecial), "", Alerts.sinceSpecial / 420f, c).sign(Signs.HOURGLASS, c);
		w.row("Specials", String.valueOf(Alerts.specials), Alerts.specials > 0 ? "1 in " + Math.max(1, (Alerts.zealotKills - Alerts.sinceSpecial) / Alerts.specials) : "").sign(Signs.SUMMONING_EYE, Hues.MONEY);
		if (kills >= 0) {
			w.band(Signs.SHIELD, "Final Destination", Hues.PERKS);
			w.row("Armour kills", String.format(Locale.ROOT, "%,d", kills), "+" + String.format(Locale.ROOT, "%,d", gained)).sign(Signs.SHIELD);
			if (hours > 0.01 && gained > 0) w.row("Per hour", String.format(Locale.ROOT, "%,d", Math.round(gained / hours))).sign(Signs.UP, Hues.GOOD);
		}
		if (nodes > 0) {
			double nh = (now - nodesSince) / 3_600_000.0;
			w.row("Ender Nodes", String.valueOf(nodes), nh > 0.01 ? String.format(Locale.ROOT, "%,d/h", Math.round(nodes / nh)) : "").sign(Signs.GEM);
		}
		return w.layout(font);
	}
}
