package dev.skyglass.board;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MaxwellScreen extends Screen {
	private static final List<String> EXTRA = List.of("True Defense", "Ability Damage", "Ferocity", "Combat Wisdom");
	private final Screen parent;
	private final Map<String, Integer> tuning = new LinkedHashMap<>();
	private Map<String, Integer> baselineTuning = Map.of();
	private final Button[] minus = new Button[8], plus = new Button[8];
	private EditBox apInput, baselineInput, trialInput;
	private int ap = Math.clamp(BoardTracker.magicalPower(), 0, MaxwellSimulator.MAX_POWER);
	private int baseline = Math.max(0, MaxwellSimulator.index(BoardTracker.power()));
	private int trial = Math.max(0, MaxwellSimulator.index("Itchy"));

	public MaxwellScreen(Screen parent) {
		super(Component.literal("Maxwell Simulator"));
		this.parent = parent;
	}

	private int panelWidth() { return Math.min(484, width - 16); }
	private int left() { return (width - panelWidth()) / 2; }
	private int rowHeight() { return Math.clamp((height - 109) / 12, 8, 17); }
	private int remaining() { return MaxwellSimulator.budget(ap) - tuning.values().stream().mapToInt(Integer::intValue).sum(); }

	@Override protected void init() {
		int x = left(), w = panelWidth(), half = w / 2;
		button("Done", x + w - 51, 12, 41, 16, this::onClose);
		if (MaxwellSimulator.POWERS.isEmpty()) return;
		apInput = field("Accessory Power", Integer.toString(ap), x + 10, 52, 48, 4);
		apInput.setResponder(s -> {
			if (!s.matches("[0-9]{0,4}")) return;
			ap = s.isEmpty() ? 0 : Integer.parseInt(s);
			var fitted = MaxwellSimulator.fit(tuning, ap);
			tuning.clear();
			tuning.putAll(fitted);
		});
		baselineInput = powerField(true, x + 63, half - 68);
		trialInput = powerField(false, x + half, w - half - 10);
		button("Load my setup", x + 10, 74, 84, 15, this::loadCurrent);
		button("Clear tuning", x + 98, 74, 71, 15, tuning::clear);
		int step = rowHeight();
		for (int i = 0; i < MaxwellSimulator.TUNABLE.size(); i++) {
			String stat = MaxwellSimulator.TUNABLE.get(i);
			int y = 110 + i * step;
			minus[i] = button("−", x + w - 60, y, 14, step - 1, () -> change(stat, -stepSize()));
			plus[i] = button("+", x + w - 25, y, 14, step - 1, () -> change(stat, stepSize()));
		}
	}

	private int stepSize() {
		var window = minecraft.getWindow();
		return InputConstants.isKeyDown(window, InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(window, InputConstants.KEY_RSHIFT) ? 10 : 1;
	}

	private Button button(String text, int x, int y, int w, int h, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, h).build());
	}

	private EditBox field(String label, String value, int x, int y, int w, int maxLength) {
		var edit = new EditBox(font, x, y, w, 17, Component.literal(label));
		edit.setMaxLength(maxLength);
		edit.setValue(value);
		return addRenderableWidget(edit);
	}

	private EditBox powerField(boolean first, int x, int w) {
		button("‹", x, 52, 14, 17, () -> stepPower(first, -1));
		button("›", x + w - 14, 52, 14, 17, () -> stepPower(first, 1));
		var field = field(first ? "Baseline Power" : "Trial Power", power(first).name(), x + 16, 52, w - 32, 25);
		field.setResponder(s -> {
			int index = MaxwellSimulator.index(s.strip());
			if (index >= 0) setPower(first, index);
		});
		return field;
	}

	private MaxwellSimulator.Power power(boolean first) { return MaxwellSimulator.POWERS.get(first ? baseline : trial); }
	private void setPower(boolean first, int index) { if (first) baseline = index; else trial = index; }
	private void stepPower(boolean first, int offset) {
		setPower(first, Math.floorMod((first ? baseline : trial) + offset, MaxwellSimulator.POWERS.size()));
		(first ? baselineInput : trialInput).setValue(power(first).name());
	}

	private void loadCurrent() {
		int current = BoardTracker.magicalPower();
		if (current >= 0) apInput.setValue(Integer.toString(Math.min(current, MaxwellSimulator.MAX_POWER)));
		int index = MaxwellSimulator.index(BoardTracker.power());
		if (index >= 0) {
			baselineInput.setValue(powerName(index));
			trialInput.setValue(powerName(index));
		}
		tuning.clear();
		tuning.putAll(MaxwellSimulator.fit(BoardTracker.maxwellTuning(), ap));
		baselineTuning = Map.copyOf(tuning);
	}

	private static String powerName(int index) { return MaxwellSimulator.POWERS.get(index).name(); }

	private void change(String stat, int change) {
		int before = tuning.getOrDefault(stat, 0);
		int next = Math.clamp(before + change, 0, before + remaining());
		if (next == 0) tuning.remove(stat);
		else tuning.put(stat, next);
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int x = left(), w = panelWidth(), half = w / 2;
		Glass.round(g, x, 6, w, height - 12, Ui.R_WINDOW, 0xFA202027);
		label(g, "Maxwell Simulator", x + 10, 15, Ui.LABEL);
		label(g, "Accessory Power · Compare Powers and allocate Tuning Points", x + 10, 28, Ui.SECONDARY);
		if (MaxwellSimulator.POWERS.isEmpty()) {
			label(g, "Power data is unavailable.", x + 10, 52, Ui.SECONDARY);
			super.extractRenderState(g, mx, my, partial);
			return;
		}
		label(g, apInput.getValue().matches("[0-9]{0,4}") ? "AP" : "Digits only", x + 10, 42, Ui.SECONDARY);
		label(g, Texts.fit(font, description(true, baselineInput), half - 68), x + 63, 42, Ui.SECONDARY);
		label(g, Texts.fit(font, description(false, trialInput), w - half - 10), x + half, 42, Ui.SECONDARY);
		String budget = remaining() + " / " + MaxwellSimulator.budget(ap) + " trial points free";
		label(g, Texts.fit(font, budget, w - 181), x + 175, 78, Ui.argb(255, Ui.MINT));
		label(g, "Stat", x + 12, 99, Ui.SECONDARY);
		label(g, "Baseline", x + w * 35 / 100, 99, Ui.SECONDARY);
		label(g, "Trial", x + w * 51 / 100, 99, Ui.SECONDARY);
		label(g, "Change", x + w * 65 / 100, 99, Ui.SECONDARY);
		label(g, "Points", x + w - 54, 99, Ui.SECONDARY);
		var stats = new ArrayList<>(MaxwellSimulator.TUNABLE);
		var reference = MaxwellSimulator.fit(baselineTuning, ap);
		for (String stat : EXTRA) if (power(true).bonus(stat, ap) != 0 || power(false).bonus(stat, ap) != 0) stats.add(stat);
		for (int i = 0; i < stats.size(); i++) {
			String stat = stats.get(i);
			int y = 110 + i * rowHeight(), ty = y + Math.max(0, (rowHeight() - 9) / 2);
			int points = tuning.getOrDefault(stat, 0);
			double a = power(true).bonus(stat, ap) + MaxwellSimulator.tuning(stat, reference.getOrDefault(stat, 0));
			double b = power(false).bonus(stat, ap) + MaxwellSimulator.tuning(stat, points);
			double delta = b - a;
			Glass.round(g, x + 10, y, w - 20, rowHeight() - 1, 3, 0x10FFFFFF);
			label(g, Texts.fit(font, stat, w * 35 / 100 - 15), x + 12, ty, Ui.LABEL);
			label(g, number(a), x + w * 35 / 100, ty, Ui.LABEL);
			label(g, number(b), x + w * 51 / 100, ty, Ui.LABEL);
			label(g, number(delta), x + w * 65 / 100, ty, Ui.argb(255, delta > .005 ? Ui.MINT : delta < -.005 ? Ui.RED : 0x9C9CA6));
			if (i < MaxwellSimulator.TUNABLE.size()) {
				minus[i].active = points > 0;
				plus[i].active = remaining() > 0;
				label(g, Integer.toString(points), x + w - 43, ty, Ui.LABEL);
			}
		}
		super.extractRenderState(g, mx, my, partial);
	}

	private String description(boolean first, EditBox field) {
		var p = power(first);
		return (first ? "A · " : "B · ") + (!p.name().equalsIgnoreCase(field.getValue().strip()) ? p.name() + " selected"
				: p.stone().equals("-") ? p.combat() == 0 ? "Starter" : "Combat " + p.combat()
				: p.stone() + " · Combat " + p.combat());
	}
	private static String number(double value) { return Math.abs(value) < .005 ? "0" : String.format(Locale.ROOT, "%+.2f", value); }
	private void label(GuiGraphicsExtractor g, String value, int x, int y, int color) { g.text(font, value, x, y, color, false); }
	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
