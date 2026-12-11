package dev.skyglass.ui;

/** What a card says, for tests. */
public final class WidgetLook {
	private WidgetLook() {
	}

	/** A line's value and the note before it. */
	public static String line(Widget w, int i) {
		return w.rows.get(i).value + " " + w.rows.get(i).extra;
	}
}
