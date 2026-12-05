package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The shards you still need (5.12.2026, asked for): a panel beside the Hunting Box, as big as the menu and left of it. "Level up": every
 * shard you have that is not maxed - "+4" = what the next level still needs (green "Syphon" when you have enough) and how many it takes
 * to level 10; "Missing": the shards you never had, with where to get them. The numbers come from SkyAttribute (inside SkyGlass: it keeps
 * each profile's box, all pages, and knows each rarity's levels); without it, from the pages of the box opened now, to the next level
 * only. A click on a line (its "?") opens SkyAttribute on that shard and asks its AI how to get it. The wheel scrolls the list.
 */
public final class ShardNeeds {
	private ShardNeeds() {
	}

	static final Pattern TITLE = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Hunting Box$");
	static final Pattern OWNED = Pattern.compile("^Owned: ([\\d,]+) Shards?");
	/** "Syphon 1 more to level up!" (seen in the game), "Syphon 4 shards to level up!", "Syphon 1 shard to unlock!". */
	static final Pattern SYPHON = Pattern.compile("^Syphon (\\d+) (?:more|shards?) to (?:level up|unlock)!?");
	static final Pattern MAXED = Pattern.compile("^Attribute Maxed!?$");
	/** The attribute's line: "Forest Fishing X (Fishing)", "Fig Sharpening (Foraging)" (not unlocked yet). */
	static final Pattern ATTRIBUTE = Pattern.compile("^\\S.*? (?:([IVX]{1,4}) )?\\([A-Z][A-Za-z]+\\)$");
	private static final String[] TABS = {"Level up", "Missing"};
	private static final int ROW = 24, PAD = 8, TINT = Ui.TEAL;

	/** One shard of the list; toMax -1 when not known (without SkyAttribute). */
	record Need(String name, String rarity, int level, int owned, int toNext, int toMax, String where) {
		boolean ready() {
			return toNext == 0 && level < 10;
		}
	}

	/** The two lists: shards you have that are not maxed (ready ones first, then the fewest to their next level), and the missing. */
	record Lists(List<Need> levelUp, List<Need> missing, boolean full) {
		int ready() {
			int n = 0;
			for (Need x : levelUp) if (x.ready()) n++;
			return n;
		}
	}

	private static int tab;
	/** Without SkyAttribute: what the box's pages showed (this profile, since the game started). */
	private static final Map<String, Need> SEEN = new LinkedHashMap<>();
	private static String seenFor = "";
	/** The pictures of the shards the box showed (name -> its item). */
	private static final Map<String, ItemStack> PICTURES = new HashMap<>();

	// ------------------------------------------------------------------------------------------------ reading (no game needed: tested)

	/** {owned, to the next level (-1: no such line), level (-1: not known), maxed (1/0)} from a shard's lore; null when it is no shard's. */
	static int[] lore(List<String> lore) {
		int owned = -1, next = -1, level = -1, maxed = 0;
		for (String l : lore) {
			String s = l.strip();
			Matcher m;
			if ((m = OWNED.matcher(s)).find()) owned = Integer.parseInt(m.group(1).replace(",", ""));
			else if ((m = SYPHON.matcher(s)).find()) next = Integer.parseInt(m.group(1));
			else if (MAXED.matcher(s).find()) maxed = 1;
			else if (level < 0 && owned < 0 && (m = ATTRIBUTE.matcher(s)).matches()) level = m.group(1) == null ? 0 : roman(m.group(1));
		}
		return owned < 0 ? null : new int[] {owned, next, level, maxed};
	}

	static int roman(String r) {
		int n = 0, prev = 0;
		for (int i = r.length() - 1; i >= 0; i--) {
			int v = switch (r.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				default -> 0;
			};
			n += v < prev ? -v : v;
			prev = Math.max(prev, v);
		}
		return n;
	}

	/** SkyAttribute's maps (see its ShardNeedsExport) as the two lists; shards the box cannot level are left out. */
	static Lists fromBridge(List<?> all) {
		List<Need> up = new ArrayList<>(), missing = new ArrayList<>();
		for (Object o : all) {
			if (!(o instanceof Map<?, ?> m) || Boolean.FALSE.equals(m.get("syphonable"))) continue;
			String name = m.get("name") instanceof String s ? s : null;
			if (name == null) continue;
			Need n = new Need(name, m.get("rarity") instanceof String r ? r : "", num(m.get("level")), num(m.get("owned")), num(m.get("toNext")),
					num(m.get("toMax")), m.get("where") instanceof String w ? w : "");
			if (n.level() >= 10) continue;
			if (n.owned() == 0 && n.level() == 0) missing.add(n);
			else up.add(n);
		}
		return new Lists(sortUp(up), sortMissing(missing), true);
	}

	/** Without SkyAttribute: the shards the pages showed, not maxed. */
	static Lists fromPages(Collection<Need> seen) {
		List<Need> up = new ArrayList<>();
		for (Need n : seen) if (n.level() < 10 && n.toNext() >= 0) up.add(n);
		return new Lists(sortUp(up), List.of(), false);
	}

	private static List<Need> sortUp(List<Need> l) {
		l.sort(Comparator.comparing((Need n) -> !n.ready()).thenComparingInt(Need::toNext).thenComparingInt(n -> n.toMax() < 0 ? Integer.MAX_VALUE : n.toMax())
				.thenComparing(Need::name));
		return l;
	}

	private static List<Need> sortMissing(List<Need> l) {
		l.sort(Comparator.comparingInt((Need n) -> rarityRank(n.rarity())).thenComparing(Need::name));
		return l;
	}

	private static int num(Object o) {
		return o instanceof Number n ? n.intValue() : 0;
	}

	static int rarityRank(String r) {
		return switch (r) {
			case "COMMON" -> 0;
			case "UNCOMMON" -> 1;
			case "RARE" -> 2;
			case "EPIC" -> 3;
			case "LEGENDARY" -> 4;
			default -> 5;
		};
	}

	private static int rarityColor(String r) {
		return switch (r) {
			case "UNCOMMON" -> 0x55FF55;
			case "RARE" -> 0x5555FF;
			case "EPIC" -> 0xAA00AA;
			case "LEGENDARY" -> 0xFFAA00;
			default -> 0xFFFFFF;
		};
	}

	/** The question SkyAttribute's AI gets for a shard (the owner's words). */
	static String question(String shard) {
		return "Wie bekomme ich diesen Shard: " + shard + "?";
	}

	// ------------------------------------------------------------------------------------------------ the menu

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs) || !TITLE.matcher(dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()).strip()).matches()) return;
			Panel panel = new Panel();
			int[] state = {Integer.MIN_VALUE};
			long[] readAt = {0};
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().shardNeeds || mc.player == null) return;
				try {
					long now = System.currentTimeMillis();
					int st = cs.getMenu().getStateId();
					if (st != state[0] || now - readAt[0] > 1500) { // the page when it changed, and every 1.5 s (SkyAttribute reads it too)
						state[0] = st;
						readAt[0] = now;
						panel.lists = read(mc, cs);
					}
					panel.draw(g, mc.font, s, mx, my);
				} catch (RuntimeException e) {
					dev.skyglass.debug.DebugLog.error("foraging.ShardNeeds", e);
				}
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !GlassConfig.get().shardNeeds || !panel.clicked(mc, e.x(), e.y()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !GlassConfig.get().shardNeeds || !panel.scrolled(mx, my, sy));
		});
	}

	/** Whether the panel stands beside this screen (the old Hunting Box card then keeps away). */
	public static boolean showing(Screen screen) {
		return GlassConfig.get().shardNeeds && screen != null && TITLE.matcher(dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()).strip()).matches();
	}

	/** The page's shards (pictures, and the list without SkyAttribute), then the lists. */
	private static Lists read(Minecraft mc, ContainerScreen cs) {
		String profile = dev.skyglass.board.BoardTracker.profileName();
		if (!profile.equals(seenFor)) { // another profile: another box
			SEEN.clear();
			seenFor = profile;
		}
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			int[] l = lore(ItemUtil.lore(st));
			if (l == null) continue;
			String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(st)).strip();
			if (name.endsWith(" Shard")) name = name.substring(0, name.length() - " Shard".length());
			if (name.isEmpty()) continue;
			if (PICTURES.size() < 512) PICTURES.putIfAbsent(name, st.copyWithCount(1));
			int level = l[3] == 1 ? 10 : l[2];
			SEEN.put(name, new Need(name, "", Math.max(0, level), l[0], l[3] == 1 ? 0 : l[1], -1, ""));
		}
		dev.skyglass.ai.AiTools.Tool t = dev.skyglass.ai.AiTools.of("skyattribute");
		if (t != null) {
			try {
				if (t.bridge().apply("shard-needs") instanceof List<?> all && !all.isEmpty()) return fromBridge(all);
			} catch (RuntimeException | LinkageError e) {
				dev.skyglass.debug.DebugLog.error("foraging.ShardNeeds.bridge", e); // an older SkyAttribute: the pages
			}
		}
		return fromPages(SEEN.values());
	}

	/** Opens SkyAttribute on the shard's page; its AI gets the question at once. */
	static void ask(Minecraft mc, String shard) {
		dev.skyglass.ai.AiTools.Tool t = dev.skyglass.ai.AiTools.of("skyattribute");
		Object sc = null;
		if (t != null) {
			try {
				sc = t.bridge().apply(Map.of("ask", question(shard), "shard", shard));
			} catch (RuntimeException | LinkageError e) {
				dev.skyglass.debug.DebugLog.error("foraging.ShardNeeds.ask", e);
			}
		}
		if (!(sc instanceof Screen next)) {
			dev.skyglass.gui.LuckShow.say(t == null ? "SkyAttribute is not there" : "SkyAttribute is too old for this", 0xFF8A5C);
			return;
		}
		mc.execute(() -> mc.gui.setScreen(next)); // after the click: the box closes, closing SkyAttribute goes back to the game
	}

	// ------------------------------------------------------------------------------------------------ the panel (one per open box)

	private static final class Panel {
		private final Texts texts = new Texts();
		Lists lists = new Lists(List.of(), List.of(), false);
		private float scroll, scrollTarget, sel = tab;
		private long scrolledAt, frameAt;
		private int px, py, pw, ph, segY, listTop, listBottom, first, last;
		private boolean shown;
		/** The lines cut to the panel's width, made again when the lists or the width change. */
		private final Map<Need, String[]> cut = new HashMap<>();
		private Lists cutFor;
		private int cutWidth;

		private List<Need> rows() {
			return tab == 1 ? lists.missing() : lists.levelUp();
		}

		void draw(GuiGraphicsExtractor g, Font font, Screen s, int mx, int my) {
			int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 222) / 2, 176, 222};
			pw = Math.min(box[2], Math.max(150, box[0] - 12));
			ph = box[3];
			px = box[0] - 8 - pw;
			py = box[1];
			shown = px >= 4 && pw >= 150;
			if (!shown) return;
			long now = System.currentTimeMillis();
			float dt = frameAt == 0 ? 0f : Math.min(0.1f, (now - frameAt) / 1000f);
			frameAt = now;
			List<Need> rows = rows();
			int head = 0xFF000000 | Theme.titleColor(Ui.accent() & 0xFFFFFF);
			int heroY = py + 20, capY = heroY + 19;
			segY = capY + 13;
			listTop = segY + 21;
			listBottom = py + ph - 6;
			float max = Math.max(0, rows.size() * ROW - (listBottom - listTop));
			scrollTarget = Math.max(0, Math.min(max, scrollTarget));
			scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-dt * 16f));
			sel += (tab - sel) * (1f - (float) Math.exp(-dt * 18f));
			int sw = pw - 2 * PAD;
			Glass.begin();
			try {
				GlassKit.pane(g, px, py, pw, ph, Math.max(6, Math.min(12, GlassConfig.get().cornerRadius + 4)));
				Symbols.draw(g, Symbols.GEM, px + PAD, py + 6, 0xFF000000 | TINT);
				int hov = inside(mx, my, px + PAD, segY, sw, 16) ? Math.min(TABS.length - 1, (mx - px - PAD) * TABS.length / sw) : -1;
				Controls.segmented(g, font, texts, px + PAD, segY, sw, TABS, sel, tab, hov, 1f);
			} finally {
				Glass.end(g);
			}
			texts.flush(g, font);
			g.text(font, "Shards", px + PAD + 13, py + 7, head, false);
			String right = lists.full() ? "all pages" : "pages opened";
			g.text(font, right, px + pw - PAD - font.width(right), py + 7, Ui.TERTIARY, false);
			String hero = String.format(Locale.ROOT, "%,d", lists.levelUp().size());
			g.pose().pushMatrix();
			g.pose().translate(px + PAD, heroY);
			g.pose().scale(2f, 2f);
			g.text(font, hero, 0, 0, Ui.LABEL, false);
			g.pose().popMatrix();
			g.text(font, "not maxed", px + PAD + font.width(hero) * 2 + 3, heroY + 8, Ui.SECONDARY, false);
			int ready = lists.ready();
			String cap = ready > 0 ? ready + " can level up now" : "None can level up yet";
			if (lists.full()) cap += " · " + lists.missing().size() + " never had";
			g.text(font, Texts.fit(font, cap, sw), px + PAD, capY, ready > 0 ? 0xFF000000 | Ui.GREEN : Ui.SECONDARY, false);
			list(g, font, rows, mx, my, max);
		}

		/** The second line and the number on the right of a row, cut once. */
		private String[] cut(Font font, Need n) {
			if (cutFor != lists || cutWidth != pw) {
				cut.clear();
				cutFor = lists;
				cutWidth = pw;
			}
			String[] known = cut.get(n);
			if (known != null) return known;
			String num = n.ready() ? "Syphon" : "+" + n.toNext();
			int room = pw - 28 - PAD - 16 - font.width(num) - 6;
			String sub;
			if (tab == 1 || n.owned() == 0 && n.level() == 0) sub = (n.toMax() > 0 ? n.toMax() + " to max" : "") + (n.where().isEmpty() ? "" : (n.toMax() > 0 ? " · " : "") + n.where());
			else sub = "Lv " + n.level() + " · " + n.owned() + " owned" + (n.toMax() >= 0 ? " · " + n.toMax() + " to max" : "");
			String[] made = {Texts.fit(font, n.name(), room), Texts.fit(font, sub, pw - 28 - PAD - 16), num};
			cut.put(n, made);
			return made;
		}

		private void list(GuiGraphicsExtractor g, Font font, List<Need> rows, int mx, int my, float max) {
			first = last = 0;
			g.enableScissor(px, listTop, px + pw, listBottom);
			try {
				if (rows.isEmpty()) {
					String e = tab == 1 ? (lists.full() ? "You have had every shard." : "SkyAttribute knows the shards you never had.")
							: lists.full() ? "Every shard you have is maxed - or open your Hunting Box's pages once." : "Open the box's pages: their shards show here.";
					int ly = listTop + 6;
					for (String l : Texts.wrap(font, e, pw - 2 * PAD)) {
						g.text(font, l, px + PAD, ly, Ui.SECONDARY, false);
						ly += 10;
					}
					return;
				}
				int base = listTop - Math.round(scroll);
				first = Math.max(0, Math.round(scroll) / ROW);
				last = Math.min(rows.size(), first + (listBottom - listTop) / ROW + 2);
				boolean inList = my >= listTop && my < listBottom;
				Glass.begin();
				try {
					for (int i = first; i < last; i++) {
						int ry = base + i * ROW;
						boolean over = inList && inside(mx, my, px + 4, ry, pw - 8, ROW);
						if (over) Glass.round(g, px + 4, ry, pw - 8, ROW, Ui.R_HOVER, Ui.HOVER);
						int bx = px + pw - PAD - 12, by = ry + 6; // the "?" - SkyAttribute's AI
						Glass.round(g, bx, by, 12, 12, 6, Glass.argb(over ? 0xE0 : 0x55, TINT));
						if (i < rows.size() - 1) Controls.separator(g, px + 28, px + pw - PAD, ry + ROW, 1f);
					}
					if (max > 0 && System.currentTimeMillis() - scrolledAt < 900) { // a thin bar while you scroll
						int track = listBottom - listTop - 4, thumb = Math.max(16, Math.round(track * track / (track + max)));
						Glass.round(g, px + pw - 4, listTop + 2 + Math.round((track - thumb) * (scroll / max)), 3, thumb, 1, 0x66FFFFFF);
					}
				} finally {
					Glass.end(g);
				}
				for (int i = first; i < last; i++) {
					Need n = rows.get(i);
					ItemStack icon = Icons.of(Shards.idOf(n.name()));
					if (icon == null) icon = PICTURES.get(n.name());
					if (icon != null) g.item(icon, px + PAD - 2, base + i * ROW + 4);
				}
				for (int i = first; i < last; i++) {
					Need n = rows.get(i);
					int ry = base + i * ROW;
					String[] t = cut(font, n);
					int nameColor = n.rarity().isEmpty() ? Ui.LABEL : 0xFF000000 | Glass.lighten(rarityColor(n.rarity()), 0.15f);
					g.text(font, t[0], px + 28, ry + 3, nameColor, false);
					g.text(font, t[1], px + 28, ry + 13, Ui.SECONDARY, false);
					int numColor = n.ready() ? 0xFF000000 | Ui.GREEN : 0xFF000000 | Ui.YELLOW;
					g.text(font, t[2], px + pw - PAD - 16 - font.width(t[2]), ry + 3, numColor, false);
					g.text(font, "?", px + pw - PAD - 12 + (12 - font.width("?")) / 2 + 1, ry + 8, Ui.LABEL, false);
				}
			} finally {
				g.disableScissor();
			}
		}

		/** True when the click was the panel's (never through to the menu: an item on the cursor would be dropped). */
		boolean clicked(Minecraft mc, double x, double y) {
			if (!shown || !inside((int) x, (int) y, px, py, pw, ph)) return false;
			int sw = pw - 2 * PAD;
			if (inside((int) x, (int) y, px + PAD, segY, sw, 16)) {
				int t = Math.max(0, Math.min(TABS.length - 1, (int) ((x - px - PAD) * TABS.length / sw)));
				if (t != tab) {
					tab = t;
					scroll = scrollTarget = 0;
				}
			} else if (y >= listTop && y < listBottom) {
				List<Need> rows = rows();
				int i = (int) Math.floor((y - listTop + scroll) / ROW);
				if (i >= first && i < last && i < rows.size()) ask(mc, rows.get(i).name());
			}
			return true;
		}

		boolean scrolled(double x, double y, double amount) {
			if (!shown || !inside((int) x, (int) y, px, py, pw, ph)) return false;
			scrollTarget -= (float) amount * ROW * 1.5f;
			scrolledAt = System.currentTimeMillis();
			return true;
		}

		private static boolean inside(int mx, int my, int x, int y, int w, int h) {
			return mx >= x && my >= y && mx < x + w && my < y + h;
		}
	}
}
