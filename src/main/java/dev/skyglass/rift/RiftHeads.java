package dev.skyglass.rift;

import dev.skyglass.nav.FairySouls;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import java.util.WeakHashMap;

/** Texture identifiers from SkyHanni-REPO, see assets/skyglass/data/thunder_spark.LICENSE.txt. */
public enum RiftHeads {
	BLOOD_ICHOR,
	KILLER_SPRING,
	VERMIN_FLY,
	VERMIN_SPIDER,
	MOB_ODONATA,
	RIFT_LARVA,
	VOLT_DOING_LIGHTNING,
	VOLT_FRIENDLY,
	VOLT_HOSTILE, OTHER;

	private static final Map<Object, RiftHeads> known = new WeakHashMap<>();
	public static RiftHeads identify(ItemStack stack) {
		var profile = stack.get(DataComponents.PROFILE);
		return profile == null ? OTHER : known.computeIfAbsent(profile, p -> texture(FairySouls.texture(stack)));
	}

	static RiftHeads texture(String id) {
		return switch (id) {
			case "c0340923a6de4825a176813d133503eff186db0896e32b6704928c2a2bf68422" -> BLOOD_ICHOR;
			case "77f7a7bc8ac86f23ca7bf98afeb76960227e1832fe209a3026f6ceb8bde74f54" -> KILLER_SPRING;
			case "7eefcb90c1030cbaff62790e690158fd18639cca5fe1f72442bd9efd5aaf422a" -> VERMIN_FLY;
			case "8fdf62d4e03ca594c8cd21dd175327f1cf77c4bc057a0959603d83a68ba27008" -> VERMIN_SPIDER;
			case "9fd806defdfdf59b1f2609c8ee364666de66127a623415b5430c9358c601ef7c" -> MOB_ODONATA;
			case "4ceb0ed8fc2272b3d3d820676d52a38e7b2e8da8c687a233e0dabaa16c0e96df" -> RIFT_LARVA;
			case "e1b1bfb536b6416b26a283d2d8ad4b1771bbe5b76896e2727d5e833bc894982d" -> VOLT_DOING_LIGHTNING;
			case "7aea6251e58e3d20552a035d424561eaee083feacd1e6cb3c2a5cf945ce6d76e" -> VOLT_FRIENDLY;
			case "8f9ede970d40c5b245cbd651349ee166f695d250345f8f0e63fcb10cfb5a2b78" -> VOLT_HOSTILE;
			default -> OTHER;
		};
	}

	public int color(boolean animals, boolean vermin, boolean blood, boolean volt) {
		return switch (this) {
			case RIFT_LARVA, MOB_ODONATA -> animals ? 0x7CFFCB : -1;
			case VERMIN_FLY, VERMIN_SPIDER -> vermin ? 0xFF8A71 : -1;
			case KILLER_SPRING, BLOOD_ICHOR -> blood ? 0xFF5362 : -1;
			case VOLT_FRIENDLY -> volt ? 0x73F899 : -1;
			case VOLT_HOSTILE -> volt ? 0xFF706A : -1;
			case VOLT_DOING_LIGHTNING -> volt ? 0x60B8FF : -1;
			default -> -1;
		};
	}
}
