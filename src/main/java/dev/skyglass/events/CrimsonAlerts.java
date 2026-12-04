package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.CrimsonReputation;
import dev.skyglass.board.Island;
import net.minecraft.client.multiplayer.ClientLevel;
import dev.skyglass.gui.Titles;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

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
	private static final Pattern PABLO = Pattern.compile("^\\[NPC] Pablo: (?:✆ )?(?:I need an? ([\\w ]+)\\.|Are you available\\? I desperately need an? ([\\w ]+) today\\.|Bring me that ([\\w ]+) as soon as you can!|Could you bring me an? ([\\w ]+)\\?|I really need an? ([\\w ]+) today, do you have one you could spare\\?)$");

	private static final double RANGE = 48;
	private static final Pattern HEALTH = Pattern.compile(
			"(?i)([0-9][0-9,.]*[kmb]?)\\s*(?:/\\s*([0-9][0-9,.]*[kmb]?))?\\s*❤");
	public record Health(String text, float fraction) { }
	private static Health health;
	private static String pending, near;
	private static long pendingUntil, nearAt;
	private static String pabloFlower;
	private static ClientLevel world;
	private static final java.util.Map<String, Long> defeats = new java.util.HashMap<>();

	private static boolean active(Minecraft mc) {
		if (world != mc.level || BoardReader.island() != Island.CRIMSON || BoardReader.isDemo()) {
			world = mc.level;
			pending = near = pabloFlower = null;
			defeats.clear();
			health = null;
		}
		return mc.player != null && mc.level != null && BoardReader.island() == Island.CRIMSON && !BoardReader.isDemo();
	}

	public static String requestedFlower() {
		return active(Minecraft.getInstance()) ? pabloFlower : null;
	}

	public static String nearby() {
		return active(Minecraft.getInstance()) && System.currentTimeMillis() - nearAt <= 5_000 ? near : null;
	}

	public static Health nearbyHealth() {
		return nearby() == null ? null : health;
	}

	static Health parseHealth(String tag) {
		var match = HEALTH.matcher(tag);
		if (!match.find()) return null;
		double amount = dev.skyglass.board.BoardParser.number(match.group(1));
		String maximum = match.group(2);
		double max = dev.skyglass.board.BoardParser.number(maximum);
		if (!Double.isFinite(amount) || (maximum != null && (!Double.isFinite(max) || max <= 0 || amount > max))) return null;
		return new Health(maximum == null ? match.group(1) : match.group(1) + "/" + maximum,
				maximum == null ? -1 : (float) (amount / max));
	}

	public static long lastDefeat(String name) {
		return active(Minecraft.getInstance()) ? defeats.getOrDefault(name, 0L) : 0L;
	}

	public static void init() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(CrimsonAlerts::tick);
	}

	/** Sample names on the current island, even when the player arrives after the spawn. */
	private static void tick(Minecraft mc) {
		if (!active(mc)) return;
		var cfg = GlassConfig.get();
		if ((!cfg.crimsonAlerts && !cfg.crimsonReputationHud && !cfg.crimsonSuccess) || mc.level.getGameTime() % 10 != 0) return;
		var local = CrimsonReputation.BOSSES.stream()
				.filter(boss -> mc.player.position().distanceToSqr(boss.position()) < 112 * 112).toList();
		if (local.isEmpty()) return;
		long now = System.currentTimeMillis();
		for (var entity : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(RANGE),
				e -> e instanceof net.minecraft.world.entity.decoration.ArmorStand && e.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(entity);
			String lower = tag.toLowerCase(java.util.Locale.ROOT);
			for (var boss : local) {
				if (!lower.contains(boss.name().toLowerCase(java.util.Locale.ROOT))) continue;
				Health seen = parseHealth(tag);
				if (seen != null && seen.fraction() == 0) continue;
				health = seen;
				near = boss.name();
				nearAt = now;
				if (cfg.crimsonAlerts && near.equalsIgnoreCase(pending) && now <= pendingUntil) {
					Titles.show(near.toUpperCase(java.util.Locale.ROOT), "is spawning", 0xFF5555);
					mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
					pending = null;
				}
				return;
			}
		}
	}

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if ((!cfg.crimsonAlerts && !cfg.crimsonReputationHud && !cfg.crimsonSuccess) || !active(Minecraft.getInstance())) return;
		Matcher s = SPAWN.matcher(t);
		if (cfg.crimsonAlerts && s.matches()) {
			// the whole island gets this line: the title waits until the boss shows up near you
			pending = s.group(1).strip();
			pendingUntil = System.currentTimeMillis() + 20_000;
			return;
		}
		Matcher d = DOWN.matcher(t);
		if (d.matches() && d.group(1).length() < 30 && d.group(1).equals(d.group(1).toUpperCase(java.util.Locale.ROOT))) {
			// only for a boss you were near
			long now = System.currentTimeMillis();
			if (near != null && d.group(1).equalsIgnoreCase(near) && now - nearAt < 5_000) {
				defeats.put(near, now);
				CrimsonReputation.bossDown(near);
				CrimsonReputation.success("Boss down", near);
				if (cfg.crimsonAlerts && !cfg.crimsonSuccess) Titles.show(d.group(1), "down", 0x6BE68A);
				near = null;
				health = null;
			}
			return;
		}
		if (t.equals("[NPC] Pablo: Thanks for supporting my passion.")
				|| t.equals("[NPC] Pablo: Thank you for supporting my passion.")
				|| t.equals("[NPC] Pablo: Great, back to painting!")) pabloFlower = null;
		Matcher p = PABLO.matcher(t);
		if (p.matches()) {
			String flower = p.group(1);
			for (int i = 2; i <= p.groupCount() && flower == null; i++) flower = p.group(i);
			pabloFlower = flower.strip();
			if (cfg.crimsonAlerts) Titles.show("PABLO", "wants a " + pabloFlower, 0xFF55FF);
		}
	}
}
