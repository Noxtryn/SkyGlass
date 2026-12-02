package dev.skyglass.board;

import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CrimsonReputationScreen extends Screen {
	private final Screen parent;
	private final Button[] bosses = new Button[CrimsonReputation.BOSSES.size()];
	private final Button[] kuudra = new Button[CrimsonReputation.KUUDRA.size()];
	private Button fewer, more;

	public CrimsonReputationScreen(Screen parent) {
		super(Component.literal("Crimson Isle Reputation"));
		this.parent = parent;
	}

	private int panelWidth() { return Math.min(452, width - 18); }
	private int left() { return (width - panelWidth()) / 2; }
	private int rowHeight() { return Math.clamp((height - 150) / 5, 12, 21); }
	private int bottom() { return 134 + 5 * rowHeight(); }

	@Override protected void init() {
		int x = left(), w = panelWidth(), half = w / 2;
		addButton("Done", x + w - 56, 13, 45, 16, this::onClose);
		var factions = CrimsonReputation.Faction.values();
		for (int i = 0; i < factions.length; i++) {
			var faction = factions[i];
			addButton(faction.title, x + 10 + i * (half - 2), 34, half - 17, 18, () -> {
				CrimsonReputation.current().selected = faction;
				BoardTracker.crimsonChanged();
			});
		}
		fewer = addButton("−", x + w - 78, 99, 16, 15, () -> countQuest(-1));
		more = addButton("+", x + w - 28, 99, 16, 15, () -> countQuest(1));
		addChecks(bosses, CrimsonReputation.BOSSES, "boss:", x + 10, half - 15);
		addChecks(kuudra, CrimsonReputation.KUUDRA, "kuudra:", x + half + 4, w - half - 14);
	}

	private void addChecks(Button[] buttons, List<CrimsonReputation.Task> tasks, String prefix, int x, int w) {
		for (int i = 0; i < tasks.size(); i++) {
			var task = tasks.get(i);
			buttons[i] = addButton(task.name(), x, 134 + i * rowHeight(), w, rowHeight() - 2, () -> {
				var checked = CrimsonReputation.current().checked;
				String key = prefix + task.name();
				if (!checked.add(key)) checked.remove(key);
				BoardTracker.crimsonChanged();
			});
		}
	}

	private Button addButton(String label, int x, int y, int w, int h, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, h).build());
	}

	private void countQuest(int delta) {
		var state = CrimsonReputation.current();
		var faction = state.shown();
		state.quests.put(faction, Math.clamp(state.quests.getOrDefault(faction, 0) + delta, 0, CrimsonReputation.QUEST_LIMIT));
		BoardTracker.crimsonChanged();
	}

	private void refresh(Button[] buttons, List<CrimsonReputation.Task> tasks, CrimsonReputation.State state, String prefix) {
		for (int i = 0; i < tasks.size(); i++) {
			var task = tasks.get(i);
			boolean checked = state.checked.contains(prefix + task.name());
			String label = (checked ? "✓ " : "○ ") + task.name() + "  +" + task.reward();
			buttons[i].setMessage(Component.literal(Texts.fit(font, label, buttons[i].getWidth() - 8)));
		}
	}

	@Override public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float partial) {
		var state = CrimsonReputation.current();
		var faction = state.shown();
		int x = left(), w = panelWidth();
		Glass.round(graphics, x, 6, w, Math.min(height - 8, bottom() + 28), Ui.R_WINDOW, 0xFA202027);
		draw(graphics, "Crimson Isle Reputation", x + 10, 17, w - 70, Ui.LABEL);
		Glass.round(graphics, x + 10, 56, w - 20, 38, Ui.R_GROUP, Ui.argb(45, faction.color));
		draw(graphics, faction.title + " · " + faction.town, x + 17, 62, w - 34, Ui.argb(255, faction.color));
		Integer total = state.totals.get(faction);
		if (total == null) draw(graphics, "Enable the faction reputation widget in /widget.", x + 17, 76, w - 34, Ui.SECONDARY);
		else {
			var rank = CrimsonReputation.rank(total);
			var next = CrimsonReputation.next(total);
			String line = CrimsonReputation.number(total) + " rep · " + rank.name();
			if (next != null) line += " · " + CrimsonReputation.number((long) next.required() - total) + " to " + next.name();
			draw(graphics, line, x + 17, 75, w - 34, Ui.LABEL);
			int progress = Math.round((w - 36) * CrimsonReputation.progress(total));
			if (progress > 0) Glass.round(graphics, x + 17, 87, progress, 3, 1, Ui.argb(255, faction.color));
		}
		int quests = state.quests.getOrDefault(faction, 0);
		fewer.active = quests > 0;
		more.active = quests < CrimsonReputation.QUEST_LIMIT;
		draw(graphics, "Town Board · manually checked", x + 12, 103, w - 96, Ui.LABEL);
		draw(graphics, quests + "/" + CrimsonReputation.QUEST_LIMIT, x + w - 56, 103, 26, Ui.LABEL);
		draw(graphics, "Bosses", x + 12, 122, w / 2 - 20, Ui.SECONDARY);
		draw(graphics, "Kuudra · first clear per tier", x + w / 2 + 5, 122, w / 2 - 15, Ui.SECONDARY);
		draw(graphics, faction.tip, x + 12, bottom() + 3, w - 24, Ui.SECONDARY);
		draw(graphics, "Daily checklist resets at midnight New York time.", x + 12, bottom() + 14, w - 24, Ui.SECONDARY);
		refresh(bosses, CrimsonReputation.BOSSES, state, "boss:");
		refresh(kuudra, CrimsonReputation.KUUDRA, state, "kuudra:");
		super.extractRenderState(graphics, mx, my, partial);
	}

	private void draw(GuiGraphicsExtractor graphics, String text, int x, int y, int max, int color) {
		graphics.text(font, Texts.fit(font, text, max), x, y, color, false);
	}
	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
