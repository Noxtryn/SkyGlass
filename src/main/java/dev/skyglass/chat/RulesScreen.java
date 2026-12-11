package dev.skyglass.chat;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.gui.GlassKit;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Your chat rules as a window (5.2, phase 11 of {@code docs/PHASES-5X.md}) - the same rules as {@code /sg rule}: a text (or a
 * {@code /regular expression/}), what happens to a line that has it - hide, gray, title, action bar, sound or replace - and, if you
 * like, only on the island you are on. The list below; one click removes a rule.
 */
public final class RulesScreen extends Screen {
	private static final ChatRules.Action[] ACTIONS = {ChatRules.Action.HIDE, ChatRules.Action.GRAY, ChatRules.Action.TITLE, ChatRules.Action.ACTIONBAR,
			ChatRules.Action.SOUND, ChatRules.Action.REPLACE};
	private static final int PER_PAGE = 7, W = 330;
	private final Screen parent;
	private EditBox match, with;
	private String matchText = "", withText = "", note = "";
	private int action, page;
	private boolean here;

	public RulesScreen(Screen parent) {
		super(Component.literal("Chat rules"));
		this.parent = parent;
	}

	static String label(ChatRules.Action a) {
		return switch (a) {
			case HIDE -> "Hide";
			case GRAY -> "Gray";
			case TITLE -> "Title";
			case ACTIONBAR -> "Action bar";
			case SOUND -> "Sound";
			case REPLACE -> "Replace";
		};
	}

	private static Island island() {
		return BoardReader.island();
	}

	@Override
	protected void init() {
		int x = (width - W) / 2, y = 44;
		match = new EditBox(font, x, y, W - 134, 20, Component.literal("Text"));
		match.setHint(Component.literal("Text in the line, or /regex/"));
		match.setMaxLength(120);
		match.setValue(matchText);
		match.setResponder(s -> matchText = s);
		addRenderableWidget(match);
		ChatRules.Action a = ACTIONS[action];
		addRenderableWidget(Button.builder(Component.literal(label(a)), b -> {
			action = (action + 1) % ACTIONS.length;
			rebuildWidgets();
		}).bounds(x + W - 130, y, 74, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Add"), b -> add()).bounds(x + W - 52, y, 52, 20).build());
		int y2 = y + 24;
		if (a == ChatRules.Action.REPLACE) {
			with = new EditBox(font, x, y2, W - 134, 18, Component.literal("New text"));
			with.setHint(Component.literal("New text"));
			with.setMaxLength(120);
			with.setValue(withText);
			with.setResponder(s -> withText = s);
			addRenderableWidget(with);
		} else with = null;
		Island isl = island();
		String where = here && isl != null ? "Only: " + isl.display : "Everywhere";
		addRenderableWidget(Button.builder(Component.literal(where), b -> {
			here = !here && island() != null;
			rebuildWidgets();
		}).bounds(x + W - 130, y2, 130, 18).build());
		List<ChatRules.Rule> rules = ChatRules.rules();
		int pages = Math.max(1, (rules.size() + PER_PAGE - 1) / PER_PAGE);
		page = Math.max(0, Math.min(page, pages - 1));
		int ry = y + 62;
		for (int i = page * PER_PAGE; i < Math.min(rules.size(), (page + 1) * PER_PAGE); i++) {
			final int n = i + 1;
			addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
				note = ChatRules.remove(n);
				rebuildWidgets();
			}).bounds(x + W - 56, ry, 56, 18).build());
			ry += 22;
		}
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
		setInitialFocus(match);
	}

	private void add() {
		Island isl = island();
		String result = ChatRules.addRule(matchText, ACTIONS[action], withText, here && isl != null ? isl.name() : null);
		note = result;
		if (result.startsWith("Rule ")) {
			matchText = "";
			withText = "";
			page = (ChatRules.rules().size() - 1) / PER_PAGE;
		}
		rebuildWidgets();
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
		boolean enter = e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER;
		if (enter && (match != null && match.isFocused() || with != null && with.isFocused())) {
			add();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int x = (width - W) / 2;
		dev.skyglass.gui.Glass.window(g, x - 18, 6, W + 36, height - 12);
		super.extractRenderState(g, mx, my, partial);
		int tw = font.width(title);
		dev.skyglass.gui.Logo.draw(g, (width - tw) / 2 - 20, 16, 16);
		g.centeredText(font, title, width / 2, 20, 0xFFFFFFFF);
		if (!note.isEmpty()) g.text(font, note, x, 92, 0xFF8A94A6, false);
		List<ChatRules.Rule> rules = ChatRules.rules();
		int ry = 106;
		if (rules.isEmpty()) g.centeredText(font, Component.literal("No rules yet: type a text, pick what happens, press Add."), width / 2, ry + 6, 0xFF8A94A6);
		for (int i = page * PER_PAGE; i < Math.min(rules.size(), (page + 1) * PER_PAGE); i++) {
			ChatRules.Rule r = rules.get(i);
			GlassKit.tile(g, x, ry, W - 60, 18, 4);
			String text = ChatRules.describe(r);
			g.text(font, dev.skyglass.gui.Glass.ellipsize(font, text, W - 70), x + 5, ry + 5, 0xFFFFFFFF, true);
			ry += 22;
		}
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
