package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

class DianaProfileTest {
	@Test
	void publicProfilesKeepTheirOwnDataAndSortSelectedFirst() throws IOException {
		JsonObject response = JsonParser.parseString("""
				{"name":"Alex","skyblock":{"status":"ok","profiles":[
				  {"name":"Apple","mode":"ironman","mythos":{"combat":11}},
				  {"name":"Pear","selected":true,"mythos":{"combat":25},"equipment":"invalid"}
				]}}
				""").getAsJsonObject();
		var selected = response.getAsJsonObject("skyblock").getAsJsonArray("profiles").get(1).getAsJsonObject();
		selected.addProperty("armor", armor());

		DianaProfile result = DianaProfile.read(response);
		assertEquals("Alex", result.name());
		assertNull(result.tracker());
		assertEquals(List.of("Pear", "Apple"), result.profiles().stream().map(DianaProfile.SkyBlock::name).toList());
		assertEquals(List.of("Crown of Avarice", "Mythos Boots"), result.profiles().getFirst().armor());
		assertEquals(List.of(), result.profiles().getFirst().equipment());
		assertEquals(25, DianaProfile.number(result.profiles().getFirst().mythos(), "combat"));
		assertEquals(11, DianaProfile.number(result.profiles().getLast().mythos(), "combat"));
		assertEquals(-1, DianaProfile.number(result.profiles().getLast().mythos(), "treasure"));
	}

	private static String armor() throws IOException {
		ListTag items = new ListTag();
		items.add(item("§6Mythos Boots"));
		items.add(new CompoundTag());
		items.add(item("§6Crown of Avarice"));
		CompoundTag root = new CompoundTag();
		root.put("i", items);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		NbtIo.writeCompressed(root, output);
		return Base64.getEncoder().encodeToString(output.toByteArray());
	}

	private static CompoundTag item(String name) {
		CompoundTag display = new CompoundTag(), data = new CompoundTag(), item = new CompoundTag();
		display.putString("Name", name);
		data.put("display", display);
		item.put("tag", data);
		return item;
	}
}
