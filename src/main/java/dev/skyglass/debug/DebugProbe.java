package dev.skyglass.debug;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.Window;
import dev.skyglass.combat.Alerts;
import dev.skyglass.combat.MobEsp;
import dev.skyglass.data.RarityGlow;
import dev.skyglass.desert.PeltGuide;
import dev.skyglass.dungeon.DungeonEsp;
import dev.skyglass.events.RiftFinds;
import dev.skyglass.foraging.Foraging;
import dev.skyglass.foraging.HuntingEsp;
import dev.skyglass.mining.BlockGlow;
import dev.skyglass.mining.CommissionMobs;
import dev.skyglass.mining.MineshaftEsp;
import dev.skyglass.mining.MiningFx;
import dev.skyglass.nav.GardenPests;
import dev.skyglass.social.People;
import dev.skyglass.util.Rx;
import dev.skyglass.world.EspLive;
import dev.skyglass.world.NameCache;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.phys.Vec3;

import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * What the debug recording ({@link DebugLog}) samples by itself while it runs: the header, every chat line, the action bar and the
 * server's titles, the sidebar and the tab list when they change, every opened screen with its slots, the clicks in menus, the world
 * around the player every five seconds (with which ESP claims which entity) and the frame times. All of it on the game's thread, at
 * most a few times a second; off, each hook is one check of {@link DebugLog#on}.
 */
public final class DebugProbe {
	private DebugProbe() {
	}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(DebugProbe::tick);
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (DebugLog.on && !overlay) DebugLog.log("chat", new Chat(message)); // action bar lines come through mixin/HudMixin
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (DebugLog.on) opened(screen);
		});
	}

	/** A chat line as it came: with its colours ({#RRGGBB}, § codes kept) and, behind it, as the plain text the features read. */
	private record Chat(Component c) {
		@Override
		public String toString() {
			String raw = DebugLog.styled(c), plain = dev.skyglass.util.Rx.noCodes(c.getString()).strip();
			return raw.equals(plain) ? raw : raw + "  ⟫  " + plain;
		}
	}

	// ---------------------------------------------------------------------------------------------- header ---

	private static long boardAt, fullAt, menuAt, worldAt, perfAt, minuteAt, menuDumpAt;
	private static List<String> lastBoard = List.of(), lastTab = List.of();
	private static String lastTitle = "", lastBar = "";
	private static boolean boardDirty, tabDirty;
	private static Island lastIsland;
	private static Screen lastScreen, slotScreen;
	private static int[] slotHash = new int[0];
	private static final int[] INV_HASH = new int[64];
	private static final Set<Integer> LORE_SEEN = new HashSet<>();

	static void started() {
		long now = System.currentTimeMillis();
		boardAt = fullAt = menuAt = worldAt = 0;
		perfAt = minuteAt = now;
		lastBoard = List.of();
		lastTab = List.of();
		lastTitle = "";
		lastBar = "";
		lastIsland = null;
		lastScreen = null;
		slotScreen = null;
		slotHash = new int[0];
		java.util.Arrays.fill(INV_HASH, 0);
		LORE_SEEN.clear();
		header();
	}

	private static String version(String mod) {
		return FabricLoader.getInstance().getModContainer(mod).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
	}

	private static void header() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		DebugLog.log("head", "SkyGlass " + SkyGlass.version() + "  |  Minecraft " + version("minecraft") + "  |  Fabric Loader " + version("fabricloader") + "  |  Fabric API " + version("fabric-api")
				+ "  |  Java " + System.getProperty("java.version") + "  |  " + System.getProperty("os.name"));
		DebugLog.log("head", "recording started " + java.time.LocalDateTime.now() + "  |  heartbeat keys: " + DebugLog.keyCount());
		try {
			var win = mc.getWindow();
			DebugLog.log("head", "effects=" + cfg.effects + " (" + (cfg.effects == 0 ? "Off" : cfg.effects == 1 ? "Minimal" : "Full") + ")  guiScale=" + win.getGuiScale() + "  window=" + win.getWidth() + "x"
					+ win.getHeight() + "  gui=" + win.getGuiScaledWidth() + "x" + win.getGuiScaledHeight() + "  server=" + (mc.getCurrentServer() == null ? "-" : mc.getCurrentServer().ip)
					+ "  memMax=" + Runtime.getRuntime().maxMemory() / (1024 * 1024) + "MB");
			DebugLog.log("head", "resource packs: " + mc.getResourcePackRepository().getSelectedIds());
		} catch (RuntimeException e) {
			DebugLog.log("head", "window / packs could not be read: " + e);
		}
		// the mods, without Fabric API's own parts and the JDK
		TreeMap<String, String> mods = new TreeMap<>();
		int parts = 0;
		for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
			String id = m.getMetadata().getId();
			if (id.startsWith("fabric-") && !id.equals("fabric-api") || id.equals("java") || id.equals("mixinextras")) {
				parts++;
				continue;
			}
			mods.put(id, m.getMetadata().getVersion().getFriendlyString());
		}
		StringBuilder b = new StringBuilder("mods (" + mods.size() + ", and " + parts + " library parts):");
		for (Map.Entry<String, String> e : mods.entrySet()) b.append("\n  ").append(e.getKey()).append(' ').append(e.getValue());
		DebugLog.log("mods", b.toString());
		try {
			DebugLog.log("conf", new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(cfg));
		} catch (RuntimeException e) {
			DebugLog.log("conf", "the config could not be written: " + e);
		}
	}

	// ------------------------------------------------------------------------------------------------ tick ---

	private static void tick(Minecraft mc) {
		if (!DebugLog.on) return;
		try {
			long now = System.currentTimeMillis();
			Screen screen = mc.gui.screen();
			if (screen != lastScreen) {
				if (screen == null) DebugLog.log("menu", "closed");
				else if (lastScreen == null || screen.getClass() != lastScreen.getClass()) opened(screen); // one that was opened without an init
				lastScreen = screen;
			}
			if (now - boardAt >= 1000) {
				boardAt = now;
				boardAndTab(mc, now);
				DebugLog.hudStates(now, "island " + BoardReader.island() + ", screen " + (screen == null ? "-" : screen.getClass().getSimpleName()));
			}
			if (now - menuAt >= 500) {
				menuAt = now;
				if (screen instanceof AbstractContainerScreen<?> cs) slots(cs, now);
			}
			if (now - worldAt >= 5000) {
				worldAt = now;
				world(mc);
			}
			if (now - perfAt >= 10_000) {
				perfAt = now;
				Runtime rt = Runtime.getRuntime();
				int ents = 0;
				if (mc.level != null) for (Entity ignored : mc.level.entitiesForRendering()) ents++;
				DebugLog.log("perf", DebugLog.takeFrames() + "  mcFps=" + mc.getFps() + "  mem=" + (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + "/" + rt.maxMemory() / (1024 * 1024) + "MB  entities=" + ents);
			}
			if (now - minuteAt >= 60_000) {
				minuteAt = now;
				DebugLog.minute();
			}
		} catch (RuntimeException e) {
			DebugLog.error("debug.DebugProbe.tick", e);
		}
	}

	// ----------------------------------------------------------------------------------- chat, bar, titles ---

	/** The action bar (mixin/HudMixin), when its text changed. */
	public static void actionBar(Component c) {
		if (c == null) return;
		String s = c.getString();
		if (s.equals(lastBar)) return;
		lastBar = s;
		DebugLog.log("abar", c);
	}

	/** A title or subtitle from the server (mixin/HudMixin). */
	public static void title(String kind, Component c) {
		DebugLog.log(kind, c == null ? "(cleared)" : c);
	}

	// ----------------------------------------------------------------------------------------- board and tab ---

	private static void boardAndTab(Minecraft mc, long now) {
		BoardState st = BoardReader.state();
		Island isl = BoardReader.island();
		TabInfo tab = BoardReader.tab();
		boolean full = now - fullAt >= 30_000;
		if (isl != lastIsland) {
			DebugLog.log("isle", lastIsland + " -> " + isl + "   area=\"" + (tab == null ? "" : tab.kv.get("area")) + "\"  location=\"" + (st == null ? "" : st.location) + "\"  sidebar=" + (st == null ? "none" : "\"" + st.title + "\""));
			lastIsland = isl;
			full = true;
			worldAt = 0; // the world around you right away
		}
		List<String> board = st == null ? List.of() : new ArrayList<>(st.lines);
		String title = st == null ? "" : st.title;
		List<String> tabNow = BoardReader.tabLines();
		if (!board.equals(lastBoard) || !title.equals(lastTitle)) {
			boardDirty = true;
			if (!full) {
				if (board.size() != lastBoard.size() || !title.equals(lastTitle)) DebugLog.log("board", "title=\"" + title + "\" lines=" + board.size() + (st == null ? "  (no sidebar)" : ""));
				for (int i = 0; i < board.size(); i++) if (i >= lastBoard.size() || !board.get(i).equals(lastBoard.get(i))) DebugLog.log("board", String.format("[%2d] %s", i, board.get(i)));
			}
			lastBoard = board;
			lastTitle = title;
		}
		if (!tabNow.equals(lastTab)) {
			tabDirty = true;
			if (!full) {
				Set<String> before = new HashSet<>(lastTab), after = new HashSet<>(tabNow);
				int n = 0;
				for (String l : lastTab) if (!after.contains(l) && n++ < 40) DebugLog.log("tab", "- " + tabLine(l));
				for (String l : tabNow) if (!before.contains(l) && n++ < 80) DebugLog.log("tab", "+ " + tabLine(l));
				if (n > 80) DebugLog.log("tab", "… " + (n - 80) + " more changes");
			}
			lastTab = tabNow;
		}
		if (!full) return;
		fullAt = now;
		if (st != null) {
			StringBuilder b = new StringBuilder("skyblock=" + st.skyblock + " lobby=" + st.lobby + " date=\"" + st.skyblockDate + "\" time=\"" + st.time + "\" location=\"" + st.locationIcon + " " + st.location + "\"");
			for (Map.Entry<BoardState.Stat, BoardState.Entry> e : st.stats.entrySet()) b.append(' ').append(e.getKey().name()).append('=').append(e.getValue().value());
			if (st.hasSlayer()) b.append(" slayer=\"").append(st.slayerBoss).append(" / ").append(st.slayerStatus).append('"');
			if (!st.objective.isEmpty()) b.append(" objective=").append(st.objective);
			if (!st.extras.isEmpty()) b.append(" unparsed=").append(st.extras);
			DebugLog.log("bstat", "island=" + isl + " " + b);
		}
		if (boardDirty) {
			boardDirty = false;
			StringBuilder b = new StringBuilder("FULL title=\"" + title + "\" lines=" + board.size());
			for (int i = 0; i < board.size(); i++) b.append(String.format("%n  [%2d] %s", i, board.get(i)));
			DebugLog.log("board", b.toString());
		}
		if (tabDirty) {
			tabDirty = false;
			StringBuilder b = new StringBuilder("FULL lines=" + tabNow.size() + " widgets=" + (tab == null ? "[]" : tab.widgets.keySet()));
			for (int i = 0; i < tabNow.size(); i++) if (!tabNow.get(i).isBlank()) b.append(String.format("%n  [%2d] %s", i, tabLine(tabNow.get(i))));
			DebugLog.log("tab", b.toString());
		}
	}

	private static String tabLine(String l) {
		return !l.isEmpty() && l.charAt(0) == TabInfo.HEADING ? "[H] " + l.substring(1) : l;
	}

	// ------------------------------------------------------------------------------------------------ menus ---

	private static void opened(Screen screen) {
		if (screen == slotScreen) return; // a resize: the same screen again
		slotScreen = screen;
		slotHash = new int[0];
		StringBuilder b = new StringBuilder("open " + screen.getClass().getName() + "  title=\"" + screen.getTitle().getString() + "\"  size=" + screen.width + "x" + screen.height);
		if (screen instanceof AbstractContainerScreen<?> cs) b.append("  slots=").append(cs.getMenu().slots.size()).append("  menu=").append(cs.getMenu().getClass().getSimpleName());
		DebugLog.log("menu", b.toString());
	}

	private static int hash(ItemStack s) {
		if (s.isEmpty()) return 0;
		int h = ItemStack.hashItemAndComponents(s) * 31 + s.getCount();
		return h == 0 ? 1 : h;
	}

	/** The slots of the open menu whose content changed (all of them the first time), at most once a second. */
	private static void slots(AbstractContainerScreen<?> cs, long now) {
		List<Slot> slots = cs.getMenu().slots;
		boolean first = slotHash.length != slots.size();
		if (first) slotHash = new int[slots.size()];
		if (!first && now - menuDumpAt < 1000) return;
		int changed = 0, filler = 0;
		StringBuilder b = null;
		for (int i = 0; i < slots.size(); i++) {
			Slot slot = slots.get(i);
			ItemStack s = slot.getItem();
			int h = hash(s);
			boolean own = slot.container instanceof Inventory;
			int at = own ? slot.getContainerSlot() : i;
			int[] known = own ? INV_HASH : slotHash;
			if (at < 0 || at >= known.length || known[at] == h) continue;
			known[at] = h;
			if (!own && !s.isEmpty() && ItemUtil.isFiller(s)) {
				filler++;
				continue;
			}
			if (changed++ >= 120) continue;
			if (b == null) b = new StringBuilder();
			b.append('\n').append(own ? "  inv " : "  slot ").append(String.format("%3d ", at));
			item(b, s, !own);
		}
		if (b == null && filler == 0) return;
		menuDumpAt = now;
		DebugLog.log("slots", "\"" + cs.getTitle().getString() + "\" " + (first ? "content" : "changed") + ": " + changed + " slots" + (filler > 0 ? ", " + filler + " filler panes" : "") + (changed > 120 ? " (120 written)" : "")
				+ (b == null ? "" : b));
	}

	/** An item in one line - kind, count, SkyBlock id, name - and its text the first time it is seen in this recording. */
	private static void item(StringBuilder b, ItemStack s, boolean withLore) {
		if (s.isEmpty()) {
			b.append("(empty)");
			return;
		}
		b.append(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()).append(" x").append(s.getCount());
		String id = SbKey.idOf(s);
		if (!id.isEmpty()) b.append(" id=").append(id);
		b.append(" \"").append(ItemUtil.name(s)).append('"');
		if (!withLore) return;
		List<String> lore = ItemUtil.lore(s);
		if (lore.isEmpty()) return;
		int h = lore.hashCode();
		b.append(" lore#").append(Integer.toHexString(h));
		if (LORE_SEEN.size() > 20_000) LORE_SEEN.clear();
		if (!LORE_SEEN.add(h)) return; // written before under this number
		int n = 0;
		for (String l : lore) {
			if (n++ >= 60) {
				b.append("\n        | … ").append(lore.size() - 60).append(" more lines");
				break;
			}
			b.append("\n        | ").append(l.length() > 300 ? l.substring(0, 300) + " …" : l);
		}
	}

	/** A click in a menu (mixin/AbstractContainerScreenMixin), before SkyGlass decides about it. */
	public static void click(Screen screen, Slot slot, int slotId, int button, Object type) {
		StringBuilder b = new StringBuilder("slot=" + slotId + " button=" + button + " type=" + type + " item=");
		if (slot == null) b.append("(none)");
		else item(b, slot.getItem(), false);
		DebugLog.log("click", b.append("  in \"").append(screen.getTitle().getString()).append('"').toString());
	}

	/** SkyGlass did not send that click. */
	public static void blocked(String by) {
		DebugLog.log("click", "BLOCKED by " + by);
	}

	// ------------------------------------------------------------------------------------------------ world ---

	private record Prov(String name, ToIntFunction<Entity> color) {
	}

	/** The glow providers, as mixin/EntityMixin asks them (the first that answers gives the colour). */
	private static final DebugProbe.Prov[] GLOW = new DebugProbe.Prov[]{
		new DebugProbe.Prov("RarityGlow", RarityGlow::colorOf),
		new DebugProbe.Prov("MobEsp", MobEsp::glowColor),
		new DebugProbe.Prov("MineshaftEsp", MineshaftEsp::glowColor),
		new DebugProbe.Prov("Alerts", Alerts::glowColor),
		new DebugProbe.Prov("DungeonEsp", DungeonEsp::glowColor),
		new DebugProbe.Prov("Foraging", Foraging::glowColor),
		new DebugProbe.Prov("HuntingEsp", HuntingEsp::glowColor),
		new DebugProbe.Prov("GardenPests", GardenPests::glowColor),
		new DebugProbe.Prov("MiningFx", MiningFx::glowColor),
		new DebugProbe.Prov("CommissionMobs", CommissionMobs::glowColor),
		new DebugProbe.Prov("PeltGuide", PeltGuide::glowColor),
		new DebugProbe.Prov("People", People::glowColor),
		new DebugProbe.Prov("RiftFinds", RiftFinds::glowColor)
	};

	/** Which ESP claims this entity and with what colour ("MobEsp#FF5555 Alerts#55FF55"), "" for none. */
	static String claims(Entity e) {
		StringBuilder b = new StringBuilder();
		for (Prov p : GLOW) {
			int c;
			try {
				c = p.color().applyAsInt(e);
			} catch (RuntimeException ex) {
				DebugLog.error("glow provider " + p.name(), ex);
				continue;
			}
			if (c >= 0) b.append(b.length() == 0 ? "" : " ").append(p.name()).append('#').append(String.format("%06X", c & 0xFFFFFF));
		}
		try {
			if (dev.skyglass.mining.BlockGlow.owns(e)) {
				DebugLog.hit("glow.mining.BlockGlow");
				b.append(b.length() == 0 ? "" : " ").append("BlockGlow").append(dev.skyglass.mining.BlockGlow.stale(e) ? "(stale)" : "");
			}
		} catch (RuntimeException ex) {
			DebugLog.error("glow provider BlockGlow", ex);
		}
		return b.toString();
	}

	private static String at(net.minecraft.world.phys.Vec3 v) {
		return String.format(Locale.ROOT, "%.1f,%.1f,%.1f", v.x, v.y, v.z);
	}

	private static int lastHeld;

	/** Every five seconds: where you are, what you hold and wear, the entities within 40 blocks by kind, and every named or claimed one. */
	private static void world(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			DebugLog.log("world", "not in a world");
			return;
		}
		BoardState st = BoardReader.state();
		int range = GlassConfig.get().espRange;
		StringBuilder b = new StringBuilder("pos=" + at(mc.player.position()) + " island=" + BoardReader.island() + " location=\"" + (st == null ? "" : st.location) + "\" dimension="
				+ mc.level.dimension().identifier().getPath() + " espRange=" + range);
		b.append("\n  held: ");
		ItemStack held = mc.player.getMainHandItem();
		int hh = hash(held);
		item(b, held, hh != lastHeld);
		lastHeld = hh;
		b.append("\n  armor:");
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack a = mc.player.getItemBySlot(slot);
			String id = SbKey.idOf(a);
			b.append(' ').append(slot.getName()).append('=').append(a.isEmpty() ? "-" : id.isEmpty() ? BuiltInRegistries.ITEM.getKey(a.getItem()).getPath() : id);
		}
		TreeMap<String, Integer> kinds = new TreeMap<>();
		List<Entity> named = new ArrayList<>();
		Map<Entity, String> claimed = new java.util.IdentityHashMap<>();
		int total = 0;
		for (Entity e : mc.level.entitiesForRendering()) {
			total++;
			if (e == mc.player || e.distanceToSqr(mc.player) > 40 * 40) continue;
			kinds.merge(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), 1, Integer::sum);
			String c = claims(e);
			if (!c.isEmpty()) claimed.put(e, c);
			if (e.hasCustomName() || !c.isEmpty() || e.isCurrentlyGlowing() || e instanceof net.minecraft.world.entity.Display.TextDisplay) named.add(e);
		}
		b.append("\n  entities within 40 (").append(total).append(" loaded):");
		for (Map.Entry<String, Integer> e : kinds.entrySet()) b.append(' ').append(e.getKey()).append('=').append(e.getValue());
		named.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)));
		int n = 0;
		for (Entity e : named) {
			if (n++ >= 80) {
				b.append("\n  … ").append(named.size() - 80).append(" more named entities");
				break;
			}
			double d = Math.sqrt(e.distanceToSqr(mc.player));
			b.append(String.format(Locale.ROOT, "%n  ent %5.1fm %-14s #%-7d ", d, BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), e.getId()));
			if (e.hasCustomName()) b.append('"').append(dev.skyglass.world.NameCache.plain(e)).append('"');
			else if (e instanceof net.minecraft.world.entity.Display.TextDisplay td && td.textRenderState() != null) b.append("text \"").append(td.textRenderState().text().getString().replace("\n", " / ")).append('"');
			else b.append("(no name)");
			if (e.isInvisible()) b.append(" invisible");
			boolean glows = mc.shouldEntityAppearGlowing(e);
			b.append(" glow=").append(glows ? "YES" : "no");
			if (e.isCurrentlyGlowing()) b.append("(server)");
			String c = claimed.get(e);
			if (c != null) {
				b.append(" claimed=[").append(c).append(']');
				if (glows) b.append(" colour=#").append(String.format("%06X", e.getTeamColor() & 0xFFFFFF));
				else b.append(" NOT GLOWING: ").append(dev.skyglass.world.EspLive.gone(e) ? "dead or removed" : d > range ? "farther than espRange " + range : "unknown");
			}
		}
		DebugLog.log("world", b.toString());
	}
}
