package dev.skyglass.party;

/** Answers in the form SBO's service gives them. The players, notes and numbers are made up. */
final class PartySample {
	private PartySample() {
	}

	static final long NOW = 1_800_000_000_000L;

	static final String DEFS = """
			{"success":true,"data":{"version":7,"stats":[
			 {"id":"sbLevel","label":"SkyBlock Level","kind":"number"},
			 {"id":"dianaKills","label":"Diana Kills","kind":"number"},
			 {"id":"griffin","label":"Griffin Pet","kind":"rarity"},
			 {"id":"looting5Blade","label":"Looting 5 Daedalus Blade","kind":"flag"},
			 {"id":"dianaItems","label":"Items","kind":"items"},
			 {"id":"lavaCreatures","label":"Lava Sea Creatures","kind":"number"},
			 {"id":"trophy","label":"Trophy Hunter","kind":"number","valueLabels":["None","Bronze","Silver","Gold"]},
			 {"id":"magicalPower","label":"Magical Power","kind":"number"},
			 {"id":"kuudraArmor","label":"Kuudra Armor","kind":"items"},
			 {"id":"slayerTierKills","label":"Boss Kills","kind":"number"}],
			"categories":[
			 {"id":"diana","label":"Diana","minSize":2,"maxSize":6,"display":["griffin"],"viewer":[],
			  "reqs":[{"stat":"sbLevel","type":"min"},{"stat":"dianaKills","type":"min"},{"stat":"griffin","type":"rarity"},{"stat":"looting5Blade","type":"flag"},
			          {"stat":"dianaItems","type":"anyOf","choices":[{"id":"DEIFIC_SPADE","label":"Deific Spade"},{"id":"FIRE_FREEZE_STAFF","label":"Fire Freeze Staff"}]}],
			  "options":[{"id":"ironman","label":"Ironman","default":"any","values":[{"id":"any","label":"Any"},{"id":"only","label":"Only"},{"id":"none","label":"None"}]}],"roles":[],"subcategories":[]},
			 {"id":"fishing","label":"Fishing","minSize":2,"maxSize":10,"display":["magicalPower"],"viewer":[],
			  "reqs":[{"stat":"sbLevel","type":"min"}],
			  "options":[{"id":"ironman","label":"Ironman","default":"any","values":[]},{"id":"place","label":"Place","default":"any","values":[{"id":"any","label":"Any"},{"id":"isle","label":"Crimson Isle"},{"id":"ch","label":"Crystal Hollows"}]}],"roles":[],
			  "subcategories":[{"id":"water","label":"Water","reqs":[]},{"id":"lava","label":"Lava","reqs":[{"stat":"lavaCreatures","type":"min"},{"stat":"trophy","type":"min"}],"display":["trophy"]},{"id":"spooky","label":"Spooky","open":false}]},
			 {"id":"kuudra","label":"Kuudra","minSize":2,"maxSize":4,"display":[],"viewer":[],
			  "reqs":[{"stat":"magicalPower","type":"min"},{"stat":"kuudraArmor","type":"anyOf","choices":[{"id":"TERROR","label":"Terror"},{"id":"AURORA","label":"Aurora"}]}],
			  "roles":[{"id":"dps","label":"DPS","weight":1},{"id":"stunner","label":"Stunner","weight":1},{"id":"support","label":"Support","weight":1}],
			  "subcategories":[{"id":"basic","label":"Basic"},{"id":"infernal","label":"Infernal"}]},
			 {"id":"slayer","label":"Slayer","minSize":2,"maxSize":4,"display":[],"viewer":[],"reqs":[{"stat":"slayerTierKills","type":"min"}],
			  "options":[{"id":"tier","label":"Tier","default":"4","values":[{"id":"4","label":"Tier 4"},{"id":"5","label":"Tier 5"}]}],"roles":[],
			  "subcategories":[{"id":"voidgloom","label":"Voidgloom"},{"id":"revenant","label":"Revenant"}]},
			 {"id":"safari","label":"Safari","minSize":2,"maxSize":4,"reqs":[],"roles":[{"id":"cavern","label":"Cavern"},{"id":"icy","label":"Icy"}],"subcategories":[]}]}}
			""";

	private static String member(String uuid, String name, String role, String stats) {
		return "{\"uuid\":\"" + uuid + "\",\"name\":\"" + name + "\",\"role\":\"" + role + "\",\"updatedAt\":1,\"stats\":{" + stats + "}}";
	}

	private static String party(String id, String type, String sub, int size, long minutes, String note, String reqs, String options, String wanted, String... members) {
		return "{\"id\":\"" + id + "\",\"partyType\":\"" + type + "\",\"subType\":\"" + sub + "\",\"partySize\":" + size + ",\"memberCount\":" + members.length + ",\"note\":\"" + note + "\",\"createdAt\":" + (NOW - minutes * 60_000)
				+ ",\"reqs\":{" + reqs + "},\"options\":{" + options + "},\"roles\":{\"wanted\":[" + wanted + "]},\"members\":[" + String.join(",", members) + "]}";
	}

	static final String PARTIES = "{\"success\":true,\"data\":{\"parties\":[" + String.join(",",
			party("a1", "diana", "", 6, 4, "chill burrows, voice optional", "\"sbLevel\":300,\"dianaKills\":30000,\"griffin\":\"LEGENDARY\",\"looting5Blade\":true", "\"ironman\":\"any\"", "",
					member("a2", "Second_Player", "", "\"sbLevel\":351,\"dianaKills\":41250,\"griffin\":\"LEGENDARY\""), member("a1", "Example_Lead", "", "\"sbLevel\":402,\"dianaKills\":61200,\"griffin\":\"LEGENDARY\"")),
			party("b1", "diana", "", 4, 11, "", "\"sbLevel\":150,\"dianaItems\":{\"match\":\"all\",\"picks\":[{\"id\":\"DEIFIC_SPADE\"},{\"id\":\"FIRE_FREEZE_STAFF\"}]}", "\"ironman\":\"only\"", "",
					member("b1", "IronSample", "", "\"sbLevel\":233,\"dianaKills\":9400,\"griffin\":\"EPIC\"")),
			party("c1", "fishing", "lava", 8, 2, "lava until 2am \\u00a7cred \\n next line", "\"sbLevel\":200,\"lavaCreatures\":5000,\"trophy\":2", "\"place\":\"isle\"", "",
					member("c1", "Fisher_One", "", "\"sbLevel\":310,\"lavaCreatures\":12400,\"trophy\":3,\"magicalPower\":980"), member("c2", "Fisher_Two", "", "\"sbLevel\":222"), member("c3", "Fisher_Three", "", "")),
			party("d1", "kuudra", "infernal", 4, 7, "t5 runs, know your role", "\"magicalPower\":1500,\"kuudraArmor\":[{\"id\":\"TERROR\",\"minTier\":\"FIERY\"},{\"id\":\"AURORA\",\"minTier\":\"INFERNAL\"}]", "", "\"stunner\",\"dps\",\"dps\",\"support\"",
					member("d1", "KuudraSample", "dps", "\"magicalPower\":1820"), member("d2", "Another_One", "support", "\"magicalPower\":1540")),
			party("e1", "slayer", "voidgloom", 3, 65, "", "\"slayerTierKills\":100", "\"tier\":\"4\"", "", member("e1", "SlayerSample", "", "\"slayerTierKills\":870")),
			party("f1", "safari", "", 4, 30, "need icy", "", "", "\"icy\"", member("f1", "SafariSample", "cavern", "")),
			// nobody can join these: full, all roles taken, a leader whose name is none, no members at all
			party("g1", "diana", "", 2, 1, "full", "", "", "", member("g1", "Full_Party", "", ""), member("g2", "Full_Guest", "", "")),
			party("h1", "kuudra", "basic", 4, 1, "", "", "", "\"dps\"", member("h1", "Taken_Role", "dps", "")),
			party("i1", "diana", "", 4, 1, "", "", "", "", member("i1", "not a name", "", "")),
			party("j1", "diana", "", 4, 1, "", "", "", "")) + ",{\"broken\":true},7]}}";

	static final String ME = """
			{"success":true,"data":{"uuid":"0","name":"Example_Me","profileName":"Apple","stats":{
			 "diana":{"":{"sbLevel":320,"dianaKills":30001,"griffin":"MYTHIC","looting5Blade":true,"ironman":false,"dianaItems":[{"id":"DEIFIC_SPADE"}]}},
			 "fishing":{"lava":{"sbLevel":320,"lavaCreatures":800,"trophy":2,"ironman":false}},
			 "kuudra":{"infernal":{"magicalPower":1622,"kuudraArmor":[{"id":"TERROR","tier":"INFERNAL"}]}},
			 "slayer":{"voidgloom":{"ironman":false}},"safari":{"":{}}},
			"byOption":{"slayer":{"voidgloom":{"tier":{"4":{"slayerTierKills":160},"5":{"slayerTierKills":3}}}}},"apisOff":[]}}
			""";
}
