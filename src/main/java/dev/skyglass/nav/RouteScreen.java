package dev.skyglass.nav;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.ai.RouteText;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.nav.RouteCatalog.Listing;
import dev.skyglass.nav.RouteLibrary.Saved;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The routes dashboard (5.1, docs/ROUTES-DASHBOARD.md R1): one window for everything about waypoints and routes - {@code /sg wp}.
 * <ul>
 * <li><b>Active</b>: the route you follow, large - where you are in it, the next point, and its points from above.</li>
 * <li><b>Library</b>: your routes as cards. A card's banner is the route's material ({@link RouteArt}).</li>
 * <li><b>Catalog</b>: every route there is to install, as the same cards on shelves (1.1.2027): the gem routes of the mineshafts that come
 * with SkyGlass, and all public routes of waypointermod.com. A click reads the route and says what is in it; Install puts it into the library.</li>
 * <li><b>Editor</b>: one route's settings and points, changed in place.</li>
 * </ul>
 * Drawn with the design system only (no game buttons); each layer of the window is one GUI element. The cards are built when
 * what they show changes, not every frame. The site is asked only from the Catalog page.
 */
public final class RouteScreen extends Screen {
	private static final int ACTIVE = 0, LIBRARY = 1, CATALOG = 2, EDITOR = 3;
	private static final String[] PAGES = {"Active", "Library", "Catalog", "Editor"};
	private static final Symbols.Glyph[] GLYPHS = {Symbols.ARROW, Symbols.LIST, Symbols.GRID, Symbols.GEAR};
	private static final int SIDE = 112, CARD_H = 92, BANNER_H = 40, GAP = 8, FOOT = 46;

	private static final int K_PAGE = 1, K_CARD = 2, K_BUTTON = 3, K_CHIP = 4, K_FIELD = 5, K_POINT = 6, K_CLOSE = 7, K_SEARCH = 8, K_CLEAR = 9, K_SHELF = 10;
	private static final int B_START = 1, B_EDIT = 2, B_COPY = 3, B_DELETE = 4, B_INSTALL = 5, B_PREV = 6, B_NEXT = 7, B_STOP = 8, B_SKIP = 9,
			B_SAVE = 10, B_POINT = 11, B_POINT_DELETE = 12, B_UP = 13, B_DOWN = 14, B_LOOP = 15, B_LIBRARY = 16, B_MOTION = 17, B_ORDER = 18, B_INSTALL_START = 19, B_RUN = 20, B_UNINSTALL = 21;
	private static final int C_NEW = 1, C_PASTE = 2, C_MARK = 3, C_ISLAND = 4, C_HERE = 5, C_SORT = 6, C_SHORTER = 7, C_RECORD = 8;
	private static final int SHELF_H = 24;

	/** A card as it is drawn: every word already cut to the card's width. */
	private record Card(String id, String title, String line1, String line2, String badge, String label, String place, RouteArt.Art art, Object ref) {
	}

	/** A text field of the editor. */
	private static final class Field {
		final String label;
		final int max;
		String value = "";

		Field(String label, int max) {
			this.label = label;
			this.max = max;
		}
	}

	private final Screen parent;
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private int page = LIBRARY;
	private String query = "", status = "";
	private final float[] scroll = new float[4];
	// the library
	private String selected;
	private long deleteArmed;
	// the catalog
	private List<Listing> rows = List.of(), updates = List.of(), site;
	private RouteCatalog.Shelf shelf = RouteCatalog.Shelf.ALL;
	private String shown;
	private final int[] counts = new int[RouteCatalog.Shelf.values().length];
	private String zone = "", zoneName = "", detail = "", about = "";
	private int pick = -1, looked;
	private boolean busy, here, checked;
	// the editor
	private Saved edit;
	private int point = -1;
	private boolean loop;
	/** What the route says of its order: "" (found out), "fixed", "any". */
	private String mode = "";
	private Field focus;
	private final Field fName = new Field("Name", 64), fIsland = new Field("Island · blank for automatic", 40), fReach = new Field("Reach radius", 6),
			fColor = new Field("Color · #RRGGBB", 7), pXyz = new Field("X Y Z", 40), pName = new Field("Point name", 24), pColor = new Field("Point color · #RRGGBB", 7);
	// the cards, and what they were built from
	private List<Card> cards = List.of();
	private Object builtFrom, builtActive;
	private String builtQuery;
	private int builtPage = -1, builtWidth;
	private RouteCatalog.Shelf builtShelf;
	// the last frame's layout, and its time for everything that moves
	private int cx, cy, cw, ch, cols = 1, cardW = 170;
	private float now;

	public RouteScreen(Screen parent) {
		this(parent, null);
	}

	/** Opens on a route of the library: its points in the editor. */
	public RouteScreen(Screen parent, String selected) {
		super(Component.literal("Routes"));
		this.parent = parent;
		this.selected = selected;
		Saved route = RouteLibrary.lookup(selected);
		if (route != null) edit(route);
		else if (Route.active()) page = ACTIVE;
	}

	@Override protected void init() {
		Island now = BoardReader.island();
		zone = now == null || now == Island.UNKNOWN ? "" : now.display;
		zoneName = zone.isEmpty() ? "" : now.display;
		if (zone.isEmpty()) here = false;
	}

	// ------------------------------------------------------------------------------------------------ pages

	private void go(int to) {
		if (to == EDITOR && edit == null) {
			Saved route = RouteLibrary.lookup(selected);
			if (route == null) {
				status = "Pick a route in the library first.";
				to = LIBRARY;
			} else {
				edit(route);
				return;
			}
		}
		page = to;
		focus = null;
		query = "";
		deleteArmed = 0;
		if (to == CATALOG && !checked) {
			checked = true;
			RouteCatalog.check(RouteLibrary.all()).whenComplete((found, failure) -> minecraft.execute(() -> {
				if (failure != null || found == null || found.isEmpty()) return;
				updates = found;
				shown = null;
			}));
		}
		shelf = RouteCatalog.Shelf.ALL;
		if (to != CATALOG) return;
		shown = null;
		if (site != null) return;
		status = "Loading the public routes…";
		RouteCatalog.all().whenComplete((found, failure) -> minecraft.execute(() -> {
			if (failure == null) site = found;
			if (page == CATALOG) status = failure == null ? "" : "The public catalog could not be reached. These work without it.";
			shown = null;
		}));
	}

	private void edit(Saved route) {
		edit = route;
		selected = route.id();
		point = -1;
		loop = route.loop();
		mode = route.mode();
		fName.value = route.name();
		fIsland.value = route.island();
		fReach.value = trim(route.radius());
		fColor.value = hex(route.color());
		fillPoint();
		page = EDITOR;
		query = "";
		focus = null;
	}

	private static String trim(double v) {
		return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
	}

	private static String hex(int rgb) {
		return rgb < 0 ? "" : "#%06X".formatted(rgb);
	}

	/** The point fields: the chosen point, or a new one where you stand. */
	private void fillPoint() {
		Point p = edit != null && point >= 0 && point < edit.points().size() ? edit.points().get(point) : null;
		if (p != null) {
			pXyz.value = p.x() + " " + p.y() + " " + p.z();
			pName.value = p.name();
			pColor.value = hex(p.rgb());
		} else {
			var at = minecraft == null || minecraft.player == null ? net.minecraft.core.BlockPos.ZERO : minecraft.player.blockPosition();
			pXyz.value = at.getX() + " " + at.getY() + " " + at.getZ();
			pName.value = "";
			pColor.value = "";
		}
	}

	// ------------------------------------------------------------------------------------------------ the catalog's logic

	/** Everything there is: updates of what you have, the mineshafts that come with the mod, the public routes (the picks until those are there). */
	private List<Listing> everything() {
		List<Listing> out = new ArrayList<>(updates);
		out.addAll(RouteCatalog.mineshafts());
		for (Listing l : site == null ? RouteCatalog.picks() : site) if (updates.stream().noneMatch(u -> u.id().equals(l.id()))) out.add(l);
		return out;
	}

	private boolean onIsland(String zone) {
		Island now = BoardReader.island();
		return now != null && RouteText.island(zone) == now;
	}

	/** Fills the shelves again when the words, the shelf or what is known have changed. */
	@Override public void tick() {
		if (page != CATALOG) return;
		String key = query + '\u0000' + here + shelf;
		if (key.equals(shown)) return;
		shown = key;
		java.util.Arrays.fill(counts, 0);
		List<Listing> out = new ArrayList<>();
		for (Listing l : everything()) {
			if (here && !onIsland(l.zone()) || !words(l.title() + " " + l.author() + " " + l.zoneName() + " " + l.material() + " " + l.about())) continue;
			RouteCatalog.Shelf on = RouteCatalog.shelf(l.title(), l.zone());
			counts[0]++;
			counts[on.ordinal()]++;
			if (shelf == RouteCatalog.Shelf.ALL || shelf == on) out.add(l);
		}
		String was = pick >= 0 && pick < rows.size() ? rows.get(pick).id() : null;
		rows = out;
		for (int i = 0; was != null && i < out.size(); i++) if (out.get(i).id().equals(was)) {
			pick = i;
			return;
		}
		scroll[CATALOG] = 0;
		choose(-1);
	}

	/** Every word of the search, in any order. */
	private boolean words(String text) {
		String t = text.toLowerCase(Locale.ROOT);
		for (String w : query.strip().toLowerCase(Locale.ROOT).split("\\s+")) if (!t.contains(w)) return false;
		return true;
	}

	/** The route of the library that came from this listing, or null. */
	private static Saved installed(Listing l) {
		return RouteLibrary.all().stream().filter(r -> r.source().equals(l.id())).findFirst().orElse(null);
	}

	/** A catalog card is chosen: its route is downloaded once, and the lines under the cards say what is in it. */
	private void choose(int index) {
		pick = index;
		detail = about = "";
		int mine = ++looked;
		if (index < 0 || index >= rows.size()) return;
		Listing l = rows.get(index);
		about = l.about();
		detail = "Reading the route…";
		RouteCatalog.readOnce(l.id()).whenComplete((routes, failure) -> minecraft.execute(() -> {
			if (mine != looked) return;
			detail = failure != null ? why(failure, "The route could not be read.") : RouteCatalog.summary(routes) + RouteCatalog.fit(routes, BoardReader.island());
		}));
	}

	private static String why(Throwable failure, String fallback) {
		Throwable cause = failure.getCause() == null ? failure : failure.getCause();
		return cause instanceof IllegalArgumentException && cause.getMessage() != null ? cause.getMessage() : fallback;
	}

	private void install(boolean start) {
		if (busy || pick < 0 || pick >= rows.size()) return;
		Listing l = rows.get(pick);
		boolean update = l.material().equals("Update");
		busy = true;
		status = "Downloading \"" + l.title() + "\"…";
		RouteCatalog.readOnce(l.id()).whenComplete((imported, failure) -> minecraft.execute(() -> {
			busy = false;
			if (failure != null) {
				status = why(failure, "The route could not be downloaded.");
				return;
			}
			try {
				RouteLibrary.install(l.id(), imported);
			} catch (IllegalStateException e) {
				status = e.getMessage();
				return;
			}
			selected = imported.getFirst().id();
			if (update) {
				updates = updates.stream().filter(u -> !u.id().equals(l.id())).toList();
				shown = null;
			}
			builtFrom = null; // the card says "Installed" now
			status = (update ? "Updated \"" : "Installed \"") + l.title() + "\" by " + l.author() + ". It is in your library.";
			if (start) run(() -> status = Route.start(imported.getFirst()));
		}));
	}

	// ------------------------------------------------------------------------------------------------ the library's actions

	private Saved chosen() {
		return RouteLibrary.lookup(selected);
	}

	private void run(Runnable action) {
		try {
			action.run();
		} catch (IllegalArgumentException | IllegalStateException e) {
			status = e.getMessage() == null ? "That did not work." : e.getMessage();
		}
	}

	private void paste() {
		run(() -> {
			String clipboard = minecraft.keyboardHandler.getClipboard();
			String link = RouteCatalog.shareId(clipboard);
			if (link == null) {
				List<Saved> imported = RouteImport.read(clipboard, Waypoints.island());
				RouteLibrary.putAll(imported);
				selected = imported.getFirst().id();
				status = "Imported " + imported.size() + " route(s) from the clipboard.";
				return;
			}
			status = "Reading the Waypointer link…";
			RouteCatalog.readOnce(link).whenComplete((imported, failure) -> minecraft.execute(() -> {
				if (failure != null) {
					status = why(failure, "The link could not be read.");
					return;
				}
				run(() -> {
					RouteLibrary.install(link, imported);
					selected = imported.getFirst().id();
					status = "Imported \"" + imported.getFirst().name() + "\" from the link.";
				});
			}));
		});
	}

	private void delete() {
		Saved route = chosen();
		if (route == null) return;
		long now = System.currentTimeMillis();
		if (now - deleteArmed > 3000) { // the first click asks, the second one within three seconds deletes
			deleteArmed = now;
			return;
		}
		deleteArmed = 0;
		run(() -> {
			if (Route.current() != null && Route.current().id().equals(route.id())) Route.stop();
			RouteLibrary.remove(route.id());
			if (edit != null && edit.id().equals(route.id())) edit = null;
			selected = null;
			status = "Deleted \"" + route.name() + "\".";
		});
	}

	// ------------------------------------------------------------------------------------------------ the editor's actions

	private static int tint(Field f) {
		String rgb = f.value.strip().replaceFirst("^#", "");
		if (rgb.isEmpty()) return -1;
		if (!rgb.matches("[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("Use a six-digit hex color, like #FF5CC8.");
		return Integer.parseInt(rgb, 16);
	}

	/** The route with what its fields say (not its points). */
	private Saved fromFields() {
		String island = fIsland.value.strip();
		if (!island.isBlank() && RouteText.island(island) == null) throw new IllegalArgumentException("Enter a SkyBlock island name, or leave it blank.");
		if (!fReach.value.matches("\\d+(?:\\.\\d+)?")) throw new IllegalArgumentException("Enter a reach radius from 0.5 to 24.");
		double reach = Double.parseDouble(fReach.value);
		if (reach < 0.5 || reach > 24) throw new IllegalArgumentException("Enter a reach radius from 0.5 to 24.");
		return new Saved(edit.id(), fName.value, island, loop, reach, tint(fColor), edit.points()).withOrigin(edit.source(), edit.author(), edit.version()).withMode(mode);
	}

	private void saveRoute() {
		if (edit == null) return;
		run(() -> {
			Saved next = fromFields();
			RouteLibrary.put(next);
			edit = next;
			restart(next);
			status = "Saved.";
		});
	}

	/** A route that is being followed follows its new points at once. */
	private static void restart(Saved next) {
		if (Route.current() != null && Route.current().id().equals(next.id())) Route.start(next);
	}

	private void savePoint() {
		if (edit == null) return;
		run(() -> {
			String raw = pXyz.value.trim();
			if (!raw.matches("-?\\d+[,\\s]+-?\\d+[,\\s]+-?\\d+")) throw new IllegalArgumentException("Enter X Y Z as whole numbers.");
			List<Point> parsed = RouteText.parse(raw);
			if (parsed.isEmpty()) throw new IllegalArgumentException("Coordinates are outside the supported range.");
			Point at = parsed.getFirst();
			List<Point> points = new ArrayList<>(edit.points());
			if (point < 0 && points.size() >= RouteText.MAX_POINTS) throw new IllegalArgumentException("A route holds up to " + RouteText.MAX_POINTS + " points.");
			Point made = new Point(at.x(), at.y(), at.z(), pName.value.strip(), tint(pColor));
			boolean added = point < 0 || point >= points.size();
			if (added) points.add(made);
			else points.set(point, made);
			Saved next = fromFields().withPoints(points);
			RouteLibrary.put(next);
			edit = next;
			restart(next);
			if (added) {
				fillPoint(); // ready for the next one where you stand
				status = "Waypoint " + points.size() + " added.";
			} else status = "Waypoint saved.";
		});
	}

	/**
	 * The same waypoints with less way between them, saved as a copy of your own - the route itself is never changed. Nothing is
	 * saved when the gain is under three percent.
	 */
	private void shorter() {
		if (edit == null || edit.points().size() < 4) {
			status = "A shorter order needs at least four waypoints.";
			return;
		}
		run(() -> {
			List<Point> points = edit.points();
			int[] order = RouteBrain.shorter(points, loop);
			List<Point> sorted = new ArrayList<>(points.size());
			for (int i : order) sorted.add(points.get(i));
			Saved copy = new Saved(java.util.UUID.randomUUID().toString(), edit.name() + " (shorter)", edit.island(), loop, edit.radius(), edit.color(), sorted)
					.withOrigin("", edit.author(), 0).withMode("fixed");
			long before = edit.withMode(mode).length(), after = copy.length();
			if (before <= 0 || after > before * 0.97) {
				status = "This order is already about as short as it gets.";
				return;
			}
			RouteLibrary.put(copy);
			status = "Saved a copy that is " + Math.round(100.0 * (before - after) / before) + " % shorter: " + blocks(before) + " → " + blocks(after) + ".";
		});
	}

	private void points(java.util.function.Consumer<List<Point>> change, String said) {
		if (edit == null) return;
		run(() -> {
			List<Point> points = new ArrayList<>(edit.points());
			change.accept(points);
			Saved next = edit.withPoints(points);
			RouteLibrary.put(next);
			edit = next;
			restart(next);
			status = said;
		});
	}

	// ------------------------------------------------------------------------------------------------ the cards

	private boolean matches(String text) {
		String q = query.strip().toLowerCase(Locale.ROOT);
		return q.isEmpty() || text.toLowerCase(Locale.ROOT).contains(q);
	}

	private static String blocks(long length) {
		return String.format(Locale.ROOT, "%,d", length) + " blocks";
	}

	private static String zoneName(String zone) {
		Island island = RouteText.island(zone);
		if (island != null) return island.display;
		return zone == null || zone.isBlank() ? "Any island" : zone;
	}

	/** Builds the cards of the page when what they show has changed (not every frame). */
	private void cards() {
		Object from = page == LIBRARY ? RouteLibrary.all() : rows;
		Saved active = Route.current();
		if (page == builtPage && from == builtFrom && active == builtActive && query.equals(builtQuery) && cardW == builtWidth && shelf == builtShelf) return;
		builtShelf = shelf;
		builtPage = page;
		builtFrom = from;
		builtActive = active;
		builtQuery = query;
		builtWidth = cardW;
		int room = cardW - 16;
		List<Card> out = new ArrayList<>();
		if (page == LIBRARY) {
			// the one you follow first, then what belongs to the island you are on
			Comparator<Saved> order = Comparator.comparing((Saved r) -> active == null || !active.id().equals(r.id())).thenComparing(r -> !onIsland(r.island())).thenComparing(Saved::name, String.CASE_INSENSITIVE_ORDER);
			java.util.Arrays.fill(counts, 0);
			for (Saved r : RouteLibrary.all().stream().sorted(order).toList()) {
				if (!words(r.name() + " " + zoneName(r.island()) + " " + r.author())) continue;
				RouteCatalog.Shelf on = RouteCatalog.shelf(r.name(), r.island());
				counts[0]++;
				counts[on.ordinal()]++;
				if (shelf != RouteCatalog.Shelf.ALL && shelf != on) continue;
				RouteArt.Art art = RouteArt.of(r.name(), r.island());
				String badge = RouteRecorder.into(r.id()) ? "REC" : active != null && active.id().equals(r.id()) ? "ACTIVE" : RouteCatalog.outdated(r) ? "UPDATE" : "";
				out.add(new Card(r.id(), Texts.fit(font, r.name(), room), Texts.fit(font, (r.author().isEmpty() ? "Your route" : "by " + r.author()) + "  ·  " + r.points().size() + " points", room),
						Texts.fit(font, blocks(r.length()) + (r.loop() ? "  ·  loop" : ""), room), badge, Texts.fit(font, art.label(), cardW - 60),
						Texts.fit(font, zoneName(r.island()), cardW - 60), art, r));
			}
		} else {
			java.util.Set<String> have = new java.util.HashSet<>();
			for (Saved r : RouteLibrary.all()) if (!r.source().isEmpty()) have.add(r.source());
			java.util.Set<String> picks = new java.util.HashSet<>();
			for (Listing l : RouteCatalog.picks()) picks.add(l.id());
			for (Listing l : rows) {
				RouteArt.Art art = RouteArt.of(l.material().isEmpty() || l.material().equals("Update") ? l.title() : l.material() + " " + l.title(), l.zone());
				String badge = l.material().equals("Update") ? "UPDATE" : have.contains(l.id()) ? "INSTALLED" : picks.contains(l.id()) ? "PICK" : "";
				String label = l.material().isEmpty() || l.material().equals("Update") ? art.label() : l.material();
				out.add(new Card(l.id(), Texts.fit(font, l.title(), room), Texts.fit(font, "by " + l.author() + (l.points() > 0 ? "  ·  " + l.points() + " points" : ""), room),
						Texts.fit(font, l.downloads() >= 0 ? String.format(Locale.ROOT, "%,d", l.downloads()) + " downloads" : l.id().startsWith(dev.skyglass.mining.ShaftRoutes.SOURCE) ? "Comes with SkyGlass" : "Pick for " + label, room), badge,
						Texts.fit(font, label, cardW - 60), Texts.fit(font, l.zone().isEmpty() ? "" : zoneName(l.zone()), cardW - 60), art, l));
			}
		}
		cards = out;
	}

	/** How much a banner moves (see {@link RouteBanner}): 0 still, 1 calm, 2 lively. */
	private static int motion(boolean pointedAt) {
		if (!GlassConfig.get().routeBanners || dev.skyglass.gui.Fx.none()) return 0;
		return pointedAt ? 2 : dev.skyglass.gui.Fx.full() ? 1 : 0;
	}

	private void card(GuiGraphicsExtractor g, Card c, int x, int y, boolean chosen, boolean hover) {
		Glass.round(g, x, y, cardW, CARD_H, Ui.R_GROUP, chosen ? Ui.argb(0x48, Ui.accent()) : hover ? 0x20FFFFFF : Ui.GROUP);
		int rgb = 0xFF000000 | c.art().rgb();
		Glass.round(g, x + 3, y + 3, cardW - 6, BANNER_H, 7, Glass.lerp(rgb, 0xFF16171D, .28f), Glass.lerp(rgb, 0xFF16171D, .80f));
		RouteBanner.draw(g, c.art(), x + 3, y + 3, cardW - 6, BANNER_H, c.id().hashCode(), motion(chosen || hover), now);
		if (chosen) Glass.outline(g, x, y, cardW, CARD_H, Ui.R_GROUP, Ui.argb(0xD0, Ui.accent()));
		texts.add(c.label(), x + 48, y + 13, Ui.LABEL);
		texts.add(c.place(), x + 48, y + 25, 0xC8FFFFFF);
		if (!c.badge().isEmpty()) {
			int bw = font.width(c.badge()) + 8;
			Glass.round(g, x + cardW - bw - 7, y + 7, bw, 12, 6, c.badge().equals("INSTALLED") ? 0x70000000 : Ui.argb(0xE0, Ui.accent()));
			texts.add(c.badge(), x + cardW - bw - 3, y + 9, Ui.LABEL);
		}
		texts.add(c.title(), x + 8, y + BANNER_H + 11, Ui.LABEL);
		texts.add(c.line1(), x + 8, y + BANNER_H + 23, Ui.SECONDARY);
		texts.add(c.line2(), x + 8, y + BANNER_H + 35, Ui.TERTIARY);
	}

	/** The material's item on the banner, twice its size; where the banner moves it floats a little, and lifts under the mouse. */
	private void icon(GuiGraphicsExtractor g, RouteArt.Art art, int x, int y, int seed, int motion) {
		float bob = motion == 0 ? 0f : (float) Math.sin(now * (motion == 2 ? 2.2f : 1.3f) + RouteBanner.rnd(seed, 0, 30) * 6.283f) * (motion == 2 ? 1.4f : .8f);
		float scale = motion == 2 ? 2.12f : 2f;
		g.pose().pushMatrix();
		g.pose().translate(x - (scale - 2f) * 8f, y + bob - (scale - 2f) * 8f);
		g.pose().scale(scale, scale);
		ItemPictures.item(g, RouteArt.icon(art), 0, 0);
		g.pose().popMatrix();
	}

	private void grid(GuiGraphicsExtractor g, int mx, int my, String empty) {
		cols = Math.max(1, (cw + GAP) / (178 + GAP));
		cardW = (cw - (cols - 1) * GAP) / cols;
		cards();
		int rowsCount = (cards.size() + cols - 1) / cols;
		scroll[page] = Math.clamp(scroll[page], 0, Math.max(0, rowsCount * (CARD_H + GAP) - GAP - ch));
		int top = cy - Math.round(scroll[page]);
		boolean inside = Glass.inside(mx, my, cx, cy, cw, ch);
		Glass.begin();
		try {
			for (int i = 0; i < cards.size(); i++) {
				int x = cx + (i % cols) * (cardW + GAP), y = top + (i / cols) * (CARD_H + GAP);
				if (y + CARD_H < cy || y > cy + ch) continue;
				Card c = cards.get(i);
				boolean chosen = page == LIBRARY ? c.id().equals(selected) : i == pick;
				card(g, c, x, y, chosen, inside && Glass.inside(mx, my, x, y, cardW, CARD_H));
				int visTop = Math.max(y, cy), visBottom = Math.min(y + CARD_H, cy + ch);
				hits.add(x, visTop, cardW, visBottom - visTop, K_CARD, i, c);
			}
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < cards.size(); i++) {
			int x = cx + (i % cols) * (cardW + GAP), y = top + (i / cols) * (CARD_H + GAP);
			if (y + CARD_H < cy || y > cy + ch) continue;
			Card c = cards.get(i);
			boolean pointed = (page == LIBRARY ? c.id().equals(selected) : i == pick) || inside && Glass.inside(mx, my, x, y, cardW, CARD_H);
			icon(g, c.art(), x + 10, y + 7, c.id().hashCode(), motion(pointed));
		}
		if (cards.isEmpty()) texts.add(empty, cx + 4, cy + 8, Ui.SECONDARY);
		texts.flush(g, font);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		dev.skyglass.gui.Theme.soften(g);
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	private int button(GuiGraphicsExtractor g, String label, int x, int y, int id, Controls.Style style, int mx, int my) {
		int w = font.width(label) + 18;
		Controls.button(g, font, texts, x, y, w, 18, label, style, Glass.inside(mx, my, x, y, w, 18) ? 1f : 0f, 1f);
		hits.add(x, y, w, 18, K_BUTTON, id, null);
		return x + w + 6;
	}

	/** A chip, right-aligned: returns the x where the next one ends. */
	private int chip(GuiGraphicsExtractor g, String label, int right, int y, int id, boolean on, int mx, int my) {
		int w = font.width(label) + 14, x = right - w;
		float hover = Glass.inside(mx, my, x, y, w, 18) ? 1f : 0f;
		Controls.tab(g, x, y, w, 18, on, hover, Ui.accent());
		texts.add(label, x + 7, y + 5, Controls.tabText(on, hover));
		hits.add(x, y, w, 18, K_CHIP, id, null);
		return x - 6;
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int w = Math.min(720, width - 24), h = Math.min(440, height - 24);
		int x0 = (width - w) / 2, y0 = (height - h) / 2;
		cx = x0 + SIDE + 10;
		cw = w - SIDE - 18;
		cy = y0 + 34;
		ch = h - 34 - FOOT - 8;
		boolean shelves = page == LIBRARY || page == CATALOG;
		if (shelves) {
			cy += SHELF_H;
			ch -= SHELF_H;
		}
		int fy = y0 + h - FOOT - 4;
		Saved route = chosen();
		hits.clear();
		now = RouteBanner.clock();
		Glass.begin();
		try {
			Glass.window(g, x0, y0, w, h);
			Controls.group(g, x0 + 6, y0 + 6, SIDE - 4, h - 12, 1f);
			texts.add("Routes", x0 + 38, y0 + 17, Ui.LABEL);
			for (int i = 0; i < PAGES.length; i++) {
				int ry = y0 + 40 + i * 24, rx = x0 + 11;
				boolean hover = Glass.inside(mx, my, rx, ry, SIDE - 14, 22);
				if (i == page) Glass.round(g, rx, ry, SIDE - 14, 22, Ui.R_HOVER, Ui.argb(0xD0, Ui.accent()));
				else if (hover) Glass.round(g, rx, ry, SIDE - 14, 22, Ui.R_HOVER, Ui.HOVER);
				boolean dim = i == EDITOR && edit == null && route == null || i == ACTIVE && !Route.active();
				Symbols.draw(g, GLYPHS[i], rx + 7, ry + 7, i == page ? Ui.LABEL : dim ? Ui.TERTIARY : Ui.SECONDARY);
				texts.add(PAGES[i], rx + 22, ry + 7, i == page ? Ui.LABEL : dim ? Ui.TERTIARY : Ui.SECONDARY);
				hits.add(rx, ry, SIDE - 14, 22, K_PAGE, i, null);
			}
			texts.add(RouteLibrary.all().size() + " routes", x0 + 18, y0 + h - 22, Ui.TERTIARY);
			Controls.toggle(g, x0 + 16, y0 + h - 46, GlassConfig.get().routeBanners ? 1f : 0f, 1f);
			texts.add("Motion", x0 + 16 + Controls.SWITCH_W + 6, y0 + h - 43, Ui.SECONDARY);
			hits.add(x0 + 12, y0 + h - 48, SIDE - 16, 19, K_BUTTON, B_MOTION, null);
			// the top row: search, and what the page offers
			int right = x0 + w - 28;
			Controls.keycap(g, x0 + w - 24, y0 + 9, 16, false, Glass.inside(mx, my, x0 + w - 24, y0 + 9, 16, 16) ? 1f : 0f, 1f);
			Symbols.draw(g, Symbols.XMARK, x0 + w - 19, y0 + 14, Controls.tabText(false, 0f));
			hits.add(x0 + w - 24, y0 + 9, 16, 16, K_CLOSE, 0, null);
			if (page == LIBRARY) {
				right = chip(g, "Paste", right, y0 + 8, C_PASTE, false, mx, my);
				right = chip(g, "+ Mark here", right, y0 + 8, C_MARK, false, mx, my);
				right = chip(g, "+ New", right, y0 + 8, C_NEW, false, mx, my);
			} else if (page == CATALOG) {
				if (!zone.isEmpty()) right = chip(g, here ? zoneName : "This island", right, y0 + 8, C_ISLAND, here, mx, my);
			} else if (page == EDITOR) {
				right = chip(g, "Shorter order", right, y0 + 8, C_SHORTER, false, mx, my);
				right = chip(g, edit != null && RouteRecorder.into(edit.id()) ? "Recording" : "Record", right, y0 + 8, C_RECORD, edit != null && RouteRecorder.into(edit.id()), mx, my);
				right = chip(g, "Sort A–Z", right, y0 + 8, C_SORT, false, mx, my);
				right = chip(g, "+ Here", right, y0 + 8, C_HERE, false, mx, my);
			}
			if (page != ACTIVE) {
				String hint = page == CATALOG ? "Search: onyx, fig, coal, relics …" : page == EDITOR ? "Search points" : "Search your routes";
				int sw = right - cx;
				int clear = Controls.search(g, font, texts, cx, y0 + 8, sw, 18, query, hint, focus == null, (System.currentTimeMillis() / 530) % 2 == 0, 0f);
				hits.add(cx, y0 + 8, sw, 18, K_SEARCH, 0, null);
				if (clear >= 0) hits.add(clear - 2, y0 + 8, 14, 18, K_CLEAR, 0, null);
			} else texts.add("The route you follow", cx + 2, y0 + 13, Ui.SECONDARY);
			if (shelves) {
				int sx = cx;
				for (RouteCatalog.Shelf s : RouteCatalog.Shelf.values()) {
					String label = s.label + (counts[s.ordinal()] > 0 ? "  " + counts[s.ordinal()] : "");
					int sw = font.width(label) + 14;
					if (sx + sw > cx + cw) break;
					float hover = Glass.inside(mx, my, sx, y0 + 33, sw, 18) ? 1f : 0f;
					Controls.tab(g, sx, y0 + 33, sw, 18, s == shelf, hover, Ui.accent());
					texts.add(label, sx + 7, y0 + 38, Controls.tabText(s == shelf, hover));
					hits.add(sx, y0 + 33, sw, 18, K_SHELF, s.ordinal(), null);
					sx += sw + 5;
				}
			}
			// the foot: what the chosen thing says, the page's actions, and the last answer
			int bx = cx, by = fy + 26;
			if (page == LIBRARY && route != null) {
				boolean running = Route.current() != null && Route.current().id().equals(route.id());
				bx = button(g, running ? "Stop" : "Start", bx, by, running ? B_STOP : B_START, Controls.Style.FILLED, mx, my);
				bx = button(g, "Edit", bx, by, B_EDIT, Controls.Style.GRAY, mx, my);
				bx = button(g, "Copy", bx, by, B_COPY, Controls.Style.GRAY, mx, my);
				boolean armed = System.currentTimeMillis() - deleteArmed <= 3000;
				bx = button(g, armed ? "Really delete?" : "Delete", bx, by, B_DELETE, armed ? Controls.Style.DESTRUCTIVE : Controls.Style.GRAY, mx, my);
				texts.add(Texts.fit(font, route.name() + "  ·  " + route.points().size() + " points  ·  " + blocks(route.length()), cw), cx + 2, fy + 2, Ui.LABEL);
				texts.add(Texts.fit(font, (route.author().isEmpty() ? "Your own route" : "by " + route.author() + (route.version() > 0 ? ", version " + route.version() : ""))
						+ "  ·  " + zoneName(route.island()), cw), cx + 2, fy + 13, Ui.SECONDARY);
			} else if (page == CATALOG) {
				if (pick >= 0 && pick < rows.size()) {
					Saved mine = installed(rows.get(pick));
					if (mine != null && !rows.get(pick).material().equals("Update")) {
						bx = button(g, "Start", bx, by, B_RUN, Controls.Style.FILLED, mx, my);
						bx = button(g, "Remove", bx, by, B_UNINSTALL, Controls.Style.GRAY, mx, my);
					} else {
						bx = button(g, mine != null ? "Update" : "Install", bx, by, B_INSTALL, Controls.Style.FILLED, mx, my);
						if (mine == null) bx = button(g, "Install and start", bx, by, B_INSTALL_START, Controls.Style.GRAY, mx, my);
					}
					texts.add(Texts.fit(font, detail, cw), cx + 2, fy + 2, Ui.LABEL);
					texts.add(Texts.fit(font, about, cw), cx + 2, fy + 13, Ui.SECONDARY);
				} else texts.add(Texts.fit(font, "Public routes belong to their authors on waypointermod.com. Double-click installs.", cw), cx + 2, fy + 13, Ui.TERTIARY);
			} else if (page == EDITOR && edit != null) {
				bx = button(g, "Save route", bx, by, B_SAVE, Controls.Style.FILLED, mx, my);
				bx = button(g, "Start", bx, by, B_START, Controls.Style.GRAY, mx, my);
				bx = button(g, "Library", bx, by, B_LIBRARY, Controls.Style.GRAY, mx, my);
			}
			texts.add(Texts.fit(font, status, Math.max(40, x0 + w - 12 - bx)), bx + 4, by + 5, Ui.SECONDARY);
		} finally {
			Glass.end(g);
		}
		dev.skyglass.settings.App.draw(g, dev.skyglass.settings.App.ROUTE, x0 + 14, y0 + 11, 20, 0xFFFFFFFF);
		texts.flush(g, font);
		g.enableScissor(cx, cy, cx + cw, cy + ch);
		try {
			switch (page) {
				case ACTIVE -> active(g, mx, my);
				case LIBRARY -> grid(g, mx, my, query.isBlank() ? "No routes yet. Take one from the Catalog, paste one, or press + New." : "No route called \"" + query.strip() + "\".");
				case CATALOG -> grid(g, mx, my, shown == null ? "" : "Nothing found.");
				default -> editor(g, mx, my);
			}
		} finally {
			g.disableScissor();
		}
	}

	// ------------------------------------------------------------------------------------------------ the page "Active"

	private void active(GuiGraphicsExtractor g, int mx, int my) {
		Saved route = Route.current();
		if (route == null) {
			texts.add("No route is running.", cx + 4, cy + 8, Ui.LABEL);
			texts.add("Pick one in the Library and press Start - or take one from the Catalog.", cx + 4, cy + 22, Ui.SECONDARY);
			Glass.begin();
			try {
				button(g, "Open the library", cx + 4, cy + 40, B_LIBRARY, Controls.Style.TINTED, mx, my);
			} finally {
				Glass.end(g);
			}
			texts.flush(g, font);
			return;
		}
		List<Point> points = route.points();
		int at = Math.clamp(Route.index(), 0, points.size() - 1);
		Point next = points.get(at);
		RouteArt.Art art = RouteArt.of(route.name(), route.island());
		int rgb = 0xFF000000 | art.rgb();
		int planY = cy + 124, planH = ch - 124;
		Glass.begin();
		try {
			Glass.round(g, cx, cy, cw, 116, Ui.R_GROUP, Ui.GROUP);
			Glass.round(g, cx + 3, cy + 3, cw - 6, 46, 7, Glass.lerp(rgb, 0xFF16171D, .28f), Glass.lerp(rgb, 0xFF16171D, .80f));
			RouteBanner.draw(g, art, cx + 3, cy + 3, cw - 6, 46, route.id().hashCode(), motion(true), now);
			texts.add(Texts.fit(font, route.name(), cw - 140), cx + 50, cy + 12, Ui.LABEL);
			texts.add(Texts.fit(font, art.label() + "  ·  " + zoneName(route.island()) + "  ·  " + Route.kind() + (route.author().isEmpty() ? "" : "  ·  by " + route.author()), cw - 140), cx + 50, cy + 26, 0xC8FFFFFF);
			String count = Route.number() + " / " + points.size();
			texts.add(count, cx + cw - 12 - font.width(count) * 2, cy + 14, Ui.LABEL, 2);
			Glass.progressBar(g, cx + 10, cy + 57, cw - 20, 5, Route.number() / (float) points.size(), 1f);
			String name = next.name().isBlank() || next.name().matches("\\d{1,4}") ? "Waypoint " + (at + 1) : next.name();
			String far = minecraft.player == null ? "" : "  ·  " + Math.round(Math.sqrt(minecraft.player.distanceToSqr(next.x() + .5, next.y() + .5, next.z() + .5))) + " m";
			texts.add(Texts.fit(font, "Next: " + name + "  ·  " + next.x() + " " + next.y() + " " + next.z() + far, cw - 20), cx + 10, cy + 68, Ui.SECONDARY);
			texts.add(Texts.fit(font, Route.tempo(), cw - 20), cx + 10, cy + 80, Ui.TERTIARY);
			int bx = button(g, "‹ Back", cx + 10, cy + 93, B_PREV, Controls.Style.GRAY, mx, my);
			bx = button(g, "Skip ›", bx, cy + 93, B_NEXT, Controls.Style.GRAY, mx, my);
			bx = button(g, "Stop", bx, cy + 93, B_STOP, Controls.Style.GRAY, mx, my);
			bx = button(g, "Edit", bx, cy + 93, B_EDIT, Controls.Style.GRAY, mx, my);
			boolean skip = GlassConfig.get().routeAutoSkip;
			int tx = cx + cw - 12 - Controls.SWITCH_W;
			Controls.toggle(g, tx, cy + 95, skip ? 1f : 0f, 1f);
			texts.add("Skip what you pass", tx - 6 - font.width("Skip what you pass"), cy + 98, Ui.SECONDARY);
			hits.add(tx - 8 - font.width("Skip what you pass"), cy + 93, Controls.SWITCH_W + 10 + font.width("Skip what you pass"), 18, K_BUTTON, B_SKIP, null);
			if (planH >= 40) plan(g, points, at, cx, planY, cw, planH, art.rgb());
		} finally {
			Glass.end(g);
		}
		icon(g, art, cx + 10, cy + 10, route.id().hashCode(), motion(true));
		texts.flush(g, font);
	}

	/** The route from above: every point where it lies (x to the right, z down), what is behind you dim, the next one bright. */
	private void plan(GuiGraphicsExtractor g, List<Point> points, int at, int x, int y, int w, int h, int tintRgb) {
		Glass.round(g, x, y, w, h, Ui.R_GROUP, 0x30000000);
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		for (Point p : points) {
			minX = Math.min(minX, p.x());
			maxX = Math.max(maxX, p.x());
			minZ = Math.min(minZ, p.z());
			maxZ = Math.max(maxZ, p.z());
		}
		float spanX = Math.max(1, maxX - minX), spanZ = Math.max(1, maxZ - minZ);
		float scale = Math.min((w - 24) / spanX, (h - 24) / spanZ);
		float ox = x + (w - spanX * scale) / 2f, oz = y + (h - spanZ * scale) / 2f;
		float hp = Glass.hp();
		int line = 0x48FFFFFF, done = 0x24FFFFFF;
		for (int i = 1; i < points.size() && !Route.anyOrder(); i++) { // a set of places has no lines: its order is yours
			Point a = points.get(i - 1), b = points.get(i);
			segment(g, ox + (a.x() - minX) * scale, oz + (a.z() - minZ) * scale, ox + (b.x() - minX) * scale, oz + (b.z() - minZ) * scale, hp, Route.passed(i) && Route.passed(i - 1) ? done : line);
		}
		int bright = 0xFF000000 | Glass.lighten(tintRgb, .25f), dim = Ui.argb(0x70, tintRgb);
		for (int i = 0; i < points.size(); i++) {
			Point p = points.get(i);
			float px = ox + (p.x() - minX) * scale, pz = oz + (p.z() - minZ) * scale;
			if (i == at) Glass.shape(g, px - 3.5f, pz - 3.5f, 7, 7, 3.5f, (a, b) -> 0xFFFFFFFF);
			else {
				int c = Route.passed(i) ? dim : bright;
				Glass.quad(g, px - 1, pz - 1, c, px + 1, pz - 1, c, px + 1, pz + 1, c, px - 1, pz + 1, c);
			}
		}
		if (minecraft.player != null) { // you, when you are inside the picture
			float px = ox + ((float) minecraft.player.getX() - minX) * scale, pz = oz + ((float) minecraft.player.getZ() - minZ) * scale;
			if (px > x + 4 && px < x + w - 4 && pz > y + 4 && pz < y + h - 4) {
				Glass.shape(g, px - 3, pz - 3, 6, 6, 3, (a, b) -> Ui.argb(0xFF, Ui.accent()));
				texts.add("you", Math.round(px) + 5, Math.round(pz) - 4, Ui.SECONDARY);
			}
		}
		texts.add("From above  ·  " + blocks(Route.current().length()), x + 8, y + 7, Ui.TERTIARY);
	}

	/** A line one screen pixel wide. */
	private static void segment(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, float hp, int color) {
		float dx = bx - ax, dy = by - ay, len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < .01f) return;
		float nx = -dy / len * hp * .5f, ny = dx / len * hp * .5f;
		// the same way round as every rectangle, whatever way the line runs (a quad the other way round may not be drawn)
		Glass.quad(g, ax - nx, ay - ny, color, bx - nx, by - ny, color, bx + nx, by + ny, color, ax + nx, ay + ny, color);
	}

	// ------------------------------------------------------------------------------------------------ the page "Editor"

	private int field(GuiGraphicsExtractor g, Field f, int x, int y, int w, int mx, int my) {
		texts.add(f.label, x, y, Ui.SECONDARY);
		boolean on = focus == f;
		Controls.input(g, x, y + 11, w, 16, on, Glass.inside(mx, my, x, y + 11, w, 16) ? 1f : 0f, 1f);
		String shown = Texts.fit(font, f.value, w - 12);
		texts.add(shown, x + 5, y + 15, Ui.LABEL);
		if (on && (System.currentTimeMillis() / 530) % 2 == 0) {
			int at = x + 6 + font.width(shown);
			Glass.rect(g, at, y + 14, at + 1, y + 24, Ui.argb(0xD0, Ui.accent()));
		}
		hits.add(x, y + 11, w, 16, K_FIELD, 0, f);
		return y + 32;
	}

	private void editor(GuiGraphicsExtractor g, int mx, int my) {
		if (edit == null) {
			texts.add("Pick a route in the Library and press Edit.", cx + 4, cy + 8, Ui.SECONDARY);
			texts.flush(g, font);
			return;
		}
		if (RouteRecorder.into(edit.id())) { // the recorder writes into the library: show what is there now
			Saved now = RouteLibrary.lookup(edit.id());
			if (now != null && now != edit) edit = now;
		}
		int formW = Math.min(190, cw / 2), listW = cw - formW - GAP, fx = cx + listW + GAP;
		List<Point> points = edit.points();
		List<Integer> shown = new ArrayList<>();
		for (int i = 0; i < points.size(); i++) {
			Point p = points.get(i);
			if (matches((i + 1) + " " + p.name() + " " + p.x() + " " + p.y() + " " + p.z())) shown.add(i);
		}
		int rowH = 18;
		scroll[EDITOR] = Math.clamp(scroll[EDITOR], 0, Math.max(0, shown.size() * rowH - ch));
		int top = cy - Math.round(scroll[EDITOR]);
		int first = Math.max(0, (int) (scroll[EDITOR] / rowH)), last = Math.min(shown.size(), first + ch / rowH + 2);
		Glass.begin();
		try {
			Glass.round(g, cx, cy, listW, ch, Ui.R_GROUP, Ui.GROUP);
			for (int k = first; k < last; k++) {
				int i = shown.get(k), ry = top + k * rowH;
				Point p = points.get(i);
				boolean hover = Glass.inside(mx, my, cx + 2, Math.max(ry, cy), listW - 4, rowH) && my < cy + ch;
				if (i == point) Glass.round(g, cx + 2, ry, listW - 4, rowH, Ui.R_HOVER, Ui.argb(0xD0, Ui.accent()));
				else if (hover) Glass.round(g, cx + 2, ry, listW - 4, rowH, Ui.R_HOVER, Ui.HOVER);
				int dot = p.rgb() >= 0 ? p.rgb() : edit.color() >= 0 ? edit.color() : Ui.accent();
				Glass.round(g, cx + 8, ry + 6, 6, 6, 3, 0xFF000000 | dot);
				String coords = p.x() + " " + p.y() + " " + p.z();
				texts.add(Texts.fit(font, (i + 1) + "   " + p.name(), listW - 34 - font.width(coords)), cx + 20, ry + 5, Ui.LABEL);
				texts.add(coords, cx + listW - 8 - font.width(coords), ry + 5, i == point ? Ui.LABEL : Ui.SECONDARY);
				hits.add(cx + 2, Math.max(ry, cy), listW - 4, Math.min(ry + rowH, cy + ch) - Math.max(ry, cy), K_POINT, i, null);
			}
			if (points.isEmpty()) texts.add("No points yet. Stand where one belongs and press + Here.", cx + 8, cy + 8, Ui.SECONDARY);
			// the route's own settings
			int y = cy;
			y = field(g, fName, fx, y, formW, mx, my);
			y = field(g, fIsland, fx, y, formW, mx, my);
			int half = (formW - GAP) / 2;
			field(g, fReach, fx, y, half, mx, my);
			y = field(g, fColor, fx + half + GAP, y, formW - half - GAP, mx, my);
			Controls.toggle(g, fx, y + 1, loop ? 1f : 0f, 1f);
			texts.add("Loop back to the start", fx + Controls.SWITCH_W + 6, y + 4, Ui.SECONDARY);
			hits.add(fx, y, formW, 17, K_BUTTON, B_LOOP, null);
			y += 22;
			// whether the waypoints have an order: said here, or found out (a route far longer in its own order than a walk from place to place has none)
			String orderWord = mode.equals("any") ? "Order: any" : mode.equals("fixed") ? "Order: fixed" : "Order: auto";
			int after = button(g, orderWord, fx, y, B_ORDER, Controls.Style.GRAY, mx, my);
			if (mode.isEmpty()) {
				RouteBrain.Order found = RouteBrain.order(edit.points(), loop, "");
				texts.add(Texts.fit(font, found == RouteBrain.Order.SET ? "found: any order" : found == RouteBrain.Order.LOOP ? "found: a loop" : "found: a line", fx + formW - after), after, y + 5, Ui.TERTIARY);
			}
			y += 26;
			Controls.separator(g, fx, fx + formW, y, 1f);
			y += 6;
			// one point: the chosen one, or a new one
			texts.add(point >= 0 ? "Waypoint " + (point + 1) : "New waypoint", fx, y, Ui.LABEL);
			y += 13;
			y = field(g, pXyz, fx, y, formW, mx, my);
			field(g, pName, fx, y, formW - 70 - GAP, mx, my);
			y = field(g, pColor, fx + formW - 70, y, 70, mx, my);
			int bx = button(g, point >= 0 ? "Apply" : "Add", fx, y, B_POINT, Controls.Style.TINTED, mx, my);
			if (point >= 0) {
				bx = button(g, "↑", bx, y, B_UP, Controls.Style.GRAY, mx, my);
				bx = button(g, "↓", bx, y, B_DOWN, Controls.Style.GRAY, mx, my);
				button(g, "Delete", bx, y, B_POINT_DELETE, Controls.Style.GRAY, mx, my);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	// ------------------------------------------------------------------------------------------------ input

	private void press(int id) {
		Saved route = page == EDITOR ? edit : page == ACTIVE ? Route.current() : chosen();
		switch (id) {
			case B_START -> run(() -> {
				if (route != null) status = Route.start(RouteLibrary.lookup(route.id()) == null ? route : RouteLibrary.lookup(route.id()));
			});
			case B_STOP -> {
				Route.stop();
				status = "Route stopped.";
			}
			case B_EDIT -> {
				if (route != null) edit(route);
			}
			case B_COPY -> {
				if (route != null) {
					minecraft.keyboardHandler.setClipboard(RouteLibrary.export(route));
					status = "Copied. Paste it anywhere to share it.";
				}
			}
			case B_DELETE -> delete();
			case B_INSTALL -> install(false);
			case B_INSTALL_START -> install(true);
			case B_RUN -> {
				Saved mine = pick >= 0 && pick < rows.size() ? installed(rows.get(pick)) : null;
				if (mine != null) run(() -> status = Route.start(mine));
			}
			case B_UNINSTALL -> {
				if (pick < 0 || pick >= rows.size()) return;
				Listing l = rows.get(pick);
				run(() -> {
					if (Route.current() != null && Route.current().source().equals(l.id())) Route.stop();
					RouteLibrary.uninstall(l.id());
					edit = null;
					selected = null;
					builtFrom = null;
					status = "Removed \"" + l.title() + "\" from your library.";
				});
			}
			case B_PREV -> Route.skip(-1);
			case B_NEXT -> Route.skip(1);
			case B_SKIP -> {
				GlassConfig.get().routeAutoSkip = !GlassConfig.get().routeAutoSkip;
				GlassConfig.save();
			}
			case B_SAVE -> saveRoute();
			case B_POINT -> savePoint();
			case B_POINT_DELETE -> {
				int at = point;
				point = -1;
				points(list -> {
					if (at >= 0 && at < list.size()) list.remove(at);
				}, "Waypoint deleted.");
				fillPoint();
			}
			case B_UP, B_DOWN -> {
				int at = point, to = point + (id == B_UP ? -1 : 1);
				if (edit == null || at < 0 || to < 0 || to >= edit.points().size()) return;
				points(list -> java.util.Collections.swap(list, at, to), "Moved.");
				point = to;
			}
			case B_LOOP -> loop = !loop;
			case B_ORDER -> mode = mode.isEmpty() ? "fixed" : mode.equals("fixed") ? "any" : "";
			case B_MOTION -> {
				GlassConfig.get().routeBanners = !GlassConfig.get().routeBanners;
				GlassConfig.save();
			}
			case B_LIBRARY -> go(LIBRARY);
			default -> {
			}
		}
	}

	private void chipped(int id) {
		switch (id) {
			case C_NEW -> edit(RouteLibrary.create("New route", Waypoints.island(), List.of()));
			case C_MARK -> {
				edit(RouteLibrary.marker("Waypoint", Waypoints.island(), List.of()));
				focus = pName;
				status = "Name the spot and press Add.";
			}
			case C_PASTE -> paste();
			case C_ISLAND -> {
				here = !here;
			}
			case C_HERE -> {
				point = -1;
				fillPoint();
				focus = pName;
			}
			case C_SHORTER -> shorter();
			case C_RECORD -> {
				if (edit == null) return;
				if (RouteRecorder.into(edit.id())) {
					RouteRecorder.stop();
					status = "Recording stopped.";
				} else run(() -> {
					Saved next = fromFields(); // what the fields say is saved first: the recorder writes into the library's copy
					RouteLibrary.put(next);
					edit = next;
					RouteRecorder.start(next);
					status = "Recording into this route: close the window, your key adds waypoints where you stand.";
				});
			}
			case C_SORT -> {
				point = -1;
				points(list -> list.sort(Comparator.comparing(Point::name, String.CASE_INSENSITIVE_ORDER)), "Sorted by name.");
			}
			default -> {
			}
		}
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (dev.skyglass.util.Mc.button(e) != 0) return super.mouseClicked(e, doubleClick);
		int hit = hits.find(e.x(), e.y());
		if (hit < 0) {
			focus = null;
			return true;
		}
		switch (hits.kind(hit)) {
			case K_PAGE -> go(hits.index(hit));
			case K_CLOSE -> onClose();
			case K_SEARCH -> focus = null;
			case K_CLEAR -> query = "";
			case K_CHIP -> chipped(hits.index(hit));
			case K_BUTTON -> press(hits.index(hit));
			case K_SHELF -> {
				shelf = RouteCatalog.Shelf.values()[hits.index(hit)];
				scroll[page] = 0;
			}
			case K_FIELD -> focus = (Field) hits.ref(hit);
			case K_POINT -> {
				point = hits.index(hit);
				fillPoint();
			}
			case K_CARD -> {
				Card c = (Card) hits.ref(hit);
				if (page == LIBRARY) {
					selected = c.id();
					deleteArmed = 0;
					if (doubleClick) press(B_START);
				} else {
					if (pick != hits.index(hit)) choose(hits.index(hit));
					if (doubleClick) press(pick < rows.size() && installed(rows.get(pick)) != null && !rows.get(pick).material().equals("Update") ? B_RUN : B_INSTALL);
				}
			}
			default -> {
			}
		}
		return true;
	}

	@Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scroll[page] -= (float) sy * 36f;
		return true;
	}

	@Override public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) {
			if (focus != null) focus = null;
			else if (!query.isEmpty()) query = "";
			else if (page == EDITOR) go(LIBRARY);
			else onClose();
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE) {
			if (focus != null) {
				if (!focus.value.isEmpty()) focus.value = focus.value.substring(0, focus.value.length() - 1);
			} else if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
			return true;
		}
		if (e.isPaste()) {
			String clip = minecraft.keyboardHandler.getClipboard().replaceAll("[\\r\\n\\t]", " ").strip();
			if (focus != null) focus.value = cut(focus.value + clip, focus.max);
			else query = cut(query + clip, 60);
			return true;
		}
		if (k == InputConstants.KEY_TAB && page == EDITOR) {
			Field[] order = {fName, fIsland, fReach, fColor, pXyz, pName, pColor};
			int at = java.util.Arrays.asList(order).indexOf(focus);
			focus = order[(at + 1) % order.length];
			return true;
		}
		if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
			if (page == EDITOR) {
				if (focus == pXyz || focus == pName || focus == pColor) savePoint();
				else saveRoute();
			} else if (page == LIBRARY) press(B_START);
			else if (page == CATALOG) install(false);
			return true;
		}
		return super.keyPressed(e);
	}

	private static String cut(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}

	@Override public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter() || page == ACTIVE) return false;
		if (focus != null) {
			if (focus.value.length() < focus.max) focus.value += e.codepointAsString();
		} else if (query.length() < 60) query += e.codepointAsString();
		return true;
	}

	@Override public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override public boolean isPauseScreen() {
		return false;
	}
}
