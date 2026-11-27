package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Your own mob list: every mob whose name tag (or kind, like "Bat") contains one of the names you entered glows in the colour you chose,
 * through walls. The list is edited in its own menu (Settings > Combat > Custom mob ESP).
 */
public final class MobEsp {
	private MobEsp() {
	}

	public static final int[] PALETTE = {0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFF55FF, 0xFFFFFF};

	/** One entry: the name to look for, its colour and whether it is on. */
	public record Entry(String name, int color, boolean on) {
		static Entry parse(String s) {
			String[] p = s.split("\\|");
			int c = 0xFF5555;
			try {
				if (p.length > 1) c = Integer.parseInt(p[1], 16);
			} catch (NumberFormatException ignored) {
			}
			return new Entry(p[0], c, p.length < 3 || !p[2].equals("0"));
		}

		public String store() {
			return name + "|" + String.format(Locale.ROOT, "%06X", color & 0xFFFFFF) + "|" + (on ? "1" : "0");
		}
	}

	public static List<Entry> entries() {
		List<Entry> out = new ArrayList<>();
		for (String s : GlassConfig.get().mobEsp) if (!s.isBlank()) out.add(Entry.parse(s));
		return out;
	}

	public static void save(List<Entry> list) {
		GlassConfig c = GlassConfig.get();
		c.mobEsp.clear();
		for (Entry e : list) c.mobEsp.add(e.store());
		GlassConfig.save();
	}

	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static final java.util.Map<net.minecraft.world.entity.EntityType<?>, String> KIND = new java.util.HashMap<>();
	private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet SPOTTED = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();

	/** A rare one seen for the first time (Littlefoot): a stamp, once per mob. */
	private static void spotted(Entry en, Entity body) {
		if (!en.name().equalsIgnoreCase("Littlefoot") || !SPOTTED.add(body.getId())) return;
		if (SPOTTED.size() > 200) SPOTTED.clear();
		dev.skyglass.gui.LuckShow.stamp("LITTLEFOOT", "spotted - follow the black glow", 0xE8ECF4, dev.skyglass.data.Icons.of("LITTLEFOOT_FLUFF"));
	}
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MobEsp::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || ++ticks % 10 != 0) return;
		List<Entry> list = new ArrayList<>();
		for (Entry e : entries()) if (e.on() && !e.name().isBlank()) list.add(e);
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		if (!list.isEmpty()) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e == mc.player || e.distanceToSqr(mc.player) > 96 * 96) continue;
				if (e instanceof ArmorStand && e.hasCustomName()) {
					String tag = dev.skyglass.world.NameCache.plain(e).toLowerCase(Locale.ROOT);
					for (Entry en : list) {
						if (!tag.contains(en.name().toLowerCase(Locale.ROOT))) continue;
						Entity body = under(mc, e);
						if (body != null) {
							next.put(body.getId(), en.color());
							spotted(en, body);
						}
						break;
					}
				} else if (e instanceof LivingEntity && !next.containsKey(e.getId())) {
					if (e instanceof Player pl && mc.getConnection() != null && mc.getConnection().getPlayerInfo(pl.getUUID()) != null && pl.getUUID().version() == 4) continue;
					String kind = KIND.computeIfAbsent(e.getType(), t -> t.getDescription().getString().toLowerCase(Locale.ROOT));
					String own = e.hasCustomName() ? dev.skyglass.world.NameCache.plain(e).toLowerCase(Locale.ROOT) : "";
					for (Entry en : list) {
						String n = en.name().toLowerCase(Locale.ROOT);
						if (kind.equals(n) || !own.isEmpty() && own.contains(n)) { // its kind, or its own name (a mob named directly)
							next.put(e.getId(), en.color());
							spotted(en, e);
							break;
						}
					}
				}
			}
		}
		glow = next;
	}

	public static int glowColor(Entity e) {
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	public static Entity under(Minecraft mc, Entity tag) {
		Entity best = null;
		double bd = Double.MAX_VALUE;
		Vec3 p = tag.position();
		for (Entity e : mc.level.getEntities(tag, tag.getBoundingBox().inflate(1.5, 4, 1.5), x -> x instanceof LivingEntity && !(x instanceof ArmorStand) && x != mc.player)) {
			if (e instanceof Player pl && mc.getConnection() != null && mc.getConnection().getPlayerInfo(pl.getUUID()) != null && pl.getUUID().version() == 4) continue;
			double dx = e.getX() - p.x, dz = e.getZ() - p.z;
			double d = dx * dx + dz * dz + Math.abs(e.getY() - p.y) * 0.05;
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}
}
