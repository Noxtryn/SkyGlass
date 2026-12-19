package dev.skyglass.rift;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import dev.skyglass.world.NameCache;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.chat.Component;

public final class RiftRun {
	private RiftRun() {}
	private static final int[] caught = new int[3];
	private static final Set<String> terminals = new HashSet<>();
	private static final List<String> crux = new ArrayList<>();
	private static RiftSignals signals = new RiftSignals();
	private static boolean mountain;
	public static String bacte() { return signals.stage(System.currentTimeMillis()); }
	public static String puff() { return mountain ? signals.mountain(System.currentTimeMillis()) : ""; }
	private static void changedPhase(int n, long now) {
		if (GlassConfig.get().riftBactePhase && signals.phase(n,now))
			Titles.showInstant("BACTE  " + n + "/5", n == 5 ? "Watch the slime floor" : "Find the tentacles", 0x7CFFC1);
	}

	private static final RiftFight fight = new RiftFight();
	public static String phase() { return fight.phase(System.currentTimeMillis()); }
	private static boolean danceRoom;
	private static int step;
	private static long beatAt, worth;
	private static String suit = "";
	public static String suit() { return suit; }
	private static final net.minecraft.world.entity.EquipmentSlot[] ARMOR = {
		net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
		net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET
	};
	public static long worth() { return worth; }
	public static String nextMove() { return danceRoom ? RiftLogic.dance(step + 1) : ""; }
	public static void sound(String path, net.minecraft.client.resources.sounds.SoundInstance sound) {
		if (mountain && path.equals("entity.chicken.egg") && GlassConfig.get().riftPuff && here()
				&& signals.puff(System.currentTimeMillis())) Titles.showInstant("PUFF", "Attack now", 0x8DE4FF);
		if (!danceRoom || !GlassConfig.get().riftDance) return;
		int beat = RiftLogic.beat(path, sound.getPitch(), sound.getVolume());
		long now = System.currentTimeMillis();
		if (beat < 0) { step = 0; beatAt = 0; }
		if (beat > 0 && now - beatAt > 150) { step = Math.min(49, step + 1); beatAt = now; }
	}
	private static long nextCheck, cueUntil, lastAlarm;
	private static RiftLogic.Warning active;
	private static String cue = "", soul = "";
	public static String cue() { return cue; }
	public static String soul() { return soul; }
	public static String progress() { return String.join(" · ", crux); }
	public static String vermin() {
		return caught[0] + " silverfish · " + caught[1] + " spiders · " + caught[2] + " flies";
	}
	public static int captures() { return caught[0] + caught[1] + caught[2]; }
	public static List<String> report() {
		if (!here()) return List.of("Enter the Rift for a visit report. Settings → Events → Rift Helper.");
		var v = dev.skyglass.events.RiftTime.visit();
		List<String> rows = new ArrayList<>();
		if (!puff().isEmpty()) rows.add("Mountain · " + puff());
		if (!bacte().isEmpty()) rows.add("Bacte · " + bacte());
		rows.addFirst("Rift · current visit");
		String gallery = RiftGallery.summary();
		if (!gallery.isEmpty()) rows.add("Timecharms · " + gallery);
		if (v.left >= 0) rows.add("Time left " + RiftLogic.clock(v.left) + " · observed peak " + RiftLogic.clock(v.peak));
		rows.add("Motes +" + v.earned + " / -" + v.spent + " · net " + (v.earned - v.spent));
		rows.add("Kloon " + terminals.size() + "/8 · " + String.join(", ", new TreeSet<>(terminals)));
		rows.add("Vermin · " + vermin());
		if (!crux.isEmpty()) rows.add(progress());
		if (!suit.isEmpty()) rows.add("Living Metal · " + suit);
		if (!soul.isEmpty()) rows.add("Enigma · " + soul);
		return rows;
	}
	public static int hacks() { return terminals.size(); }
	public static boolean hacked(String color) { return terminals.contains(color); }
	public static boolean here() { return !BoardReader.isDemo() && BoardReader.island() == Island.RIFT; }

	public static void reset() {
		Arrays.fill(caught, 0);
		terminals.clear();
		crux.clear();
		signals = new RiftSignals();
		mountain = false;
		fight.reset();
		active = null;
		step = 0;
		danceRoom = false;
		worth = beatAt = 0;
		nextCheck = cueUntil = lastAlarm = 0;
		suit = soul = cue = "";
		RiftMarks.clear();
		RiftQuests.reset();
	}

	public static void chat(String text) {
		if (!here()) return;
		String line = Rx.noCodes(text).strip();
		if (line.equals("BUFF! A vending machine splashed you with Gravity I!")) signals.gravity(System.currentTimeMillis());
		changedPhase(RiftSignals.growth(line),System.currentTimeMillis());
		int k = RiftLogic.vermin(line);
		if (k >= 0) caught[k]++;
		String color = RiftLogic.terminal(line);
		if (!color.isEmpty() && RiftMarks.validColor(color)) terminals.add(color);
	}

	public static void title(Component title) {
		if (title == null || !here() || !GlassConfig.get().riftDance) return;
		String s = Rx.noCodes(title.getString()).strip().toUpperCase(Locale.ROOT);
		if (s.isEmpty() || s.length() > 70 || !s.matches(".*(SNEAK|JUMP|PUNCH|STAND STILL|DANCE).*")) return;
		BoardState st = BoardReader.state();
		if (st == null || !st.location.toLowerCase(Locale.ROOT).contains("mirror")) return;
		cue = s;
		cueUntil = System.currentTimeMillis() + 1800;
	}

	public static void tick(Minecraft mc, BoardState st, long now) {
		var cfg = GlassConfig.get();
		mountain = st.location.toLowerCase(Locale.ROOT).contains("mountaintop");
		RiftStorage.capture(mc);
		RiftQuests.tick(mc, now);
		var pos = mc.player.position();
		danceRoom = cfg.riftDance && pos.x >= -267 && pos.x <= -260 && pos.y >= 32 && pos.y <= 40 && pos.z >= -110 && pos.z <= -102;
		if (!danceRoom) { step = 0; beatAt = 0; }
		if (now > cueUntil || !cfg.riftDance) cue = "";
		if (danceRoom) cue = step >= 49 ? "Done" : (step + 1) + "/49 " + RiftLogic.dance(step);
		if (now >= nextCheck) {
			nextCheck = now + 1500;
			soul = cfg.riftSoulProgress ? dev.skyglass.nav.EnigmaSouls.summary(mc.player.position()) : "";
			crux.clear();
			worth = 0;
			suit = "";
			if (cfg.riftSuit) {
				int sum = 0, count = 0;
				for (var slot : ARMOR) {
					var data = dev.skyglass.data.SbKey.data(mc.player.getItemBySlot(slot));
					int value = data == null ? -1 : data.getIntOr("lm_evo", -1);
					if (value >= 0) { sum += Math.min(value, 100); count++; }
				}
				if (count > 0) suit = Math.round((float)sum / count) + "% · " + count + "/4";
			}
			if (cfg.riftCrux || cfg.riftWorth) {
				for (int i = 0; i < 36; i++) {
					var stack = mc.player.getInventory().getItem(i);
					if (stack.isEmpty()) continue;
					if (cfg.riftWorth) {
						Double price = dev.skyglass.data.Prices.motes(dev.skyglass.data.SbKey.idOf(stack));
						if (price != null && Double.isFinite(price) && price > 0) worth += Math.round(price * stack.getCount());
					}
					if (!cfg.riftCrux || !ItemUtil.name(stack).contains("Crux")) continue;
					for (String line : ItemUtil.lore(stack)) {
						String value = RiftLogic.crux(Rx.noCodes(line));
						if (!value.isEmpty() && !crux.contains(value)) crux.add(value);
					}
				}
			}
		}
		boolean slayer = st.slayerBoss.contains("Vampire") || st.slayerBoss.contains("Bloodfiend");
		boolean vampire = cfg.riftVampire && slayer;
		boolean clock = cfg.riftFightClock && slayer;
		boolean boss = false, mania = false;
		RiftLogic.Warning best = null;
		boolean arena = cfg.riftBactePhase && st.location.toLowerCase(Locale.ROOT).contains("colosseum");
		if (vampire || clock || cfg.riftShy || arena) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (!e.hasCustomName() || !e.isAlive()) continue;
				double distance = e.distanceToSqr(mc.player);
				if (arena && distance < 96 * 96) changedPhase(RiftSignals.boss(NameCache.plain(e)), now);
				if (distance > 18 * 18) continue;
				String tag = NameCache.plain(e).strip();
				if (clock) {
					boss |= tag.contains("Bloodfiend");
					mania |= tag.contains("MANIA");
				}
				var w = RiftLogic.warning(tag, vampire, cfg.riftShy && e.distanceToSqr(mc.player) < 64);
				if (w != null && (best == null || w.ordinal() < best.ordinal())) best = w;
			}
		}
		fight.sample(boss || mania, mania, now);
		if (best == null && cfg.riftHeal && (vampire || st.location.contains("Stillgore"))
				&& mc.player.isAlive() && mc.player.getHealth() <= mc.player.getMaxHealth() * .4f) best = RiftLogic.Warning.HEAL;
		if (best != null && best != active && (now - lastAlarm >= 800 || best == RiftLogic.Warning.STAKE || best == RiftLogic.Warning.CLAWS)) {
			Titles.showInstant(best.title, best.hint, best.color);
			lastAlarm = now;
		}
		active = best;
	}

	public static RiftLogic.Warning warning() { return active; }
}
