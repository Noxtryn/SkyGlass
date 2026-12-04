package dev.skyglass.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.skyglass.gui.VisualShader;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(PostPass.class)
public abstract class VisualPostPassMixin {
	@Shadow @Final private RenderPipeline pipeline;

	@ModifyArg(method = "<init>", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/GpuDevice;createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;"), // #mc26.2
			//#mc26.3 target = "Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"),
			index = 1)
	private int skyglass$writableVisualUniform(int usage) {
		boolean ours = VisualShader.FRAGMENT.equals(pipeline.getFragmentShader()); // #mc26.2
		//#mc26.3 boolean ours = pipeline.getShaders().containsValue(VisualShader.FRAGMENT);
		return ours ? usage | GpuBuffer.USAGE_COPY_DST : usage;
	}
}
