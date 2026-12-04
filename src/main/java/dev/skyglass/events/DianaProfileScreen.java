package dev.skyglass.events;

import static dev.skyglass.events.DianaProfile.count;
import static dev.skyglass.events.DianaProfile.number;
import static dev.skyglass.events.DianaProfile.object;

import com.google.gson.JsonObject;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.roles.RolesCloud;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Dashboard for the searched account's SkyBlock profiles and any SkyGlass data it shared. */
public final class DianaProfileScreen extends Screen {
	private enum Tab {
		OVERVIEW("Overview", 0x75E3C6), BESTIARY("Bestiary", 0xFF998B), LOOT("Loot", 0xFFDA76),
		GEAR("Gear", 0x8DCBFF), TRACKING("Tracking", 0xCA9EFF);

		final String label;
		final int color;
		final Identifier icon;

		Tab(String label, int color) {
			this.label = label;
			this.color = color;
			icon = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/diana/" + name().toLowerCase(Locale.ROOT) + ".png");
		}

		void draw(GuiGraphicsExtractor g, int x, int y, int size) {
			g.blit(RenderPipelines.GUI_TEXTURED, icon, x, y, 0, 0, size, size, 1024, 1024, 1024, 1024, 0xFFFFFFFF);
		}
	}

	private record Entry(String label, String value, String detail, long bar) {
		Entry(String label, String value) { this(label, value, "", -1); }
	}

	private record Section(String title, String source, List<Entry> rows) {
	}

	private record View(List<Entry> metrics, List<Section> sections, String notice) {
		static View empty(String notice) { return new View(List.of(), List.of(), notice); }
	}

	private record Layout(int x, int y, int w, int h) {
		int left() { return x + 12; }
		int inner() { return w - 24; }
		int top() { return y + 136; }
		int bottom() { return y + h - 12; }
		int searchWidth() { return Math.min(196, inner() - 112); }
	}

	private static final Tab[] TABS = Tab.values();
	private static final int DONE = 1, SEARCH = 2, CATEGORY = 3, PROFILE = 4;
	private static final int ROW_H = 29, METRIC_H = 56, GAP = 8;
	private static final String HYPIXEL = "Hypixel API", TRACKER = "SkyGlass tracker · all time";
	private static final String NO_TRACKER = "This player hasn't shared Diana tracker data with you.";
	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private EditBox search;
	private String requested, error = "";
	private CompletableFuture<DianaProfile> pending;
	private DianaProfile loaded;
	private Tab tab = Tab.OVERVIEW;
	private int profileIndex;
	private View view = View.empty("");
	private float scroll, scrollTarget, maxScroll;

	public DianaProfileScreen(Screen parent, String name) {
		super(Component.literal("Diana Profile Viewer"));
		this.parent = parent;
		load(name);
	}

	@Override
	protected void init() {
		Layout l = layout();
		String previous = search == null ? requested : search.getValue();
		search = new EditBox(font, l.left() + 8, l.y() + 35, l.searchWidth() - 16, 18, Component.literal("Minecraft username"));
		search.setBordered(false);
		search.setMaxLength(16);
		search.setHint(Component.literal("Minecraft username"));
		search.setValue(previous);
		addRenderableWidget(search);
	}

	private Layout layout() {
		int w = Math.min(680, width - 16), h = Math.min(450, height - 16);
		return new Layout((width - w) / 2, (height - h) / 2, w, h);
	}

	private void load(String name) {
		requested = name.strip();
		error = "";
		loaded = null;
		profileIndex = 0;
		tab = Tab.OVERVIEW;
		resetScroll();
		pending = RolesCloud.profile(requested).thenApplyAsync(answer -> {
			if (answer.error() != null) throw new IllegalStateException(answer.error());
			return DianaProfile.read(answer.json());
		});
	}

	private void finishRequest() {
		if (pending == null || !pending.isDone()) return;
		try {
			loaded = pending.join();
			updateView();
		} catch (RuntimeException e) {
			loaded = null;
			Throwable cause = e.getCause();
			error = cause instanceof IllegalStateException ? cause.getMessage() : "The profile could not be read.";
		} finally {
			pending = null;
		}
	}

	private DianaProfile.SkyBlock skyblock() {
		return loaded.profiles().isEmpty() ? null : loaded.profiles().get(profileIndex);
	}

	private void resetScroll() {
		scroll = scrollTarget = maxScroll = 0;
	}

	private void updateView() {
		DianaProfile.SkyBlock sky = skyblock();
		JsonObject tracking = loaded.tracker();
		view = switch (tab) {
			case OVERVIEW -> sky == null ? View.empty(loaded.publicNotice()) : overview(sky);
			case BESTIARY -> sky == null ? View.empty(loaded.publicNotice()) : bestiary(sky.bestiary());
			case LOOT -> tracking == null ? View.empty(NO_TRACKER) : loot(tracking);
			case GEAR -> gear(sky);
			case TRACKING -> tracking(tracking);
		};
		resetScroll();
	}

	private static View overview(DianaProfile.SkyBlock sky) {
		JsonObject myth = sky.mythos();
		if (myth == null || myth.isEmpty()) return View.empty("The Hypixel API didn't return mythological activity for this profile.");
		long trail = number(myth, "trail"), combat = number(myth, "combat"), treasure = number(myth, "treasure");
		long burrows = trail >= 0 && combat >= 0 && treasure >= 0 ? trail + combat + treasure : -1;
		List<Entry> metrics = List.of(new Entry("Burrows dug", formatted(burrows)), new Entry("Chains completed", formatted(number(myth, "chains"))),
				new Entry("Mythos kills", formatted(number(myth, "kills"))));
		List<Entry> rows = List.of(bar("Trail burrows", trail), bar("Combat burrows", combat), bar("Treasure burrows", treasure));
		return new View(metrics, List.of(new Section("Griffin burrows", HYPIXEL, rows)), "");
	}

	private static View bestiary(JsonObject bestiary) {
		if (bestiary == null) return View.empty("The Hypixel API didn't return bestiary data for this profile.");
		if (bestiary.isEmpty()) return View.empty("No mythological creature kills are recorded in this bestiary.");
		List<Entry> rows = bestiary.keySet().stream().map(id -> bar(DianaProfile.title(id), number(bestiary, id)))
				.sorted(Comparator.comparingLong(Entry::bar).reversed().thenComparing(Entry::label)).toList();
		return new View(List.of(), List.of(new Section("Mythological creatures", HYPIXEL, rows)), "");
	}

	private static Entry bar(String label, long value) {
		return new Entry(label, formatted(value), "", value);
	}

	private static View loot(JsonObject tracking) {
		JsonObject loot = object(tracking, "loot"), rare = object(tracking, "rare"), kills = object(tracking, "mobKinds");
		JsonObject sinceDrop = object(tracking, "sinceDrop");
		List<Entry> drops = new ArrayList<>(), finds = new ArrayList<>();
		for (String[] drop : DianaFacts.BIG_DROPS) {
			long found = count(loot, drop[0]), from = Math.max(count(rare, drop[1]), count(kills, drop[1]));
			String detail = drop[1] + " · " + formatted(from) + " kills · " + drop[3] + "% base";
			if (from > 0) detail += String.format(Locale.ROOT, " · %.2f%% observed", 100.0 * found / from);
			long since = number(sinceDrop, drop[0]);
			if (since >= 0) detail += " · " + formatted(since) + " since";
			drops.add(new Entry(drop[2], formatted(found), detail, -1));
		}
		if (loot != null) {
			for (String id : loot.keySet()) {
				boolean big = false;
				for (String[] drop : DianaFacts.BIG_DROPS) if (drop[0].equals(id)) big = true;
				long quantity = count(loot, id);
				if (!big && quantity > 0) finds.add(bar(id.equals(DianaRewards.LOOTING) ? "Looting VII" : dev.skyglass.planner.ForgeData.name(id), quantity));
			}
		}
		finds.sort(Comparator.comparingLong(Entry::bar).reversed().thenComparing(Entry::label));
		List<Section> sections = new ArrayList<>();
		sections.add(new Section("Rare drops", TRACKER, drops));
		if (!finds.isEmpty()) sections.add(new Section("Other finds", TRACKER, finds));
		return new View(List.of(), sections, "");
	}

	private View gear(DianaProfile.SkyBlock sky) {
		List<Section> sections = new ArrayList<>();
		if (sky != null) {
			addGear(sections, "Armor", HYPIXEL, sky.armor());
			addGear(sections, "Equipment", HYPIXEL, sky.equipment());
			addGear(sections, "Griffin pets", HYPIXEL, sky.griffins());
		}
		addGear(sections, "Last shared loadout", "SkyGlass · account snapshot", loaded.sharedGear());
		return sections.isEmpty() ? View.empty("This player has no public or shared gear for this view.") : new View(List.of(), sections, "");
	}

	private static void addGear(List<Section> sections, String title, String source, List<String> names) {
		if (!names.isEmpty()) sections.add(new Section(title, source, names.stream().map(name -> new Entry(name, "")).toList()));
	}

	private View tracking(JsonObject tracking) {
		List<Section> sections = new ArrayList<>();
		Section account = loaded.role() == null ? null : new Section("SkyGlass account", "", List.of(new Entry("Role", loaded.role().title),
				new Entry("Time with SkyGlass", clock(loaded.play())), new Entry("Achievements", formatted(loaded.achievements()))));
		if (tracking == null) return new View(List.of(), account == null ? List.of() : List.of(account), NO_TRACKER);
		long play = count(tracking, "playMs"), profit = count(tracking, "profit"), burrows = count(tracking, "burrows"), mobs = count(tracking, "mobs");
		List<Entry> metrics = List.of(rate("Estimated profit", profit, play, true), rate("Tracked burrows", burrows, play, false), rate("Tracked mobs", mobs, play, false));
		List<Entry> rows = new ArrayList<>(List.of(new Entry("Active Diana time", clock(play)), new Entry("Coins dug out", Prices.fmt(count(tracking, "coins")))));
		if (count(tracking, "bestMf") > 0) rows.add(new Entry("Best Magic Find on a drop", count(tracking, "bestMf") + "%"));
		JsonObject rare = object(tracking, "rare"), since = object(tracking, "since");
		List<Entry> rareMobs = new ArrayList<>();
		for (String name : Diana.RARE) {
			long kills = count(rare, name), waited = number(since, name);
			String detail = waited >= 0 ? formatted(waited) + " mobs since" : "";
			if (mobs > 0 && kills > 0) detail = "1 in " + formatted(Math.round(mobs / (double) kills)) + (detail.isEmpty() ? "" : " · " + detail);
			rareMobs.add(new Entry(name, formatted(kills), detail, -1));
		}
		sections.add(new Section("Activity", TRACKER, rows));
		sections.add(new Section("Rare creatures", TRACKER, rareMobs));
		if (account != null) sections.add(account);
		return new View(metrics, sections, "");
	}

	private static Entry rate(String name, long value, long ms, boolean coins) {
		String rate = "";
		if (ms >= 60_000) {
			double perHour = value * 3_600_000.0 / ms;
			rate = (coins ? Prices.fmt(perHour) : formatted(Math.round(perHour))) + " / h";
		}
		return new Entry(name, coins ? Prices.fmt(value) : formatted(value), rate, -1);
	}

	private static String formatted(long value) {
		return value < 0 ? "—" : String.format(Locale.ROOT, "%,d", value);
	}

	private static String clock(long ms) {
		long min = ms / 60_000;
		return min < 60 ? min + " min" : min / 60 + " h " + min % 60 + " min";
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		finishRequest();
		motion.frame();
		hits.clear();
		Layout l = layout();
		header(g, l, mx, my);
		super.extractRenderState(g, mx, my, partial);
		if (loaded != null) drawView(g, l);
	}

	private void header(GuiGraphicsExtractor g, Layout l, int mx, int my) {
		int x = l.left(), y = l.y(), w = l.inner(), tabsY = y + 94;
		int tabW = (w - 4 * GAP) / TABS.length;
		Glass.begin();
		try {
			Glass.shadow(g, l.x(), y, l.w(), l.h(), Ui.R_WINDOW, 10, 0x90);
			Glass.round(g, l.x(), y, l.w(), l.h(), Ui.R_WINDOW, 0xFA242429, 0xFA18181D);
			Glass.outline(g, l.x(), y, l.w(), l.h(), Ui.R_WINDOW, 0x2EFFFFFF);
			texts.add("Diana Profile Viewer", x, y + 15, Ui.LABEL);
			button(g, x + w - 43, y + 11, 43, "Done", DONE, 0, mx, my);
			Glass.round(g, x, y + 33, l.searchWidth(), 18, Ui.R_CONTROL, Ui.CONTROL);
			Glass.outline(g, x, y + 33, l.searchWidth(), 18, Ui.R_CONTROL, search.isFocused() ? Ui.argb(0xB0, Ui.accent()) : Ui.SEPARATOR);
			button(g, x + l.searchWidth() + 6, y + 34, 48, "View", SEARCH, 0, mx, my);
			if (loaded == null) {
				String status = pending == null ? error : "Loading " + requested + "…";
				texts.add(Texts.fit(font, status, w), x, y + 70, pending == null ? Ui.argb(255, Ui.ORANGE) : Ui.SECONDARY);
			} else {
				int selectW = skyblock() == null ? 0 : Math.min(188, w / 2);
				int nameWidth = w - selectW - 44;
				Glass.round(g, x, y + 58, w, 30, Ui.R_GROUP, Ui.argb(0x24, tab.color), 0x14FFFFFF);
				int scale = font.width(loaded.name()) * 2 <= nameWidth ? 2 : 1;
				texts.add(Texts.fit(font, loaded.name(), nameWidth / scale), x + 36, y + (scale == 2 ? 65 : 69), Ui.LABEL, scale);
				if (selectW > 0) profileSelector(g, x + w - selectW - 5, y + 65, selectW, mx, my);
				for (Tab item : TABS) {
					int tx = x + item.ordinal() * (tabW + GAP);
					boolean selected = item == tab, hover = inside(mx, my, tx, tabsY, tabW, 36);
					Glass.round(g, tx, tabsY, tabW, 36, Ui.R_CONTROL, selected ? Ui.argb(0x30, item.color) : hover ? 0x24FFFFFF : Ui.GROUP);
					if (selected) Glass.outline(g, tx, tabsY, tabW, 36, Ui.R_CONTROL, Ui.argb(0xA0, item.color));
					String label = Texts.fit(font, item.label, tabW - 4);
					texts.add(label, tx + (tabW - font.width(label)) / 2, tabsY + 24, selected ? Ui.argb(255, item.color) : Ui.SECONDARY);
					hits.add(tx, tabsY, tabW, 36, CATEGORY, item.ordinal(), null);
				}
			}
		} finally {
			Glass.end(g);
		}
		if (loaded != null) {
			Tab.OVERVIEW.draw(g, x + 4, y + 60, 26);
			for (Tab item : TABS) item.draw(g, x + item.ordinal() * (tabW + GAP) + (tabW - 20) / 2, tabsY + 3, 20);
		}
		texts.flush(g, font);
	}

	private void profileSelector(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
		DianaProfile.SkyBlock sky = skyblock();
		boolean multiple = loaded.profiles().size() > 1;
		String label = sky.name() + " · " + sky.mode() + (sky.level() >= 0 ? " · Lv " + sky.level() : "");
		int pad = multiple ? 21 : 0;
		String display = Texts.fit(font, label, w - pad * 2 - 4);
		Glass.round(g, x + pad, y, w - pad * 2, 16, Ui.R_CONTROL, 0x1B000000);
		texts.add(display, x + (w - font.width(display)) / 2, y + 4, Ui.LABEL);
		if (multiple) {
			button(g, x, y, 17, "‹", PROFILE, -1, mx, my);
			button(g, x + w - 17, y, 17, "›", PROFILE, 1, mx, my);
		}
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int kind, int index, int mx, int my) {
		float fade = motion.fade("button-" + kind + "-" + index, inside(mx, my, x, y, w, Controls.CONTROL_H), 12f);
		Controls.button(g, font, texts, x, y, w, Controls.CONTROL_H, label, Controls.Style.TINTED, fade, 1f);
		hits.add(x, y, w, Controls.CONTROL_H, kind, index, null);
	}

	private void drawView(GuiGraphicsExtractor g, Layout l) {
		int x = l.left(), w = l.inner() - 6, top = l.top(), bottom = l.bottom();
		if (bottom <= top) return;
		List<String> notice = view.notice().isEmpty() ? List.of() : Texts.wrap(font, view.notice(), w - 24);
		int noticeH = notice.isEmpty() ? 0 : 20 + 12 * notice.size();
		int content = noticeH == 0 ? 0 : noticeH + GAP;
		if (!view.metrics().isEmpty()) content += METRIC_H + GAP;
		for (Section section : view.sections()) content += sectionHeight(section, w) + GAP;
		maxScroll = Math.max(0, content - (bottom - top));
		scrollTarget = Math.clamp(scrollTarget, 0f, maxScroll);
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		int y = top - Math.round(scroll);
		g.enableScissor(l.left(), top, l.left() + l.inner(), bottom);
		try {
			Glass.begin();
			try {
				if (!notice.isEmpty()) {
					Controls.group(g, x, y, w, noticeH, 1f);
					for (int i = 0; i < notice.size(); i++) texts.add(notice.get(i), x + 12, y + 11 + i * 12, Ui.SECONDARY);
					y += noticeH + GAP;
				}
				if (!view.metrics().isEmpty()) {
					metrics(g, x, y, w);
					y += METRIC_H + GAP;
				}
				for (Section section : view.sections()) y += section(g, section, x, y, w, top, bottom) + GAP;
				if (maxScroll > 0) {
					int thumb = Math.max(12, (bottom - top) * (bottom - top) / content);
					int offset = Math.round(scroll / maxScroll * (bottom - top - thumb));
					Glass.round(g, x + w + 3, top + offset, 3, thumb, 2, Ui.argb(0x9C, tab.color));
				}
			} finally {
				Glass.end(g);
			}
			texts.flush(g, font);
		} finally {
			g.disableScissor();
		}
	}

	private void metrics(GuiGraphicsExtractor g, int x, int y, int w) {
		int cell = (w - 2 * GAP) / 3;
		for (int i = 0; i < view.metrics().size(); i++) {
			Entry metric = view.metrics().get(i);
			int left = x + i * (cell + GAP), width = i == 2 ? x + w - left : cell;
			Glass.round(g, left, y, width, METRIC_H, Ui.R_GROUP, Ui.argb(0x29, tab.color), Ui.GROUP);
			Glass.outline(g, left, y, width, METRIC_H, Ui.R_GROUP, Ui.argb(0x40, tab.color));
			texts.add(Texts.fit(font, metric.label(), width - 16), left + 8, y + 8, Ui.SECONDARY);
			int scale = font.width(metric.value()) * 2 <= width - 16 ? 2 : 1;
			texts.add(Texts.fit(font, metric.value(), (width - 16) / scale), left + 8, y + (scale == 2 ? 22 : 26), Ui.argb(255, tab.color), scale);
			texts.add(Texts.fit(font, metric.detail(), width - 16), left + 8, y + 43, Ui.SECONDARY);
		}
	}

	private int sectionHeight(Section section, int w) {
		int height = 29;
		for (Entry entry : section.rows()) height += ROW_H + (font.width(entry.detail()) > w - 24 ? 11 : 0);
		return height;
	}

	private int section(GuiGraphicsExtractor g, Section section, int x, int y, int w, int top, int bottom) {
		int h = sectionHeight(section, w);
		if (y + h < top || y >= bottom) return h;
		Controls.group(g, x, y, w, h, 1f);
		int sourceW = font.width(section.source());
		texts.add(Texts.fit(font, section.title(), w - 28 - sourceW), x + 12, y + 10, Ui.argb(255, tab.color));
		texts.add(section.source(), x + w - 12 - sourceW, y + 10, Ui.SECONDARY);
		long max = section.rows().stream().mapToLong(Entry::bar).max().orElse(0);
		int nextRow = y + 24;
		for (Entry row : section.rows()) {
			int rowY = nextRow;
			boolean wrap = font.width(row.detail()) > w - 24;
			nextRow += ROW_H + (wrap ? 11 : 0);
			if (nextRow <= top || rowY >= bottom) continue;
			Glass.rect(g, x + 12, rowY, x + w - 12, rowY + 1, Ui.SEPARATOR);
			int valueW = font.width(row.value());
			texts.add(Texts.fit(font, row.label(), w - 28 - valueW), x + 12, rowY + 6, Ui.LABEL);
			texts.add(row.value(), x + w - 12 - valueW, rowY + 6, row.bar() < 0 ? Ui.SECONDARY : Ui.argb(255, tab.color));
			if (wrap) {
				List<String> lines = Texts.wrap(font, row.detail(), w - 24);
				texts.add(lines.getFirst(), x + 12, rowY + 17, Ui.SECONDARY);
				texts.add(Texts.fit(font, String.join(" ", lines.subList(1, lines.size())), w - 24), x + 12, rowY + 28, Ui.SECONDARY);
			} else {
				texts.add(row.detail(), x + 12, rowY + 17, Ui.SECONDARY);
			}
			if (row.bar() >= 0) {
				int barW = w - 24;
				Glass.round(g, x + 12, rowY + 19, barW, 4, 2, 0x24FFFFFF);
				int fill = max > 0 ? (int) Math.round(barW * (double) row.bar() / max) : 0;
				if (row.bar() > 0) Glass.round(g, x + 12, rowY + 19, Math.max(2, fill), 4, 2, Ui.argb(0xCC, tab.color));
			}
		}
		return h;
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (dev.skyglass.util.Mc.button(e) != 0) return super.mouseClicked(e, doubleClick);
		int hit = hits.find(e.x(), e.y());
		if (hit < 0) return super.mouseClicked(e, doubleClick);
		switch (hits.kind(hit)) {
			case DONE -> onClose();
			case SEARCH -> load(search.getValue());
			case CATEGORY -> {
				tab = TABS[hits.index(hit)];
				updateView();
			}
			case PROFILE -> {
				profileIndex = Math.floorMod(profileIndex + hits.index(hit), loaded.profiles().size());
				updateView();
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (search.isFocused() && (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) {
			load(search.getValue());
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		Layout l = layout();
		if (!inside(mx, my, l.left(), l.top(), l.inner(), l.bottom() - l.top()) || maxScroll <= 0) return false;
		scrollTarget = Math.clamp(scrollTarget - (float) sy * 32, 0f, maxScroll);
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
