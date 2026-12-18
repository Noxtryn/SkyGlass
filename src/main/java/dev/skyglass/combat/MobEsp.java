package dev.skyglass.combat;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.NameCache;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.debug.DebugLog;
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
		dev.skyglass.gui.LuckShow.alert("LITTLEFOOT", "spotted - follow the black glow", 0xE8ECF4);
	}
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(MobEsp::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player != null && mc.level != null && ++ticks % 10 == 0) {
			List<MobEsp.Entry> list = new ArrayList<>();

			for (MobEsp.Entry e : entries()) {
				if (e.on() && !e.name().isBlank()) {
					list.add(e);
				}
			}

			if (GlassConfig.get().jerryGlow) {
				list.addAll(JERRYS);
			}

			if (GlassConfig.get().areaBossGlow) {
				list.addAll(AREA_BOSSES);
			}

			Int2IntOpenHashMap next = new Int2IntOpenHashMap();
			StringBuilder dbg = DebugLog.on && DebugLog.due("mobesp") ? new StringBuilder() : null;
			int dbgSeen = 0;
			int dbgTags = 0;
			int dbgLiving = 0;
			int dbgMatches = 0;
			int dbgNoBody = 0;
			if (DebugLog.on) {
				DebugLog.hit("combat.MobEsp.scan");
			}

			if (!list.isEmpty()) {
				for (Entity ex : mc.level.entitiesForRendering()) {
					if (ex != mc.player && !(ex.distanceToSqr(mc.player) > 9216.0)) {
						dbgSeen++;
						if (ex instanceof ArmorStand && ex.hasCustomName()) {
							dbgTags++;
							String tag = NameCache.plain(ex).toLowerCase(Locale.ROOT);

							for (MobEsp.Entry en : list) {
								if (tag.contains(en.name().toLowerCase(Locale.ROOT))) {
									Entity body = under(mc, ex);
									if (DebugLog.on) {
										DebugLog.hit("combat.MobEsp.match");
									}

									if (dbg != null && dbgMatches++ < 12) {
										dbg.append(
											String.format(
												Locale.ROOT,
												"%n  tag \"%s\" #%d %.1fm matches \"%s\" -> body %s",
												tag,
												ex.getId(),
												Math.sqrt(ex.distanceToSqr(mc.player)),
												en.name(),
												body == null
													? "NONE (no living entity within 1.5 blocks sideways / 4 up and down of the tag): nothing glows"
													: BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).getPath() + " #" + body.getId() + debugGlow(mc, body)
											)
										);
									}

									if (body == null) {
										dbgNoBody++;
									}

									if (body != null) {
										next.put(body.getId(), en.color());
										spotted(en, body);
									}
									break;
								}
							}
						} else if (ex instanceof LivingEntity
							&& !next.containsKey(ex.getId())
							&& !(ex instanceof Player pl && mc.getConnection() != null && mc.getConnection().getPlayerInfo(pl.getUUID()) != null && pl.getUUID().version() == 4)) {
							dbgLiving++;
							String kind = KIND.computeIfAbsent(ex.getType(), t -> t.getDescription().getString().toLowerCase(Locale.ROOT));
							String own = ex.hasCustomName() ? NameCache.plain(ex).toLowerCase(Locale.ROOT) : "";

							for (MobEsp.Entry enx : list) {
								String n = enx.name().toLowerCase(Locale.ROOT);
								if (kind.equals(n) || !own.isEmpty() && own.contains(n)) {
									if (DebugLog.on) {
										DebugLog.hit("combat.MobEsp.match");
									}

									if (dbg != null && dbgMatches++ < 12) {
										dbg.append(
											String.format(
												Locale.ROOT,
												"%n  mob %s \"%s\" #%d %.1fm matches \"%s\" by its %s%s",
												kind,
												own,
												ex.getId(),
												Math.sqrt(ex.distanceToSqr(mc.player)),
												enx.name(),
												kind.equals(n) ? "kind" : "own name",
												debugGlow(mc, ex)
											)
										);
									}

									next.put(ex.getId(), enx.color());
									spotted(enx, ex);
									break;
								}
							}
						}
					}
				}
			}

			glow = next;
			if (dbg != null) {
				StringBuilder head = new StringBuilder(
					"list="
						+ GlassConfig.get().mobEsp
						+ " active="
						+ list.size()
						+ " espRange="
						+ GlassConfig.get().espRange
						+ " (scan reaches 96, an outline shows only within espRange) looked at: entities="
						+ dbgSeen
						+ " nameTags="
						+ dbgTags
						+ " otherLiving="
						+ dbgLiving
						+ " matches="
						+ dbgMatches
						+ " tagsWithoutBody="
						+ dbgNoBody
						+ " glowing="
						+ next.size()
				);
				if (list.isEmpty()) {
					head.append("  NOTHING TO DO: no entry is switched on");
				} else if (dbgMatches == 0 && dbgTags > 0 && dbgRound++ % 10 == 0) {
					int n = 0;

					for (Entity exx : mc.level.entitiesForRendering()) {
						if (exx instanceof ArmorStand && exx.hasCustomName() && !(exx.distanceToSqr(mc.player) > 1600.0)) {
							if (n++ >= 10) {
								break;
							}

							head.append(String.format(Locale.ROOT, "%n  no match: tag \"%s\" %.1fm", NameCache.plain(exx), Math.sqrt(exx.distanceToSqr(mc.player))));
						}
					}
				}

				String text = head.append((CharSequence)dbg).toString();
				long now = System.currentTimeMillis();
				if (!text.equals(dbgLast) || now - dbgLastAt > 10000L) {
					dbgLast = text;
					dbgLastAt = now;
					DebugLog.log("mesp", text);
				}
			}
		}
	}

	private static String dbgLast = "";
	private static long dbgLastAt;
	private static int dbgRound;

	/** For the debug recording: whether the body really shows an outline, and if not, what stops it. */
	private static String debugGlow(Minecraft mc, Entity body) {
		double d = Math.sqrt(body.distanceToSqr(mc.player));
		int range = GlassConfig.get().espRange;
		if (dev.skyglass.world.EspLive.gone(body)) return " - NO outline: EspLive.gone (dead, removed or health <= 0: health=" + (body instanceof LivingEntity le ? le.getHealth() : -1) + ")";
		if (d > range) return String.format(Locale.ROOT, " - NO outline: %.1fm away, espRange is %d", d, range);
		if (body.isInvisible()) return " - outline asked for, but the body is invisible";
		return " - outline asked for";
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

	private static final List<MobEsp.Entry> JERRYS = List.of(
		new MobEsp.Entry("Green Jerry", 5635925, true),
		new MobEsp.Entry("Blue Jerry", 6065407, true),
		new MobEsp.Entry("Purple Jerry", 12868863, true),
		new MobEsp.Entry("Golden Jerry", 16755200, true)
	);

	private static final List<MobEsp.Entry> AREA_BOSSES = List.of(
		new MobEsp.Entry("Golden Ghoul", 16770140, true),
		new MobEsp.Entry("Old Wolf", 16755200, true),
		new MobEsp.Entry("Soul of the Alpha", 16755200, true),
		new MobEsp.Entry("Voidling Extremist", 16744416, true),
		new MobEsp.Entry("Millennia-Aged Blaze", 16734798, true)
	);
}
