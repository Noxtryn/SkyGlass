package dev.skyglass.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.Addons;
import dev.skyglass.garden.FarmKeys;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
	private static void skyglass$routeInput(InputConstants.Key key, Consumer<KeyMapping> action, CallbackInfo ci) {
		List<KeyMapping> bound = MAP.get(key);
		List<KeyMapping> routed = FarmKeys.route(key, bound);
		List<KeyMapping> mappings = routed == null ? bound : routed;
		KeyMapping suppressed = null;
		if (mappings != null && Addons.any()
				&& key.getType() == InputConstants.Type.MOUSE && key.getValue() == InputConstants.MOUSE_BUTTON_LEFT) {
			Minecraft mc = Minecraft.getInstance();
			if (mappings.contains(mc.options.keyAttack) && Addons.ownsAttackKey(mc)) suppressed = mc.options.keyAttack;
		}
		if (routed == null && suppressed == null) return;
		// Filter press, release and queued clicks for attack alone. The miner sets its KeyMapping directly.
		for (KeyMapping m : mappings) if (m != suppressed) action.accept(m);
		ci.cancel();
	}
}
