package dev.skyglass.hud;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.garden.Visitors;
import dev.skyglass.gui.Glass;
import dev.skyglass.track.Tracker;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/**
 * The active pet, bottom right: its picture in a round glass tile with the pet item as a small picture at its lower right, a green ring
 * around the tile that fills clockwise from the top with the progress to the next level (it glides, it never jumps), and to the right of
 * it a flatter glass bar with the pet's name - bold, in its rarity colour - and the pet item below, small, grey and italic. The right end
 * of the bar stays where it is; a longer name makes the whole thing grow to the left.
 *
 * <p>Name, level and progress come from the tab list's Pet widget. The picture and the pet item are learnt in the Pets menu (and the
 * item also from the chat lines about it), so they are there after the menu was opened once.
 */
public final class PetHud {
	private PetHud() {
	}

	private static final Pattern NAME = Pattern.compile("\\[Lvl ([\\d,]+)\\] (?:\\[[^\\]]*\\] )?(.+?)(?: ✦)?$");
	private static final Pattern PCT = Pattern.compile("\\(([\\d.]+)%\\)");
	private static final Pattern HOLDING = Pattern.compile("^Your pet is now holding (.+?)\\.$");
	private static final Pattern REMOVED = Pattern.compile("^You removed (.+?) from your pet!$");

	private static final Map<String, ItemStack> PICTURES = new HashMap<>();
	private static final Map<String, Integer> COLORS = new HashMap<>();
	private static String name = "", level = "";
	private static float target = -1, shown = 0;
	private static int color = 0xFFFFFF;
	private static long readAt, frameAt;
	/** Set by the development harness only. */
	public static String[] debug;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay || name.isEmpty()) return;
			String t = message.getString().trim();
			Matcher h = HOLDING.matcher(t);
			if (h.matches()) setItem(name, h.group(1));
			else if (REMOVED.matcher(t).matches()) setItem(name, "");
		});
		// the Pets menu: every pet's picture, and for the one that is out its pet item
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs) || !screen.getTitle().getString().contains("Pets")) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (mc.player == null || mc.player.tickCount % 10 != 0) return;
				for (Slot slot : cs.getMenu().slots) {
					if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
					ItemStack st = slot.getItem();
					Matcher m = NAME.matcher(st.getHoverName().getString().trim());
					if (!m.find()) continue;
					String pet = m.group(2).trim();
					PICTURES.put(pet, st.copyWithCount(1));
					int c = Rarity.colorOf(st);
					if (c >= 0) COLORS.put(pet, c & 0xFFFFFF);
					ItemLore lore = st.get(DataComponents.LORE);
					if (lore == null) continue;
					boolean out = false;
					String held = "";
					for (Component line : lore.lines()) {
						String l = line.getString().trim();
						if (l.startsWith("Held Item:")) held = l.substring(10).trim();
						if (l.contains("Click to despawn")) out = true;
					}
					if (out) setItem(pet, held);
				}
			});
		});
	}

	/** 5.2: the pet that is out, as the tab list names it ("Griffin"); "" while it is not known. */
	public static String activeName() {
		return name;
	}

	private static void setItem(String pet, String item) {
		GlassConfig cfg = GlassConfig.get();
		String old = cfg.petItems.get(pet);
		if (item.equals(old == null ? "" : old)) return;
		if (item.isEmpty()) cfg.petItems.remove(pet);
		else cfg.petItems.put(pet, item);
		GlassConfig.save();
	}

	/**
	 * The pet that follows you is an armour stand wearing the pet's head, with a tag "[Lv83] <you>'s <pet>" over it: its head is the picture,
	 * so nothing has to be opened first. (With pets hidden in the SkyBlock settings there is no such stand; then the Pets menu fills it in.)
	 */
	private static void lookForPet(Minecraft mc) {
		if (name.isEmpty() || PICTURES.containsKey(name) || mc.level == null) return;
		String mine = mc.player.getGameProfile().name() + "'s";
		for (net.minecraft.world.entity.Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(8), x -> x instanceof net.minecraft.world.entity.decoration.ArmorStand && x.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(e);
			if (!tag.contains(mine) || !tag.contains(name)) continue;
			ItemStack best = null;
			double bd = 9;
			for (net.minecraft.world.entity.Entity o : mc.level.getEntities(e, e.getBoundingBox().inflate(1.5, 3, 1.5), x -> x instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
				ItemStack head = ((net.minecraft.world.entity.decoration.ArmorStand) o).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
				double d = o.distanceToSqr(e);
				if (!head.isEmpty() && d < bd) {
					bd = d;
					best = head;
				}
			}
			ItemStack own = ((net.minecraft.world.entity.decoration.ArmorStand) e).getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
			if (!own.isEmpty()) best = own;
			if (best != null) {
				PICTURES.put(name, best.copyWithCount(1));
				return;
			}
		}
	}

	private static final Pattern TAB_ITEM = Pattern.compile("^(?:Held Item|Pet Item|Item):\\s*(.+)$");

	/** The rarity colour of a pet by its name (the active one, or one seen before), or -1. */
	public static int colorFor(String pet) {
		if (pet == null) return -1;
		String n = pet.replaceAll("\u00a7.", "").strip();
		if (n.equals(name)) return color & 0xFFFFFF;
		Integer c = COLORS.get(n);
		return c == null ? -1 : c & 0xFFFFFF;
	}

	/** The picture of a pet: the one seen on its armor stand or in a menu, else its head from the repo. */
	public static ItemStack pictureOf(String pet, int rarityRgb) {
		ItemStack seen = PICTURES.get(pet);
		if (seen != null) return seen;
		ItemStack head = dev.skyglass.data.Icons.pet(pet, rarityOf(rarityRgb));
		return head != null ? head : new ItemStack(Items.BONE);
	}

	/** The rarity a pet's name colour stands for. */
	private static String rarityOf(int rgb) {
		return switch (rgb & 0xFFFFFF) {
			case 0xFFFFFF -> "COMMON";
			case 0x55FF55 -> "UNCOMMON";
			case 0x5555FF -> "RARE";
			case 0xAA00AA -> "EPIC";
			case 0xFFAA00 -> "LEGENDARY";
			case 0xFF55FF -> "MYTHIC";
			default -> null;
		};
	}

	/** Name, level, progress (and the pet item when it is listed) from the tab list, four times a second. */
	private static void read(Minecraft mc) {
		if (debug != null) {
			name = debug[0];
			level = debug[1];
			target = Float.parseFloat(debug[2]) / 100f;
			color = Integer.decode(debug[3]);
			return;
		}
		BoardReader.state(); // reads the tab list anew (at most four times a second), also when no scoreboard is drawn
		TabInfo tab = BoardReader.tab();
		TabInfo.Widget w = tab == null ? null : tab.widgets.get("pet");
		if (w == null) {
			name = "";
			return;
		}
		String found = "";
		float pct = -1;
		String tabItem = null;
		java.util.List<String> lines = new java.util.ArrayList<>(w.lines());
		if (w.value() != null) lines.add(0, w.value());
		for (String l : lines) {
			String t = l.trim();
			Matcher m = NAME.matcher(t);
			if (found.isEmpty() && m.find()) {
				found = m.group(2).trim();
				String lv = m.group(1);
				if (!found.equals(name) || !lv.equals(level)) shown = 0; // another pet, or the next level: the ring starts over
				level = lv;
				continue;
			}
			Matcher p = PCT.matcher(t);
			if (p.find()) pct = Float.parseFloat(p.group(1)) / 100f;
			else if (t.toUpperCase(java.util.Locale.ROOT).contains("MAX LEVEL")) pct = 1f;
			Matcher it = TAB_ITEM.matcher(t);
			if (it.find()) tabItem = it.group(1).replaceAll("\u00a7.", "").strip();
		}
		name = found;
		target = pct;
		// the tab list knows the pet item too (when its widget shows it): that one wins
		if (!found.isEmpty() && tabItem != null) setItem(found, tabItem.equalsIgnoreCase("None") ? "" : tabItem);
		// the rarity colour: the colour the tab list writes the name in
		Integer known = COLORS.get(name);
		if (known != null) color = known;
		else if (mc.getConnection() != null && !name.isEmpty()) {
			for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
				Component c = info.getTabListDisplayName();
				if (c == null || !c.getString().contains("[Lvl") || !c.getString().contains(name)) continue;
				int[] got = {-1};
				String want = name;
				c.visit((Style st, String part) -> {
					if (got[0] < 0 && st.getColor() != null && part.contains(want)) got[0] = st.getColor().getValue();
					return java.util.Optional.empty();
				}, Style.EMPTY);
				if (got[0] >= 0) {
					color = got[0];
					COLORS.put(name, color);
				}
				break;
			}
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.petHud || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (now - readAt > 250) {
			readAt = now;
			read(mc);
			lookForPet(mc);
		}
		if (name.isEmpty()) return;
		// the ring glides towards the real progress: quick while it is far, slower as it arrives
		float dt = Math.min(0.1f, (now - frameAt) / 1000f);
		frameAt = now;
		float goal = Math.max(0f, target);
		shown += (goal - shown) * Math.min(1f, dt * 2.2f);
		if (Math.abs(goal - shown) < 0.0008f) shown = goal;

		Font font = mc.font;
		String item = debug != null ? debug[4] : cfg.petItems.getOrDefault(name, "");
		Component title = Component.literal(name).withStyle(Style.EMPTY.withBold(true));
		String lv = "Lvl " + level;
		float small = 0.75f;
		Component sub = Component.literal(item.isEmpty() ? lv : item).withStyle(Style.EMPTY.withItalic(!item.isEmpty()));
		int lvW = item.isEmpty() ? 0 : Math.round(font.width(lv) * small) + 6; // the level sits behind the name when the line below is taken
		int textW = Math.max(font.width(title) + lvW, Math.round(font.width(sub) * small));
		int d = 36, barH = Math.round(d * 0.6f), margin = 5;
		int barRight = g.guiWidth() - margin;
		int w = d + 5 + textW + 10;
		// AI 9 (30.11.2026): right above the scoreboard (bottom right belongs to the Agent Pet); without a board in the top right corner
		int x = Math.max(2, barRight - w), y = margin;
		HudLayout.Box board = HudLayout.last("board");
		if (board != null && HudLayout.shown("board", 2000) && board.y() - d - 4 >= 2) {
			x = Math.max(2, Math.round(board.x() + board.w()) - w);
			y = Math.round(board.y()) - d - 4;
		}
		HudLayout.begin(g, "pet", x, y, w, d);
		try {
			int accent = cfg.accent & 0xFFFFFF;
			int rare = Glass.lighten(color, 0.15f);
			int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.92f, 0.34f + dev.skyglass.gui.Theme.opacity() * 0.6f)));
			// the bar: flatter than the tile (a fifth off above and below), from the middle of the tile to the right end
			int bx = x + d / 2, by = y + (d - barH) / 2, bw = x + w - bx, br = barH / 2;
			Glass.shadow(g, bx, by, bw, barH, br, 3, 44);
			Glass.round(g, bx, by, bw, barH, br, Glass.argb(a, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.18f)), Glass.argb(a, dev.skyglass.gui.Theme.tint()));
			Glass.round(g, bx + 1, by + 1, bw - 2, barH / 2 - 1, br - 1, 0x22FFFFFF, 0x04FFFFFF);
			Glass.outline(g, bx, by, bw, barH, br, Glass.argb(0xA0, Glass.lerp(0xFFFFFF, rare, 0.55f)));
			int tx = x + d + 5;
			g.text(font, title, tx, by + 3, 0xFF000000 | rare, true);
			if (!item.isEmpty()) {
				g.pose().pushMatrix();
				g.pose().translate(tx + font.width(title) + 5, by + 5);
				g.pose().scale(small, small);
				g.text(font, lv, 0, 0, 0xFF000000 | Glass.lighten(accent, 0.35f), true);
				g.pose().popMatrix();
			}
			g.pose().pushMatrix();
			g.pose().translate(tx, by + 13);
			g.pose().scale(small, small);
			g.text(font, sub, 0, 0, 0xFFA8B2C4, true);
			g.pose().popMatrix();

			// the round tile lies on top of the bar: soft shadow, a dark rim, the glass body with a light from above
			float cx = x + d / 2f, cy = y + d / 2f, r = d / 2f;
			disc(g, cx, cy + 1.5f, r + 1.5f, 0x50000000);
			disc(g, cx, cy, r, Glass.argb(0xFF, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.45f)));
			disc(g, cx, cy, r - 2.6f, Glass.argb(0xFF, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.14f)));
			disc(g, cx, cy - r * 0.28f, r * 0.62f, 0x16FFFFFF);
			// the ring: a faint track all round, the progress on it in green with a glow and a bright head
			float rr = r - 1.3f;
			arc(g, cx, cy, rr, 1f, 2.2f, 0x38FFFFFF, false);
			arc(g, cx, cy, rr, shown, 4.6f, 0x405BEA6A, false);
			arc(g, cx, cy, rr, shown, 2.4f, 0xFF5BEA6A, true);
			ItemStack pic = PICTURES.get(name);
			if (pic == null) pic = dev.skyglass.data.Icons.pet(name, rarityOf(color)); // not seen yet: the pet's head from the repo
			g.pose().pushMatrix();
			g.pose().translate(cx - 9.6f, cy - 9.6f);
			g.pose().scale(1.2f, 1.2f);
			g.item(pic != null ? pic : new ItemStack(Items.BONE), 0, 0);
			g.pose().popMatrix();
			if (!item.isEmpty()) { // the pet item, small, at the lower right of the tile
				String id = Visitors.idOf(item);
				ItemStack held = id == null ? null : dev.skyglass.data.Icons.of(id); // seen in the inventory, else built from the item list
				float ix = x + d - 7.5f, iy = y + d - 7.5f;
				disc(g, ix, iy, 7f, Glass.argb(0xFF, Glass.lerp(0xFFFFFF, rare, 0.6f)));
				disc(g, ix, iy, 6f, Glass.argb(0xFF, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.25f)));
				if (held != null) {
					g.pose().pushMatrix();
					g.pose().translate(ix - 4.5f, iy - 4.5f);
					g.pose().scale(0.56f, 0.56f);
					g.item(held, 0, 0);
					g.pose().popMatrix();
				} else {
					disc(g, ix, iy, 2.6f, 0xFF000000 | Glass.lighten(accent, 0.3f));
				}
			}
		} finally {
			HudLayout.end(g);
		}
	}

	// a smooth disc, drawn from one soft-edged texture at any size and at any spot between the pixels
	private static net.minecraft.resources.Identifier discTex;
	private static final int TEX = 64;

	private static void disc(GuiGraphicsExtractor g, float cx, float cy, float radius, int argb) {
		if (radius <= 0 || (argb >>> 24) == 0) return;
		if (discTex == null) {
			com.mojang.blaze3d.platform.NativeImage img = new com.mojang.blaze3d.platform.NativeImage(com.mojang.blaze3d.platform.NativeImage.Format.RGBA, TEX, TEX, false);
			float c = TEX / 2f, rad = TEX / 2f - 1f;
			for (int py = 0; py < TEX; py++) {
				for (int px = 0; px < TEX; px++) {
					double dist = Math.sqrt((px + 0.5 - c) * (px + 0.5 - c) + (py + 0.5 - c) * (py + 0.5 - c));
					int al = (int) Math.round(255 * Math.max(0, Math.min(1, rad - dist + 0.5) ));
					img.setPixel(px, py, (al << 24) | 0xFFFFFF);
				}
			}
			discTex = net.minecraft.resources.Identifier.fromNamespaceAndPath("skyglass", "pet_disc");
			Minecraft.getInstance().getTextureManager().register(discTex, new net.minecraft.client.renderer.texture.DynamicTexture(() -> "skyglass_disc", img));
		}
		float s = radius * 2f / (TEX - 2f);
		g.pose().pushMatrix();
		g.pose().translate(cx - TEX / 2f * s, cy - TEX / 2f * s);
		g.pose().scale(s, s);
		g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, discTex, 0, 0, 0f, 0f, TEX, TEX, TEX, TEX, TEX, TEX, argb);
		g.pose().popMatrix();
	}

	/** An arc of the circle from the top, clockwise, {@code frac} of the way round: many small soft dots, so it is smooth at any angle. */
	private static void arc(GuiGraphicsExtractor g, float cx, float cy, float r, float frac, float thick, int argb, boolean head) {
		frac = Math.max(0f, Math.min(1f, frac));
		if (frac <= 0.002f) return;
		// one element: a band of quads around the circle, with a soft edge inside and outside
		int steps = Math.max(8, Math.round(48 * frac));
		float ro = r + thick / 2f, ri = Math.max(0f, r - thick / 2f), feather = 0.8f;
		int clear = argb & 0xFFFFFF;
		Glass.begin();
		try {
			double prev = -Math.PI / 2;
			float pc = (float) Math.cos(prev), ps = (float) Math.sin(prev);
			for (int i = 1; i <= steps; i++) {
				double ang = -Math.PI / 2 + 2 * Math.PI * frac * i / steps;
				float c = (float) Math.cos(ang), s = (float) Math.sin(ang);
				Glass.quad(g, cx + pc * ro, cy + ps * ro, argb, cx + pc * ri, cy + ps * ri, argb, cx + c * ri, cy + s * ri, argb, cx + c * ro, cy + s * ro, argb);
				Glass.quad(g, cx + pc * (ro + feather), cy + ps * (ro + feather), clear, cx + pc * ro, cy + ps * ro, argb, cx + c * ro, cy + s * ro, argb,
						cx + c * (ro + feather), cy + s * (ro + feather), clear);
				if (ri > feather) Glass.quad(g, cx + pc * ri, cy + ps * ri, argb, cx + pc * (ri - feather), cy + ps * (ri - feather), clear, cx + c * (ri - feather),
						cy + s * (ri - feather), clear, cx + c * ri, cy + s * ri, argb);
				pc = c;
				ps = s;
			}
		} finally {
			Glass.end(g);
		}
		if (frac < 0.999f) disc(g, cx, cy - r, thick / 2f, argb); // a round start
		if (head && frac < 0.999f) {
			double ang = -Math.PI / 2 + 2 * Math.PI * frac;
			disc(g, cx + (float) Math.cos(ang) * r, cy + (float) Math.sin(ang) * r, thick / 2f + 0.9f, 0xFFD6FFDF);
		}
	}

}
