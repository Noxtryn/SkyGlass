package dev.skyglass.debug;

import dev.skyglass.SkyGlass;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** While a recording runs: what SkyGlass writes to the game's log at warn or error also goes into the recording (tag {@code log}). */
final class LogTap {
	private LogTap() {
	}

	private static AbstractAppender tap;

	static void attach() {
		try {
			if (!(LogManager.getLogger(SkyGlass.MOD_ID) instanceof org.apache.logging.log4j.core.Logger lg)) return;
			if (tap == null) {
				tap = new AbstractAppender("SkyGlassDebugLog", null, null, true, Property.EMPTY_ARRAY) {
					@Override
					public void append(LogEvent ev) {
						if (!DebugLog.on || !ev.getLevel().isMoreSpecificThan(Level.WARN)) return;
						String msg = ev.getLevel() + " " + ev.getMessage().getFormattedMessage();
						Throwable t = ev.getThrown();
						if (t != null) DebugLog.error("log: " + msg, t);
						else DebugLog.log("log", msg);
					}
				};
				tap.start();
			}
			lg.addAppender(tap);
		} catch (Throwable t) {
			DebugLog.log("info", "the game's log could not be tapped: " + t);
		}
	}

	static void detach() {
		try {
			if (tap != null && LogManager.getLogger(SkyGlass.MOD_ID) instanceof org.apache.logging.log4j.core.Logger lg) lg.removeAppender(tap);
		} catch (Throwable ignored) {
			// the tap checks DebugLog.on itself
		}
	}
}
