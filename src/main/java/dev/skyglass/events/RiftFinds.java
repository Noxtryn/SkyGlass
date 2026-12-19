package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.util.Pk;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.NameCache;
import dev.skyglass.rift.RiftHeads;
import dev.skyglass.world.Soft;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import dev.skyglass.rift.RiftLight;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class RiftFinds {
	private static final int ANIMAL = 8191851;
	private static final int VERMIN = 16747084;
	private static final int READY = 16734830;
	private static final int WAITING = 10134453;
	private static final int BUSH = 13667583;
	private static final int ORB = 16744416;
	private static final Pattern RESPAWN = Pattern.compile("^Respawn (?:(\\d+)m)?(?:(\\d+)s)? \\(or click!\\)$");
	private static final long BUSH_MS = 1200L;
	private static final long ORB_MS = 400L;
	private static boolean here;
	private static String tool = "";
	private static ClientLevel level;
	private static int ticks;
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static final Map<BlockPos, Long> EFFIGIES = new HashMap<>();
	private static final List<RiftFinds.Cloud> CLOUDS = new ArrayList<>();
	private static Vec3 boss, ichor;
	private static BlockPos bush;
	private static long bushAt;

	private RiftFinds() {
	}

	static int effigy(String tag) {
		String t = tag.strip();
		if (t.equals("Break it!")) {
			return 0;
		} else {
			Matcher m = RESPAWN.matcher(t);
			return m.matches() && (m.group(1) != null || m.group(2) != null)
				? (m.group(1) == null ? 0 : Integer.parseInt(m.group(1)) * 60) + (m.group(2) == null ? 0 : Integer.parseInt(m.group(2)))
				: -1;
		}
	}

	static boolean orbLike(int particles, long ageMs) {
		if (ageMs < 500L) {
			return false;
		} else {
			double perSecond = particles * 1000.0 / ageMs;
			return perSecond >= 50.0 && perSecond <= 100.0;
		}
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(RiftFinds::tick);
	}

	private static void reset() {
		glow.clear();
		boss = ichor = null;
		EFFIGIES.clear();
		dev.skyglass.rift.RiftMarks.clear();
		CLOUDS.clear();
		bush = null;
		tool = "";
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 5 == 0) {
			if (mc.level != level) {
				level = mc.level;
				reset();
			}

			boolean active = mc.player != null && mc.level != null && Soft.on() && BoardReader.island() == Island.RIFT && !BoardReader.isDemo();
			if (here && !active) {
				reset();
			}

			here = active;
			if (here) {
				GlassConfig c = GlassConfig.get();
				String id = SbKey.idOf(mc.player.getMainHandItem());
				tool = id == null ? "" : id;
				boss = ichor = null;
				Vec3 me = mc.player.position();
				Map<String, List<Vec3>> goals = new HashMap<>();
				var board = BoardReader.state();
				boolean puff = c.riftPuffGlow && board != null && board.location.toLowerCase(java.util.Locale.ROOT).contains("mountaintop");
				boolean hook = tool.equals("LARVA_HOOK") || tool.equals("EMPTY_ODONATA_BOTTLE");
				boolean vacuum = tool.equals("TURBOMAX_VACUUM");
				boolean animals = hook && c.riftAnimals || vacuum && c.riftVermin;
				Int2IntOpenHashMap next = new Int2IntOpenHashMap();

				if (animals || puff || c.riftEffigies || c.riftBacte || c.riftTargets || c.riftBlood || c.riftVolt || c.riftIchorLine || c.riftPunchcard) {
					long ms = System.currentTimeMillis();
					double range = Math.max(8, c.espRange);

					for (Entity e : mc.level.entitiesForRendering()) {
						if (!(e.distanceToSqr(mc.player) > range * range)) {
							if (e instanceof ArmorStand a) {
								RiftHeads kind = RiftHeads.identify(a.getItemBySlot(EquipmentSlot.HEAD));
								if (kind == RiftHeads.OTHER) kind = RiftHeads.identify(a.getItemBySlot(EquipmentSlot.MAINHAND));
								int tint = kind.color(hook && c.riftAnimals, vacuum && c.riftVermin, c.riftBlood, c.riftVolt);
								if (c.riftIchorLine && kind == RiftHeads.BLOOD_ICHOR && (ichor == null || ichor.distanceToSqr(me) > a.distanceToSqr(mc.player)))
									ichor = a.position().add(0, 1, 0);
								if (tint >= 0) next.put(a.getId(), tint);
								if (a.hasCustomName()) {
									String tag = NameCache.plain(a).strip();
									if (c.riftIchorLine && tag.contains("Bloodfiend") && (boss == null || boss.distanceToSqr(me) > a.distanceToSqr(mc.player)))
										boss = a.position();
									if (c.riftIchorLine && tag.contains("Blood Ichor") && ichor == null) ichor = a.position();
									int rgb = dev.skyglass.rift.RiftLogic.target(tag, c.riftBacte, c.riftTargets, c.riftBlood);
									if (puff && dev.skyglass.rift.RiftSignals.isPuff(tag)) {
										rgb = 0x79E6FF;
										goals.computeIfAbsent("puff", k -> new ArrayList<>()).add(a.position());
									}
									if (c.riftBacte && tag.contains("Blobbercyst"))
										goals.computeIfAbsent("blob", k -> new ArrayList<>()).add(a.position());
									if (tint < 0 && rgb >= 0) next.put(a.getId(), rgb);
									int s = c.riftEffigies ? effigy(tag) : -1;
									if (s >= 0) {
										EFFIGIES.put(a.blockPosition(), ms + s * 1000L);
									}
								}
							} else if (e instanceof net.minecraft.world.entity.player.Player p && dev.skyglass.rift.RiftQuests.unpunched(p)) {
								next.put(e.getId(), 0xFF8FD8);
							} else if (vacuum && animals && e instanceof Silverfish) {
								next.put(e.getId(), 16747084);
							}
						}
					}

				}

				glow = next;
				// #full
				long now = System.currentTimeMillis();
				if (c.riftBerberis && bush != null && now - bushAt < 1200)
					goals.put("berberis", List.of(Vec3.atCenterOf(bush)));
				if (c.riftEffigies) goals.put("effigy", EFFIGIES.entrySet().stream()
						.filter(e -> e.getValue() <= now).map(e -> Vec3.atCenterOf(e.getKey())).toList());
				if (c.riftOrbs) goals.put("orb", CLOUDS.stream().filter(o -> now - o.last <= 400 && orbLike(o.count, o.last - o.since))
						.map(o -> o.at).toList());
				dev.skyglass.rift.RiftMarks.tick(mc, tool, goals);
				// #end
			}
		}
	}

	public static int glowColor(Entity e) {
		return !glow.isEmpty() && !EspLive.gone(e) ? glow.getOrDefault(e.getId(), -1) : -1;
	}

	public static void onParticle(ClientboundLevelParticlesPacket p) {
		if (here) {
			GlassConfig c = GlassConfig.get();
			ParticleType<?> type = Pk.particle(p).getType();
			long now = System.currentTimeMillis();
			if (type == ParticleTypes.FIREWORK && c.riftBerberis && tool.equals("FARMING_WAND")) {
				BlockPos at = BlockPos.containing(Pk.x(p), Pk.y(p), Pk.z(p));
				Minecraft mc = Minecraft.getInstance();
				if (mc.level == null || mc.player == null || mc.player.distanceToSqr(Vec3.atCenterOf(at)) > 400.0) {
					return;
				}

				if (!mc.level.getBlockState(at.below()).is(Blocks.FARMLAND)) {
					return;
				}

				bush = at;
				bushAt = now;
			} else if (type == ParticleTypes.ENTITY_EFFECT && c.riftOrbs) {
				Vec3 atx = new Vec3(Pk.x(p), Pk.y(p), Pk.z(p));
				CLOUDS.removeIf(ox -> now - ox.last > 400L);
				RiftFinds.Cloud near = null;

				for (RiftFinds.Cloud o : CLOUDS) {
					if (o.at.distanceToSqr(atx) < 4.0) {
						near = o;
					}
				}

				if (near == null) {
					if (CLOUDS.size() > 100) {
						return;
					}

					near = new RiftFinds.Cloud(atx, now);
					CLOUDS.add(near);
				}

				near.last = now;
				near.count++;
			}
		}
	}

	public static void onChat(String plain) {
		if (here && plain.startsWith("ORB! Picked up ")) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) {
				CLOUDS.removeIf(o -> o.at.distanceToSqr(mc.player.position()) < 25.0);
			}
		}
	}

	public static void changed(BlockPos pos) {
		if (bush != null && pos.equals(bush)) {
			bush = null;
		}
	}

	public static void emit() {
		if (here) {
			long now = System.currentTimeMillis();
			GlassConfig c = GlassConfig.get();
			if (c.riftBerberis && bush != null && now - bushAt < 1200L) {
				RiftLight.halo(Vec3.atCenterOf(bush), .44, BUSH, true);
			}

			if (c.riftIchorLine && boss != null && ichor != null && boss.distanceToSqr(ichor) <= 32 * 32) {
				RiftLight.ribbon(boss, ichor, 0xFF688F, false);
				RiftLight.halo(ichor, .48, 0xFF688F, true);
			}
			if (c.riftOrbs) {
				for (RiftFinds.Cloud o : CLOUDS) {
					if (now - o.last <= 400L && orbLike(o.count, o.last - o.since)) {
						RiftLight.halo(o.at, .35, ORB, true);
					}
				}
			}

			if (c.riftEffigies) {
				for (Entry<BlockPos, Long> e : EFFIGIES.entrySet()) {
					long left = (e.getValue() - now) / 1000L;
					boolean ready = left <= 0L;
					int rgb = ready ? 16734830 : 10134453;
					Vec3 at = Vec3.atCenterOf((Vec3i)e.getKey());
					if (ready) {
						RiftLight.halo(at, .56, rgb, true);
					}

					String text = ready ? "Effigy" : left / 60L + ":" + (left % 60L < 10L ? "0" : "") + left % 60L;
					Gizmos.billboardText(text, at.add(0.0, 1.2, 0.0), Style.forColorAndCentered(0xFF000000 | rgb).withScale(0.6F)).setAlwaysOnTop();
				}
			}
		}
	}

	private static final class Cloud {
		final Vec3 at;
		final long since;
		long last;
		int count;

		Cloud(Vec3 at, long now) {
			this.at = at;
			this.since = this.last = now;
		}
	}
}
