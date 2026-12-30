package dev.skyglass.dungeon;

import dev.skyglass.combat.MobEsp;
import dev.skyglass.combat.WandRadius;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.NameCache;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The soft cheats of the two boss fights (26.12.2026, asked for; only the cheat edition has this class): the Professor's four Guardians glow, each in its own
 * colour, and a ring lies where his TNT and Livid's potions come down, before they do. {@link DungeonEsp} asks it; the rest of Livid's is in {@link LividEsp}.
 */
final class BossEsp {
	private BossEsp() {
	}

	private static final String[] GUARDIANS = {"Chaos Guardian", "Healthy Guardian", "Reinforced Guardian", "Laser Guardian"};
	private static final int[] COLOURS = {0xB45CFF, 0x5CF08A, 0xFFC94A, 0xFF5C5C};
	private static final double TNT = 3, SPLASH = 4;

	private record Drop(Entity from, Vec3 at, double radius, int argb) {
	}

	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static List<Drop> drops = List.of();
	private static int ticks = dev.skyglass.pace.Beat.phase();

	static void tick(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		boolean professor = Professor.fighting(), livid = Livid.fighting();
		if (!professor && !livid || mc.level == null || mc.player == null || !dev.skyglass.world.Soft.on()) {
			if (!glow.isEmpty()) glow = new Int2IntOpenHashMap();
			drops = List.of();
			LividEsp.stop();
			return;
		}
		if (livid) LividEsp.tick(mc);
		else LividEsp.stop();
		if (++ticks % 5 == 0) guardians(mc, professor && c.guardianGlow);
		List<Drop> next = new ArrayList<>();
		if (professor && c.tntRings || livid && c.potionRings) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (professor && c.tntRings && (e instanceof PrimedTnt || e instanceof FallingBlockEntity f && f.getBlockState().is(Blocks.TNT))) add(mc, next, e, 0.98, TNT, 0xFFFF7A3D);
				else if (livid && c.potionRings && e instanceof AbstractThrownPotion) add(mc, next, e, 0.99, SPLASH, 0xFFFF5CC8);
			}
		}
		drops = next;
	}

	private static void add(Minecraft mc, List<Drop> to, Entity e, double drag, double radius, int argb) {
		Vec3 at = BossFights.land(e.position(), e.getDeltaMovement(), drag, e.getGravity(), 100, (a, b) -> {
			HitResult h = mc.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
			return h.getType() == HitResult.Type.MISS ? null : h.getLocation();
		});
		if (at != null) to.add(new Drop(e, at, radius, argb));
	}

	private static void guardians(Minecraft mc, boolean on) {
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		if (on) for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
			String s = NameCache.plain(e);
			for (int i = 0; i < GUARDIANS.length; i++) {
				if (!s.contains(GUARDIANS[i])) continue;
				Entity body = MobEsp.under(mc, e);
				if (body != null) next.put(body.getId(), COLOURS[i]);
			}
		}
		glow = next;
	}

	static int glowColor(Entity e) {
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	static void emit() {
		for (Drop d : drops) if (!EspLive.gone(d.from)) WandRadius.ring(d.at.add(0, 0.08, 0), d.radius, d.argb);
		Minecraft mc = Minecraft.getInstance();
		if (Livid.fighting() && mc.player != null && dev.skyglass.world.Soft.on()) LividEsp.emit(mc);
	}
}
