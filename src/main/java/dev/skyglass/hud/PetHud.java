package dev.skyglass.hud;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.garden.Visitors;
import dev.skyglass.gui.Glass;
import dev.skyglass.track.Tracker;
import dev.skyglass.ui.Dial;
import dev.skyglass.ui.Roll;
import dev.skyglass.ui.Spring;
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
 * The active pet, above the scoreboard: its picture in a round glass tile with the pet item as a small picture at its lower right, a ring of
 * green cells around the tile that fills clockwise from the top with the progress to the next level (it glides, it never jumps), and to the
 * right of it a flatter glass bar with the pet's name - bold, in its rarity colour - and the pet item below, small and grey. The right end
 * of the bar stays where it is; a longer name makes the whole thing grow to the left. In Classic: the pet's head and up to three lines of text.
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
	private static final PetPace PACE = new PetPace();
	private static final Roll LEVEL = new Roll();
	private static final Spring WIDTH = new Spring(-1f);
	/** A level was gained and the ring still runs to its end; when it got there; when this pet came out. */
	private static boolean levelUp;
	private static long flashAt, cameAt;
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
	static void read(Minecraft mc) {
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
				if (found.equals(name) && !lv.equals(level)) levelUp = true; // the next level: the ring fills up first, then starts over
				level = lv;
				continue;
			}
			Matcher p = PCT.matcher(t);
			if (p.find()) pct = Float.parseFloat(p.group(1)) / 100f;
			else if (t.toUpperCase(java.util.Locale.ROOT).contains("MAX LEVEL")) pct = 1f;
			Matcher it = TAB_ITEM.matcher(t);
			if (it.find()) tabItem = it.group(1).replaceAll("\u00a7.", "").strip();
		}
		if (pct < 0 && !found.isEmpty() && level.replace(",", "").length() >= 3) pct = 1f; // at its last level the list shows no percent
		if (!found.equals(name)) {
			shown = 0;
			levelUp = false;
			cameAt = System.currentTimeMillis();
		}
		name = found;
		target = pct;
		PACE.add(name + level, pct, System.currentTimeMillis());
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
		float goal = levelUp ? 1f : Math.max(0f, target);
		shown += (goal - shown) * Math.min(1f, dt * (levelUp ? 7f : 2.2f));
		if (levelUp && shown > 0.985f) {
			levelUp = false;
			flashAt = now;
			if (target < 1f) shown = 0f;
		}
		if (Math.abs(goal - shown) < 0.0008f || dev.skyglass.gui.Fx.none()) shown = goal;
		WIDTH.update(dt);
		draw(g, mc.font, cfg);
	}

	/** Where it stands: right above the scoreboard (bottom right belongs to the Agent Pet; AI 9, 30.11.2026); without a board in the top right corner. */
	private static int[] spot(GuiGraphicsExtractor g, int w, int h) {
		int margin = 5;
		HudLayout.Box board = HudLayout.last("board");
		if (board != null && HudLayout.shown("board", 2000) && board.y() - h - 4 >= 2)
			return new int[] {Math.max(2, Math.round(board.x() + board.w()) - w), Math.round(board.y()) - h - 4};
		return new int[] {Math.max(2, g.guiWidth() - margin - w), margin};
	}

	/** The pet's picture: as it was seen, else its head from the repo. */
	private static ItemStack picture() {
		ItemStack pic = PICTURES.get(name);
		if (pic == null) pic = dev.skyglass.data.Icons.pet(name, rarityOf(color));
		return pic != null ? pic : new ItemStack(Items.BONE);
	}

	/** Classic: the pet's head, its name in its rarity's colour, the level with the way to the next one, and the item it holds. */
	private static void plain(GuiGraphicsExtractor g, Font font, String item) {
		Component title = Component.literal(name).withStyle(Style.EMPTY.withBold(true));
		String lv = "Lvl " + level, pct = target < 0 || target >= 1 ? "" : String.format(java.util.Locale.ROOT, " %.1f%%", target * 100);
		int w = 28 + Math.max(font.width(title), Math.max(font.width(lv + pct), font.width(item))), h = item.isEmpty() ? 26 : 36;
		int[] at = spot(g, w, h);
		int x = at[0], y = at[1];
		HudLayout.begin(g, "pet", x, y, w, h);
		try {
			Glass.surface(g, x, y, w, h, 0, 1f, 0); // nothing, or a flat field
			g.item(picture(), x + 4, y + (h - 16) / 2);
			g.text(font, title, x + 24, y + 4, 0xFF000000 | color, true);
			g.text(font, lv, x + 24, y + 14, dev.skyglass.gui.Theme.C_LABEL, true);
			if (!pct.isEmpty()) g.text(font, pct, x + 24 + font.width(lv), y + 14, dev.skyglass.gui.Theme.C_VALUE, true);
			if (!item.isEmpty()) g.text(font, item, x + 24, y + 24, dev.skyglass.gui.Theme.C_DIM, true);
		} finally {
			HudLayout.end(g);
		}
	}

	static void draw(GuiGraphicsExtractor g, Font font, GlassConfig cfg) {
		String item = debug != null ? debug[4] : cfg.petItems.getOrDefault(name, "");
		if (dev.skyglass.gui.Theme.classic()) {
			plain(g, font, item);
			return;
		}
		Component title = Component.literal(name).withStyle(Style.EMPTY.withBold(true));
		String lv = "Lvl " + level;
		float small = 0.75f;
		Component sub = Component.literal(item.isEmpty() ? lv : item).withStyle(Style.EMPTY.withItalic(!item.isEmpty()));
		long now = System.currentTimeMillis();
		LEVEL.set(lv, now);
		String way = target < 0 || target >= 1 ? "" : String.format(java.util.Locale.ROOT, "%.0f%%", Math.floor(target * 100)), left = PetPace.words(PACE.left(now));
		if (!left.isEmpty()) way += "  " + left;
		int lvW = item.isEmpty() ? 0 : Math.round(font.width(lv) * small) + 6; // the level sits behind the name when the line below is taken
		int subW = Math.round(font.width(sub) * small), wayW = way.isEmpty() ? 0 : Math.round(font.width(way) * small) + 8;
		int textW = Math.max(font.width(title) + lvW, subW + wayW);
		int d = 36, barH = Math.round(d * 0.6f);
		WIDTH.target(d + 5 + textW + 10);
		if (WIDTH.value() < 0) WIDTH.snap(WIDTH.target());
		int w = Math.round(WIDTH.value());
		int[] at = spot(g, w, d);
		int x = at[0], y = at[1];
		HudLayout.begin(g, "pet", x, y, w, d);
		try {
			int accent = cfg.accent & 0xFFFFFF;
			int rare = Glass.lighten(color, 0.15f);
			int tint = dev.skyglass.gui.Theme.tint();
			// the bar: flatter than the tile (a fifth off above and below), from the middle of the tile to the right end
			int bx = x + d / 2, by = y + (d - barH) / 2, bw = x + w - bx;
			float cx = x + d / 2f, cy = y + d / 2f, r = d / 2f;
			String id = item.isEmpty() ? null : Visitors.idOf(item);
			ItemStack held = id == null ? null : dev.skyglass.data.Icons.of(id); // seen in the inventory, else built from the item list
			float ix = x + d - 7.5f, iy = y + d - 7.5f;
			Glass.begin(); // all of it as one element: the bar, then the round tile on top of it with its ring
			try {
				dev.skyglass.gui.GlassKit.pane(g, bx, by, bw, barH, dev.skyglass.ui.Ui.R_GROUP, 1f, rare & 0xFFFFFF);
				dev.skyglass.ui.Bands.field(g, bx, by, bw, barH, dev.skyglass.ui.Ui.R_GROUP, rare, 1f); // 7.12.2026: in its rarity's colour, as every head
				Dial.tile(g, cx, cy, r, 4.6f);
				boolean top = target >= 1f && !levelUp; // at its last level the ring is gold
				float flash = flashAt == 0 || dev.skyglass.gui.Fx.none() ? 0f : Math.max(0f, 1f - (now - flashAt) / 700f);
				Dial.ring(g, cx, cy, r - 2.3f, 1.1f, shown, top ? 0xC98A1E : 0x3FAE55, top ? 0xFFD45C : 0x5BEA6A, flash);
			} finally {
				Glass.end(g);
			}
			int tx = x + d + 5;
			boolean shadow = dev.skyglass.gui.Theme.textShadow();
			g.text(font, title, tx, by + 3, 0xFF000000 | dev.skyglass.ui.Bands.bandName(rare), shadow);
			if (!item.isEmpty()) {
				g.pose().pushMatrix();
				g.pose().translate(tx + font.width(title) + 5, by + 5);
				g.pose().scale(small, small);
				LEVEL.draw(g, font, 0, 0, 0xFF000000 | Glass.lighten(rare, 0.35f), shadow, now);
				g.pose().popMatrix();
			}
			g.pose().pushMatrix();
			g.pose().translate(tx, by + 13);
			g.pose().scale(small, small);
			g.text(font, sub, 0, 0, 0xFFC6CEDC, shadow);
			if (!way.isEmpty()) g.text(font, way, Math.round((x + w - 9 - tx) / small) - font.width(way), 0, 0xFF7FE08C, shadow);
			g.pose().popMatrix();

			g.pose().pushMatrix();
			float grow = dev.skyglass.gui.Fx.none() ? 1.2f : 1.2f * (0.55f + 0.45f * dev.skyglass.ui.Flow.in(now - cameAt)); // another pet grows into its place
			g.pose().translate(cx - 8 * grow, cy - 8 * grow);
			g.pose().scale(grow, grow);
			g.item(picture(), 0, 0);
			g.pose().popMatrix();
			if (!item.isEmpty()) { // the pet item, small, at the lower right of the tile
				Glass.begin();
				try {
					Dial.disc(g, ix, iy, 7f, Glass.argb(0xFF, Glass.lerp(0xFFFFFF, rare, 0.6f)));
					Dial.disc(g, ix, iy, 6f, Glass.argb(0xFF, Glass.lerp(0xFF000000 | tint, 0xFF000000, 0.25f) & 0xFFFFFF));
					if (held == null) Dial.disc(g, ix, iy, 2.6f, 0xFF000000 | Glass.lighten(accent, 0.3f));
				} finally {
					Glass.end(g);
				}
				if (held != null) {
					g.pose().pushMatrix();
					g.pose().translate(ix - 4.5f, iy - 4.5f);
					g.pose().scale(0.56f, 0.56f);
					g.item(held, 0, 0);
					g.pose().popMatrix();
				}
			}
		} finally {
			HudLayout.end(g);
		}
	}
}
