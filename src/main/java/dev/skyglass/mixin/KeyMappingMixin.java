package dev.skyglass.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.garden.FarmKeys;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Your own keys while you farm (6.12.2026, see {@link dev.skyglass.garden.FarmKeys}): where the game hands a pressed or released key to
 * the actions bound to it, the farming keys are asked first. Nothing changes while they are not in use.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
	@Shadow
	@Final
	private static Map<InputConstants.Key, List<KeyMapping>> MAP;

	@Inject(method = "forAllKeyMappings", at = @At("HEAD"), cancellable = true)
	private static void skyglass$farmKeys(InputConstants.Key key, Consumer<KeyMapping> action, CallbackInfo ci) {
		List<KeyMapping> routed = FarmKeys.route(key, MAP.get(key));
		if (routed == null) return; // as always
		for (KeyMapping m : routed) action.accept(m);
		ci.cancel();
	}
}
