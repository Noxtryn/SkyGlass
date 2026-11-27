package dev.skyglass.settings;

import java.util.List;

/** A group of settings on a page: a small heading over it (may be empty) and a sentence under it that explains it (may be empty). */
public record Group(String header, String footer, List<Opt> opts) {
}
