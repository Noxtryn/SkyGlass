package dev.skyglass.ai;

import dev.skyglass.SkyGlass;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.screens.Screen;

/**
 * The other AI tools (30.11.2026): SkyAttribute and SkyForge, shipped inside the SkyGlass jar (jar-in-jar) and as their own jars. Each
 * offers a small bridge through the Fabric entrypoint "skyglass" (a {@code Function<Object, Object>}): given a screen it returns its
 * dashboard, given "name" / "version" / "chats" it answers. SkyGlass knows nothing else of them and runs the same without them.
 */
public final class AiTools {
	/** One tool that is there: its mod id and its bridge. */
	public record Tool(String mod, Function<Object, Object> bridge) {
		public String name() {
			Object n = bridge.apply("name");
			return n instanceof String s ? s : mod;
		}

		public String version() {
			Object v = bridge.apply("version");
			return v instanceof String s ? s : "";
		}

		/** Its chats folder (format "skyglass-chat"), or null. */
		public Path chats() {
			Object c = bridge.apply("chats");
			return c instanceof String s ? Path.of(s) : null;
		}

		/**
		 * Its settings for SkyGlass's settings app (the tool's own pages go away when SkyGlass is there): one map per setting with id,
		 * page, group, label, kind (toggle | choice | slider | button), options, min/max/step, get (Supplier), set (Consumer), run
		 * (Runnable), hint. Empty when the tool has none or is too old.
		 */
		@SuppressWarnings("unchecked")
		public java.util.List<java.util.Map<String, Object>> settings() {
			try {
				return bridge.apply("settings") instanceof java.util.List<?> l ? (java.util.List<java.util.Map<String, Object>>) l : java.util.List.of();
			} catch (RuntimeException | LinkageError e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: settings of {} unreadable", mod, e);
				return java.util.List.of();
			}
		}

		/** The tool saves its settings (after each change made in SkyGlass). */
		public void saved() {
			try {
				bridge.apply("settings-saved");
			} catch (RuntimeException | LinkageError e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: {} did not save", mod, e);
			}
		}

		/** Its dashboard; closing it returns to {@code parent}. Null when it cannot be opened. */
		public Screen open(Screen parent) {
			try {
				return bridge.apply(parent) instanceof Screen s ? s : null;
			} catch (RuntimeException | LinkageError e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: {} did not open", mod, e);
				return null;
			}
		}
	}

	private static List<Tool> tools;

	private AiTools() {
	}

	@SuppressWarnings("unchecked")
	public static synchronized List<Tool> all() {
		if (tools == null) {
			List<Tool> out = new ArrayList<>();
			try {
				for (EntrypointContainer<Function> c : FabricLoader.getInstance().getEntrypointContainers("skyglass", Function.class)) {
					String id = c.getProvider().getMetadata().getId();
					if (!id.equals("skyglass")) out.add(new Tool(id, (Function<Object, Object>) c.getEntrypoint()));
				}
			} catch (RuntimeException | LinkageError e) {
				SkyGlass.LOGGER.warn("SkyGlass AI: tools not found", e);
			}
			tools = List.copyOf(out);
		}
		return tools;
	}

	/** The tool with this mod id, or null when it is not there. */
	public static Tool of(String mod) {
		for (Tool t : all()) if (t.mod().equals(mod)) return t;
		return null;
	}

	/** Whether the mod is loaded at all (also an old version without the bridge). */
	public static boolean loaded(String mod) {
		return FabricLoader.getInstance().isModLoaded(mod);
	}
}
