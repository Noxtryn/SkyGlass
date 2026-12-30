package dev.skyglass.look;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.Sacks;
import dev.skyglass.dungeon.RewardChest;
import dev.skyglass.gui.*;
import dev.skyglass.inventory.Accessories;
import dev.skyglass.inventory.RecipeView;
import dev.skyglass.planner.Stock;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/** Synthetic menu contents, rendered by the panel code without a connection or a live inventory. */
class SheetLookTest {
	private static final int W = 580, H = 300;
	private final Map<Field, Object> saved = new LinkedHashMap<>();
	private final List<String> faint = new ArrayList<>();
	private final GlassConfig cfg = GlassConfig.get();
	private final String theme = cfg.theme;
	private final float density = cfg.glassOpacity, opacity = cfg.rarityOpacity;
	private final boolean common = cfg.rarityShowCommon, rarity = cfg.rarityBackground, hud = Theme.hud;

	@BeforeAll static void boot() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
	}

	private void sample(Class<?> type, String key, Object value) throws Exception {
		Field f = Stage.field(type, key);
		if (!saved.containsKey(f)) saved.put(f, f.get(null));
		f.set(null, value);
	}

	@AfterEach void restore() throws Exception {
		for (var entry : saved.entrySet()) entry.getKey().set(null, entry.getValue());
		cfg.theme = theme;
		cfg.rarityBackground = rarity;
		cfg.rarityShowCommon = common;
		cfg.rarityOpacity = opacity;
		cfg.glassOpacity = density;
		Theme.hud = hud;
		Easel.leave();
	}

	private static ItemStack item(int i) {
		Item[] items = {Items.DIAMOND, Items.EMERALD, Items.APPLE, Items.GOLD_INGOT, Items.AMETHYST_SHARD, Items.ENDER_PEARL};
		var stack = new ItemStack(items[i % items.length], 64 - i % 60);
		var tier = Rarity.values()[i % Rarity.values().length];
		stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(tier.name().replace('_', ' ') + " ITEM"))));
		assertEquals(tier, Rarity.shown(stack));
		return stack;
	}

	private static void slot(Easel e, int x, int y, int i) {
		var stack = item(i);
		Rarity.paint(e, stack, x, y, 16, 16);
		e.item(stack, x, y);
		String count = Integer.toString(stack.getCount());
		int w = e.font().width(count);
		// The dark shadow of the game's stack number sits on the icon, not the panel.
		String world = e.world;
		e.world = "";
		e.text(e.font(), count, x + 17 - w, y + 9, 0xFFFFFFFF, true);
		e.world = world;
		int edges = 0;
		for (float dx = 17 - w; dx < 17; dx += 0.5f) for (float dy = 9; dy < 17; dy += 0.5f) {
			int ink = e.at(x + dx, y + dy);
			if ((ink & 0xFFFFFF) == 0xFFFFFF && Tone.contrast(ink, e.at(x + dx + 1, y + dy + 1)) >= 3) edges++;
		}
		assertTrue(edges >= count.length(), "stack number " + count + " needs a visible edge");
	}

	private record Grid(int[] box, List<Slot> slots) implements GlassContainers.Access {
		public int[] skyglass$box() { return box; }
		public List<Slot> skyglass$slots() { return slots; }
		public void skyglass$hover(Slot ignored) {}
	}

	// drawShapes only reads coordinates. No menu, backing inventory or slot actions are needed.
	private static Slot position(int x, int y) {
		Slot slot = Easel.bare(Slot.class);
		Easel.set(Slot.class, slot, "x", x);
		Easel.set(Slot.class, slot, "y", y);
		return slot;
	}

	private Screen container(Easel e, boolean inventory, String title) throws Exception {
		int h = inventory ? 166 : 222, x = (W - 176) / 2, y = (H - h) / 2;
		Screen s = inventory ? Easel.bare(InventoryScreen.class) : Easel.bare(ContainerScreen.class);
		s.width = W;
		s.height = H;
		List<Slot> slots = new ArrayList<>();
		if (inventory) {
			slots.add(position(154, 28));
			for (int i = 0; i < 4; i++) {
				slots.add(position(98 + i % 2 * 18, 18 + i / 2 * 18));
				slots.add(position(8, 8 + i * 18));
			}
		} else for (int i = 0; i < 54; i++) slots.add(position(8 + i % 9 * 18, 18 + i / 9 * 18));
		for (int i = 0; i < 36; i++) slots.add(position(8 + i % 9 * 18, h - 82 + i / 9 * 18 + (i >= 27 ? 4 : 0)));
		var grid = new Grid(new int[]{x, y, 176, h}, slots);
		if (Theme.classic()) {
			// Classic keeps vanilla's background. Supply a neutral stand-in for that layer.
			e.fill(x, y, x + 176, y + h, 0xFFC6C6C6);
			for (Slot sl : slots) e.fill(x + sl.x - 1, y + sl.y - 1, x + sl.x + 16, y + sl.y + 16, 0xFF858585);
		} else Stage.call(GlassContainers.class, "drawShapes", s, e, cfg, grid, grid.box());
		e.text(e.font(), title, x + (inventory ? 97 : 8), y + (inventory ? 7 : 6), Theme.classic() ? 0xFF353535 : 0xFFDCE6F2, false);
		for (int i = 0; i < slots.size(); i++) {
			var sl = slots.get(i);
			if (i < 18 || i % 4 == 1) slot(e, x + sl.x, y + sl.y, i);
		}
		return s;
	}

	private void panels(Easel e, String kind) throws Exception {
		Screen s = container(e, kind.equals("inventory"), switch (kind) {
			case "inventory" -> "Crafting";
			case "sacks" -> "Mining Sack";
			case "bag" -> "Accessory Bag";
			case "rewards" -> "Reward Chest";
			default -> "Practice Chest";
		});
		if (kind.equals("sacks")) {
			List<Object> rows = new ArrayList<>();
			for (String id : List.of("DIAMOND", "EMERALD", "GOLD_INGOT", "REDSTONE", "IRON_INGOT", "COAL"))
				rows.add(Stage.make("dev.skyglass.data.Sacks$Row", id.replace('_', ' '), id, 123456L, 3456789d));
			sample(Sacks.class, "rowsCache", rows);
			sample(Sacks.class, "rowsAt", System.currentTimeMillis());
			Object panel = Stage.make("dev.skyglass.data.SackPanel", false);
			Stage.on(panel.getClass(), panel, "draw", e, e.font(), s, 0, 0);
		} else if (kind.equals("bag")) {
			List<Object> rows = new ArrayList<>();
			for (int i = 0; i < 4; i++) rows.add(Stage.make("dev.skyglass.inventory.Accessories$Row", "DIAMOND", "Practice Charm " + (i + 1), "Craft with four gems", 8, Rarity.values()[i + 1].rgb));
			sample(Accessories.class, "cached", Stage.make("dev.skyglass.inventory.Accessories$Summary", 1274, 82, 81, rows, List.of(), List.of(), 0, List.of(), false));
			sample(Accessories.class, "cachedVersion", Stage.field(Accessories.class, "version").get(null));
			sample(Accessories.class, "cachedLive", Stage.field(Accessories.class, "live").get(null));
			sample(Accessories.class, "cachedNames", Prices.names());
			sample(Accessories.class, "pricedAt", System.currentTimeMillis());
			Object panel = Stage.make("dev.skyglass.inventory.AccessoryPanel");
			Stage.on(panel.getClass(), panel, "draw", e, e.font(), s, 0, 0);
		} else if (kind.equals("rewards")) {
			Object chest = Stage.make("dev.skyglass.dungeon.RewardChest$Chest");
			List<Object> lines = new ArrayList<>();
			for (int i = 0; i < 4; i++) lines.add(Stage.make("dev.skyglass.dungeon.RewardChest$Line", item(i), "Gem", i == 0 ? 0d : 100000d, "Practice Gem " + i, i == 0 ? "-" : "100k"));
			for (var v : Map.of("lines", lines, "profit", -200000d, "cost", 500000d, "key", "Dungeon Chest Key", "totalText", "300k", "costText", "500k").entrySet())
				Stage.field(chest.getClass(), v.getKey()).set(chest, v.getValue());
			Stage.call(RewardChest.class, "draw", e, Minecraft.getInstance(), s, chest, 0L, new Fx.Smooth());
		} else if (kind.equals("recipe")) {
			sample(Stock.class, "at", System.currentTimeMillis());
			var view = new RecipeView();
			view.show("ENCHANTED_DIAMOND", false);
			Stage.field(RecipeView.class, "rowsFor").set(view, view.id());
			Stage.field(RecipeView.class, "rowsStock").set(view, Stock.version());
			Stage.field(RecipeView.class, "rows").set(view, List.of(new String[]{null, "NEEDS", "", ""}, new String[]{"DIAMOND", "Diamond", "63/160", "", "need"}, new String[]{"EMERALD", "Emerald", "80/40", "+", "need"}));
			view.draw(e, e.font(), 386, 39, 176, 222, 0, 0, true, true);
			Stage.call(Class.forName("dev.skyglass.gui.RecipeGlassTest"), "filled", e);
		}
	}

	@Test void filledSheets() throws Exception {
		Theme.hud = false;
		cfg.rarityBackground = cfg.rarityShowCommon = true;
		cfg.glassOpacity = 0.25f;
		for (String id : List.of("glassy", "classic")) for (String world : List.of("snow", "cave")) {
			cfg.theme = id;
			int previous = Letters.begin();
			try {
				for (String kind : List.of("chest", "inventory", "sacks", "bag", "recipe", "rewards")) {
					for (int strength : new int[]{20, 100}) {
						cfg.rarityOpacity = strength / 100f;
						Easel e = Easel.of(W, H);
						e.world = world;
						e.world();
						panels(e, kind);
						String name = "sheet-" + kind + "-" + id + "-" + world + "-" + strength;
						e.save(name);
						assertEquals(0f, e.pose().m20());
						e.faint.headMap(3.0).forEach((ratio, word) -> {
							faint.add(String.format(Locale.ROOT, "%s %.2f %s", name, ratio, word));
						});
					}
				}
			} finally {
				Letters.end(previous);
			}
		}
		assertTrue(faint.isEmpty(), String.join(" | ", faint));
	}
}
