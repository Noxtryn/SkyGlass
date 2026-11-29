package dev.skyglass.mixin;

import java.util.Set;
import net.minecraft.client.multiplayer.ClientDebugSubscriber;
import net.minecraft.util.debug.DebugSubscription;
import net.minecraft.util.debugchart.RemoteDebugSampleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.56.11: asks the server for its tick times (what F3's TPS chart shows) while the FPS / Ping / TPS bar is on, so the bar shows the
 * server's real TPS. The server sends them only to operators; for everyone else it changes nothing.
 */
@Mixin(ClientDebugSubscriber.class)
public abstract class ClientDebugSubscriberMixin {
	@Inject(method = "requestedSubscriptions", at = @At("RETURN"), cancellable = true)
	private void skyglass$tickTime(CallbackInfoReturnable<Set<DebugSubscription<?>>> cir) {
		if (!dev.skyglass.gui.StatsHud.wantsTickSamples()) return;
		DebugSubscription<?> tick = RemoteDebugSampleType.TICK_TIME.subscription();
		Set<DebugSubscription<?>> set = cir.getReturnValue();
		if (set.contains(tick)) return;
		Set<DebugSubscription<?>> more = new it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet<>(set);
		more.add(tick);
		cir.setReturnValue(more);
	}
}
