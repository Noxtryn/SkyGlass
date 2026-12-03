package dev.skyglass.board;

import dev.skyglass.events.CrimsonAlerts;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.nav.Navigator;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

public final class CrimsonReputationScreen extends Screen {
	private enum View {
		TOWN_BOARD("Town Board"), BOSSES("Bosses"), KUUDRA("Kuudra"), NPCS("NPCs"), DOJO("Dojo");
		final String title;
		View(String title) { this.title = title; }
	}

	private record Npc(String name, String task, int reward, Vec3 point) { }

	private static final List<Npc> MAGE_NPCS = List.of(
			new Npc("Pablo", "Requested flower · every 2 days", 25, new Vec3(-130, 127.5, -815.5)),
			new Npc("Rollim", "Training duel · 7 days", 25, new Vec3(-147, 106, -854)),
			new Npc("Avorius", "Cup of Blood · every 3 days", 5, new Vec3(-152.5, 128, -809.5)));
	private static final List<Npc> BARBARIAN_NPCS = List.of(
			new Npc("Pomtair", "Enchanted Bone Meal · daily", 50, new Vec3(-569.5, 120, -775.5)),
			new Npc("Kaus", "Training duel · 7 days", 25, new Vec3(-596, 113, -640)),
			new Npc("Sirih", "Sulphur while in pig form", 10, new Vec3(-699.5, 131, -887.5)),
			new Npc("Suus", "Recover Turd's toy", 40, new Vec3(-615.5, 115, -706.5)));

	private final Screen parent;
	private final List<Button> controls = new ArrayList<>();
	private final Button[] rows = new Button[DojoProgress.Trial.values().length];
	private final Button[] checks = new Button[5];
	private final Button[] tabs = new Button[View.values().length];
	private final Button[] factions = new Button[CrimsonReputation.Faction.values().length];
	private View view = View.TOWN_BOARD;
	private int selected;
	private Button minus, plus, destination, supply;
	private int questCount;

	public CrimsonReputationScreen(Screen parent) {
		super(Component.literal("Crimson Isle Reputation"));
		this.parent = parent;
	}

	public static CrimsonReputationScreen dojo(Screen parent) {
		var screen = new CrimsonReputationScreen(parent);
		screen.view = View.DOJO;
		return screen;
	}

	private int panelWidth() { return Math.min(484, width - 12); }
	private int left() { return (width - panelWidth()) / 2; }
	private int rowHeight() { return Math.clamp((height - 114) / rows.length, 9, 20); }
	private int panelHeight() { return 108 + rows.length * rowHeight(); }
	private int top() { return Math.max(2, (height - panelHeight()) / 2); }
	private int footer() { return top() + 85 + rows.length * rowHeight(); }

	@Override protected void init() {
		controls.clear();
		int x = left(), y = top(), w = panelWidth(), column = (w - 20) / 3;
		button("Done", x + w - 50, y + 6, 42, 15, this::onClose);
		for (var faction : CrimsonReputation.Faction.values()) {
			int i = faction.ordinal();
			factions[i] = button(faction.title, x + 8 + i * (column + 2), y + 24, column, 15, () -> {
				CrimsonReputation.current().selected = faction;
				selected = 0;
				BoardTracker.crimsonChanged();
			});
		}
		for (var tab : View.values()) {
			int i = tab.ordinal(), tabWidth = (w - 22) / tabs.length;
			tabs[i] = button(tab.title, x + 8 + i * (tabWidth + 2), y + 65, tabWidth, 16, () -> {
				view = tab;
				selected = 0;
			});
		}
		for (int i = 0; i < rows.length; i++) {
			int index = i, yy = y + 84 + i * rowHeight();
			rows[i] = button("", x + 8, yy, w - 42, rowHeight() - 2, () -> {
				selected = index;
				if (view == View.KUUDRA) toggle("kuudra:" + CrimsonReputation.KUUDRA.get(index).name());
			});
			if (i < checks.length) checks[i] = button("✓", x + w - 30, yy, 22, rowHeight() - 2, () -> {
				if (view == View.BOSSES) toggle("boss:" + CrimsonReputation.BOSSES.get(index).name());
			});
		}
		minus = button("−", x + w - 47, y + 84, 16, rowHeight() - 2, () -> count(-1));
		plus = button("+", x + w - 28, y + 84, 17, rowHeight() - 2, () -> count(1));
		destination = button("Navigate", x + w - 67, footer(), 59, 15, this::navigate);
		supply = button("From sacks", x + w - 134, footer(), 62, 15, this::fetchSupply);
	}

	private Button button(String text, int x, int y, int w, int h, Runnable action) {
		var button = addWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, w, h).build());
		controls.add(button);
		return button;
	}

	private void toggle(String key) {
		var checked = CrimsonReputation.current().checked;
		if (!checked.add(key)) checked.remove(key);
		BoardTracker.crimsonChanged();
	}

	private void count(int delta) {
		var state = CrimsonReputation.current();
		var faction = state.shown();
		state.quests.put(faction, Math.clamp(state.quests.getOrDefault(faction, 0) + delta, 0, CrimsonReputation.QUEST_LIMIT));
		BoardTracker.crimsonChanged();
	}

	private void navigate() {
		var faction = CrimsonReputation.current().shown();
		switch (view) {
			case BOSSES -> {
				var boss = CrimsonReputation.BOSSES.get(selected);
				go(boss.name(), boss.position());
			}
			case DOJO -> go("Master Tao", new Vec3(-234, 108, -602));
			case KUUDRA -> go("Kuudra Gatekeeper", new Vec3(-371, 114, -1042));
			case NPCS -> {
				var npc = npcs(faction).get(selected);
				go(npc.name(), npc.point());
			}
			case TOWN_BOARD -> {
				var quest = selectedQuest(CrimsonReputation.current(), faction);
				if (quest != null && quest.status() == CrimsonReputation.QuestStatus.ACTIVE) {
					if (quest.name().equalsIgnoreCase("Rescue")) {
						boolean mage = faction == CrimsonReputation.Faction.MAGE;
						boolean briefed = CrimsonReputation.current().rescueBriefed.contains(faction);
						Vec3 recruiter = mage ? new Vec3(-120.5, 92, -751.5) : new Vec3(-581.5, 100, -690.5);
						Vec3 agent = mage ? new Vec3(-624.5, 120, -961.5) : new Vec3(-15, 93, -845);
						go(briefed ? "Undercover Agent" : "Rescue Recruiter", briefed ? agent : recruiter);
						return;
					}
					if (quest.name().equalsIgnoreCase("Dojo")) {
						go("Dojo", new Vec3(-234, 108, -602));
						return;
					}
					if (quest.name().equalsIgnoreCase("Kuudra")) {
						go("Kuudra Gatekeeper", new Vec3(-371, 114, -1042));
						return;
					}
					for (var boss : CrimsonReputation.BOSSES) {
						if (quest.objective().toLowerCase(java.util.Locale.ROOT).contains(boss.name().toLowerCase(java.util.Locale.ROOT))) {
							go(boss.name(), boss.position());
							return;
						}
					}
				}
				go(faction.town + " Town Board", faction == CrimsonReputation.Faction.MAGE
						? new Vec3(-122.5, 92, -745.5) : new Vec3(-586, 115, -687));
			}
		}
	}

	private CrimsonReputation.Quest selectedQuest(CrimsonReputation.State state, CrimsonReputation.Faction faction) {
		if (!CrimsonReputation.hasBoard(state, faction)) return null;
		return state.townBoard.values().stream().skip(selected).findFirst().orElse(null);
	}

	private void fetchSupply() {
		if (view != View.TOWN_BOARD || BoardReader.island() != Island.CRIMSON) return;
		var state = CrimsonReputation.current();
		var need = CrimsonReputation.fetchSupply(selectedQuest(state, state.shown()));
		var ingredient = need == null ? null : need.ingredient();
		if (ingredient != null) dev.skyglass.inventory.SackFetch.fetch(ingredient);
	}

	private static List<Npc> npcs(CrimsonReputation.Faction faction) {
		return faction == CrimsonReputation.Faction.MAGE ? MAGE_NPCS : BARBARIAN_NPCS;
	}

	private void go(String label, Vec3 point) {
		if (BoardReader.island() != Island.CRIMSON) return;
		Navigator.go(new Navigator.Target(label, point, CrimsonReputation.current().shown().color, 4, false));
		minecraft.gui.setScreen(null);
	}

	@Override public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float partial) {
		var state = CrimsonReputation.current();
		var faction = state.shown();
		int x = left(), y = top(), w = panelWidth();
		Theme.colorCard(graphics, x, y, w, panelHeight(), Ui.R_WINDOW, faction.color, 1, 220);
		draw(graphics, "Crimson Isle Reputation", x + 10, y + 10, w - 68, Ui.LABEL);
		long reset = minutesToReset();
		draw(graphics, "Reset " + reset / 60 + "h " + reset % 60 + "m", x + 12 + 2 * ((w - 20) / 3 + 2),
				y + 27, (w - 20) / 3 - 4, Ui.SECONDARY);
		if (view == View.DOJO) drawDojo(graphics, state, x + 10, y + 44, w - 20);
		else drawRank(graphics, state.totals.get(faction), x + 10, y + 44, w - 20);
		refreshRows(state, faction);
		boolean onIsland = BoardReader.island() == Island.CRIMSON;
		destination.active = onIsland;
		var needed = view == View.TOWN_BOARD ? CrimsonReputation.fetchSupply(selectedQuest(state, faction)) : null;
		var ingredient = needed == null ? null : needed.ingredient();
		long held = ingredient == null ? 0 : dev.skyglass.planner.Stock.inInventory(ingredient.id());
		supply.visible = ingredient != null;
		supply.active = onIsland && ingredient != null && held < ingredient.amount();
		String detail = switch (view) {
			case TOWN_BOARD -> {
				if (ingredient != null) yield needed.name() + " · " + CrimsonReputation.number(held) + "/"
						+ CrimsonReputation.number(ingredient.amount()) + " in inventory";
				var quest = selectedQuest(state, faction);
				String flower = faction == CrimsonReputation.Faction.MAGE ? CrimsonAlerts.requestedFlower() : null;
				if (quest != null && quest.name().equalsIgnoreCase("Rescue") && quest.status() == CrimsonReputation.QuestStatus.ACTIVE)
					yield state.rescueBriefed.contains(faction) ? "Next: Undercover Agent" : "Next: Rescue Recruiter";
				if (quest != null && !quest.objective().isEmpty()) yield quest.objective();
				yield flower != null ? "Pablo requests " + flower + " (+25)" : faction.tip;
			}
			case BOSSES -> {
				var boss = CrimsonReputation.BOSSES.get(selected);
				var health = boss.name().equals(CrimsonAlerts.nearby()) ? CrimsonAlerts.nearbyHealth() : null;
				yield (health == null ? "" : health.text() + " HP · ") + boss.tip();
			}
			case KUUDRA -> "Reputation requirement + previous-tier completion.";
			case NPCS -> npcDetail(state, npcs(faction).get(selected));
			case DOJO -> DojoProgress.Trial.values()[selected].tip;
		};
		draw(graphics, detail, x + 9, footer() + 4, w - (supply.visible ? 148 : 80), Ui.SECONDARY);
		for (Button control : controls) {
			if (!control.visible) continue;
			int xx = control.getX(), yy = control.getY(), ww = control.getWidth(), hh = control.getHeight();
			boolean hovered = mx >= xx && mx < xx + ww && my >= yy && my < yy + hh;
			boolean active = control == factions[faction.ordinal()] || control == tabs[view.ordinal()]
					|| ((view == View.BOSSES || view == View.NPCS || view == View.DOJO || (view == View.TOWN_BOARD && selected < questCount)) && control == rows[selected]);
			Glass.card(graphics, xx, yy, ww, hh, Math.min(6, hh / 2), control.active && (hovered || control.isFocused()) ? 1f : 0f, active, faction.color);
			String label = Texts.fit(font, control.getMessage().getString(), ww - 8);
			boolean row = java.util.Arrays.asList(rows).contains(control);
			int labelX = row ? xx + 4 : xx + (ww - font.width(label)) / 2;
			draw(graphics, label, labelX, yy + (hh - 8) / 2, ww - 6, control.active ? Ui.LABEL : Ui.SECONDARY);
		}
	}

	private void drawRank(GuiGraphicsExtractor g, Integer total, int x, int y, int w) {
		if (total == null) {
			draw(g, "Enable the faction reputation widget in /widget.", x, y, w, Ui.SECONDARY);
			return;
		}
		var rank = CrimsonReputation.rank(total);
		var goal = CrimsonReputation.next(total);
		String line = CrimsonReputation.number(total) + " rep · " + rank.name();
		if (goal != null) line += " · " + CrimsonReputation.number((long) goal.required() - total) + " to " + goal.name();
		draw(g, line, x, y, w, Ui.LABEL);
		Glass.progressBar(g, x, y + 12, w, 3, CrimsonReputation.progress(total), 1f);
	}

	private void drawDojo(GuiGraphicsExtractor graphics, CrimsonReputation.State state, int x, int y, int w) {
		int score = state.dojo.values().stream().mapToInt(DojoProgress.Result::score).sum();
		var next = DojoProgress.nextBelt(score);
		String summary = state.dojo.isEmpty() ? "Open Master Tao's Challenges menu to read your scores."
				: CrimsonReputation.number(score) + " known points · " + (next == null ? "Black Belt threshold reached"
						: CrimsonReputation.number(next.points() - score) + " to " + next.name() + " Belt");
		draw(graphics, summary, x, y, w, Ui.LABEL);
		Glass.progressBar(graphics, x, y + 12, w, 3, Math.min(1f, score / 7000f), 1f);
	}

	private void refreshRows(CrimsonReputation.State state, CrimsonReputation.Faction faction) {
		boolean town = view == View.TOWN_BOARD;
		boolean synced = town && CrimsonReputation.hasBoard(state, faction);
		var quests = synced ? new ArrayList<>(state.townBoard.values()) : List.<CrimsonReputation.Quest>of();
		questCount = quests.size();
		if (synced && selected >= questCount) selected = 0;
		int manual = state.quests.getOrDefault(faction, 0);
		minus.visible = plus.visible = town && !synced;
		minus.active = manual > 0;
		plus.active = manual < CrimsonReputation.QUEST_LIMIT;
		for (int i = 0; i < rows.length; i++) {
			Button row = rows[i], check = i < checks.length ? checks[i] : null;
			if (check != null) check.visible = view == View.BOSSES;
			row.visible = switch (view) {
				case TOWN_BOARD -> i < (synced ? quests.size() : 2);
				case BOSSES -> i < CrimsonReputation.BOSSES.size();
				case KUUDRA -> i < CrimsonReputation.KUUDRA.size();
				case NPCS -> i < npcs(faction).size();
				case DOJO -> true;
			};
			row.active = row.visible && (!town || synced);
			row.setWidth(panelWidth() - (view == View.BOSSES ? 42 : town && !synced ? 58 : 16));
			if (!row.visible) continue;
			String label = switch (view) {
				case TOWN_BOARD -> {
					if (!synced) yield i == 0 ? "Manually checked · " + manual + "/5" : "Open the quest posters at Hypixel’s Town Board.";
					var quest = quests.get(i);
					yield quest.status().label + " · " + quest.name() + (quest.reward() > 0 ? " +" + quest.reward() : "")
							+ (quest.objective().isEmpty() ? "" : " · " + quest.objective());
				}
				case BOSSES -> {
					var boss = CrimsonReputation.BOSSES.get(i);
					boolean seen = boss.name().equals(CrimsonAlerts.nearby());
					long down = CrimsonAlerts.lastDefeat(boss.name());
					check.setMessage(Component.literal(state.checked.contains("boss:" + boss.name()) ? "✓" : "○"));
					yield boss.name() + " · " + boss.area() + " · +20" + (seen ? " · Nearby"
							: down > 0 ? " · Down " + Math.max(0, (System.currentTimeMillis() - down) / 1000) + "s ago" : "");
				}
				case DOJO -> {
					var trial = DojoProgress.Trial.values()[i];
					var result = state.dojo.get(trial);
					yield trial.label() + " · " + (result == null ? "—" : CrimsonReputation.number(result.score()) + " pts"
							+ (result.rank().isEmpty() ? "" : " · Rank " + result.rank()));
				}
				case NPCS -> {
					var npc = npcs(faction).get(i);
					yield npc.name() + " · +" + npc.reward() + " · " + npcDetail(state, npc);
				}
				case KUUDRA -> {
					var tier = CrimsonReputation.KUUDRA.get(i);
					int required = CrimsonReputation.RANKS.get(i).required();
					yield (state.checked.contains("kuudra:" + tier.name()) ? "✓ " : "○ ") + tier.name() + " · +" + tier.reward()
							+ " daily · " + CrimsonReputation.number(required) + " rep required";
				}
			};
			row.setMessage(Component.literal(label));
		}
	}

	private static String npcDetail(CrimsonReputation.State state, Npc npc) {
		long days = switch (npc.name()) {
			case "Pablo" -> 2;
			case "Avorius" -> 3;
			default -> 0;
		};
		long recorded = state.npcCompletedAt.getOrDefault(npc.name(), 0L);
		long remaining = Duration.ofDays(days).toMillis() - (System.currentTimeMillis() - recorded);
		if (recorded > 0 && remaining > 0) {
			long minutes = Duration.ofMillis(remaining).toMinutes();
			return "Estimated cooldown · " + minutes / 60 + "h " + minutes % 60 + "m";
		}
		String flower = npc.name().equals("Pablo") ? CrimsonAlerts.requestedFlower() : null;
		return flower == null ? npc.task() : flower;
	}

	private static long minutesToReset() {
		var now = ZonedDateTime.now(java.time.ZoneId.of("America/New_York"));
		return Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(now.getZone())).toMinutes();
	}

	private void draw(GuiGraphicsExtractor graphics, String text, int x, int y, int max, int color) {
		graphics.text(font, Texts.fit(font, text, max), x, y, color, false);
	}

	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
