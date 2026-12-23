package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.DropFly;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.world.NameCache;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A display-only roll for one Diana mob's loot, with a shared reveal time for chat and both inventory HUDs. */
public final class DianaRoll {
	private static final int SLOT = 26, HALF = 4, STRIP = 46, LAND = STRIP - 5;
	private static final long RECEIPT_MS = 1400, STAND_MS = 480;
	private static final DianaRollInventory INVENTORY = new DianaRollInventory();
	private static final ArrayDeque<Roll> ROLLS = new ArrayDeque<>();
	private static final Map<UUID, Seen> NEARBY = new HashMap<>();
	private static final Map<UUID, Long> SEEN_DEAD = new HashMap<>();
	private static final Map<DianaRollLoot, Seen> LAST_DEATH = new HashMap<>();
	private static final Map<String, Long> CHAT_REVEALS = new HashMap<>();
	private static Level level;
	private static int lastTick = -1;
	// 6.2 (asked for): a real Mythological Dye never rides the strip - it gets its own longer celebration instead
	private static final long DYE_MS = 4200;
	private static long dyeAt, dyeAmount;
	private static String dyeName = "", dyeMob = "";

	private record Seen(DianaRollLoot mob, Vec3 pos, boolean low, long at) { }

	private static final class Roll {
		final DianaRollLoot mob;
		final long observedAt, starts, reveals;
		final List<ItemStack> strip = new ArrayList<>(STRIP);
		boolean death;
		String winner, name;
		long amount;

		Roll(DianaRollLoot mob, long observedAt, long starts, boolean death) {
			this.mob = mob;
			this.observedAt = observedAt;
			this.starts = starts;
			this.reveals = starts + mob.duration;
			this.death = death;
			// the dye never shows among the rolling icons (asked for) - only as its own reveal when truly won
			ItemStack[] choices = mob.pool.stream().filter(key -> !key.equals("DYE_MYTHOLOGICAL")).map(DianaRoll::icon).toArray(ItemStack[]::new);
			var random = ThreadLocalRandom.current();
			for (int i = 0; i < STRIP; i++)
				strip.add(i == LAND || random.nextInt(5) == 0 ? ItemStack.EMPTY : choices[random.nextInt(choices.length)]);
		}

		void receive(String id, String label, long delta) {
			if (id.equals(winner)) {
				amount += delta;
			} else if (winner == null || mob.pool.indexOf(id) > mob.pool.indexOf(winner)) {
				winner = id;
				name = label;
				amount = delta;
			}
			strip.set(LAND, winner == null ? ItemStack.EMPTY : icon(winner));
		}
	}

	private DianaRoll() { }

	private static boolean enabled() {
		var cfg = GlassConfig.get();
		return cfg.diana && cfg.dianaRoll && Fx.light();
	}

	public static long holdUntil(String plain) {
		Long reveal = CHAT_REVEALS.remove(plain);
		return reveal == null ? 0L : reveal;
	}

	static boolean offer(String id, String name, long amount, String chat, long now) {
		if (!enabled() || !DianaRollLoot.eligible(id)) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !Diana.trackingLoot(now)) return false;
		refreshLevel(mc);
		DianaRollLoot source = DianaRollLoot.uniqueDrop(id);
		if (source == null && chat != null) {
			int from = Math.max(chat.lastIndexOf(" for assisting "), chat.lastIndexOf(" from "));
			if (from >= 0) source = DianaRollLoot.named(chat.substring(from));
		}
		if (source == null && (ROLLS.isEmpty() || now - ROLLS.getLast().observedAt > RECEIPT_MS)) scanDeaths(mc, now);
		Roll roll = null;
		for (var it = ROLLS.descendingIterator(); it.hasNext();) {
			Roll candidate = it.next();
			if (now - candidate.observedAt > RECEIPT_MS || now >= candidate.reveals - STAND_MS) continue;
			if ((source == null || source == candidate.mob) && candidate.mob.pool.contains(id)) {
				roll = candidate;
				break;
			}
		}
		if (roll == null && source != null && (source.trigger == null || source.trigger.equals(id)))
			roll = enqueue(source, now, false);
		if (roll == null) return false;
		if (amount > 0) {
			roll.receive(id, name, amount);
			boolean dye = "DYE_MYTHOLOGICAL".equals(roll.winner);
			if (dye) { // remember the win so the special reveal can run after the strip is gone
				dyeAt = roll.reveals;
				dyeAmount = roll.amount;
				dyeName = roll.name;
				dyeMob = roll.mob.name;
			}
			// the HUD only shows the drop once the reveal AND the short flight into the inventory (or the dye reveal) have finished
			long shownAt = dye ? roll.reveals + DYE_MS : roll.reveals + flightMs(roll.winner);
			INVENTORY.hold(mc.player.getInventory(), id, amount, now, shownAt);
		}
		if (chat != null) CHAT_REVEALS.put(chat, roll.reveals);
		return true;
	}

	private static Roll enqueue(DianaRollLoot mob, long now, boolean death) {
		var tail = ROLLS.peekLast();
		var roll = new Roll(mob, now, tail == null ? now : Math.max(now, tail.reveals), death);
		ROLLS.addLast(roll);
		return roll;
	}

	private static void recordDeath(UUID uuid, DianaRollLoot mob, Vec3 pos, long now) {
		if (SEEN_DEAD.putIfAbsent(uuid, now) != null) return;
		Seen previous = LAST_DEATH.get(mob);
		// The named mob and its health hologram can report the same death.
		if (previous != null && now - previous.at < 450 && previous.pos.distanceToSqr(pos) < 9) return;
		LAST_DEATH.put(mob, new Seen(mob, pos, false, now));
		for (var it = ROLLS.descendingIterator(); it.hasNext();) {
			Roll recent = it.next();
			if (recent.mob == mob && !recent.death && now - recent.observedAt <= RECEIPT_MS) {
				recent.death = true;
				return;
			}
		}
		enqueue(mob, now, true);
	}

	private static void refreshLevel(Minecraft mc) {
		if (level == mc.level) return;
		level = mc.level;
		ROLLS.clear();
		NEARBY.clear();
		SEEN_DEAD.clear();
		LAST_DEATH.clear();
		CHAT_REVEALS.clear();
		INVENTORY.clear();
		dyeAt = 0;
		lastTick = -1;
	}

	/** When you were last hit. */
	private static long hurtAt;

	/** Snapshot once before the redesigned hotbar and inventory HUD draw. */
	public static void prepareHud(Minecraft mc) {
		refreshLevel(mc);
		long now = System.currentTimeMillis();
		if (mc.player != null && mc.player.hurtTime > 0) hurtAt = now;
		// 4.14: in a fight your hotbar shows what is really there - nothing is held back for the reveal
		if (mc.player == null || !enabled() || !Diana.trackingLoot(now) || now - hurtAt < 3_000) {
			INVENTORY.clear();
			return;
		}
		INVENTORY.prepare(mc.player.getInventory(), now, key -> {
			var source = DianaRollLoot.uniqueDrop(key);
			if (source != null && (source.trigger == null || key.equals(source.trigger))) return true;
			for (Roll roll : ROLLS)
				if (now - roll.observedAt <= RECEIPT_MS && roll.mob.pool.contains(key)) return true;
			return false;
		});
	}

	public static ItemStack hudItem(Inventory inventory, int slot, ItemStack stack) {
		return INVENTORY.visible(inventory, slot, stack);
	}

	static void tick(Minecraft mc) {
		refreshLevel(mc);
		long now = System.currentTimeMillis();
		while (!ROLLS.isEmpty() && ROLLS.getFirst().reveals <= now) {
			revealFly(ROLLS.removeFirst()); // the winner leaves the strip and flies into the inventory (asked for)
			lastTick = -1;
		}
		CHAT_REVEALS.values().removeIf(until -> until <= now);
		if (!enabled() || mc.player == null || mc.level == null || !Diana.trackingLoot(now)) {
			NEARBY.clear();
			return;
		}
		scanDeaths(mc, now);
	}

	private static void scanDeaths(Minecraft mc, long now) {
		Set<UUID> present = new HashSet<>();
		for (var entity : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(30),
				e -> e instanceof LivingEntity && e.hasCustomName())) {
			String tag = NameCache.plain(entity);
			var mob = DianaRollLoot.named(tag);
			if (mob == null || mob.trigger != null) continue;
			UUID uuid = entity.getUUID();
			present.add(uuid);
			if (DianaMobs.zeroHealth(tag, mob.name) || (!(entity instanceof ArmorStand) && ((LivingEntity) entity).isDeadOrDying())) {
				recordDeath(uuid, mob, entity.position(), now);
				NEARBY.remove(uuid);
			} else if (entity instanceof ArmorStand && tag.contains("❤")) {
				float hp = DianaMobs.rollHealth(tag, mob.name);
				NEARBY.put(uuid, new Seen(mob, entity.position(), hp > 0 && hp <= .15f, now));
			}
		}
		NEARBY.entrySet().removeIf(entry -> {
			if (present.contains(entry.getKey())) return false;
			Seen seen = entry.getValue();
			if (now - seen.at < 180) return false;
			if (seen.low && now - seen.at <= RECEIPT_MS && mc.player.position().distanceToSqr(seen.pos) <= 24 * 24)
				recordDeath(entry.getKey(), seen.mob, seen.pos, now);
			return true;
		});
		SEEN_DEAD.values().removeIf(at -> now - at > 10_000);
	}

	private static ItemStack icon(String id) {
		ItemStack stack = Icons.of(id);
		if (stack != null && !stack.isEmpty()) return stack;
		return new ItemStack(switch (id) {
			case DianaRewards.CHIMERA, DianaRewards.LOOTING -> Items.ENCHANTED_BOOK;
			case "ENCHANTED_GOLD" -> Items.GOLD_INGOT;
			case "ANCIENT_CLAW", "ENCHANTED_ANCIENT_CLAW" -> Items.BONE;
			case "DYE_MYTHOLOGICAL" -> Items.FIREWORK_STAR;
			case "DAEDALUS_STICK", "FATEFUL_STINGER" -> Items.STICK;
			case "CROWN_OF_GREED" -> Items.GOLDEN_HELMET;
			case "SHIMMERING_WOOL" -> Items.STRING;
			default -> Items.NETHER_STAR;
		});
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (enabled() && mc.player != null && mc.gui.screen() == null && dyeAt > 0 && now >= dyeAt && now < dyeAt + DYE_MS)
			renderDye(g, mc, now); // the special, longer dye reveal (asked for), after the strip is gone
		Roll roll = ROLLS.peekFirst();
		if (!enabled() || roll == null || now < roll.starts || now >= roll.reveals || mc.player == null || mc.gui.screen() != null) return;
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() * .40f;
		float p = Math.min(1f, (now - roll.starts) / (float) (roll.mob.duration - STAND_MS));
		float pos = (1 - (float) Math.pow(1 - p, 4)) * LAND;
		int mid = Math.round(pos);
		if (mid != lastTick && p < 1f) {
			lastTick = mid;
			if (GlassConfig.get().luckSounds) mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), .18f, .9f + .9f * p);
		}
		int rgb = roll.winner == null ? 0xD6DBE6 : Rarity.rgbOf(Icons.tier(roll.winner), 0xFFD25A);
		int accent = p >= 1 ? 0xFF000000 | rgb : 0xE6FFFFFF;
		int mx = Math.round(cx - SLOT / 2f), my = Math.round(cy - SLOT / 2f);
		Glass.outline(g, mx, my, SLOT, SLOT, 6, accent);
		int x0 = Math.round(cx - (HALF + .5f) * SLOT), x1 = Math.round(cx + (HALF + .5f) * SLOT);
		g.enableScissor(x0, Math.round(cy - SLOT), x1, Math.round(cy + SLOT));
		try {
			for (int i = Math.max(0, mid - HALF - 1); i <= Math.min(STRIP - 1, mid + HALF + 1); i++) {
				ItemStack item = roll.strip.get(i);
				if (item.isEmpty()) continue;
				float dx = (i - pos) * SLOT, far = Math.abs(dx) / (HALF * SLOT);
				if (far > 1.15f) continue;
				float scale = (i == LAND && p >= 1 ? 1.55f : 1.25f) * Math.max(.25f, 1 - far * far * .75f);
				g.pose().pushMatrix();
				g.pose().translate(cx + dx, cy);
				g.pose().scale(scale, scale);
				g.item(item, -8, -8);
				g.pose().popMatrix();
			}
		} finally {
			g.disableScissor();
		}
		g.text(mc.font, roll.mob.name, Math.round(cx - mc.font.width(roll.mob.name) / 2f), my - 15, 0xFFFFFFFF, false);
		if (p >= 1) {
			String label = roll.winner == null ? "No loot confirmed" : "+" + roll.amount + " " + roll.name;
			g.text(mc.font, label, Math.round(cx - mc.font.width(label) / 2f), my + SLOT + 8, accent, false);
		}
	}

	private static boolean bigWinner(String id) {
		return switch (Icons.tier(id)) {
			case "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL", "ULTIMATE", "SUPREME" -> true;
			default -> false;
		};
	}

	private static long flightMs(String winner) {
		return bigWinner(winner) ? 2300 : 1550; // matches DropFly.total()
	}

	/** The winning item leaves the strip and flies down into the inventory; the HUD only shows it once this lands (asked for). */
	private static void revealFly(Roll roll) {
		if (roll.winner == null || "DYE_MYTHOLOGICAL".equals(roll.winner)) return; // the dye has its own celebration, no flight
		if (!GlassConfig.get().dropFly) return;
		DropFly.show(icon(roll.winner), "+" + roll.amount + " " + roll.name, roll.mob.name,
				Rarity.rgbOf(Icons.tier(roll.winner), 0xFFD25A), bigWinner(roll.winner));
	}

	/** The special, longer reveal for a real Mythological Dye: pink to purple, pulsing, well after the strip is gone. */
	private static void renderDye(GuiGraphicsExtractor g, Minecraft mc, long now) {
		float t = (now - dyeAt) / (float) DYE_MS;
		float pop = Math.min(1f, (now - dyeAt) / 240f);
		float fade = t > 0.86f ? Math.max(0f, 1 - (t - 0.86f) / 0.14f) : 1f;
		int alpha = Math.round(255 * fade);
		int rgb = Glass.lerp(0xFF4FD0, 0x9B5CFF, (float) (0.5 + 0.5 * Math.sin(now / 190.0)));
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() * 0.32f;
		float scale = 2.6f * (0.55f + 0.45f * pop) * (1f + 0.05f * (float) Math.sin(now / 150.0));
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		g.item(icon("DYE_MYTHOLOGICAL"), -8, -8);
		g.pose().popMatrix();
		String title = "MYTHOLOGICAL DYE";
		g.text(mc.font, title, Math.round(cx - mc.font.width(title) / 2f), Math.round(cy - 8 * scale - 22), Glass.argb(alpha, rgb), false);
		String label = "+" + dyeAmount + " " + (dyeName.isEmpty() ? "Dye" : dyeName) + (dyeMob.isEmpty() ? "" : "  \u00b7  " + dyeMob);
		g.text(mc.font, label, Math.round(cx - mc.font.width(label) / 2f), Math.round(cy + 8 * scale + 10), Glass.argb(alpha, 0xFFFFFF), false);
	}
}
