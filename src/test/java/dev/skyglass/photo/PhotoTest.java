package dev.skyglass.photo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyGlass 7, phase 4: the light of a photo, and how it looks with its frame and card (build/look/photo-*.png). */
class PhotoTest {
	@BeforeAll static void boot() throws Exception {
		look("boot");
	}

	@org.junit.jupiter.api.AfterAll static void leave() throws Exception {
		look("back");
	}

	private static void look(String what) throws Exception {
		var m = Class.forName("dev.skyglass.look.LookTest").getDeclaredMethod(what);
		m.setAccessible(true);
		m.invoke(null);
	}

	@AfterEach void back() {
		GlassConfig.get().theme = "glassy";
	}

	private static final int[] SOME = {0xFF000000, 0xFFFFFFFF, 0xFF808080, 0xFF3060C0};

	@Test void naturalChangesNothing() {
		assertArrayEquals(SOME, Grade.apply(SOME, 4, 1, 0, 0));
	}

	@Test void lightAndLooks() {
		int up = Grade.apply(SOME, 4, 1, 0, .5f)[2] & 255, down = Grade.apply(SOME, 4, 1, 0, -.5f)[2] & 255;
		assertTrue(up > 140 && down < 116, up + " " + down);
		assertEquals(0xFFFFFFFF, Grade.apply(SOME, 4, 1, 0, 1)[1], "white stays white");
		int noir = Grade.apply(SOME, 4, 1, 5, 0)[3];
		assertEquals(noir & 255, noir >> 16 & 255, "no colour in it");
		int gold = Grade.apply(SOME, 4, 1, 2, 0)[2], frost = Grade.apply(SOME, 4, 1, 3, 0)[2];
		assertTrue((gold >> 16 & 255) > (gold & 255) && (frost >> 16 & 255) < (frost & 255));
	}

	@Test void smallerIsTheMean() {
		assertArrayEquals(new int[] {0xFF7F7F7F}, Grade.small(new int[] {0xFF000000, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000}, 2, 2, 1, 1));
		assertEquals(320 * 180, Grade.small(new int[1000 * 563], 1000, 563, 320, 180).length);
	}

	@Test void noPhotoReplacesAnother() throws Exception {
		var dir = Files.createTempDirectory("photo");
		LocalDateTime t = LocalDateTime.of(2026, 12, 27, 21, 30, 5);
		var a = Photo.free(dir, t);
		assertEquals("2026-12-27_21.30.05_photo.png", a.getFileName().toString());
		Files.createFile(a);
		var b = Photo.free(dir, t);
		assertEquals("2026-12-27_21.30.05_photo_2.png", b.getFileName().toString());
		Files.delete(a);
		Files.delete(dir);
	}

	private static ItemStack sword() {
		ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
		s.set(DataComponents.CUSTOM_NAME, Component.literal("§dHeroic Glass Blade"));
		s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("§7Damage: §c+260"), Component.literal("§7Strength: §c+150"), Component.literal(""), Component.literal("§d§lMYTHIC SWORD"))));
		return s;
	}

	@Test void pictures() throws Exception {
		int w = 480, h = 270;
		var sky = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
		var p = sky.createGraphics();
		p.setPaint(new GradientPaint(0, 0, new Color(0x3C6FB8), 0, 340, new Color(0xF5C38A)));
		p.fillRect(0, 0, 960, 540);
		p.setColor(new Color(0x2F5A35));
		for (int i = 0; i < 9; i++) p.fillOval(i * 130 - 80, 330 + i % 3 * 30, 260, 400);
		p.dispose();
		var id = Identifier.fromNamespaceAndPath("skyglass", "photo/test");
		ItemStack item = sword();
		var was = PhotoArt.lines;
		PhotoArt.lines = s -> {
			var out = new java.util.ArrayList<Component>(List.of(s.getHoverName()));
			out.addAll(s.get(DataComponents.LORE).lines());
			return out;
		};
		int saved = 0;
		int[][] ways = {{0, 0, 0}, {2, 1, 0}, {4, 2, 0}, {5, 2, 2}, {1, 1, 1}};
		for (String theme : new String[] {"glassy", "classic"}) for (int[] way : ways) {
			GlassConfig.get().theme = theme;
			var l = new PhotoArt.Look();
			l.look = way[0];
			l.frame = way[1];
			l.shape = way[2];
			var img = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
			img.setRGB(0, 0, 960, 540, Grade.apply(sky.getRGB(0, 0, 960, 540, null, 0, 960), 960, 540, l.look, 0), 0, 960);
			Easel.put("/assets/skyglass/photo/test", img);
			int pw = PhotoArt.width(l.shape, w, h);
			Easel e = Easel.of(pw, h);
			int letters = dev.skyglass.gui.Letters.begin();
			PhotoArt.draw(e, e.font(), id, 960, 540, pw, h, l, item, "Dwarven Village", "Early Winter 12th");
			dev.skyglass.gui.Letters.end(letters);
			e.save("photo-" + theme + "-" + way[0] + way[1] + way[2]);
			saved++;
		}
		PhotoArt.lines = was;
		assertEquals(10, saved);
	}

	/** Outside the game a tooltip cannot read Minecraft's lines and gives up; the tests after this one want it whole again. */
	@org.junit.jupiter.api.AfterEach void tooltipsBack() throws Exception {
		var broken = Class.forName("dev.skyglass.tooltip.TipCards").getDeclaredField("broken");
		broken.setAccessible(true);
		broken.setBoolean(null, false);
	}

	@Test void theWindow() throws Exception {
		for (String theme : new String[] {"glassy", "classic"}) {
			GlassConfig.get().theme = theme;
			int[] px = new int[640 * 360];
			for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | 70 + i / 640 / 3 << 16 | 110 << 8 | 190 - i / 640 / 3;
			Easel e = Easel.of(640, 360);
			var s = new PhotoScreen(new Photo.Shot(px, 640, 360, sword(), "Dwarven Village", "Early Winter 12th"));
			var side = PhotoScreen.class.getDeclaredMethod("side", net.minecraft.client.gui.GuiGraphicsExtractor.class, int.class, int.class, int.class);
			side.setAccessible(true);
			Easel.set(net.minecraft.client.gui.screens.Screen.class, s, "font", e.font());
			s.width = 640;
			s.height = 360;
			e.fill(0, 0, 640, 360, 0xFF14161C);
			int letters = dev.skyglass.gui.Letters.begin();
			side.invoke(s, e, -1, -1, 470);
			dev.skyglass.gui.Letters.end(letters);
			e.save("photo-window-" + theme);
		}
	}
}
