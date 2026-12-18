package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;

public final class Flowstate {
	private static final long TIMEOUT = 10000L;
	private static final int CAP = 200;
	private static final Flowstate.Streak STREAK = new Flowstate.Streak();
	private static Object world;
	private static Object data;
	private static String uuid = "";
	private static String item = "";
	private static int slot = -1;
	private static int tier;
	private static BlockPos target;
	private static BlockState original;
	private static long aimedAt;

	private Flowstate() {
	}

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(Flowstate::tick);
	}

	private static void tick(Minecraft mc) {
		if (GlassConfig.get().flowstateBoard && mc.player != null && mc.level != null && PickaxeAbility.miningIsland()) {
			ItemStack held = mc.player.getMainHandItem();
			CustomData nextData = (CustomData)held.get(DataComponents.CUSTOM_DATA);
			int nextSlot = mc.player.getInventory().getSelectedSlot();
			if (world != mc.level || slot != nextSlot || data != nextData) {
				String nextUuid = SbKey.uuidOf(held);
				String nextItem = SbKey.idOf(held);
				CompoundTag tag = SbKey.data(held);
				int nextTier = tag == null ? 0 : tag.getCompoundOrEmpty("enchantments").getIntOr("ultimate_flowstate", 0);
				if (world != mc.level || slot != nextSlot || !item.equals(nextItem) || !uuid.equals(nextUuid) || tier != nextTier) {
					resetStreak();
				}

				world = mc.level;
				slot = nextSlot;
				data = nextData;
				uuid = nextUuid;
				item = nextItem;
				tier = nextTier >= 1 && nextTier <= 3 ? nextTier : 0;
			}

			if (tier != 0 && mc.gui.screen() == null && mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
				BlockState state = mc.level.getBlockState(hit.getBlockPos());
				if (!state.isAir() && !state.is(Blocks.BEDROCK)) {
					target = hit.getBlockPos().immutable();
					original = state;
					aimedAt = System.currentTimeMillis();
				}
			}
		} else {
			clear();
		}
	}

	public static void changed(BlockPos pos, BlockState state) {
		if (tier != 0 && pos.equals(target) && state.getBlock() != original.getBlock()) {
			target = null;
			long now = System.currentTimeMillis();
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == world
				&& mc.player != null
				&& mc.player.getInventory().getSelectedSlot() == slot
				&& now - aimedAt <= 750L
				&& (state.isAir() || state.is(Blocks.BEDROCK))) {
				STREAK.mined(now);
			}
		}
	}

	public static String line() {
		if (tier != 0 && GlassConfig.get().flowstateBoard) {
			long now = System.currentTimeMillis();
			int count = STREAK.count(now);
			return count == 0 ? "" : "≈ +" + STREAK.speed(tier, now) + " speed · " + count + "/200 · " + (STREAK.left(now) + 999L) / 1000L + "s";
		} else {
			return "";
		}
	}

	private static void resetStreak() {
		target = null;
		STREAK.reset();
	}

	private static void clear() {
		if (world != null) {
			resetStreak();
			world = null;
			data = null;
			slot = -1;
			tier = 0;
		}
	}

	static final class Streak {
		private long last;
		private int count;

		void mined(long now) {
			this.count = Math.min(200, this.count(now) + 1);
			this.last = now;
		}

		void reset() {
			this.count = 0;
		}

		int count(long now) {
			return now - this.last < 10000L ? this.count : 0;
		}

		int speed(int level, long now) {
			return this.count(now) * level;
		}

		long left(long now) {
			return this.count(now) == 0 ? 0L : 10000L - (now - this.last);
		}
	}
}
