package dev.skyglass.mixin;

import dev.skyglass.gui.BossBars;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss bars (and SkyBlock's event / objective banners) as glass capsules, see {@link BossBars}. */
@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin implements BossBars.Access {
	@Shadow
	@Final
	private Map<UUID, LerpingBossEvent> events;

	@Override
	public Collection<LerpingBossEvent> skyglass$events() {
		return events.values();
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyglass$glass(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!BossBars.active()) return;
		BossBars.render(graphics, events.values());
		ci.cancel();
	}
}
