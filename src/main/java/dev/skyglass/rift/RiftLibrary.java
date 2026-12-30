package dev.skyglass.rift;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.PageStore;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.ItemPictures;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Inventory, page search and ranking use one keyboard-accessible browser. */
public final class RiftLibrary extends Screen {
	private final Screen parent;
	private final List<Button> actions = new ArrayList<>();
	private final Button[] tabs = new Button[4];
	private Button layout, load, file, order;
	private int tab, offset;
	private String query = "", profile;
	private List<RiftStorage.Item> items = List.of();
	private List<RiftWeight.Row> ranks = List.of(), source;
	private EditBox filter;

	public RiftLibrary(Screen parent, int initial) {
		super(Component.literal("Rift library"));
		this.parent = parent;
		this.tab = initial;
	}

	private int w() { return Math.min(484, width - 16); }
	private int x() { return (width - w()) / 2; }
	private int y() { return (height - h()) / 2; }
	private int h() { return Math.min(342, height - 12); }
	private int columns() { return tab == 3 || !GlassConfig.get().riftGrid ? 1 : Math.max(1, (w() - 24) / 34); }
	private int stride() { return columns() > 1 ? 33 : 22; }
	private int visible() { return Math.max(1, (h() - 104) / stride()); }
	private int total() { return tab == 3 ? ranks.size() : items.size(); }
	private int max() { return Math.max(0, (total() + columns() - 1) / columns() - visible()); }

	private Button button(String text, int left, int top, int span, Runnable action) {
		var b = addWidget(Button.builder(Component.literal(text), ignored -> action.run()).bounds(left,top,span,17).build());
		actions.add(b);
		return b;
	}

	@Override protected void init() {
		actions.clear();
		int x = x(), y = y(), w = w(), tw = (w - 20) / 4;
		button("Done", x + w - 54,y + 7,44,this::onClose);
		String[] names = {"All items","Inventory","Storage","Rift Weight"};
		for (int i = 0; i < tabs.length; i++) {
			int index = i;
			tabs[i] = button(names[i], x + 10 + i * tw,y + 28,tw - 2,() -> {
				tab = index;
				filter.setValue("");
				refresh("");
			});
		}
		order = button("Bag first",x + w - 150,y + 51,74,() -> {
			var cfg = GlassConfig.get();
			cfg.riftInventoryFirst = !cfg.riftInventoryFirst;
			GlassConfig.save();
			refresh(query);
		});
		layout = button("Grid", x + w - 72,y + 51,60,() -> {
			var cfg = GlassConfig.get();
			cfg.riftGrid = !cfg.riftGrid;
			GlassConfig.save();
			offset = 0;
		});
		load = button("Fetch", x + w - 122,y + 51,52,() -> RiftWeight.load(false));
		file = button("Import", x + w - 66,y + 51,54,() -> RiftWeight.load(true));
		filter = new EditBox(font,x + 12,y + 51,w - 142,17,Component.literal("Search"));
		filter.setValue(query);
		filter.setResponder(this::refresh);
		addRenderableWidget(filter);
		setInitialFocus(filter);
		refresh(query);
	}

	private void refresh(String input) {
		query = input;
		offset = 0;
		profile = PageStore.get().profileId();
		items = tab == 3 ? List.of() : RiftStorage.items(tab, input);
		source = RiftWeight.rows();
		String term = input.strip().toLowerCase(Locale.ROOT);
		ranks = tab != 3 ? List.of() : source.stream().filter(r -> r.name().toLowerCase(Locale.ROOT).contains(term)
				|| term.equals("#" + r.rank())).toList();
		filter.setHint(Component.literal(tab == 3 ? "Player or #rank" : "Name, lore, ID or page"));
		show(order, tab == 0 && w() >= 264);
		filter.setWidth(Math.max(38,w() - (tab == 3 ? 142 : hidden.contains(order) ? 92 : 168)));
		show(load, tab == 3);
		show(file, tab == 3);
		show(layout, tab != 3);
	}

	/** Widget visibility is a field before 26.4 and a setter after it; reads go through this set so both compile. */
	private final java.util.Set<Button> hidden = new java.util.HashSet<>();
	private void show(Button b, boolean on) {
		b.visible = on;
		if (on) hidden.remove(b); else hidden.add(b);
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (!java.util.Objects.equals(profile, PageStore.get().profileId()) || tab == 3 && source != RiftWeight.rows()) refresh(query);
		int x = x(), y = y(), w = w(), cols = columns(), step = stride(), cell = (w - 24) / cols;
		int count = Math.min(visible() * cols, total() - offset * cols);
		layout.setMessage(Component.literal(cols == 1 ? "Grid" : "List"));
		order.setMessage(Component.literal(GlassConfig.get().riftInventoryFirst ? "Bag first" : "Pages first"));
		Glass.begin();
		try {
			Glass.window(g,x,y,w,h());
			for (Button b : actions) if (!hidden.contains(b)) {
				Glass.card(g,b.getX(),b.getY(),b.getWidth(),17,5,b.isMouseOver(mx,my) || b.isFocused() ? 1f : 0f,
						b == tabs[tab], Ui.PURPLE);
			}
			for (int n = 0; n < count; n++) {
				int left = x + 11 + n % cols * cell, top = y + 75 + n / cols * step;
				boolean hover = mx >= left && mx < left + cell && my >= top && my < top + step;
				Glass.round(g,left,top,cell - 2,step - 2,4,hover ? 0x385EE6C0 : (n % 2 == 0 ? 0x16BBC1FF : 0x10BAC5EA));
				if (hover) Glass.round(g,left,top + 3,2,step - 8,1,0xFF63E8C4);
			}
			if (max() > 0) {
				int track = visible() * step, thumb = Math.max(10,track * visible() / (max() + visible()));
				Glass.round(g,x + w - 9,y + 75 + (track - thumb) * offset / max(),2,thumb,1,0xFFBA9BFF);
			}
		} finally { Glass.end(g); }
		g.text(font,"Rift library",x + 12,y + 11,Ui.LABEL,false);
		g.text(font,total() + " results",x + 91,y + 11,0xFF75EACD,false);
		for (Button b : actions) if (!hidden.contains(b)) {
			String title = Texts.fit(font,b.getMessage().getString(),b.getWidth() - 4);
			g.text(font,title,b.getX() + (b.getWidth() - font.width(title)) / 2,b.getY() + 4,Ui.LABEL,false);
		}
		ItemStack hover = ItemStack.EMPTY;
		for (int n = 0; n < count; n++) {
			int index = offset * cols + n, left = x + 11 + n % cols * cell, top = y + 75 + n / cols * step;
			if (tab == 3) {
				var r = ranks.get(index);
				g.text(font,"#" + r.rank(),left + 6,top + 6,r.rank() <= 3 ? 0xFFFFCF68 : 0xFFBBA3FF,false);
				g.text(font,r.name(),left + 52,top + 6,Ui.LABEL,false);
				String score = r.score().isEmpty() ? "—" : r.score();
				g.text(font,score,left + cell - 10 - font.width(score),top + 6,Ui.FIELD,false);
			} else {
				var item = items.get(index);
				int ix = left + (cols == 1 ? 4 : (cell - 18) / 2);
				ItemPictures.item(g, font, item.stack(), ix, top + 2);
				String place = item.location() + " · " + item.slot();
				if (cols == 1) {
					int right = left + cell - 9 - font.width(place);
					g.text(font,Texts.fit(font,ItemUtil.name(item.stack()),Math.max(1,right - left - 30)),left + 26,top + 6,Ui.LABEL,false);
					g.text(font,place,right,top + 6,0xFF91DACD,false);
				} else {
					String tag = item.location().replace("Inventory","INV").replace("Ender ","E").replace("Pack ","P");
					g.text(font,tag,left + (cell - font.width(tag)) / 2,top + 20,Ui.FIELD,false);
				}
				if (mx >= left && mx < left + cell && my >= top && my < top + step) hover = item.stack();
			}
		}
		if (total() == 0) {
			String empty = !query.isBlank() ? "No matches" : tab == 3 ? "Fetch public ranks or import a local list"
					: profile == null ? "Waiting for your SkyBlock profile" : "Visit the Rift and open the storage pages you want to search";
			g.text(font,Texts.fit(font,empty,w - 28),x + 14,y + 82,Ui.FIELD,false);
		}
		String note = tab == 3 ? RiftWeight.status() : "Last observed · read only · INV inventory / E ender chest / P backpack";
		g.text(font,Texts.fit(font,note,w - 24),x + 12,y + h() - 16,Ui.SECONDARY,false);
		super.extractRenderState(g, mx, my, partial);
		if (!hover.isEmpty()) g.setTooltipForNextFrame(font,hover,mx,my);
	}

	@Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		offset = Math.clamp(offset - (int)Math.signum(sy) * (columns() == 1 ? 3 : 1),0,max());
		return true;
	}
	@Override public boolean isPauseScreen() { return false; }
	@Override public void onClose() { minecraft.gui.setScreen(parent); }
}
