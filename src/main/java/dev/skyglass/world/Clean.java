package dev.skyglass.world;

import dev.skyglass.config.GlassConfig;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * The cleaner screen's world part (General > Cleaner screen), each behind its own switch and all off unless chosen:
 * <ul>
 * <li>entities farther away than a chosen distance are not drawn - what SkyGlass outlines (ESP) stays;</li>
 * <li>invisible armor stands that show nothing (no name tag, nothing worn or held) are not drawn;</li>
 * <li>the name tags over pets are not drawn;</li>
 * <li>lightning bolts are not drawn (the sky's flicker is stopped in ClientLevelMixin);</li>
 * <li>particles by kind: explosions, smoke and flames, hits, potion swirls.</li>
 * </ul>
 * Only what is drawn changes: the entities and the particle packets are still there for everything that reads them.
 */
public final class Clean {
	private Clean() {
	}

	/** Whether this entity is left out of the picture (asked for every entity in every frame: only field reads and one distance). */
	public static boolean hides(Entity e) {
		GlassConfig c = GlassConfig.get();
		if (c.hideLightning && e instanceof LightningBolt) return true;
		if (e instanceof ArmorStand stand) {
			if ((c.hideEmptyStands || c.visualRenderOptimizer) && empty(stand) && !Minecraft.getInstance().shouldEntityAppearGlowing(e)) return true;
			if (c.hidePetTags && stand.isCustomNameVisible() && petTag(NameCache.plain(stand))) return true;
		}
		if (!c.hideFarEntities && !c.visualRenderOptimizer) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || e == mc.player || e == mc.player.getVehicle() || e == mc.player.fishing) return false;
		double r = c.hideFarEntities ? c.farEntityRange : 64;
		if (mc.player.distanceToSqr(e) <= r * r) return false;
		return !mc.shouldEntityAppearGlowing(e); // an outline of SkyGlass (or the server's) is wanted from far away
	}

	/** An armor stand that draws nothing: invisible, no name tag shown, nothing worn or held. */
	private static boolean empty(ArmorStand s) {
		if (!s.isInvisible() || s.isCustomNameVisible()) return false;
		for (EquipmentSlot slot : EquipmentSlot.VALUES) if (!s.getItemBySlot(slot).isEmpty()) return false;
		return true;
	}

	/** "[Lv100] Steve's Golden Dragon": a level, an owner, and no health (a mob's tag ends with its health and a heart). */
	static boolean petTag(String plain) {
		if (!plain.startsWith("[Lv")) return false;
		int close = plain.indexOf("] ");
		if (close < 4 || close > 9) return false;
		return plain.indexOf('❤') < 0 && (plain.indexOf("'s ", close) > 0 || plain.indexOf("' ", close) > 0);
	}

	// ------------------------------------------------------------------------------------------------ particles

	private static final byte NONE = 0, EXPLOSION = 1, SMOKE = 2, HIT = 3, EFFECT = 4;
	/** Every particle type's group, by the type itself (made on first use: the registry is filled by then). */
	private static Map<ParticleType<?>, Byte> groups;

	private static byte groupOf(String path) {
		return switch (path) {
			case "explosion", "explosion_emitter", "poof", "flash", "gust", "small_gust", "gust_emitter_large", "gust_emitter_small" -> EXPLOSION;
			case "smoke", "large_smoke", "white_smoke", "campfire_cosy_smoke", "campfire_signal_smoke", "flame", "small_flame", "soul_fire_flame", "lava", "ash", "white_ash" -> SMOKE;
			case "crit", "enchanted_hit", "damage_indicator", "sweep_attack" -> HIT;
			case "entity_effect", "effect", "instant_effect", "witch" -> EFFECT;
			default -> NONE;
		};
	}

	/** Whether a particle of this kind is not made at all (asked once per particle: a look-up by its type). */
	public static boolean hidesParticle(ParticleOptions options) {
		GlassConfig c = GlassConfig.get();
		if (!(c.visualRenderOptimizer || c.hideExplosionParticles || c.hideSmokeParticles || c.hideHitParticles || c.hideEffectParticles) || options == null) return false;
		Map<ParticleType<?>, Byte> g = groups;
		if (g == null) {
			g = new IdentityHashMap<>();
			for (ParticleType<?> t : BuiltInRegistries.PARTICLE_TYPE) {
				Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(t);
				byte group = id == null ? NONE : groupOf(id.getPath());
				if (group != NONE) g.put(t, group);
			}
			groups = g;
		}
		Byte group = g.get(options.getType());
		if (group == null) return false;
		return switch (group) {
			case EXPLOSION -> c.hideExplosionParticles || c.visualRenderOptimizer;
			case SMOKE -> c.hideSmokeParticles;
			case HIT -> c.hideHitParticles;
			case EFFECT -> c.hideEffectParticles;
			default -> false;
		};
	}

	// ------------------------------------------------------------------------------------------------ hand

	/**
	 * Whether the item in your hand is still "the same item" although its data changed (a drill's fuel, a cooldown or counter in its
	 * text): the same SkyBlock item by its own uuid, or by its id for items without one. Then the hand does not dip.
	 */
	public static boolean sameItem(net.minecraft.world.item.ItemStack was, net.minecraft.world.item.ItemStack now) {
		if (!GlassConfig.get().steadyHand || was == null || now == null || was.isEmpty() || now.isEmpty() || was.getItem() != now.getItem()) return false;
		String a = dev.skyglass.data.SbKey.uuidOf(was), b = dev.skyglass.data.SbKey.uuidOf(now);
		if (!a.isEmpty() || !b.isEmpty()) return a.equals(b);
		String id = dev.skyglass.data.SbKey.idOf(now);
		return !id.isEmpty() && id.equals(dev.skyglass.data.SbKey.idOf(was));
	}
}
