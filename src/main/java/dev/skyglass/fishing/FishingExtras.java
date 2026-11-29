package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/**
 * The smaller fishing helpers: titles for great and outstanding treasure catches, a charged bottle of thunder, the Spirit Mask saving you,
 * a new hotspot near you and the one you fish in going away, running out of air under water (with or without a rod), and - if chosen - other players standing
 * close to your bobber are not drawn.
 */
public final class FishingExtras {
	private FishingExtras() {
	}

	private static final Pattern COINS = Pattern.compile("^\\s*(.*) CATCH! You caught ([\\d,]+) Coins!$");
	private static final Pattern FROZEN = Pattern.compile("^FROZEN TREASURE! You found (.+)!$");
	private static final Pattern TREASURE = Pattern.compile("^\\S*\\s*(GOOD|GREAT|OUTSTANDING) CATCH! You (?:found|caught) (?:an? |\\d+x )?(.+?)!?$");
	private static final Set<java.util.UUID> HOTSPOTS = new HashSet<>();
	private static volatile java.util.List<net.minecraft.world.phys.Vec3> SPOTS = java.util.List.of();

	/** Hotspots in the world: a pink beam and a ring that breathes, visible from afar. */
	public static void emit() {
		if (!GlassConfig.get().fishingHotspots || SPOTS.isEmpty()) return;
		float pulse = dev.skyglass.gui.Fx.full() ? 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 350.0) : 0.85f; // minimal: it stands still
		for (net.minecraft.world.phys.Vec3 at : SPOTS) {
			net.minecraft.world.phys.Vec3 base = new net.minecraft.world.phys.Vec3(at.x, Math.floor(at.y) - 1.0, at.z);
			net.minecraft.gizmos.Gizmos.line(base, base.add(0, 30, 0), ((int) (0xC0 * pulse) << 24) | 0xFF55FF, 4f).setAlwaysOnTop();
			net.minecraft.gizmos.Gizmos.circle(base.add(0, 0.1, 0), 3.5f + pulse, net.minecraft.gizmos.GizmoStyle.strokeAndFill(0xE0FF55FF, 2.5f, ((int) (0x28 * pulse) << 24) | 0xFF55FF)).setAlwaysOnTop();
		}
	}
	private static java.util.UUID mine;
	private static boolean airWarned;
	private static int ticks;
	private static final String SPIRIT_SAVED = "Second Wind Activated! Your Spirit Mask saved your life!";
	/** A cooldown line of an item's lore, as the ability cooldowns read it ("Cooldown: 30s"). */
	private static final Pattern COOLDOWN = Pattern.compile("^Cooldown: (\\d{1,4})s$");
	/** Until when the Spirit Mask's Second Wind is on cooldown (0: not running, or its cooldown was not in the mask's lore). */
	private static long spiritUntil;

	/**
	 * The Spirit Mask saved you (1.57.2): its cooldown is taken from the mask you wear - the "Cooldown: 30s" line of its own lore - so the
	 * board's fishing rows can count it down. No number of SkyGlass's own: a mask whose lore has no such line gives no row.
	 */
	private static void spiritMask() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		net.minecraft.world.item.ItemStack head = mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
		if (head.isEmpty() || !dev.skyglass.util.Rx.noCodes(head.getHoverName().getString()).contains("Spirit Mask")) return;
		for (String line : dev.skyglass.data.ItemUtil.lore(head)) {
			Matcher m = COOLDOWN.matcher(dev.skyglass.util.Rx.noCodes(line).strip());
			if (m.matches()) {
				spiritUntil = System.currentTimeMillis() + Long.parseLong(m.group(1)) * 1000L;
				return;
			}
		}
	}

	/** How long the Spirit Mask's cooldown still runs, in milliseconds (0 when it does not). */
	static long spiritMaskLeft(long now) {
		return Math.max(0, spiritUntil - now);
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(FishingExtras::tick);
	}

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (t.equals(SPIRIT_SAVED) && cfg.fishingBoardRows) spiritMask();
		if (!cfg.fishingAlerts) return;
		Matcher coins = COINS.matcher(t);
		if (coins.matches() && cfg.fishingTreasureTitles) {
			double v = Double.parseDouble(coins.group(2).replace(",", ""));
			if (cfg.fishingMoments && dev.skyglass.gui.LuckShow.on()) { // archived moments: the plain title below
				String tier = coins.group(1).toUpperCase(java.util.Locale.ROOT);
				if (tier.contains("OUTSTANDING")) dev.skyglass.gui.LuckShow.big("OUTSTANDING", "coins from the deep", 0xFF55FF, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT), v, true);
				else dev.skyglass.gui.LuckShow.pop("+" + dev.skyglass.data.Prices.fmt(v) + " coins", 0xFFC93A, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET));
			}
			return;
		}
		Matcher m = TREASURE.matcher(t);
		if (m.matches() && cfg.fishingTreasureTitles && !t.contains(" Shard")) {
			String item = m.group(2).trim();
			if (cfg.fishingMoments && dev.skyglass.gui.LuckShow.on()) { // archived moments: the plain title below
				String id = dev.skyglass.garden.Visitors.idOf(item);
				net.minecraft.world.item.ItemStack pic = dev.skyglass.data.Icons.of(id);
				double v = dev.skyglass.combat.Alerts.worthOf(id);
				String vs = v >= 1 ? "  " + dev.skyglass.data.Prices.fmt(v) : "";
				switch (m.group(1)) {
					case "OUTSTANDING" -> dev.skyglass.gui.LuckShow.big("OUTSTANDING CATCH", item, 0xFF55FF, pic, v, true);
					case "GREAT" -> dev.skyglass.gui.LuckShow.stamp("GREAT CATCH", item + vs, 0xFFAA00, pic);
					default -> dev.skyglass.gui.LuckShow.pop("+ " + item + vs, 0x55FFFF, pic);
				}
			} else if (!m.group(1).equals("GOOD")) {
				boolean out = m.group(1).equals("OUTSTANDING");
				Titles.showInstant(m.group(1) + " CATCH", item, out ? 0xFF55FF : 0xFFAA00);
				ding(out ? 1.2f : 0.9f);
			}
		}
		Matcher fz = FROZEN.matcher(t);
		if (fz.matches() && cfg.fishingMoments) {
			String item = fz.group(1).trim();
			dev.skyglass.gui.LuckShow.pop("+ " + item, 0x9FE7FF, dev.skyglass.data.Icons.byName(item));
		}
		if (t.equals("> Your bottle of thunder has fully charged!")) Titles.showInstant("THUNDER", "bottle fully charged", 0x55FFFF);
		if (t.equals(SPIRIT_SAVED)) Titles.showInstant("SPIRIT MASK", "saved your life", 0xAAAAFF);
		if (t.equals("Automatically picked up the Chum Bucket you left back there!")) Titles.showInstant("CHUM BUCKET", "picked up", 0xC9D3E3);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || ++ticks % 10 != 0) return;
		GlassConfig cfg = GlassConfig.get();
		boolean fishing = mc.player.fishing != null;
		// air: a title once when the bubbles run low under water - while you fish, and on a SkyBlock island also without a rod (diving
		// for Sea Lumies on Galatea). The island is only asked once the air is low
		if (cfg.fishingAirAlert && mc.player.getAirSupply() < 90 && mc.player.isUnderWater()
				&& (fishing || dev.skyglass.board.BoardReader.island() != dev.skyglass.board.Island.UNKNOWN)) {
			if (!airWarned) Titles.showInstant("AIR", "almost out of air", 0x55AAFF);
			airWarned = true;
		} else if (mc.player.getAirSupply() >= mc.player.getMaxAirSupply()) airWarned = false;
		if (!cfg.fishingHotspots) return;
		// hotspots: Hypixel marks them with a tag "HOTSPOT"
		Set<java.util.UUID> seen = new HashSet<>();
		java.util.List<net.minecraft.world.phys.Vec3> spots = new java.util.ArrayList<>();
		java.util.UUID under = null;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(48), x -> x instanceof ArmorStand && x.hasCustomName())) {
			if (!dev.skyglass.world.NameCache.plain(e).contains("HOTSPOT")) continue;
			seen.add(e.getUUID());
			spots.add(e.position());
			if (!HOTSPOTS.contains(e.getUUID()) && fishingRodHeld(mc.player)) {
				Titles.showInstant("HOTSPOT", Math.round(e.distanceTo(mc.player)) + " m away", 0xFF55FF);
				ding(1.4f);
			}
			if (fishing && e.distanceToSqr(mc.player.fishing) < 6 * 6) under = e.getUUID();
		}
		if (mine != null && !seen.contains(mine) && fishingRodHeld(mc.player)) Titles.showInstant("HOTSPOT GONE", "find a new one", 0xFF6A5C);
		mine = under != null ? under : (mine != null && seen.contains(mine) ? mine : null);
		SPOTS = spots;
		HOTSPOTS.clear();
		HOTSPOTS.addAll(seen);
	}

	private static boolean fishingRodHeld(Player p) {
		return p.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem;
	}

	/** Another player standing close to your bobber (they are not drawn when that is chosen). */
	public static boolean hideNearBobber(Entity e) {
		if (!GlassConfig.get().fishingHidePlayersNearBobber || !(e instanceof Player) || e instanceof net.minecraft.client.player.LocalPlayer) return false;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.fishing != null && e.distanceToSqr(mc.player.fishing) < 3 * 3 && !e.getName().getString().isEmpty();
	}

	private static void ding(float pitch) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, pitch);
	}
}
