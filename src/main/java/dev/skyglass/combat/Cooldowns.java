package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Ability cooldowns on the items: right-clicking an item whose ability has a cooldown ("Cooldown: 4s" under a RIGHT CLICK ability) darkens
 * its slot from the top and lets the shade run down as the time passes, like vanilla's cooldowns - but without stopping you from using
 * the item. When the server answers that the ability is still on cooldown or the mana ran short, the shade is taken back.
 * <p>
 * Ability ready (1.52): when a cooldown of ten seconds or more runs out, the item pops up with "ready" and a soft ding - short ones
 * stay quiet, they would only be noise.
 */
public final class Cooldowns {
	private Cooldowns() {
	}

	private static final Pattern COOLDOWN = Pattern.compile("^Cooldown: ([\\d.]+)s$");
	private static final long READY_FROM_MS = 10_000;

	/** A running cooldown: when it started and ends, the item's name and picture for the "ready" pop. */
	private record Run(long start, long end, String name, ItemStack icon) {
	}

	private static final Map<String, Run> RUNNING = new HashMap<>(); // id -> run
	private static String lastId;
	private static long lastAt;
	private static int ticks;

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) used(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) used(player, player.getItemInHand(hand));
			return InteractionResult.PASS;
		});
		ClientTickEvents.END_CLIENT_TICK.register(Cooldowns::tick);
	}

	private static void used(Player player, ItemStack stack) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.abilityCooldowns && !cfg.abilityReady || player != Minecraft.getInstance().player || stack.isEmpty()) return;
		String id = SbKey.idOf(stack);
		if (id.isEmpty()) return;
		long now = System.currentTimeMillis();
		Run run = RUNNING.get(id);
		if (run != null && now < run.end()) return; // still running: this click did nothing
		double secs = cooldown(ItemUtil.lore(stack));
		if (secs <= 0) return;
		RUNNING.put(id, new Run(now, now + Math.round(secs * 1000), stack.getHoverName().getString().replaceAll("§.", "").strip(), stack.copy()));
		lastId = id;
		lastAt = now;
	}

	/** Four times a second: finished cooldowns go, the long ones say they are ready. */
	private static void tick(Minecraft mc) {
		if (RUNNING.isEmpty() || ++ticks % 5 != 0) return;
		long now = System.currentTimeMillis();
		GlassConfig cfg = GlassConfig.get();
		for (Iterator<Run> it = RUNNING.values().iterator(); it.hasNext(); ) {
			Run r = it.next();
			if (now < r.end()) continue;
			it.remove();
			if (!cfg.abilityReady || r.end() - r.start() < READY_FROM_MS || mc.player == null || now - r.end() > 2000) continue;
			if (miningTool(r.icon())) continue; // 1.59.25: no "ready" for a drill, pickaxe or gauntlet any more (asked for)
			dev.skyglass.gui.LuckShow.say(r.name() + " ready", 0x6BE68A, r.icon());
			if (cfg.luckSounds) mc.player.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.35f, 1.6f);
		}
	}

	/** A drill, pickaxe or gauntlet, by its SkyBlock id: their ability gets no "ready". */
	private static boolean miningTool(ItemStack s) {
		String id = SbKey.idOf(s);
		return id.contains("DRILL") || id.contains("PICKAXE") || id.contains("GAUNTLET") || id.contains("PICKONIMBUS");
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

	/** A chat line: the server refused the last ability, so its shade (and its "ready") goes. */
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
		Run run = id.isEmpty() ? null : RUNNING.get(id);
		if (run == null) return;
		long now = System.currentTimeMillis();
		if (now >= run.end()) return; // the tick takes it away (and says it is ready)
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.Cooldowns.paint");
		float left = (run.end() - now) / (float) (run.end() - run.start());
		int h = Math.max(1, Math.round(16 * left));
		g.fill(x, y + 16 - h, x + 16, y + 16, 0x80FFFFFF);
	}
}
