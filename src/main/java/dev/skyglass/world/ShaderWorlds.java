package dev.skyglass.world;

import dev.skyglass.pace.Beat;
import com.mojang.blaze3d.platform.FramerateLimitTracker.FramerateThrottleReason;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * A warp that does not wait for the shader (25.12.2026, asked for). Iris builds a shader pack anew for every kind of world - most islands, the Crimson Isle (a nether),
 * the End - and only once you are there: with a big pack the game then stands still for five to eight seconds. The second time takes a blink, because Iris and the
 * graphics driver know the programs by then. So every kind is built once before you need it: while the game loads, and after a change of the pack or its options as
 * soon as you look away from the game. What was built that way is thrown away at once, nothing lies on the graphics card twice.
 * <p>
 * Called is only what Iris does itself when the world changes, in the same order. Without Iris, or with one that looks different inside, nothing happens here.
 */
public final class ShaderWorlds {
	private ShaderWorlds() {
	}

	/** The kinds of worlds a pack can have files of its own for. */
	private static final List<String> KINDS = List.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");
	/** So long you have to look away before the game may stand still for a shader (ticks), and so long it goes on after each one, for the server's sake. */
	static final int AWAY = 100, REST = 40;
	/** A slow graphics card and a big pack: after so long the loading screen does not wait for another world, that one comes later (ms). */
	private static final long LOADING = 15_000;

	private static WeakReference<Object> pack = new WeakReference<>(null);
	private static final Set<String> ready = new HashSet<>();
	private static int away, rest;
	private static long loaded;
	private static Shaders iris;
	private static boolean looked;

	/** What is asked of Iris; the tests put their own in its place. */
	interface Shaders {
		/** The pack in use - another object after every change of it or of its options; null: none. */
		Object pack() throws ReflectiveOperationException;

		/** The kind of world Iris cares for itself right now. */
		String here() throws ReflectiveOperationException;

		/** Whether the pack has the same files for both: then there is nothing to build. */
		boolean same(String a, String b) throws ReflectiveOperationException;

		/** Builds the shader for a kind of world and throws it away again; afterwards everything is as before. */
		void build(String kind) throws ReflectiveOperationException;
	}

	public static boolean possible() {
		return FabricLoader.getInstance().isModLoaded("iris");
	}

	public static void init() {
		if (possible()) Beat.end("world.ShaderWorlds", ShaderWorlds::tick);
	}

	private static void tick(Minecraft mc) {
		if (looked && iris == null || !GlassConfig.get().shaderWorlds) return;
		try {
			if (!looked) {
				looked = true;
				iris = new Iris();
			}
			boolean loading = mc.gui.overlay() != null;
			String kind = next(iris, loading && loaded < LOADING, !mc.isWindowActive() || asleep(mc.getFramerateLimitTracker().getThrottleReason()));
			if (kind == null) return;
			long since = System.nanoTime();
			iris.build(kind);
			long took = (System.nanoTime() - since) / 1_000_000;
			if (loading) loaded += took;
			SkyGlass.LOGGER.info("Shader ready for {} after {} ms", kind, took);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			iris = null; // another Iris than the ones known: it does what it always did
			SkyGlass.LOGGER.warn("Shaders are not built ahead: {}", String.valueOf(e.getCause() == null ? e : e.getCause()));
		}
	}

	/** Nobody at the keyboard, or nothing to see of the window: the game itself draws fewer pictures then. */
	private static boolean asleep(FramerateThrottleReason reason) {
		return reason == FramerateThrottleReason.SHORT_AFK || reason == FramerateThrottleReason.LONG_AFK || reason == FramerateThrottleReason.WINDOW_ICONIFIED;
	}

	/** The kind of world to build in this tick, null for none. One at a time: at once while the game loads, otherwise only while you look away. */
	static String next(Shaders iris, boolean loading, boolean lookAway) throws ReflectiveOperationException {
		away = lookAway ? away + 1 : 0;
		if (rest > 0) rest--;
		Object now = iris.pack();
		if (now != pack.get()) {
			pack = new WeakReference<>(now);
			ready.clear();
		}
		if (now == null || ready.containsAll(KINDS)) return null;
		String here = iris.here();
		ready.add(here);
		if (!loading && (away < AWAY || rest > 0)) return null;
		for (String kind : KINDS) if (ready.add(kind) && !iris.same(here, kind)) {
			rest = REST;
			return kind;
		}
		return null;
	}

	/** Iris itself, by the names of its methods: SkyGlass is built without it. */
	private static final class Iris implements Shaders {
		private final Method manager, current, dimension, programs, built, destroy, prepare;
		private final Constructor<?> id;
		private final Field error, fallback;

		Iris() throws ReflectiveOperationException {
			Class<?> main = Class.forName("net.irisshaders.iris.Iris");
			manager = main.getMethod("getPipelineManager");
			current = main.getMethod("getCurrentPack");
			dimension = main.getMethod("getCurrentDimension");
			Class<?> name = dimension.getReturnType();
			id = name.getConstructor(String.class);
			programs = Class.forName("net.irisshaders.iris.shaderpack.ShaderPack").getMethod("getProgramSet", name);
			built = manager.getReturnType().getMethod("getPipelineNullable");
			destroy = manager.getReturnType().getMethod("destroyPipeline");
			prepare = manager.getReturnType().getMethod("preparePipeline", name);
			error = main.getDeclaredField("storedError");
			fallback = main.getDeclaredField("fallback");
			error.setAccessible(true);
			fallback.setAccessible(true);
		}

		@Override
		public Object pack() throws ReflectiveOperationException {
			return manager.invoke(null) == null ? null : ((Optional<?>) current.invoke(null)).orElse(null);
		}

		@Override
		public String here() throws ReflectiveOperationException {
			Object here = dimension.invoke(null);
			return here == null ? KINDS.getFirst() : here.toString(); // before the first world of all; Iris begins with this one, too
		}

		@Override
		public boolean same(String a, String b) throws ReflectiveOperationException {
			Object pack = pack();
			return pack == null || programs.invoke(pack, id.newInstance(a)) == programs.invoke(pack, id.newInstance(b));
		}

		@Override
		public void build(String kind) throws ReflectiveOperationException {
			Object all = manager.invoke(null), home = dimension.invoke(null);
			boolean was = home != null && built.invoke(all) != null; // while the game loads there is none yet, and Iris builds its own when it needs it
			Object failed = error.get(null), instead = fallback.get(null);
			destroy.invoke(all);
			try {
				prepare.invoke(all, id.newInstance(kind));
			} finally {
				destroy.invoke(all);
				error.set(null, failed); // a pack that is broken only there: Iris says so when you get there, as ever
				fallback.set(null, instead);
				if (was) prepare.invoke(all, home);
			}
		}
	}
}
