package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;

/**
 * Fishing II (5.2, phase 13 of {@code docs/PHASES-5X.md}) - the words are the game's, from the owner's logs:
 * <ul>
 * <li><b>Your bait</b> - read from the item Hypixel puts in the last hotbar slot while you hold a rod ("Active Bait: Whale Bait (12)"):
 * a title when another bait is used, a warning when it runs out.</li>
 * <li><b>The Golden Fish</b> - how often it escaped weakened ("The Golden Fish escapes your hook but looks weakened."), beside its timer.</li>
 * <li><b>A cocooned sea creature</b> - "CAUGHT! You cocooned a Crypt Ghoul!" while you fish: a title.</li>
 * <li><b>Legion and Bobbin' Time</b> - the other players and their bobbers within 30 blocks, as a scoreboard row.</li>
 * </ul>
 */
public final class FishingAlerts {
	private FishingAlerts() {
	}

	private static final Pattern BAIT = Pattern.compile("^Active Bait: (.+?)(?: \\((\\d[\\d,]*)\\))?$");
	private static final Pattern COCOON = Pattern.compile("^CAUGHT! You cocooned an? (.+)!$");
	static final String WEAKENED = "The Golden Fish escapes your hook but looks weakened.";
	/** Legion's and Bobbin' Time's reach. */
	static final double REACH = 30;

	private static String bait = "";
	private static int baitLeft = -1, tick, players, bobbers;
	private static ItemStack seen;
	private static Object seenLore;
	private static int weakened;
	private static long weakenedAt;

	/** {name, count} of the bait from the slot item's lore ("None" and no count: no bait, count 0); null when the lore has no bait line. */
	static Object[] bait(List<String> lore) {
		for (String l : lore) {
			Matcher m = BAIT.matcher(l.strip());
			if (!m.matches()) continue;
			String name = m.group(1).strip();
			int n = m.group(2) == null ? 0 : Integer.parseInt(m.group(2).replace(",", ""));
			return new Object[] {name.equalsIgnoreCase("None") ? "" : name, name.equalsIgnoreCase("None") ? 0 : n};
		}
		return null;
	}

	/** "CAUGHT! You cocooned a Crypt Ghoul!" - the creature; null for any other line. */
	static String cocooned(String plain) {
		Matcher m = COCOON.matcher(plain);
		return m.matches() ? m.group(1).strip() : null;
	}

	/** How often the Golden Fish escaped weakened lately (two minutes), 0 when it did not. */
	public static int weakened() {
		return weakened > 0 && System.currentTimeMillis() - weakenedAt < 120_000 ? weakened : 0;
	}

	/** A Golden Fish showed: its count starts over. */
	public static void goldenShown() {
		weakened = 0;
	}

	/** "4 players · 3 bobbers" within reach while you fish; null when there are none. */
	public static String nearby() {
		if (players <= 0 && bobbers <= 0) return null;
		return players + (players == 1 ? " player" : " players") + " · " + bobbers + (bobbers == 1 ? " bobber" : " bobbers");
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String t = message.getString();
				if (!t.contains("Golden Fish") && !t.contains("cocooned")) return;
				String plain = Rx.noCodes(t).strip();
				if (plain.startsWith(WEAKENED)) {
					weakened++;
					weakenedAt = System.currentTimeMillis();
					return;
				}
				String c = cocooned(plain);
				if (c != null && GlassConfig.get().cocoonTitle && SeaCreatures.fishingActive()) Titles.show("COCOONED", c, 0xC060FF);
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++tick % 10 != 0 || mc.player == null || mc.level == null) return;
			try {
				baitCheck(mc);
				if (tick % 20 == 0) count(mc);
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("fishing.FishingAlerts", e);
			}
		});
	}

	private static void baitCheck(Minecraft mc) {
		if (!GlassConfig.get().baitWarn || !(mc.player.getMainHandItem().getItem() instanceof FishingRodItem)) return;
		dev.skyglass.board.BoardState st = dev.skyglass.board.BoardReader.state();
		if (st == null || !st.skyblock) return;
		ItemStack s = mc.player.getInventory().getItem(8);
		Object lore = s.get(net.minecraft.core.component.DataComponents.LORE);
		if (s == seen && lore == seenLore) return;
		seen = s;
		seenLore = lore;
		Object[] b = bait(ItemUtil.lore(s));
		if (b == null) return;
		String name = (String) b[0];
		int n = (Integer) b[1];
		if (!name.isEmpty() && !bait.isEmpty() && !name.equals(bait)) Titles.show("BAIT", name, 0x4FC3F7);
		else if (n == 0 && baitLeft > 0) dev.skyglass.gui.LuckShow.alert("NO BAIT", "your bait ran out", 0xFF8A5C);
		if (!name.isEmpty()) bait = name;
		baitLeft = n;
	}

	/** The other players (real ones: NPCs are no version-4 players) and the other bobbers within reach - only while you fish. */
	private static void count(Minecraft mc) {
		if (!SeaCreatures.fishingActive() && mc.player.fishing == null) {
			players = bobbers = 0;
			return;
		}
		int p = 0, b = 0;
		for (Player o : mc.level.players()) {
			if (o != mc.player && o.getUUID().version() == 4 && o.distanceToSqr(mc.player) <= REACH * REACH) p++;
		}
		for (FishingHook h : mc.level.getEntitiesOfClass(FishingHook.class, mc.player.getBoundingBox().inflate(REACH))) {
			if (h.getPlayerOwner() != mc.player && h.distanceToSqr(mc.player) <= REACH * REACH) b++;
		}
		players = p;
		bobbers = b;
	}
}
