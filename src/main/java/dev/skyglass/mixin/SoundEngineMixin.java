package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sounds that are left out: the death cry of endermen (zealots die by the hundred). */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void skyglass$mute(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (sound == null) return;
		String path = sound.getIdentifier().getPath();
		dev.skyglass.rift.RiftRun.sound(path, sound);
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.sound(path);
		if (path.equals("block.glass.break") && dev.skyglass.sound.Tones.replaceGlass(sound)) {
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
			return;
		}
		if (dev.skyglass.mining.MetalDetector.mutes(path)) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		if (GlassConfig.get().muteEndermanDeath && path.equals("entity.enderman.death")) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		// 5.2: the noise of your slayer boss fight, when chosen
		if (dev.skyglass.combat.SlayerQuiet.mutes(path)) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		// the corpse ping in a Glacite Mineshaft: the Organ Donor accessory's harp note
		if (GlassConfig.get().muteCorpsePing && path.equals("block.note_block.harp") && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.MINESHAFT)
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		// the phantoms that fall out of trees on Galatea, and the ones of the Critter Safari
		if (GlassConfig.get().mutePhantoms && path.startsWith("entity.phantom.")) {
			dev.skyglass.board.Island is = dev.skyglass.board.BoardReader.island();
			if (is != null && is.foraging() || dev.skyglass.foraging.HuntingEsp.inSafari()) cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		}
	}
}
