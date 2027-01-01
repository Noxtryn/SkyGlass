package dev.skyglass.gui;

import com.mojang.blaze3d.buffers.GpuBuffer; // #mc26.2
//#mc26.3 import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.mixin.PostChainAccessor;
import dev.skyglass.mixin.PostPassAccessor;
import java.util.Arrays;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryStack;

public final class VisualShader {
	private static final Identifier ID = Identifier.fromNamespaceAndPath("skyglass", "visuals");
	public static final Identifier FRAGMENT = Identifier.fromNamespaceAndPath("skyglass", "post/visuals");
	private static final Set<Identifier> TARGETS = Set.of(PostChain.MAIN_TARGET_ID);
	private static final String CONFIG = "SkyGlassVisuals";
	private static final long WORLD_SETTLE_NS = 250_000_000L;
	private static final float[] values = new float[12], uploaded = new float[12];
	private static final BooleanSupplier EXTERNAL_SHADER = irisCheck();
	private static float lastYaw, lastPitch;
	private static long lastFrame;
	private static ClientLevel readyLevel;
	private static long readyAfter;
	private static boolean runThisFrame;
	private static Vec3 lastPosition;
	private static int lastWidth, lastHeight;
	private static GpuBuffer lastBuffer;
	private static PostChain failedChain;
	private static boolean failedLoad;

	private VisualShader() { }

	/** Called before extracting the frame, including frames that never render a level. */
	public static void beginFrame(Minecraft mc, boolean renderLevel) {
		runThisFrame = false;
		if (!GlassConfig.get().visualShader) {
			failedChain = null;
			failedLoad = false;
			resetWorld();
			return;
		}
		var connection = mc.getConnection();
		if (mc.level == null || mc.player == null || mc.player.level() != mc.level
				|| connection == null || !connection.hasClientLoaded()
				|| mc.gui.overlay() != null || mc.gui.screen() instanceof LevelLoadingScreen
				|| mc.gui.screen() instanceof ProgressScreen) {
			resetWorld();
			return;
		}
		long now = System.nanoTime();
		if (readyLevel != mc.level) {
			resetWorld();
			readyLevel = mc.level;
			readyAfter = now + WORLD_SETTLE_NS;
		}
		runThisFrame = renderLevel && now - readyAfter >= 0;
	}

	private static void resetWorld() {
		readyLevel = null;
		lastFrame = 0;
		lastPosition = null;
		lastBuffer = null;
	}

	public static void render(GameRenderer renderer, GraphicsResourceAllocator resources) {
		if (!runThisFrame || failedLoad) return;
		Minecraft mc = Minecraft.getInstance();
		var target = renderer.mainRenderTarget();
		boolean other = renderer.currentPostEffect() != null; // #mc26.2
		//#mc26.3 boolean other = renderer.spectatedEntityPostEffect() != null;
		if (other || EXTERNAL_SHADER.getAsBoolean() || !renderer.mainCamera().isInitialized()
				|| target == null || target.getDepthTextureView() == null || target.width < 2 || target.height < 2) {
			lastFrame = 0;
			return;
		}
		PostChain chain = null;
		try {
			chain = mc.getShaderManager().getPostChain(ID, TARGETS);
			if (chain == null || chain == failedChain) return;
			var uniforms = ((PostPassAccessor) (Object) ((PostChainAccessor) (Object) chain).skyglass$passes().getFirst()).skyglass$uniforms();
			GpuBuffer buffer = uniforms.get(CONFIG);
			if (buffer == null || buffer.isClosed() || (buffer.usage() & GpuBuffer.USAGE_COPY_DST) == 0)
				throw new IllegalStateException("Visual shader uniform buffer is unavailable");
			updateValues(GlassConfig.get(), renderer, target.width, target.height);
			upload(buffer);
			chain.process(target, resources);
		} catch (RuntimeException e) {
			failedChain = chain;
			failedLoad = chain == null;
			lastFrame = 0;
			SkyGlass.LOGGER.warn("SkyGlass visual shader paused after a render failure", e);
		}
	}

	private static void updateValues(GlassConfig cfg, GameRenderer renderer, int width, int height) {
		var camera = renderer.mainCamera();
		long now = System.nanoTime();
		float yaw = camera.yRot(), pitch = camera.xRot();
		Vec3 position = camera.position();
		float blurX = 0, blurY = 0;
		float dyaw = Mth.wrapDegrees(yaw - lastYaw), dpitch = pitch - lastPitch;
		if (lastFrame != 0 && now - lastFrame < 100_000_000L
				&& width == lastWidth && height == lastHeight && lastPosition != null && position.distanceToSqr(lastPosition) < 9
				&& Math.abs(dyaw) <= 35 && Math.abs(dpitch) <= 30) {
			float frameScale = Math.clamp(16_666_667f / Math.max(1, now - lastFrame), .25f, 3f);
			float amount = safe(cfg.visualMotionBlur, 0, 1, 0) * frameScale / 100f;
			float aspect = width / (float) height;
			blurX = dyaw * amount / aspect;
			blurY = dpitch * amount;
			float length = (float) Math.hypot(blurX * aspect, blurY);
			float max = safe(cfg.visualBlurRadius, .004f, .05f, .022f);
			if (length > max) {
				blurX *= max / length;
				blurY *= max / length;
			}
		}
		lastFrame = now;
		lastYaw = yaw;
		lastPitch = pitch;
		lastPosition = position;
		lastWidth = width;
		lastHeight = height;
		values[0] = safe(cfg.visualSaturation, 0, 2, 1);
		values[1] = safe(cfg.visualContrast, .65f, 1.55f, 1);
		values[2] = safe(cfg.visualExposure, -1, 1, 0);
		values[3] = safe(cfg.visualTemperature, -1, 1, 0);
		values[4] = blurX;
		values[5] = blurY;
		values[6] = safe(cfg.visualBlurEdge, 0, 1, .8f);
		values[7] = Math.clamp(cfg.visualBlurQuality, 0, 2);
		values[8] = safe(cfg.visualVibrance, 0, 1, 0);
		values[9] = safe(cfg.visualVignette, 0, .6f, 0);
		values[10] = safe(cfg.visualSharpen, 0, .6f, 0);
	}

	private static float safe(float value, float min, float max, float fallback) {
		return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
	}

	private static void upload(GpuBuffer buffer) {
		if (buffer == lastBuffer && Arrays.equals(values, uploaded)) return;
		try (var stack = MemoryStack.stackPush()) {
			var data = stack.malloc(48);
			for (float value : values) data.putFloat(value);
			data.flip();
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
			lastBuffer = buffer;
			System.arraycopy(values, 0, uploaded, 0, values.length);
		}
	}

	/** An Iris shader pack draws the world. */
	public static boolean externalShader() {
		return EXTERNAL_SHADER.getAsBoolean();
	}

	private static BooleanSupplier irisCheck() {
		if (!FabricLoader.getInstance().isModLoaded("iris")) return () -> false;
		try {
			Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			var instance = type.getMethod("getInstance").invoke(null);
			var active = type.getMethod("isShaderPackInUse");
			return () -> {
				try {
					return Boolean.TRUE.equals(active.invoke(instance));
				} catch (ReflectiveOperationException e) {
					return true;
				}
			};
		} catch (ReflectiveOperationException | LinkageError e) {
			return () -> true;
		}
	}
}
