package dev.skyglass.combat;

import dev.skyglass.gui.GlassKit;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The list of the custom mob ESP: add a name, pick its colour, switch it on or off, remove it. */
public final class MobEspScreen extends Screen {
	private static final String[] SUGGEST = {"Zealot", "Ghost", "Sven", "Tarantula", "Bat", "Enderman", "Blaze", "Star Sentry"};
	private final Screen parent;
	private EditBox field;
	private int page;

	public MobEspScreen(Screen parent) {
		super(Component.literal("Custom mob ESP"));
		this.parent = parent;
	}

	private static final int PER_PAGE = 8;

	@Override
	protected void init() {
		List<MobEsp.Entry> list = MobEsp.entries();
		int w = 300, x = (width - w) / 2, y = 40;
		field = new EditBox(font, x, y, w - 64, 20, Component.literal("Mob name"));
		field.setHint(Component.literal("Mob name, e.g. Zealot"));
		field.setMaxLength(40);
		addRenderableWidget(field);
		addRenderableWidget(Button.builder(Component.literal("Add"), b -> add(field.getValue())).bounds(x + w - 60, y, 60, 20).build());
		// quick picks
		int qx = x;
		for (String s : SUGGEST) {
			int bw = font.width(s) + 10;
			if (qx + bw > x + w) break;
			addRenderableWidget(Button.builder(Component.literal(s), b -> add(s)).bounds(qx, y + 24, bw, 16).build());
			qx += bw + 3;
		}
		page = Math.max(0, Math.min(page, (list.size() - 1) / PER_PAGE));
		int ry = y + 50;
		for (int i = page * PER_PAGE; i < Math.min(list.size(), (page + 1) * PER_PAGE); i++) {
			final int idx = i;
			MobEsp.Entry e = list.get(i);
			addRenderableWidget(Button.builder(Component.literal(e.on() ? "On" : "Off"), b -> {
				List<MobEsp.Entry> l = MobEsp.entries();
				MobEsp.Entry o = l.get(idx);
				l.set(idx, new MobEsp.Entry(o.name(), o.color(), !o.on()));
				MobEsp.save(l);
				rebuildWidgets();
			}).bounds(x + w - 150, ry, 40, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Colour"), b -> {
				List<MobEsp.Entry> l = MobEsp.entries();
				MobEsp.Entry o = l.get(idx);
				int at = 0;
				for (int k = 0; k < MobEsp.PALETTE.length; k++) if (MobEsp.PALETTE[k] == o.color()) at = k;
				l.set(idx, new MobEsp.Entry(o.name(), MobEsp.PALETTE[(at + 1) % MobEsp.PALETTE.length], o.on()));
				MobEsp.save(l);
				rebuildWidgets();
			}).bounds(x + w - 106, ry, 56, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
				List<MobEsp.Entry> l = MobEsp.entries();
				l.remove(idx);
				MobEsp.save(l);
				rebuildWidgets();
			}).bounds(x + w - 46, ry, 46, 18).build());
			ry += 22;
		}
		int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
		if (pages > 1) {
			addRenderableWidget(Button.builder(Component.literal("<"), b -> {
				page = (page - 1 + pages) % pages;
				rebuildWidgets();
			}).bounds(x, height - 52, 20, 20).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> {
				page = (page + 1) % pages;
				rebuildWidgets();
			}).bounds(x + 24, height - 52, 20, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds((width - 100) / 2, height - 28, 100, 20).build());
		setInitialFocus(field);
	}

	private void add(String name) {
		String n = name == null ? "" : name.strip().replace("|", "");
		if (n.isEmpty()) return;
		List<MobEsp.Entry> l = MobEsp.entries();
		for (MobEsp.Entry e : l) if (e.name().equalsIgnoreCase(n)) return;
		l.add(new MobEsp.Entry(n, MobEsp.PALETTE[l.size() % MobEsp.PALETTE.length], true));
		MobEsp.save(l);
		page = (l.size() - 1) / PER_PAGE;
		rebuildWidgets();
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
		if ((e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) && field != null && field.isFocused()) {
			add(field.getValue());
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int w = 300, x = (width - w) / 2;
		dev.skyglass.gui.Glass.window(g, x - 18, 6, w + 36, height - 12);
		super.extractRenderState(g, mx, my, partial);
		int tw = font.width(title);
		dev.skyglass.gui.Logo.draw(g, (width - tw) / 2 - 20, 16, 16);
		g.centeredText(font, title, width / 2, 20, 0xFFFFFFFF);
		List<MobEsp.Entry> list = MobEsp.entries();
		int ry = 90;
		if (list.isEmpty()) g.centeredText(font, Component.literal("No mobs yet: type a name and press Add."), width / 2, ry + 6, 0xFF8A94A6);
		for (int i = page * PER_PAGE; i < Math.min(list.size(), (page + 1) * PER_PAGE); i++) {
			MobEsp.Entry e = list.get(i);
			GlassKit.tile(g, x, ry, w - 154, 18, 4);
			g.fill(x + 5, ry + 5, x + 13, ry + 13, 0xFF000000 | e.color());
			g.text(font, e.name(), x + 18, ry + 5, e.on() ? 0xFFFFFFFF : 0xFF8A94A6, true);
			ry += 22;
		}
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
