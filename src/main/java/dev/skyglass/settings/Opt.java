package dev.skyglass.settings;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.screens.Screen;

/**
 * One setting of the catalog: what kind of control it is, its title, and how it reads and writes {@link GlassConfig}. The config is
 * always asked for at the moment of use ({@code GlassConfig.get()}), because "Reset all settings" puts a new one in its place.
 */
public final class Opt {
	public enum Kind {
		SWITCH, SEGMENTED, MENU, SLIDER, STEPPER, SWATCHES, KEY, BUTTON, LINK, SCREEN, INFO, PREVIEW, FOLD
	}

	public final Kind kind;
	public final String title;
	String note = "";
	String keywords = "";
	Predicate<GlassConfig> when;
	/** A feature, not only an option of one: its page's main switch turns it on and off, fresh settings start it as {@link #essential}. */
	boolean feature;
	/** On in fresh settings: what SkyBlock players need. */
	boolean essential;
	/** Comes on with its page's main switch the first time, next to the essential ones. */
	boolean recommended;
	/** It speaks up - a title, a sound, a show: the package Quiet leaves it off (settings/Packs). */
	boolean loud;
	/** It acts for you or tells others something: no package touches it. */
	boolean apart;
	/** A soft cheat (ESP and the like, 2.0): not shown and not found by the search while they are locked (world/Soft). */
	boolean soft;
	/** It lets the game write to others by itself: only the player switches it (SkyGlass AI never does). */
	boolean playersOwn;
	/** A switch that stands for other switches (a page's main switch, Debug's parts): its state follows theirs. */
	boolean aggregate;

	Predicate<GlassConfig> isOn;
	BiConsumer<GlassConfig, Boolean> setOn;
	String[] options;
	int[] colors;
	ToIntFunction<GlassConfig> index;
	ObjIntConsumer<GlassConfig> setIndex;
	double min, max, step;
	ToDoubleFunction<GlassConfig> number;
	ObjDoubleConsumer<GlassConfig> setNumber;
	DoubleFunction<String> format;
	String command;
	Runnable action;
	boolean destructive;
	String confirm, confirmText, confirmButton;
	Page page;
	Function<Screen, Screen> screen;
	Supplier<String> value;

	// filled in by the catalog
	Page owner;
	Group group;
	String searchText = "";

	/** Something changed since the last save (the settings screen saves a moment later, not on every slider step). */
	static boolean dirty;

	Opt(Kind kind, String title) {
		this.kind = kind;
		this.title = title;
	}

	// ------------------------------------------------------------------------------------------------ building

	/** A second, grey line under the title. */
	public Opt note(String n) {
		note = n;
		return this;
	}

	/** More words the search finds it by. */
	public Opt keywords(String k) {
		keywords = k;
		return this;
	}

	/** Only shown while this holds (the main switch it belongs to is on). */
	public Opt when(Predicate<GlassConfig> w) {
		when = w;
		return this;
	}

	/** A feature that is on in fresh settings (what SkyBlock players need). */
	public Opt essential() {
		feature = true;
		essential = true;
		return this;
	}

	/** A feature that comes on when its page's main switch is turned on for the first time. */
	public Opt recommended() {
		feature = true;
		recommended = true;
		return this;
	}

	/** Marks a feature no package switches: it acts for you or tells others something. */
	public Opt apart() {
		apart = true;
		return this;
	}

	/** Marks a feature that speaks up (a title, a sound, a show): not in the package Quiet. */
	public Opt loud() {
		loud = true;
		return this;
	}

	/** A button that asks first: a dialog with this title and text, and {@code button} on its red button. */
	public Opt confirm(String sheetTitle, String text, String button) {
		confirm = sheetTitle;
		confirmText = text;
		confirmButton = button;
		return this;
	}

	// ------------------------------------------------------------------------------------------------ reading

	public String note() {
		return note;
	}

	public Page page() {
		return page;
	}

	public Page owner() {
		return owner;
	}

	public Group group() {
		return group;
	}

	/** (1.57.17) Choices that are only worked out when first asked for (a list from the item data, not there while the mod starts). */
	java.util.function.Supplier<String[]> lazyOptions;
	/** 6.12.2026: choices that change while you play (your loadouts): asked for each time instead of once. */
	boolean liveOptions;

	public String[] options() {
		if (lazyOptions != null && (options == null || liveOptions)) options = lazyOptions.get();
		return options;
	}

	public int[] colors() {
		return colors;
	}

	public boolean destructive() {
		return destructive;
	}

	public String confirm() {
		return confirm;
	}

	public String confirmText() {
		return confirmText;
	}

	public String confirmButton() {
		return confirmButton;
	}

	/** Marks a soft cheat; a link takes the whole page behind it along. */
	public Opt soft() {
		soft = true;
		if (page != null) for (Group g : page.groups) for (Opt o : g.opts()) if (!o.soft) o.soft();
		return this;
	}

	/** Marks a setting that makes the game write to other players by itself. */
	public Opt playersOwn() {
		playersOwn = true;
		return this;
	}

	/** A soft cheat while they are locked: as if it were not there. */
	public boolean locked() {
		return soft && !dev.skyglass.world.Soft.on();
	}

	public boolean visible() {
		if (locked()) return false;
		if (owner != null && owner.master != null && owner.master != this && !owner.master.on()) return false; // its whole page is switched off
		return when == null || when.test(GlassConfig.get());
	}

	/** Whether the settings around it want it shown, no matter what its page hides (settings/Front). */
	boolean wanted() {
		return when == null || when.test(GlassConfig.get());
	}

	public boolean on() {
		return isOn.test(GlassConfig.get());
	}

	public int index() {
		return index.applyAsInt(GlassConfig.get());
	}

	public double number() {
		return number.applyAsDouble(GlassConfig.get());
	}

	/** Where the number stands between its smallest and largest value. */
	public float frac() {
		return max <= min ? 0f : (float) ((number() - min) / (max - min));
	}

	/** The value as shown beside the control ("85%", "Balanced", "R", "3 mobs"). */
	public String valueText() {
		return switch (kind) {
			case SLIDER, STEPPER -> format.apply(number());
			case SEGMENTED, MENU -> {
				int i = index();
				yield i >= 0 && i < options().length ? options()[i] : "";
			}
			case KEY -> keyName();
			case LINK -> value != null ? value.get() : featuresOn(page);
			case SCREEN, INFO, FOLD -> value == null ? "" : value.get();
			default -> "";
		};
	}

	/** 5.2: beside a link to a sub page with features, how many of them are on ("3 of 12 on"); "" when it has none. */
	static String featuresOn(Page p) {
		if (p == null) return "";
		int on = 0, all = 0;
		for (Opt f : p.features()) {
			if (f.locked()) continue;
			all++;
			if (f.on()) on++;
		}
		return all == 0 ? "" : on + " of " + all + " on";
	}

	private String keyName() {
		Integer k = GlassConfig.get().keybinds.get(command);
		if (k == null || k < 0) return "None";
		return dev.skyglass.util.Mc.keyName(k);
	}

	// ------------------------------------------------------------------------------------------------ changing

	public void toggle() {
		setOn.accept(GlassConfig.get(), !on());
		changed();
	}

	public void pick(int i) {
		int n = kind == Kind.SWATCHES ? colors.length : options().length;
		setIndex.accept(GlassConfig.get(), Math.max(0, Math.min(n - 1, i)));
		changed();
	}

	/** Sets the number, snapped to its steps and kept in its range. */
	public void set(double v) {
		double snapped = min + Math.round((v - min) / step) * step;
		snapped = Math.max(min, Math.min(max, snapped));
		snapped = Math.round(snapped * 10000) / 10000.0; // no 0.30000000004
		if (snapped == number()) return;
		setNumber.accept(GlassConfig.get(), snapped);
		changed();
	}

	public void stepBy(int dir) {
		set(number() + dir * step);
	}

	public void setFrac(float f) {
		set(min + Math.max(0, Math.min(1, f)) * (max - min));
	}

	/** A key that may be a mouse button too: the farming keys (6.12.2026). */
	boolean mouseKey() {
		return kind == Kind.KEY && command != null && command.startsWith(dev.skyglass.garden.FarmKeys.PREFIX);
	}

	public void bindKey(int key) {
		if (key < 0) GlassConfig.get().keybinds.remove(command);
		else GlassConfig.get().keybinds.put(command, key);
		changed();
	}

	public void run() {
		if (action != null) action.run();
	}

	public Screen open(Screen parent) {
		return screen.apply(parent);
	}

	void changed() {
		dirty = true;
	}

	/** Whether {@code q} (lower case) finds this setting. */
	boolean matches(String q) {
		if (searchText.isEmpty()) searchText = (title + " " + ShortNames.of(this) + " " + Front.alias(this) + " " + ShortNames.note(this) + " " + note + " " + keywords + " " + (group == null ? "" : group.header()) + " " + (owner == null ? "" : owner.title)).toLowerCase(Locale.ROOT);
		if (searchText.contains(q)) return true;
		dev.skyglass.gui.Fuzzy.Result r = dev.skyglass.gui.Fuzzy.match(title, q); // initials ("hda" = Hide damage …), not loose letters
		return r != null && r.score() >= 650;
	}
}
