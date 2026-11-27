package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Ability cooldowns on the items: right-clicking an item whose ability has a cooldown ("Cooldown: 4s" under a RIGHT CLICK ability) darkens
 * its slot from the top and lets the shade run down as the time passes, like vanilla's cooldowns - but without stopping you from using
 * the item. When the server answers that the ability is still on cooldown or the mana ran short, the shade is taken back.
 */
public final class Cooldowns {
	private Cooldowns() {
	}

	private static final Pattern COOLDOWN = Pattern.compile("^Cooldown: ([\\d.]+)s$");
	private static final Map<String, long[]> RUNNING = new HashMap<>(); // id -> {start, end}
	private static String lastId;
	private static long lastAt;

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) used(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) used(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
	}

	private static void used(Player player, ItemStack stack) {
		if (!GlassConfig.get().abilityCooldowns || player != Minecraft.getInstance().player || stack.isEmpty()) return;
		String id = SbKey.idOf(stack);
		if (id.isEmpty()) return;
		long now = System.currentTimeMillis();
		long[] run = RUNNING.get(id);
		if (run != null && now < run[1]) return; // still running: this click did nothing
		double secs = cooldown(ItemUtil.lore(stack));
		if (secs <= 0) return;
		RUNNING.put(id, new long[] {now, now + Math.round(secs * 1000)});
		lastId = id;
		lastAt = now;
	}

	/** The cooldown of the first right-click ability in the lore, in seconds; 0 when there is none. */
	static double cooldown(List<String> lore) {
		boolean right = false;
		for (String raw : lore) {
			String l = raw.strip();
			if (l.startsWith("Ability:") || l.contains("Item Ability:")) right = l.contains("RIGHT CLICK");
			Matcher m = COOLDOWN.matcher(l);
			if (right && m.matches()) {
				try {
					return Double.parseDouble(m.group(1));
				} catch (NumberFormatException e) {
					return 0;
				}
			}
		}
		return 0;
	}

	/** A chat line: the server refused the last ability, so its shade goes. */
	public static void onChat(String t) {
		if (lastId == null || System.currentTimeMillis() - lastAt > 600) return;
		if (t.startsWith("This ability is on cooldown") || t.startsWith("This ability is currently on cooldown") || t.equals("You do not have enough mana to do this!")
				|| t.startsWith("No more charges")) {
			RUNNING.remove(lastId);
			lastId = null;
		}
	}

	/** Over a slot (hotbar or inventory): the share of the cooldown still to run, as a shade from the top. */
	public static void paint(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (RUNNING.isEmpty() || stack.isEmpty() || !GlassConfig.get().abilityCooldowns) return;
		String id = SbKey.idOf(stack);
		long[] run = id.isEmpty() ? null : RUNNING.get(id);
		if (run == null) return;
		long now = System.currentTimeMillis();
		if (now >= run[1]) {
			RUNNING.remove(id);
			return;
		}
		float left = (run[1] - now) / (float) (run[1] - run[0]);
		int h = Math.max(1, Math.round(16 * left));
		g.fill(x, y + 16 - h, x + 16, y + 16, 0x80FFFFFF);
	}
}
