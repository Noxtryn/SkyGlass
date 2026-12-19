package dev.skyglass.rift;

import dev.skyglass.gui.Glass;
import dev.skyglass.rift.RiftGallery.Charm;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class GalleryScreen extends Screen {
	private final Screen parent;
	private final Button[] cards = new Button[8];
	private Button done;

	public GalleryScreen(Screen parent) {
		super(Component.literal("Rift Gallery"));
		this.parent = parent;
	}

	private int span() { return Math.min(396, width - 16); }
	private int row() { return Math.clamp((height - 82) / 4, 20, 38); }
	private int top() { return (height - 68 - row() * 4) / 2; }

	@Override protected void init() {
		int x = (width - span()) / 2, y = top(), column = (span() - 20) / 2;
		done = addWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(x + span() - 54, y + 7, 44, 16).build());
		for (Charm charm : Charm.values()) {
			int i = charm.ordinal();
			cards[i] = addWidget(Button.builder(Component.literal(charm.title), b -> RiftGallery.toggle(charm))
					.bounds(x + 10 + i % 2 * column, y + 41 + i / 2 * row(), column - 3, row() - 3).build());
		}
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int w = span(), x = (width - w) / 2, y = top();
		var view = RiftGallery.view();
		Glass.begin();
		try {
			Glass.window(g, x, y, w, 68 + row() * 4);
			Glass.progressBar(g, x + 12, y + 30, w - 24, 4,
					(float)java.util.Arrays.stream(Charm.values()).filter(view::checked).count() / 8, 1f);
			card(g, done, mx, my, false);
			for (Charm charm : Charm.values()) {
				var b = cards[charm.ordinal()];
				b.active = view.editable();
				card(g, b, mx, my, view.checked(charm));
			}
		} finally { Glass.end(g); }
		g.text(font, "Rift Gallery   " + view.count(), x + 12, y + 11, Ui.LABEL, false);
		g.text(font, "Done", done.getX() + 10, done.getY() + 4, Ui.LABEL, false);
		for (Charm charm : Charm.values()) {
			Button b = cards[charm.ordinal()];
			boolean checked = view.checked(charm);
			int tx = b.getX() + 7, ty = b.getY() + (b.getHeight() - 9) / 2;
			String status = checked ? "✓" : view.api() == null && view.checks() < 0 ? "?" : "–";
			g.text(font, status, tx, ty, checked ? 0xFF72E5BC : Ui.SECONDARY, false);
			String name = charm.title;
			if (view.api() != null && view.api().secured().getOrDefault(charm, 0) > 0)
				name += " · #" + view.api().secured().get(charm);
			g.text(font, Texts.fit(font, name, b.getWidth() - 27), tx + 13, ty, Ui.LABEL, false);
		}
		String note = view.api() != null ? "Hypixel profile · # indicates the visit when secured"
				: view.editable() ? "Local checklist · click a charm to mark it on this profile" : "Waiting for your SkyBlock profile ID";
		g.text(font, Texts.fit(font, note, w - 24), x + 12, y + 46 + row() * 4, Ui.FIELD, false);
	}

	private void card(GuiGraphicsExtractor g, Button b, int mx, int my, boolean selected) {
		boolean hot = b.active && (b.isMouseOver(mx, my) || b.isFocused());
		Glass.card(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), Ui.R_CONTROL, hot ? 1f : 0f, selected, Ui.PURPLE);
	}

	@Override public void onClose() { minecraft.gui.setScreen(parent); }
}
