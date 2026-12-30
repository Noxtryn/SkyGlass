package dev.skyglass.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.RecipePicture.Part;
import dev.skyglass.gui.RecipePicture.Run;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Lux;
import dev.skyglass.ui.Ui;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * The recipe viewer RRV (Reliable Recipe Viewer) and SkyRecipes in SkyGlass's look (26.12.2026, asked for: "dark glassy rounded"). Their windows are pictures in the
 * light grey of Minecraft's old ones, with dark letters. Each picture is caught where it is drawn (mixin/GuiGraphicsExtractorMixin, over {@link GlassUi}) and answered
 * with a dark rounded card, its slots and its signs ({@link RecipePicture} finds them); the letters turn light on the way (mixin/GuiTextRenderStateMixin). What the two
 * draw as plain rectangles - the ground of the item list, the light on an item, the calculator - comes over their own mixins (RrvListMixin and its neighbours). Nothing
 * of what they do changes. In Classic they stay as they are, and a texture pack's own idea of their pictures stays, too.
 */
public final class RecipeGlass {
	private RecipeGlass() {
	}

	private static final String RRV = "rrv", SKY = "skyrecipes", WINDOW = "cc.cassian.rrv.common.recipe.inventory.RecipeViewScreen";
	/** Words on the dark glass: the usual ones, quieter ones. */
	private static final int WORD = 0xDCE6F2, QUIET = 0xA3AEBE;
	private static final int SIGN = 0x9CFFFFFF;

	/** While RRV's recipe window draws itself. */
	private static boolean here;
	private static WeakReference<Screen> seen = new WeakReference<>(null);
	private static List<String> packs = List.of();

	private record Asked(Identifier id, int w, int h) {
	}

	private record Kept(Object of, int u, int v, int w, int h, int tint, float pixel) {
	}

	private static final RecipePicture NONE = RecipePicture.read(new int[] {0xFF000000 | 0xC6C6C6}, 1, 1, true);
	private static final Map<Asked, RecipePicture> PICTURES = new HashMap<>();
	private static final Map<Identifier, int[][]> SIGNS = new HashMap<>();
	private static final Map<Style, Style> STYLES = new HashMap<>();

	public static boolean on() {
		return GlassConfig.get().recipeGlass && !Theme.classic();
	}

	/** A screen is drawn from here on (mixin/ScreenMixin), until {@link #end}. */
	public static void begin(Screen s) {
		here = s != null && WINDOW.equals(s.getClass().getName()) && on();
		if (!here || seen.get() == s) return;
		seen = new WeakReference<>(s);
		List<String> now = List.copyOf(Minecraft.getInstance().getResourcePackRepository().getSelectedIds());
		if (now.equals(packs)) return;
		packs = now; // other texture packs, other pictures
		PICTURES.clear();
		SIGNS.clear();
	}

	public static void end() {
		here = false;
	}

	public static boolean here() {
		return here;
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** One of the two mods' sprites is about to be drawn. False: it is drawn as it is. */
	static boolean sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, int color) {
		boolean sky = SKY.equals(id.getNamespace());
		if (!sky && !RRV.equals(id.getNamespace()) || !on()) return false;
		String p = id.getPath();
		float a = (color >>> 24) / 255f;
		if (sky) return p.startsWith("item_list/") && category(g, p, x, y, w, h, a);
		switch (p) {
			case "recipe_screen" -> pane(g, x, y, w, h, Ui.R_WINDOW);
			case "recipe_book" -> {
				pane(g, x, y, w, h, Ui.R_WINDOW);
				GlassKit.tile(g, x + 6, y + 6, w - 12, h - 12, 6);
			}
			case "workstation_slot" -> GlassKit.tile(g, x + 1, y + 1, w - 2, h - 2, 4);
			case "entity_drops_slot" -> GlassKit.tile(g, x, y, w, h, 3);
			case "crafting_shapeless" -> {
				return picture(g, Identifier.fromNamespaceAndPath(RRV, "textures/gui/sprites/crafting_shapeless.png"), x, y, 0, 0, w, h, w, h, false);
			}
			case "settings_wheel", "side_panel_bookmarks", "side_panel_craftables", "side_panel_disabled" -> {
				return sign(g, id, x, y, 0xE4EAF4, a, false);
			}
			case "widget/searchbar_filtermode" -> GlassUi.field(g, x, y, w, h, false, a, 0xFFC14D);
			case "widget/searchbar_no_results" -> GlassUi.field(g, x, y, w, h, false, a, 0xFF5C5C);
			case "widget/switch/checked", "widget/switch/checked_hovered", "widget/switch/checked_focused" -> flip(g, x, y, w, h, 1, a);
			case "widget/switch/unchecked", "widget/switch/unchecked_hovered", "widget/switch/unchecked_focused" -> flip(g, x, y, w, h, 0, a);
			case "widget/switch/checked_disabled" -> flip(g, x, y, w, h, 1, a * 0.4f);
			case "widget/switch/unchecked_disabled" -> flip(g, x, y, w, h, 0, a * 0.4f);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** One of Minecraft's own sprites in the recipe window: its tabs are those of the creative inventory, and the light on a slot. */
	static boolean game(GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
		switch (path) {
			case "container/creative_inventory/tab_top_unselected_2" -> tab(g, x + 2, y + 5, 22, 22, false);
			case "container/creative_inventory/tab_top_selected_2" -> tab(g, x + 2, y + 5, 22, 22, true);
			case "container/slot_highlight_back" -> {
			}
			case "container/slot_highlight_front" -> MenuSlots.light(g, x + 3, y + 3);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** One of the two mods' textures is about to be drawn, whole or a part of it. False: it is drawn as it is. */
	public static boolean drawn(GuiGraphicsExtractor g, Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th) {
		boolean rrv = RRV.equals(id.getNamespace());
		if (w <= 0 || h <= 0 || !rrv && !SKY.equals(id.getNamespace()) || !id.getPath().startsWith("textures/gui/") || !on()) return false;
		if (rrv && id.getPath().endsWith("/recipe_view.png")) {
			if (w != 25 || h != 24) return false; // the marks that there is more: white, they can be seen
			GlassKit.tile(g, x + 1, y + 1, 22, 22, 4); // the ground of a workstation beside the window
			return true;
		}
		return picture(g, id, x, y, Math.round(u), Math.round(v), w, h, tw, th, rrv && id.getPath().endsWith("/rrv_widgets.png"));
	}

	private static boolean picture(GuiGraphicsExtractor g, Identifier id, int x, int y, int u, int v, int w, int h, int tw, int th, boolean art) {
		RecipePicture p = PICTURES.computeIfAbsent(new Asked(id, tw, th), k -> {
			int[] px = pixels(id, tw, th);
			RecipePicture read = px == null ? null : RecipePicture.read(px, tw, th, art);
			return read == null ? NONE : read;
		});
		if (p == NONE) return false;
		Glass.begin();
		try {
			Glass.kept(g, new Kept(p, u, v, w, h, Theme.tint(), Glass.hp()), x, y, () -> draw(g, p, u, v, w, h));
		} finally {
			Glass.end(g);
		}
		return true;
	}

	/** The parts of a picture around (0, 0); of its signs those from (u, v) on, as wide and high as asked. */
	static void draw(GuiGraphicsExtractor g, RecipePicture p, int u, int v, int w, int h) {
		if (p.card) GlassKit.tile(g, 0, 0, p.w, p.h, 6);
		for (Part s : p.slots) GlassKit.tile(g, s.x() - u, s.y() - v, s.w(), s.h(), s.w() > 20 && s.h() > 20 ? 5 : 3);
		for (Part s : p.windows) {
			Glass.round(g, s.x() - u - 2, s.y() - v - 2, s.w() + 4, s.h() + 4, 5, 0x96000000, 0x6C000000);
			Glass.outline(g, s.x() - u - 2, s.y() - v - 2, s.w() + 4, s.h() + 4, 5, 0x34FFFFFF);
		}
		for (Run r : p.runs) {
			int x0 = Math.max(0, r.x() - u), x1 = Math.min(w, r.x() + r.w() - u), y = r.y() - v;
			if (x1 > x0 && y >= 0 && y < h) Glass.rect(g, x0, y, x1, y + 1, (r.argb() & 0xFFFFFF) == 0x8B8B8B ? SIGN : r.argb());
		}
	}

	/** The pixels of a picture, as many as it is meant to have (a texture pack may have more of them). Null: there is none. */
	private static int[] pixels(Identifier id, int w, int h) {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(id); NativeImage of = NativeImage.read(in)) {
			int[] px = new int[w * h];
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = of.getPixel(x * of.getWidth() / w, y * of.getHeight() / h);
			return px;
		} catch (Exception e) {
			return null;
		}
	}

	// ------------------------------------------------------------------------------------------------ signs

	/** A small dark sign as a light one: its black outline goes. {@code pressed}: it is pressed into a button that is drawn already, so only what is darker than that counts. */
	private static boolean sign(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int rgb, float alpha, boolean pressed) {
		int[][] runs = SIGNS.computeIfAbsent(sprite, k -> {
			Identifier file = Identifier.fromNamespaceAndPath(k.getNamespace(), "textures/gui/sprites/" + k.getPath() + ".png");
			int size = pressed ? 16 : 14;
			int[] px = pixels(file, size, size);
			return px == null ? new int[0][] : pressed ? pressed(px, size) : dark(px, size);
		});
		if (runs.length == 0) return false;
		Glass.begin();
		try {
			for (int[] r : runs) Glass.rect(g, x + r[0], y + r[1], x + r[0] + r[2], y + r[1] + 1, Glass.argb(Math.round(r[3] * alpha), rgb));
		} finally {
			Glass.end(g);
		}
		return true;
	}

	/** {x, y, width, alpha} of a sign that is dark grey in a black outline. */
	static int[][] dark(int[] px, int size) {
		int most = 1;
		for (int p : px) if (p >>> 24 > 127) most = Math.max(most, p >> 8 & 255);
		int m = most;
		return lines(px, size, p -> p >>> 24 < 128 || (p >> 8 & 255) < 0x12 ? 0 : 120 + 135 * (p >> 8 & 255) / m);
	}

	/** {x, y, width, alpha} of a sign that is pressed into a button: what is darker than the button's own grey, inside its frame. */
	static int[][] pressed(int[] px, int size) {
		int[] seen = new int[256];
		int ground = 0, deep = 255;
		for (int y = 2; y < size - 2; y++) for (int x = 2; x < size - 2; x++) if (++seen[px[y * size + x] >> 8 & 255] > seen[ground]) ground = px[y * size + x] >> 8 & 255;
		for (int y = 2; y < size - 2; y++) for (int x = 2; x < size - 2; x++) deep = Math.min(deep, px[y * size + x] >> 8 & 255);
		int[] in = px.clone();
		for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) if (x < 2 || y < 2 || x >= size - 2 || y >= size - 2) in[y * size + x] = 0;
		int from = ground, span = Math.max(1, ground - deep);
		return lines(in, size, p -> {
			int d = from - (p >> 8 & 255);
			return p >>> 24 < 128 || d * 4 < span ? 0 : 70 + 185 * d / span;
		});
	}

	private static int[][] lines(int[] px, int size, IntUnaryOperator alpha) {
		List<int[]> out = new ArrayList<>();
		for (int y = 0; y < size; y++) for (int x = 0; x < size; ) {
			int a = alpha.applyAsInt(px[y * size + x]), to = x + 1;
			while (to < size && alpha.applyAsInt(px[y * size + to]) == a) to++;
			if (a > 0) out.add(new int[] {x, y, to - x, a});
			x = to;
		}
		return out.toArray(new int[0][]);
	}

	/** A category of SkyRecipes over the search field: its button in glass, in the accent while it is chosen, and its sign. */
	private static boolean category(GuiGraphicsExtractor g, String path, int x, int y, int w, int h, float a) {
		String name = path.replace("_highlighted", "");
		boolean hot = name.length() != path.length(), chosen = name.endsWith("_toggled");
		if (chosen) name = name.substring(0, name.length() - 8);
		Glass.begin();
		try {
			if (chosen) lit(g, x, y, w, h, 4, a);
			else GlassUi.button(g, x, y, w, h, hot, true, a, -1);
			return sign(g, Identifier.fromNamespaceAndPath(SKY, name), x, y, chosen || hot ? 0xFFFFFF : 0xB9C4D4, a, true);
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ parts

	/** SkyGlass's glass, never so thin or so light that one could not read on it. */
	private static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		GlassKit.sheet(g, x, y, w, h, r);
	}

	/** A kind of recipe over the window: a small tile, the chosen one in the accent. */
	private static void tab(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean chosen) {
		if (chosen) lit(g, x, y, w, h, 5, 1f);
		else pane(g, x, y, w, h, 5);
	}

	private static void lit(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float a) {
		int accent = GlassConfig.get().accent;
		Glass.begin();
		try {
			pane(g, x, y, w, h, r);
			Glass.round(g, x, y, w, h, r, Glass.argb(Math.round(0x78 * a), Glass.lighten(accent, 0.1f)), Glass.argb(Math.round(0x40 * a), accent));
			Glass.outline(g, x, y, w, h, r, Glass.argb(Math.round(0xE6 * a), Glass.lighten(accent, 0.25f)));
		} finally {
			Glass.end(g);
		}
	}

	private static void flip(GuiGraphicsExtractor g, int x, int y, int w, int h, float on, float a) {
		Controls.toggle(g, x + (w - Controls.SWITCH_W) / 2, y + (h - Controls.SWITCH_H) / 2, on, a);
	}

	/** The ground of the item list and of the bookmarks: a card with some air around it. */
	public static boolean ground(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		if (!on() || x1 - x0 < 16 || y1 - y0 < 16) return false;
		pane(g, x0 + 1, y0 + 2, x1 - x0 - 2, y1 - y0 - 4, Ui.R_WINDOW);
		return true;
	}

	/** The light on the item under the mouse, as in every menu. */
	public static boolean light(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		if (!on()) return false;
		Glass.begin();
		try {
			Glass.round(g, x0, y0, x1 - x0, y1 - y0, 4, 0x30FFFFFF);
			Glass.outline(g, x0, y0, x1 - x0, y1 - y0, 4, Glass.argb(0xC0, GlassConfig.get().accent));
		} finally {
			Glass.end(g);
		}
		return true;
	}

	/** How far one has turned the pages: a slim line in the accent. {@code whole}: the line it runs on. */
	public static boolean progress(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean whole) {
		if (!on()) return false;
		if (x1 - x0 < 3) return true;
		Glass.round(g, x0, y0 + 1, x1 - x0, 2, 1, whole ? 0x2CFFFFFF : Glass.argb(0xF0, Glass.lighten(GlassConfig.get().accent, 0.15f)));
		return true;
	}

	/** A small box of text at the search field (SkyRecipes's calculator). Its frame of single lines is part of the glass. */
	public static boolean box(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		if (!on()) return false;
		if (x1 - x0 > 1 && y1 - y0 > 1) pane(g, x0, y0, x1 - x0, y1 - y0, Ui.R_CONTROL);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ words

	/** Letters written for a light grey window as one reads them on dark glass: greys turn light, a colour keeps its hue and gets bright enough. */
	public static int words(int argb) {
		int r = argb >> 16 & 255, gr = argb >> 8 & 255, b = argb & 255, max = Math.max(r, Math.max(gr, b)), min = Math.min(r, Math.min(gr, b));
		float l = (0.299f * r + 0.587f * gr + 0.114f * b) / 255;
		if (l >= 0.6f) return argb;
		int to;
		if (max - min < 32) to = Glass.lerp(WORD, QUIET, l / 0.6f) & 0xFFFFFF;
		else {
			float[] c = java.awt.Color.RGBtoHSB(r, gr, b, null);
			to = java.awt.Color.HSBtoRGB(c[0], Math.min(c[1], 0.62f), Math.max(c[2], 0.96f)) & 0xFFFFFF;
			float is = (0.299f * (to >> 16 & 255) + 0.587f * (to >> 8 & 255) + 0.114f * (to & 255)) / 255;
			if (is < 0.58f) to = Glass.lighten(to, (0.58f - is) / (1 - is)); // blue is dark at its brightest
		}
		return argb & 0xFF000000 | to;
	}

	/** Words whose parts have colours of their own. */
	public static FormattedCharSequence words(FormattedCharSequence s) {
		return sink -> s.accept((i, style, cp) -> sink.accept(i, style.getColor() == null ? style : style(style), cp));
	}

	private static Style style(Style s) {
		Style to = STYLES.get(s);
		if (to == null) {
			if (STYLES.size() >= 512) STYLES.clear();
			STYLES.put(s, to = s.withColor(words(0xFF000000 | s.getColor().getValue()) & 0xFFFFFF));
		}
		return to;
	}
}
