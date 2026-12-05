package dev.skyglass.settings;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Writes the whole settings tree to build/catalog-tree.txt (to plan the new order; not a check). */
class CatalogDumpTest {
	@Test
	void dump() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		StringBuilder b = new StringBuilder();
		int[] n = {0};
		for (App.Section s : Catalog.home()) {
			b.append("\n## ").append(s.title()).append('\n');
			for (App a : s.apps()) {
				b.append("\n### ").append(a.title).append("  (icon ").append(a.icon).append(")\n");
				for (Page p : a.pages) page(b, p, 0, n);
			}
		}
		b.append("\nrows: ").append(n[0]).append('\n');
		Files.writeString(Path.of("build/catalog-tree.txt"), b.toString());
	}

	private static void page(StringBuilder b, Page p, int depth, int[] n) {
		String ind = "  ".repeat(depth);
		b.append(ind).append("PAGE ").append(p.title).append(p.master != null ? "  [area: " + p.tile() + "]" : "").append(" — ").append(p.blurb).append('\n');
		for (Group g : p.groups) {
			b.append(ind).append("  [").append(g.header().isEmpty() ? "-" : g.header()).append("]").append(g.footer().isEmpty() ? "" : "  // " + g.footer()).append('\n');
			for (Opt o : g.opts()) {
				n[0]++;
				String f = (o.feature ? "F" : "") + (o.essential ? "E" : "") + (o.recommended ? "R" : "") + (o.soft ? "S" : "") + (o.aggregate ? "A" : "");
				b.append(ind).append("    ").append(String.format("%-9s", o.kind.name().toLowerCase())).append(o.title).append(f.isEmpty() ? "" : "  {" + f + "}")
						.append(o.note().isEmpty() ? "" : "  — " + o.note()).append('\n');
				if (o.kind == Opt.Kind.LINK && o.page != null) page(b, o.page, depth + 3, n);
			}
		}
	}
}
