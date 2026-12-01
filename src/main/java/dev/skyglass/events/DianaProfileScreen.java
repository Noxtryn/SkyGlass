package dev.skyglass.events;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.roles.Badges;
import dev.skyglass.roles.Role;
import dev.skyglass.roles.RolesCloud;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A SkyGlass user's Diana profile (3.4, docs/PARTY-ROLES-PLAN.md P3 - asked for: "/sg diana profile Name ... sein komplettes
 * Dashboard"): role and time with the mod, the numbers of their Diana card (profit, burrows and mobs per hour, play time, each rare
 * mob), every big drop with how many came from how many of its mob and the chance that makes, the loot, the bestiary's Diana
 * creatures and what they wear. All of it is what their own SkyGlass sent to the service - who has that switched off has no profile.
 * <p>
 * The rows are worked out once when the answer arrives; a frame only draws them.
 */
public final class DianaProfileScreen extends Screen {
	private record Row(String label, String value, int color) {
	}

	private final Screen parent;
	private final String name;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private CompletableFuture<RolesCloud.Answer> pending;
	private String error = "";
	private RolesCloud.Entry who;
	private String sub = "";
	private final List<Row> card = new ArrayList<>(), drops = new ArrayList<>(), extra = new ArrayList<>(), mine = new ArrayList<>();
	private float scroll, scrollTarget;

	public DianaProfileScreen(Screen parent, String name) {
		super(Component.literal("SkyGlass Diana profile"));
		this.parent = parent;
		this.name = name;
		pending = RolesCloud.profile(name);
	}

	private static long num(JsonObject o, String k) {
		return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsLong() : 0;
	}

	private static JsonObject obj(JsonObject o, String k) {
		return o != null && o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : new JsonObject();
	}

	private static String n(long v) {
		return String.format(Locale.ROOT, "%,d", v);
	}

	private static String clock(long ms) {
		long m = ms / 60_000;
		return m >= 60 ? m / 60 + " h " + m % 60 + " min" : m + " min";
	}

	private void fill(JsonObject json) {
		JsonObject u = json.getAsJsonObject("user");
		long now = System.currentTimeMillis();
		who = RolesCloud.ofName(u.get("n").getAsString());
		Role role = Role.of(u.get("r").getAsString());
		if (who == null) who = new RolesCloud.Entry(null, u.get("n").getAsString(), role == null ? Role.NEW : role, new dev.skyglass.roles.NameStyle());
		sub = who.role().title + "  ·  " + (now - num(u, "first")) / 86_400_000L + " days with SkyGlass  ·  " + clock(num(u, "play")) + " played  ·  "
				+ (u.has("ach") ? u.getAsJsonArray("ach").size() : 0) + " achievements";
		JsonObject d = u.has("diana") && u.get("diana").isJsonObject() ? u.getAsJsonObject("diana") : null;
		card.clear();
		drops.clear();
		extra.clear();
		if (d == null) {
			card.add(new Row("No Diana numbers shared.", "", Ui.SECONDARY));
			return;
		}
		main(d, card);
		// your own numbers beside theirs (not on your own profile)
		mine.clear();
		if (minecraft == null || !who.name().equalsIgnoreCase(net.minecraft.client.Minecraft.getInstance().getUser().getName())) main(Diana.cloudNumbers(), mine);
		JsonObject rare = obj(d, "rare"), loot = obj(d, "loot"), sinceDrop = obj(d, "sinceDrop"), kinds = obj(d, "mobKinds");
		// every big drop: how many, from how many of its mob, the chance that makes (and the game's, before Magic Find)
		for (String[] b : DianaFacts.BIG_DROPS) {
			long got = num(loot, b[0]), from = b[1].equals("Minos Inquisitor") || b[1].equals("Sphinx") || b[1].equals("King Minos") || b[1].equals("Manticore") ? num(rare, b[1]) : num(kinds, b[1]);
			String v = n(got) + " from " + n(from) + " " + b[1] + (from == 1 ? "" : "s");
			if (got > 0 && from > 0) v += "  ·  " + String.format(Locale.ROOT, "%.2f", 100.0 * got / from) + "%";
			v += "  (" + b[3] + "% base)  ·  " + n(num(sinceDrop, b[0])) + " since";
			drops.add(new Row(b[2], v, got > 0 ? 0xFFFFD25A : Ui.SECONDARY));
		}
		for (Map.Entry<String, JsonElement> e : loot.entrySet()) {
			boolean big = false;
			for (String[] b : DianaFacts.BIG_DROPS) big |= b[0].equals(e.getKey());
			if (big || !e.getValue().isJsonPrimitive() || e.getValue().getAsLong() <= 0) continue;
			String label = e.getKey().equals(DianaRewards.LOOTING) ? "Looting VII" : dev.skyglass.planner.ForgeData.name(e.getKey());
			extra.add(new Row(label, n(e.getValue().getAsLong()), Ui.LABEL));
		}
		if (json.has("bestiary") && json.get("bestiary").isJsonObject()) {
			extra.add(new Row("BESTIARY", "", Ui.SECONDARY));
			for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("bestiary").entrySet()) {
				String label = e.getKey().replace('_', ' ');
				extra.add(new Row(Character.toUpperCase(label.charAt(0)) + label.substring(1), n(e.getValue().getAsLong()) + " kills", Ui.LABEL));
			}
		}
		if (u.has("gear") && u.get("gear").isJsonArray() && !u.getAsJsonArray("gear").isEmpty()) {
			extra.add(new Row("WEARS AND HOLDS", "", Ui.SECONDARY));
			for (JsonElement g : u.getAsJsonArray("gear")) extra.add(new Row(g.getAsString(), "", Ui.LABEL));
		}
	}

	/** The rows of a Diana card from its numbers: profit, burrows, mobs (each with per hour), play time, coins, the rare mobs. */
	private static void main(JsonObject d, List<Row> out) {
		long burrows = num(d, "burrows"), mobs = num(d, "mobs"), play = num(d, "playMs");
		double hours = play / 3_600_000.0;
		boolean perHour = play >= 60_000;
		out.add(new Row("Profit", Prices.fmt(num(d, "profit")) + (perHour ? "  ·  " + Prices.fmt(num(d, "profit") / hours) + "/h" : ""), 0xFFFFC94A));
		out.add(new Row("Burrows", n(burrows) + (perHour ? "  ·  " + n(Math.round(burrows / hours)) + "/h" : ""), 0xFF6BE68A));
		out.add(new Row("Mobs", n(mobs) + (perHour ? "  ·  " + n(Math.round(mobs / hours)) + "/h" : ""), 0xFFFF8A80));
		out.add(new Row("Play time", clock(play), Ui.LABEL));
		out.add(new Row("Coins dug out", Prices.fmt(num(d, "coins")), 0xFFFFC93A));
		if (num(d, "bestMf") > 0) out.add(new Row("Best Magic Find on a drop", num(d, "bestMf") + "%", Ui.LABEL));
		JsonObject rare = obj(d, "rare"), since = obj(d, "since");
		for (String r : Diana.RARE) {
			long c = num(rare, r);
			out.add(new Row(r, n(c) + (mobs > 0 && c > 0 ? "  ·  1 in " + n(Math.round(mobs / (double) c)) : "") + "  ·  " + n(num(since, r)) + " since", c > 0 ? 0xFFFFAA00 : Ui.SECONDARY));
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		long now = System.currentTimeMillis();
		if (pending != null && pending.isDone()) {
			RolesCloud.Answer a = pending.getNow(new RolesCloud.Answer(null, "Something went wrong."));
			pending = null;
			try {
				if (a.error() != null) error = a.error();
				else fill(a.json());
			} catch (RuntimeException e) {
				error = "The profile could not be read.";
			}
		}
		int ww = Math.min(640, width - 24), wh = Math.min(430, height - 24), wx = (width - ww) / 2, wy = (height - wh) / 2;
		int x = wx + 18, w = ww - 36, top = wy + 62, bottom = wy + wh - 12;
		int dw = font.width("Done") + 18;
		int colW = (w - 10) / 2, row = 13;
		int leftH = 14 + card.size() * row + 10, dropsH = 14 + drops.size() * row + 10, extraH = extra.isEmpty() ? 0 : 14 + extra.size() * row + 10;
		int mineH = mine.isEmpty() ? 0 : 14 + mine.size() * row + 10;
		int contentH = Math.max(leftH + (extraH > 0 ? extraH + 8 : 0), dropsH + (mineH > 0 ? mineH + 8 : 0));
		float max = Math.max(0, contentH - (bottom - top));
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		int oy = top - Math.round(scroll);
		Glass.begin();
		try {
			Glass.shadow(g, wx, wy, ww, wh, Ui.R_WINDOW, 10, 0x90);
			Glass.round(g, wx, wy, ww, wh, Ui.R_WINDOW, 0xF8262628, 0xF91C1C1F);
			Glass.outline(g, wx, wy, ww, wh, Ui.R_WINDOW, 0x2EFFFFFF);
			Controls.button(g, font, texts, wx + ww - dw - 14, wy + 14, dw, Controls.CONTROL_H, "Done", Controls.Style.TINTED, motion.fade("done", mx >= wx + ww - dw - 14 && mx < wx + ww - 14 && my >= wy + 14 && my < wy + 14 + Controls.CONTROL_H, 12f), 1f);
			hits.add(wx + ww - dw - 14, wy + 14, dw, Controls.CONTROL_H, 1, 0, null);
			if (who != null) {
				int rc = who.role().colorAt(0.5f, now);
				Glass.round(g, x, wy + 14, 34, 34, 17, Ui.argb(0x40, rc));
				Glass.outline(g, x, wy + 14, 34, 34, 17, Ui.argb(0xFF, rc));
				String initial = who.name().substring(0, 1).toUpperCase(Locale.ROOT);
				texts.add(initial, x + 17 - font.width(initial), wy + 23, Ui.LABEL, 2);
				texts.add(sub, x + 44, wy + 38, Ui.SECONDARY);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		if (who != null) {
			g.pose().pushMatrix();
			g.pose().translate(x + 44, wy + 16);
			g.pose().scale(2f, 2f);
			g.text(font, Badges.styled(who, who.name(), now), 0, 0, 0xFFFFFFFF, false);
			g.pose().popMatrix();
		}
		if (pending != null || !error.isEmpty()) {
			Glass.begin();
			Glass.end(g);
			texts.add(pending != null ? "Loading " + name + ".".repeat((int) (now / 350 % 4)) : error, x, top, pending != null ? Ui.SECONDARY : Ui.argb(0xFF, Ui.ORANGE));
			texts.flush(g, font);
			return;
		}
		g.enableScissor(wx, top, wx + ww, bottom);
		Glass.begin();
		try {
			Controls.group(g, x, oy, colW, leftH, 1f);
			Controls.group(g, x + colW + 10, oy, colW, dropsH, 1f);
			if (extraH > 0) Controls.group(g, x, oy + leftH + 8, colW, extraH, 1f);
			if (mineH > 0) Controls.group(g, x + colW + 10, oy + dropsH + 8, colW, mineH, 1f);
		} finally {
			Glass.end(g);
		}
		rows("DIANA", card, x, oy, colW, row, top, bottom);
		rows("BIG DROPS", drops, x + colW + 10, oy, colW, row, top, bottom);
		if (extraH > 0) rows("LOOT", extra, x, oy + leftH + 8, colW, row, top, bottom);
		if (mineH > 0) rows("YOU, TO COMPARE", mine, x + colW + 10, oy + dropsH + 8, colW, row, top, bottom);
		texts.flush(g, font);
		g.disableScissor();
	}

	private void rows(String title, List<Row> rows, int x, int y, int w, int row, int top, int bottom) {
		texts.add(title, x + 10, y + 6, Ui.SECONDARY);
		for (int i = 0; i < rows.size(); i++) {
			int ry = y + 20 + i * row;
			if (ry < top - row || ry > bottom) continue;
			Row r = rows.get(i);
			int vw = font.width(r.value());
			texts.add(Texts.fit(font, r.label(), w - 26 - Math.min(vw, w / 2 + 40)), x + 10, ry, r.color());
			if (!r.value().isEmpty()) {
				String v = Texts.fit(font, r.value(), w - 30 - Math.min(font.width(r.label()), w / 3));
				texts.add(v, x + w - 10 - font.width(v), ry, Ui.SECONDARY);
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i >= 0 && hits.kind(i) == 1) onClose();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		scrollTarget -= (float) sy * 34f;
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
