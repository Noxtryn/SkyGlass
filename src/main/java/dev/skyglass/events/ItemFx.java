package dev.skyglass.events;

import java.util.ArrayList;
import java.util.List;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A small pulse when you use one of Diana's items, so a dig, a heal or a hit shows at a glance:
 * <ul>
 * <li>the spade (Ancestral / Archaic / Deific): a warm-and-cool ring at your feet - the fire and frost of the dig;
 * <li>the healing wands (Healing, Restoration, Mending): a soft green ring that rises from you;
 * <li>the Florid Zombie Sword and the Daedalus blades (Blade, Axe): a short spark on what you hit.
 * </ul>
 * SkyGlass draws them itself (the kind of line the Etherwarp preview uses), so they are there with "Particles: Minimal" and no other mod
 * takes them away. They follow {@code Look > Effects}: the full pulse with "Full", a single quiet one with "Minimal", nothing with "Off".
 * Nothing is kept from frame to frame - a pulse is its time and place alone, so it costs no tick, never leaves one behind, and is as smooth
 * as the frame rate.
 */
public final class ItemFx {
	private ItemFx() {
	}

	private enum Kind { HEAL, SPADE, BLADE }

	/** One pulse: where it is, which kind (its colour and shape), rich (Full) or a flash (Minimal), when it began. */
	private record Pulse(double x, double y, double z, Kind kind, boolean rich, long at) {
	}

	private static final List<Pulse> PULSES = new ArrayList<>(8);
	private static final long LIFE = 520, FLASH = 260; // ms: the full pulse, the Minimal flash

	public static void init() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (level.isClientSide() && player == mc.player) {
				ItemStack st = player.getItemInHand(hand);
				Kind k = st.isEmpty() ? null : useKind(SbKey.idOf(st));
				if (k != null) add(player.getEyePosition(1.0f), k);
			}
			return InteractionResult.PASS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			if (level.isClientSide() && player == mc.player) {
				ItemStack st = player.getItemInHand(hand);
				if (!st.isEmpty() && isBlade(SbKey.idOf(st))) add(entity.position().add(0, 1.0, 0), Kind.BLADE);
			}
			return InteractionResult.PASS;
		});
	}

	/** The pulse a right-click gives, or {@code null} for anything else. */
	private static Kind useKind(String id) {
		if (id == null) return null;
		if (id.equals("WAND_OF_HEALING") || id.equals("WAND_OF_RESTORATION") || id.equals("WAND_OF_MENDING")) return Kind.HEAL;
		if (id.endsWith("_SPADE") && (id.startsWith("ANCESTRAL") || id.startsWith("ARCHAIC") || id.startsWith("DEIFIC"))) return Kind.SPADE;
		return null;
	}

	private static boolean isBlade(String id) {
		return "FLORID_ZOMBIE_SWORD".equals(id) || "DAEDALUS_BLADE".equals(id) || "DAEDALUS_AXE".equals(id);
	}

	private static void add(Vec3 at, Kind kind) {
		if (Fx.none() || !GlassConfig.get().itemFx) return;
		long now = System.currentTimeMillis();
		PULSES.removeIf(p -> now - p.at() > LIFE);
		if (PULSES.size() < 12) PULSES.add(new Pulse(at.x, at.y, at.z, kind, Fx.full(), now));
	}

	/** Once per frame, while the gizmos are collected ({@code LevelRendererMixin}). */
	public static void emit() {
		if (PULSES.isEmpty()) return;
		long now = System.currentTimeMillis();
		PULSES.removeIf(p -> now - p.at() > (p.rich() ? LIFE : FLASH));
		if (PULSES.isEmpty() || Minecraft.getInstance().level == null) return;
		for (Pulse p : PULSES) draw(p, now);
	}

	private static void draw(Pulse p, long now) {
		double life = p.rich() ? LIFE : FLASH;
		double t = Math.min(1.0, (now - p.at()) / life); // 0 at the start, 1 when it is gone
		double ease = 1 - (1 - t) * (1 - t); // slows towards the end
		int a = (int) Math.round((p.rich() ? 180 : 110) * (1 - t)); // fades out
		if (a <= 4) return;
		switch (p.kind()) {
			case HEAL -> { // a green ring rising from the feet
				double y = p.y() - 1.62 + ease * 1.25, half = lerp(0.3, 0.95, ease);
				box(p.x(), y, p.z(), half, 0.06, a << 24 | 0x6BE07A, p.rich() ? 2.2f : 1.6f);
				if (p.rich()) box(p.x(), y + 0.25, p.z(), half * 0.7, 0.05, (a * 3 / 5) << 24 | 0xCFF6D6, 1.6f);
			}
			case SPADE -> { // warm, then cool: fire and frost at the feet
				double y = p.y() - 1.5, half = lerp(0.35, 1.1, ease);
				box(p.x(), y, p.z(), half, 0.5, a << 24 | 0xFFB24D, p.rich() ? 2.4f : 1.8f);
				if (p.rich()) box(p.x(), y + 0.1, p.z(), half * 0.62, 0.4, (a * 3 / 5) << 24 | 0x8AD8FF, 1.8f);
			}
			case BLADE -> { // a short spark on what you hit
				double h = lerp(0.25, 0.85, ease);
				box(p.x(), p.y(), p.z(), h, h, a << 24 | 0xD8B24B, p.rich() ? 2.6f : 1.9f);
			}
		}
	}

	private static void box(double x, double y, double z, double half, double halfH, int argb, float width) {
		Gizmos.cuboid(new AABB(x - half, y - halfH, z - half, x + half, y + halfH, z + half), GizmoStyle.stroke(argb, width));
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}
}
