package dev.skyglass.fishing;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.FairySouls;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;

public final class ThunderSparks {
	private static final String SKIN = "7b3328d3e9d710420322555b17239307f12270adf81bf63afc50faa04b5c06e1";
	private static final WeakHashMap<Object, Boolean> MATCHES = new WeakHashMap<>();
	private static List<ArmorStand> nearby = List.of();
	private static Object world;

	private ThunderSparks() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ThunderSparks::tick);
	}

	private static boolean enabled(Minecraft mc) {
		return GlassConfig.get().thunderSparks && mc.level != null && mc.player != null && BoardReader.island() == Island.CRIMSON;
	}

	private static void tick(Minecraft mc) {
		if (!enabled(mc) || world != mc.level) {
			nearby = List.of();
			world = mc.level;
		}

		if (enabled(mc) && mc.player.tickCount % 4 == 0) {
			List<ArmorStand> found = new ArrayList<>();

			for (Entity entity : mc.level.entitiesForRendering()) {
				if (entity instanceof ArmorStand stand && stand.distanceToSqr(mc.player) <= 576.0 && carriesSpark(stand)) {
					found.add(stand);
				}
			}

			nearby = found;
		}
	}

	private static boolean isSpark(ItemStack item) {
		ResolvableProfile profile = (ResolvableProfile)item.get(DataComponents.PROFILE);
		return profile != null
			&& MATCHES.computeIfAbsent(profile, key -> "7b3328d3e9d710420322555b17239307f12270adf81bf63afc50faa04b5c06e1".equals(FairySouls.texture(item)));
	}

	private static boolean carriesSpark(ArmorStand stand) {
		return isSpark(stand.getItemBySlot(EquipmentSlot.HEAD)) || isSpark(stand.getMainHandItem()) || isSpark(stand.getOffhandItem());
	}

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		if (!nearby.isEmpty() && mc.level == world && enabled(mc)) {
			for (ArmorStand spark : nearby) {
				if (!spark.isRemoved() && spark.isAlive() && carriesSpark(spark)) {
					double x = spark.getX();
					double y = spark.getY();
					double z = spark.getZ();
					Gizmos.cuboid(new AABB(x - 0.25, y, z - 0.25, x + 0.25, y + 0.7, z + 0.25), GizmoStyle.strokeAndFill(-7806977, 2.0F, 1082712063));
				}
			}
		}
	}
}
