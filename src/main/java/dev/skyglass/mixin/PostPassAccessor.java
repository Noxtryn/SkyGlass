package dev.skyglass.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.util.Map;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PostPass.class)
public interface PostPassAccessor {
	@Accessor("customUniforms")
	Map<String, GpuBuffer> skyglass$uniforms();
}
