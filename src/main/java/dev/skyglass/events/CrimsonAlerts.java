package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Crimson Isle: a title when a miniboss is spawning near you (within 48 blocks: the announcement goes to the whole island, so the title
 * waits until the boss shows up close by) and when a boss you were near is down, and Pablo's flower: which one he wants stays as a short line (and
 * a title) so you do not have to scroll for it.
 */
public final class CrimsonAlerts {
	private CrimsonAlerts() {
	}

	private static final Pattern SPAWN = Pattern.compile("^BEWARE - (.+) Is Spawning\\.$");
	private static final Pattern DOWN = Pattern.compile("^(.+) DOWN!$");
	private static final Pattern PABLO = Pattern.compile("^\\[NPC] Pablo: (?:✆ )?(?:Are you available\\? I desperately need an? ([\\w ]+) today\\.|Bring me that ([\\w ]+) as soon as you can!|Could you bring me an? ([\\w ]+)\\?|I really need an? ([\\w ]+) today, do you have one you could spare\\?)$");

	private static final double RANGE = 48;
	private static String pending, near;
	private static long pendingUntil, nearAt;

	public static void init() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(CrimsonAlerts::tick);
	}

	/** Looks for the announced boss's name tag near you. */
	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (near != null && now - nearAt < 120_000 && mc.level.getGameTime() % 20 == 0 && seen(mc, near)) nearAt = now; // still around
		if (pending == null) return;
		if (now > pendingUntil) {
			pending = null;
			return;
		}
		if (mc.level.getGameTime() % 5 != 0) return;
		if (seen(mc, pending)) {
			Titles.show(pending.toUpperCase(java.util.Locale.ROOT), "is spawning", 0xFF5555);
			mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
			near = pending;
			nearAt = now;
			pending = null;
		}
	}

	private static boolean seen(Minecraft mc, String name) {
		String low = name.toLowerCase(java.util.Locale.ROOT);
		for (net.minecraft.world.entity.Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(RANGE),
				x -> x instanceof net.minecraft.world.entity.decoration.ArmorStand && x.hasCustomName())) {
			if (dev.skyglass.world.NameCache.plain(e).toLowerCase(java.util.Locale.ROOT).contains(low)) return true;
		}
		return false;
	}

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.crimsonAlerts) return;
		Matcher s = SPAWN.matcher(t);
		if (s.matches()) {
			// the whole island gets this line: the title waits until the boss shows up near you
			pending = s.group(1).strip();
			pendingUntil = System.currentTimeMillis() + 20_000;
			return;
		}
		Matcher d = DOWN.matcher(t);
		if (d.matches() && d.group(1).length() < 30 && d.group(1).equals(d.group(1).toUpperCase(java.util.Locale.ROOT))) {
			// only for a boss you were near
			if (near != null && d.group(1).equalsIgnoreCase(near) && System.currentTimeMillis() - nearAt < 120_000) Titles.show(d.group(1), "down", 0x6BE68A);
			return;
		}
		Matcher p = PABLO.matcher(t);
		if (p.matches()) {
			String flower = p.group(1) != null ? p.group(1) : p.group(2) != null ? p.group(2) : p.group(3) != null ? p.group(3) : p.group(4);
			Titles.show("PABLO", "wants a " + flower.strip(), 0xFF55FF);
		}
	}
}
