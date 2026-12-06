package dev.skyglass.board;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class BestiaryPicker extends Screen {
	private final Screen parent;
	private EditBox filter;
	private String query = "";
	private int offset;
	private List<BestiaryHud.Mob> matches = List.of();
	public BestiaryPicker(Screen parent) {
		super(Component.literal("Bestiary mobs"));
		this.parent = parent;
	}
	private int panelWidth() { return Math.min(390, width - 24); }
	private int left() { return (width - panelWidth()) / 2; }
	private int visible() { return Math.max(0, (height - 82) / 22); }
	@Override protected void init() {
		int x = left(), w = panelWidth();
		filter = new EditBox(font, x + 12, 41, w - 24, 18, Component.literal("Search mobs"));
		filter.setHint(Component.literal("Search mobs"));
		filter.setValue(query);
		filter.setResponder(this::search);
		addRenderableWidget(filter);
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x + w - 57, 14, 45, 18).build());
		search(query);
	}
	private void search(String value) {
		query = value;
		String term = value.strip().toLowerCase(Locale.ROOT);
		matches = BestiaryHud.mobs().stream().filter(mob -> mob.name().toLowerCase(Locale.ROOT).contains(term) || mob.area().replace('_', ' ').contains(term)).toList();
		offset = 0;
	}
	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int x = left(), w = panelWidth();
		boolean classic = dev.skyglass.gui.Theme.classic();
		Glass.window(g, x, 8, w, height - 16);
		g.text(font, "Bestiary · " + GlassConfig.get().bestiaryMobs.size() + " selected", x + 12, 20, Ui.LABEL, classic);
		for (int i = 0; i < visible() && i + offset < matches.size(); i++) {
			var mob = matches.get(i + offset);
			int y = 66 + 22 * i;
			boolean selected = GlassConfig.get().bestiaryMobs.contains(BestiaryHud.key(mob.name()));
			Glass.begin();
			Controls.tab(g, x + 12, y, w - 24, 20, selected, 0f, Ui.accent());
			Glass.end(g);
			g.item(BestiaryHud.icon(mob), x + 16, y + 2);
			g.text(font, Texts.fit(font, mob.name(), w - 74), x + 38, y + 6, Ui.LABEL, classic);
			g.text(font, selected ? "✓" : "+", x + w - 28, y + 6, selected ? Ui.argb(255, Ui.MINT) : Ui.SECONDARY, classic);
		}
		super.extractRenderState(g, mx, my, partial);
	}
	@Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (dev.skyglass.util.Mc.button(e) == 0 && e.x() >= left() + 12 && e.x() < left() + panelWidth() - 12 && e.y() >= 66) {
			int row = (int) (e.y() - 66) / 22;
			if (row < visible() && offset + row < matches.size()) {
				String key = BestiaryHud.key(matches.get(offset + row).name());
				if (!GlassConfig.get().bestiaryMobs.remove(key)) GlassConfig.get().bestiaryMobs.add(key);
				GlassConfig.save();
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}
	@Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		offset = Math.clamp(offset - (int) Math.signum(sy) * 3, 0, Math.max(0, matches.size() - visible()));
		return true;
	}
	@Override public boolean isPauseScreen() { return false; }
	@Override public void onClose() { minecraft.gui.setScreen(parent); }
}
