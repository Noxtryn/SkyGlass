package dev.skyglass.world;

import com.mojang.blaze3d.buffers.GpuBuffer; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline; // #mc26.2
//#mc26.3= import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#mc26.4 import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.PrimitiveTopology; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.systems.RenderPass; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.VisualShader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;

/**
 * SkyGlass's own sky (1.1.2027, asked for): one clear, light blue day on every island and at every hour, without clouds and stars. It takes
 * the place of the whole sky step, so a pack's sky rests meanwhile; the fog takes the colour of its foot, and the light is that of noon.
 * The colours are in shaders/core/clear_sky.fsh. Only on your screen. It rests with an Iris shader pack, and after a failure the game's own
 * sky is back.
 */
public final class ClearSky {
	/** The foot of the sky per depth, as in the shader (FOOT). */
	static final int[] HORIZON = {0xC5E9F1, 0xAFDDEB, 0x90C5DA};
	private static final int VERTICES = 36;
	private static final RenderPipeline[] PIPELINES = new RenderPipeline[HORIZON.length];
	private static GpuBuffer cube;
	private static boolean failed;

	private ClearSky() { }

	public static boolean on() {
		return GlassConfig.get().clearSky && !failed && !VisualShader.externalShader();
	}

	static int depth() {
		return Math.clamp(GlassConfig.get().clearSkyDepth, 0, HORIZON.length - 1);
	}

	/** The colour of the fog in the open air; under water, in lava and while blind it stays the game's. */
	public static void fog(Vector4f color) {
		int air = Mood.air();
		if (air < 0 && (!on() || Mood.underground())) return; // under the ground there is no sky to melt into
		Minecraft mc = Minecraft.getInstance();
		var camera = mc.gameRenderer.mainCamera();
		FogType in = camera.getFluidInCamera(); // #mc<26.4
		//#mc26.4 FogType in = camera.getFogType();
		if (in == FogType.WATER || in == FogType.LAVA || in == FogType.POWDER_SNOW) return;
		if (camera.entity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return;
		int c = air >= 0 ? air : HORIZON[depth()];
		color.set((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, color.w);
	}

	// #mc<26.4
	/** The sky step of its own pass; false: nothing was drawn, and the game's sky comes back with the next frame. */
	public static void draw() {
		var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "SkyGlass sky",
				target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			draw(pass);
		} catch (RuntimeException e) {
			fail(e);
		}
	}
	// #end

	/** Into a pass that is open already. */
	public static void draw(RenderPass pass) {
		try {
			RenderPipeline sky = pipeline(depth());
			var place = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(1, 1, 1, 1));
			pass.setPipeline(sky); // #mc26.2
			//#mc26.3= pass.setPipeline(RenderSystem.getCompiledPipeline(sky));
			//#mc26.4 pass.setPipeline(RenderSystem.getCompiledPipeline(sky, pass.activeSubpass()));
			pass.setUniform("DynamicTransforms", place);
			pass.setVertexBuffer(0, cube().slice());
			pass.draw(VERTICES, 1, 0, 0);
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	private static void fail(RuntimeException e) {
		failed = true;
		SkyGlass.LOGGER.warn("SkyGlass sky paused after a render failure", e);
	}

	private static RenderPipeline pipeline(int depth) {
		RenderPipeline p = PIPELINES[depth];
		if (p != null) return p;
		Identifier shader = Identifier.fromNamespaceAndPath("skyglass", "core/clear_sky");
		p = RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath("skyglass", "pipeline/clear_sky_" + depth))
				.withVertexShader(shader).withFragmentShader(shader).withShaderDefine("SKY_DEPTH", depth)
				.withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION) // #mc26.2
				//#mc26.3 .withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withVertexBinding(0, DefaultVertexFormat.POSITION).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false)
				//#mc26.3 .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT)
				.build();
		if (!RenderSystem.getDevice().precompilePipeline(p).isValid()) throw new IllegalStateException("The sky's shader does not compile"); // #mc26.2
		return PIPELINES[depth] = p;
	}

	private static GpuBuffer cube() {
		if (cube == null || cube.isClosed()) cube = RenderSystem.getDevice().createBuffer(() -> "SkyGlass sky", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, box(100));
		return cube;
	}

	/** A box around you, two triangles a side. */
	static ByteBuffer box(float r) {
		ByteBuffer b = ByteBuffer.allocateDirect(VERTICES * 3 * Float.BYTES).order(ByteOrder.nativeOrder());
		float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
		for (int axis = 0; axis < 3; axis++) for (int end = -1; end <= 1; end += 2) for (float[] c : corners) {
			float[] p = new float[3];
			p[axis] = end;
			p[(axis + 1) % 3] = c[0];
			p[(axis + 2) % 3] = c[1];
			for (float v : p) b.putFloat(v * r);
		}
		return b.flip();
	}
}
