package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Titles;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * Diana's Mythological Ritual: a card with the burrows you dug (and per hour), the mobs, Inquisitors and mobs since the last one, coins and
 * feathers; a title for every rare mob you dig out (with a [Share] button that sends its spot to your party), and a waypoint for an
 * Inquisitor a party member shares.
 */
public final class Diana {
	private Diana() {
	}

	private static final Pattern BURROW = Pattern.compile("^You (?:dug out a Griffin Burrow!|finished the Griffin burrow chain!)(?: \\((\\d+)/(\\d+)\\))?");
	private static final Pattern MOB = Pattern.compile("^(?:Oh|Uh oh|Yikes|Oi|Good Grief|Danger|Woah)! You dug out (?:a )?([\\w\\s]+)!$");
	private static final Pattern COINS = Pattern.compile("^Wow! You dug out ([\\d,.]+) coins!$");
	private static final Pattern SHARE = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{2,16}): x: (-?[\\d.]+),? y: (-?[\\d.]+),? z: (-?[\\d.]+)(.*)$");
	private static final Pattern SHARE2 = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{2,16}): A MINOS INQUISITOR has spawned near \\[(.*)] at Coords (-?\\d+) (-?\\d+) (-?\\d+)");
	private static final String[] RARE = {"Minos Inquisitor", "Sphinx", "Manticore", "King Minos"};

	private static int burrows, mobs, inquisitors, sinceInq, feathers;
	private static long coins, startedAt, lastAt;

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana) return;
		long now = System.currentTimeMillis();
		if (BURROW.matcher(t).find()) {
			touch(now);
			burrows++;
			return;
		}
		Matcher m = MOB.matcher(t);
		if (m.matches()) {
			touch(now);
			mobs++;
			String mob = m.group(1).strip();
			boolean rare = false;
			for (String r : RARE) if (mob.equals(r)) rare = true;
			if (mob.equals("Minos Inquisitor")) {
				inquisitors++;
				say(Component.literal("Inquisitor after " + sinceInq + " mobs. ").withStyle(ChatFormatting.GOLD).append(shareButton(mob)));
				sinceInq = 0;
			} else sinceInq++;
			if (rare) {
				Titles.show(mob.toUpperCase(Locale.ROOT), "dug out", 0xFFAA00);
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
				if (!mob.equals("Minos Inquisitor")) say(shareButton(mob));
			}
			return;
		}
		Matcher c = COINS.matcher(t);
		if (c.matches()) {
			touch(now);
			coins += (long) Double.parseDouble(c.group(1).replace(",", ""));
			return;
		}
		if (t.equals("RARE DROP! You dug out a Griffin Feather!")) {
			touch(now);
			feathers++;
			return;
		}
		// a party member shares a rare mob: a waypoint for it
		Minecraft mc = Minecraft.getInstance();
		Matcher s = SHARE.matcher(t);
		Matcher s2 = SHARE2.matcher(t);
		String who = null;
		int x = 0, y = 0, z = 0;
		if (s.matches() && (s.group(5).contains("Inquisitor") || s.group(5).contains("Sphinx") || s.group(5).contains("Manticore") || s.group(5).contains("King Minos")
				|| now - lastAt < 600_000)) {
			who = s.group(1);
			x = (int) Math.floor(Double.parseDouble(s.group(2)));
			y = (int) Math.floor(Double.parseDouble(s.group(3)));
			z = (int) Math.floor(Double.parseDouble(s.group(4)));
		} else if (s2.find()) {
			who = s2.group(1);
			x = Integer.parseInt(s2.group(3));
			y = Integer.parseInt(s2.group(4));
			z = Integer.parseInt(s2.group(5));
		}
		if (who != null && mc.player != null && !who.equals(mc.player.getGameProfile().name()) && cfg.dianaShared) {
			dev.skyglass.nav.Waypoints.add("Inquisitor (" + who + ")", x, y, z);
			Titles.show("INQUISITOR", who + " - " + x + " " + y + " " + z, 0xFFAA00);
		}
	}

	private static void touch(long now) {
		if (startedAt == 0) startedAt = now;
		lastAt = now;
	}

	private static Component shareButton(String mob) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return Component.empty();
		String cmd = String.format(Locale.ROOT, "/pc x: %d, y: %d, z: %d | %s", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), mob);
		return Component.literal("[Share]").withStyle(s -> s.withColor(ChatFormatting.AQUA).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(cmd)).withHoverEvent(new HoverEvent.ShowText(Component.literal(cmd.substring(1)))));
	}

	private static void say(Component c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendSystemMessage(c);
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (!cfg.diana || mc.player == null || mc.gui.screen() != null || lastAt == 0 || now - lastAt > 600_000) return;
		if (dev.skyglass.board.BoardReader.island() != dev.skyglass.board.Island.HUB) return; // Diana's burrows are in the Hub: the card stays there
		double h = Math.max(1e-6, (now - startedAt) / 3_600_000.0);
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] {"Burrows", burrows + (h > 0.02 ? String.format(Locale.ROOT, "  (%,d/h)", Math.round(burrows / h)) : ""), "FFFFFF"});
		rows.add(new String[] {"Mobs", String.valueOf(mobs), "FFFFFF"});
		rows.add(new String[] {"Inquisitors", String.valueOf(inquisitors), "FFAA00"});
		rows.add(new String[] {"Since Inquisitor", String.valueOf(sinceInq), sinceInq >= 100 ? "FF6A5C" : "FFC94A"});
		if (coins > 0) rows.add(new String[] {"Coins", String.format(Locale.ROOT, "%,d", coins), "FFC94A"});
		if (feathers > 0) rows.add(new String[] {"Feathers", String.valueOf(feathers), "C792EA"});
		Font font = mc.font;
		int w = 140, hh = 18 + rows.size() * 10 + 3;
		int x = 6, y = Math.round(g.guiHeight() * 0.36f);
		HudLayout.begin(g, "diana", x, y, w, hh);
		try {
			GlassKit.pane(g, x, y, w, hh, Math.max(4, cfg.cornerRadius));
			Glass.text(g, font, "Diana", x + 6, y + 5, 0xFFFFAA00);
			g.fill(x + 6, y + 15, x + w - 6, y + 16, 0x30FFFFFF);
			for (int i = 0; i < rows.size(); i++) {
				int ry = y + 19 + i * 10;
				g.text(font, rows.get(i)[0], x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, rows.get(i)[1], x + w - 6 - font.width(rows.get(i)[1]), ry, 0xFF000000 | Integer.parseInt(rows.get(i)[2], 16), true);
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
