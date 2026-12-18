package dev.skyglass.hud;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Pictures;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

public final class GifHud {
	static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("skyglass-gifs");
	static final List<GifHud> items = new ArrayList<>();
	static String status = "";
	private static boolean initialized;
	private static final Gson JSON = new Gson();
	private static final int LIMIT = 16777216;
	private static final Queue<Runnable> jobs = new ArrayDeque<>();
	private static boolean busy;
	UUID key = UUID.randomUUID();
	double x = 0.5;
	double y = 0.5;
	int w = 96;
	int h = 96;
	int rotation;
	int opacity = 100;
	boolean flipX;
	boolean flipY;
	transient GifFrames animation;
	private transient Pictures.Canvas texture;
	private transient int frame = -1;
	private transient long start;
	transient boolean failed;

	static void init() {
		if (!initialized) {
			initialized = true;
			Path file = DIR.resolve("layout.json");
			if (Files.exists(file)) {
				try {
					for (GifHud gif : (GifHud[])JSON.fromJson(Files.readString(file), GifHud[].class)) {
						if (gif != null && gif.key != null && items.size() < 12) {
							items.add(gif);
							gif.load(null);
						}
					}
				} catch (Exception var5) {
					status = "Cannot read GIF layout";
				}
			}
		}
	}

	static boolean save() {
		try {
			Files.createDirectories(DIR);
			Files.writeString(DIR.resolve("layout.tmp"), JSON.toJson(items));
			Files.move(DIR.resolve("layout.tmp"), DIR.resolve("layout.json"), StandardCopyOption.REPLACE_EXISTING);
			return true;
		} catch (IOException var1) {
			status = "Cannot save GIF layout";
			return false;
		}
	}

	private Path file() {
		return DIR.resolve(this.key + ".gif");
	}

	private Identifier id() {
		return Identifier.fromNamespaceAndPath("skyglass", "gif/" + this.key);
	}

	void remove() {
		items.remove(this);
		Pictures.drop(this.id());
		if (save()) {
			try {
				Files.deleteIfExists(this.file());
			} catch (IOException var2) {
				status = "Cannot delete cached GIF";
			}
		}
	}

	private InputStream open(String source) throws IOException {
		if (source == null) {
			return Files.newInputStream(this.file());
		} else if (!source.startsWith("https://") && !source.startsWith("http://")) {
			Path path = Path.of(source);
			if (!Files.isRegularFile(path)) {
				throw new IOException("Missing file");
			} else {
				return Files.newInputStream(path);
			}
		} else {
			HttpURLConnection connection = (HttpURLConnection)URI.create(source).toURL().openConnection();
			connection.setConnectTimeout(7000);
			connection.setReadTimeout(10000);
			return connection.getInputStream();
		}
	}

	private static void next() {
		if (!busy && !jobs.isEmpty()) {
			busy = true;
			jobs.remove().run();
		}
	}

	void load(String source) {
		jobs.add(() -> {
			long used = items.stream().map(i -> i.animation).filter(Objects::nonNull).mapToLong(a -> (long)a.width * a.height * a.frames.size()).sum();
			status = "Loading GIF...";
			CompletableFuture.<GifFrames>supplyAsync(() -> {
				try {
					GifFrames var7;
					try (InputStream input = this.open(source)) {
						byte[] data = input.readNBytes(16777217);
						if (data.length > 16777216) {
							throw new IOException("File too large");
						}

						GifFrames result = new GifFrames(data, 50331648L - used);
						if (source != null) {
							Files.createDirectories(DIR);
							Files.write(this.file(), data);
						}

						var7 = result;
					}

					return var7;
				} catch (Exception var10) {
					return null;
				}
			}).whenComplete((result, error) -> Minecraft.getInstance().execute(() -> {
				busy = false;
				status = "";
				if (!items.contains(this)) {
					try {
						Files.deleteIfExists(this.file());
					} catch (IOException var4) {
					}
				} else if (result == null) {
					this.failed = true;
					status = "Check GIF, URL or size (16 MiB / 192 MiB decoded total)";
					if (source != null) {
						items.remove(this);
					}
				} else {
					this.animation = result;
					this.start = System.nanoTime();
					if (source != null) {
						this.w = Math.max(4, 112 * result.width / Math.max(result.width, result.height));
						this.h = Math.max(4, 112 * result.height / Math.max(result.width, result.height));
						save();
					}
				}

				next();
			}));
		});
		next();
	}

	int bw() {
		return this.rotation % 2 == 0 ? this.w : this.h;
	}

	int bh() {
		return this.rotation % 2 == 0 ? this.h : this.w;
	}

	int left(int width) {
		return (int)Math.round(this.x * (width - this.bw()));
	}

	int top(int height) {
		return (int)Math.round(this.y * (height - this.bh()));
	}

	public static void render(GuiGraphicsExtractor g) {
		if (GlassConfig.get().gifHud && !(Minecraft.getInstance().gui.screen() instanceof GifEditor)) {
			init();
			if (!items.isEmpty()) {
				g.nextStratum();

				for (GifHud item : items) {
					item.draw(g);
				}
			}
		}
	}

	void draw(GuiGraphicsExtractor g) {
		GifFrames a = this.animation;
		if (a != null) {
			int time = (int)((System.nanoTime() - this.start) / 1000000L % a.duration);
			int index = 0;

			while (time >= a.ends.get(index)) {
				index++;
			}

			if (this.frame != index) {
				NativeImage image = this.texture == null ? new NativeImage(a.width, a.height, false) : this.texture.image();
				int[] pixels = a.frames.get(index);

				for (int j = 0; j < a.height; j++) {
					for (int i = 0; i < a.width; i++) {
						image.setPixel(i, j, pixels[j * a.width + i]);
					}
				}

				if (this.texture == null) {
					this.texture = Pictures.canvas(this.id(), "GIF HUD", image);
				} else {
					this.texture.update();
				}

				this.frame = index;
			}

			Matrix3x2fStack pose = g.pose();
			pose.pushMatrix();
			pose.translate(this.left(g.guiWidth()) + this.bw() / 2.0F, this.top(g.guiHeight()) + this.bh() / 2.0F);
			pose.rotate((float)(this.rotation * Math.PI / 2.0));
			pose.scale(this.flipX ? -1.0F : 1.0F, this.flipY ? -1.0F : 1.0F);
			pose.translate(-this.w / 2.0F, -this.h / 2.0F);
			g.blit(
				RenderPipelines.GUI_TEXTURED, this.id(), 0, 0, 0.0F, 0.0F, this.w, this.h, a.width, a.height, a.width, a.height, this.opacity * 255 / 100 << 24 | 16777215
			);
			pose.popMatrix();
		}
	}
}
