package dev.skyglass.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 27.12.2026, only in the cheat edition: how long a second W still starts the sprint. The small steps of seal/BallWalk are no double tap of yours. */
@Mixin(LocalPlayer.class)
public interface SprintTapAccessor {
	@Accessor("sprintTriggerTime")
	void skyglass$sprintTap(int ticks);
}
