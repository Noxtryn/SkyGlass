package dev.skyglass.map;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.look.Easel;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.client.resources.model.ClientItemInfoLoader;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResourcesBuilder;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.state.BlockState;

/** Minecraft's own block models and textures, read from its jar the way the game does it: so what the map makes of real blocks can be tested without the game. */
final class BlockModels {
	private static Map<BlockState, BlockStateModel> models;
	private static ResourceManager files;

	private BlockModels() {
	}

	/** How all blocks look from above, with Minecraft's own textures. */
	static BlockTops tops() {
		return new BlockTops(models()::get, BlockColors.createDefault(), files);
	}

	private static synchronized Map<BlockState, BlockStateModel> models() {
		try {
			if (models == null) load();
		} catch (ReflectiveOperationException | IOException e) {
			throw new IllegalStateException(e);
		}
		return models;
	}

	/** A game that knows its blocks: for {@link BlockWorld}, which asks it for them. */
	static void into(Minecraft mc) {
		var set = new BlockStateModelSet(models(), models().values().iterator().next());
		var manager = Easel.bare(ModelManager.class);
		Easel.set(ModelManager.class, manager, "blockStateModelSet", set);
		Easel.set(Minecraft.class, mc, "modelManager", manager);
		Easel.set(Minecraft.class, mc, "blockColors", BlockColors.createDefault());
		var resources = Easel.bare(ReloadableResourceManager.class);
		Easel.set(ReloadableResourceManager.class, resources, "resources", files);
		Easel.set(Minecraft.class, mc, "resourceManager", resources);
	}

	@SuppressWarnings("unchecked")
	private static void load() throws ReflectiveOperationException, IOException {
		var jar = new VanillaPackResourcesBuilder().exposeNamespace("minecraft").pushJarResources()
				.build(new PackLocationInfo("vanilla", Component.literal("Minecraft"), PackSource.BUILT_IN, Optional.empty()));
		files = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(jar)); // #mc<26.3
		//#mc26.3 files = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(jar.fullResources()));
		Executor here = Runnable::run;
		var states = BlockStateModelLoader.loadBlockStates(files, here).join();
		Method read = ModelManager.class.getDeclaredMethod("loadBlockModels", ResourceManager.class, Executor.class);
		read.setAccessible(true);
		var plain = ((CompletableFuture<Map<Identifier, ?>>) read.invoke(null, files, here)).join();
		Method resolve = ModelManager.class.getDeclaredMethod("discoverModelDependencies", Map.class, BlockStateModelLoader.LoadedModels.class, ClientItemInfoLoader.LoadedClientInfos.class);
		resolve.setAccessible(true);
		Object all = resolve.invoke(null, plain, states, new ClientItemInfoLoader.LoadedClientInfos(Map.of()));
		Method missing = all.getClass().getDeclaredMethod("missing"), resolved = all.getClass().getDeclaredMethod("models");
		missing.setAccessible(true);
		resolved.setAccessible(true);
		models = new ModelBakery(null, null, null, states.models(), Map.of(), (Map<Identifier, ResolvedModel>) resolved.invoke(all), (ResolvedModel) missing.invoke(all))
				.bakeModels(baker(), here).join().blockStateModels();
	}

	private static MaterialBaker baker() throws IOException {
		Map<Identifier, TextureAtlasSprite> sprites = new HashMap<>();
		for (Map.Entry<Identifier, Resource> e : files.listResources("textures/block", id -> id.getPath().endsWith(".png")).entrySet()) {
			String path = e.getKey().getPath();
			try (InputStream in = e.getValue().open()) {
				NativeImage img = NativeImage.read(in);
				int size = Math.min(img.getWidth(), img.getHeight()); // the frames of a moving one lie below each other
				Identifier id = e.getKey().withPath(path.substring("textures/".length(), path.length() - ".png".length()));
				sprites.put(id, sprite(new SpriteContents(id, new FrameSize(size, size), img)));
			}
		}
		var sheet = new SpriteLoader.Preparations(16, 16, 0, sprite(MissingTextureAtlasSprite.create()), sprites, CompletableFuture.completedFuture(null));
		//#mc26.3 return new MaterialBaker(sheet, sheet);
		// #mc<26.3
		return new MaterialBaker(sheet.missing()) {
			@Override
			protected Material.Baked bake(Material m) {
				return bakeForAtlas(m, sheet);
			}
		};
		// #end
	}

	/** Each on a sheet of its own. */
	private static TextureAtlasSprite sprite(SpriteContents of) {
		return new TextureAtlasSprite(TextureAtlas.LOCATION_BLOCKS, of, of.width(), of.height(), 0, 0, 0) {
		};
	}
}
