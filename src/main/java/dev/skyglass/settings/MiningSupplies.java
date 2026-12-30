package dev.skyglass.settings;

final class MiningSupplies {
	private MiningSupplies() {}

	static Page add(Page page) {
		// #full
		page.group("Supplies", "After use, request the amount missing from one stack with /gfs after 750–1500 ms.",
				Catalog.feature("Auto get from sack", c -> c.autoGetFromSack, (c, v) -> c.autoGetFromSack = v).apart()
						.note("Ascension Rope, Oil Barrel and Biofuel").keywords("refill fuel ropes sacks gfs"));
		// #end
		return page;
	}
}
