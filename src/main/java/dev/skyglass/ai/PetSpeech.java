package dev.skyglass.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.text2speech.Narrator;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;
import org.lwjgl.system.MemoryUtil;

/**
 * The Agent Pet reads its answers aloud (AI 10.2, 30.11.2026, the owner's wish: "jetzt soll das pet vorlesen"). Only what is in its
 * bubble (at most 400 characters; the whole answer stays in /sg ai). The SkyGlass service turns it into speech ({@code POST /v1/speak},
 * a Microsoft Azure neural voice - Cloudflare has no German one) and sends back a WAV, played here through one OpenAL source at the
 * pet's own "Voice volume" (times the master volume). Off unless "Read answers aloud" is on; the talk key or leaving the world stops it.
 * Azure reads half a million characters a month for free; once those are used up the service says so, and the computer's own voice (the
 * one Minecraft's narrator uses: free, no network, plainer) reads instead (24.12.2026).
 * <p>FPS: the request runs in the background; a tick only asks the source whether it is still playing.
 */
public final class PetSpeech {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	static final int MAX_TEXT = 400;
	private static int source, buffer;
	/** Counts requests, so an answer that arrives after a newer one (or a stop) is dropped. */
	private static int ticket;
	private static volatile boolean loading;
	/** The month's free voice is used up: the computer reads until the game is started again. */
	private static boolean own;
	private static Narrator computer;
	/** About when the computer is done reading (it does not tell), 0 when it is not. */
	private static long ownUntil;

	private PetSpeech() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(PetSpeech::tick);
	}

	/** Playing right now. */
	static boolean speaking() {
		if (System.currentTimeMillis() < ownUntil) return true;
		if (source == 0) return false;
		try {
			return AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING;
		} catch (RuntimeException | LinkageError e) {
			return false;
		}
	}

	static boolean loading() {
		return loading;
	}

	/** Reads {@code text} aloud when "Read answers aloud" is on; quietly does nothing otherwise or on any error. */
	static void say(String text) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.aiSpeak || !AiCloud.allowed(cfg) || !AiCloud.available() || text == null) return;
		String t = clean(text);
		if (t.isEmpty()) return;
		stop();
		Minecraft mc = Minecraft.getInstance();
		if (own) {
			readOwn(mc, t);
			return;
		}
		int mine = ++ticket;
		loading = true;
		JsonObject o = new JsonObject();
		o.addProperty("install", AiCloud.install());
		o.addProperty("mod", SkyGlass.version());
		o.addProperty("lang", AgentPet.de() ? "de" : "en");
		o.addProperty("text", t);
		HttpRequest req = AiCloud.signed(HttpRequest.newBuilder(URI.create(AiCloud.url() + "/v1/speak")).timeout(Duration.ofSeconds(20))
				.header("Content-Type", "application/json").header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)")
				.POST(HttpRequest.BodyPublishers.ofString(o.toString()))).build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofByteArray()).handle((res, err) -> {
			Wav w = err == null && res.statusCode() == 200 ? Wav.parse(res.body()) : null;
			boolean usedUp = err == null && res.statusCode() == 429 && monthOver(res.body());
			mc.execute(() -> {
				if (mine != ticket) return; // stopped or replaced meanwhile
				loading = false;
				if (w != null) play(mc, w);
				else if (usedUp) {
					own = true;
					readOwn(mc, t);
				}
			});
			return null;
		});
	}

	/** Stops reading (the talk key, leaving the world, switching it off). */
	static void stop() {
		ticket++;
		loading = false;
		free();
		if (ownUntil != 0 && computer != null) computer.clear();
		ownUntil = 0;
	}

	/** Whether the service turned a reading away because the month's free characters are used up. Pure (tests). */
	static boolean monthOver(byte[] body) {
		try {
			return JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject().get("scope").getAsString().equals("month");
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Reads with the computer's own voice; quiet on a computer without one (Linux without flite). */
	private static void readOwn(Minecraft mc, String text) {
		try {
			if (computer == null) computer = Narrator.getNarrator();
			if (!computer.active()) return;
			computer.say(text, true, gain(mc));
			ownUntil = System.currentTimeMillis() + 500 + text.length() * 70L;
		} catch (RuntimeException | LinkageError e) {
			SkyGlass.LOGGER.warn("SkyGlass AI: the computer's voice does not work", e);
		}
	}

	private static void play(Minecraft mc, Wav w) {
		free();
		ByteBuffer data = MemoryUtil.memAlloc(w.pcm.length);
		try {
			data.put(w.pcm).flip();
			AL10.alGetError();
			buffer = AL10.alGenBuffers();
			AL10.alBufferData(buffer, w.channels == 2 ? AL10.AL_FORMAT_STEREO16 : AL10.AL_FORMAT_MONO16, data, w.rate);
			source = AL10.alGenSources();
			if (AL10.alGetError() != AL10.AL_NO_ERROR) {
				free();
				return;
			}
			AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE); // at the listener, wherever the player looks
			AL10.alSource3f(source, AL10.AL_POSITION, 0f, 0f, 0f);
			AL10.alSourcef(source, AL10.AL_GAIN, gain(mc));
			AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
			AL10.alSourcePlay(source);
		} catch (RuntimeException | LinkageError e) {
			free();
		} finally {
			MemoryUtil.memFree(data);
		}
	}

	/** The pet's own slider times the game's master volume (not "Voice/Speech": often 0, owner 30.11.2026). Read each tick while it talks. */
	private static float gain(Minecraft mc) {
		float v = Math.max(0f, Math.min(1f, GlassConfig.get().aiPetVolume));
		return v * mc.options.getSoundSourceVolume(SoundSource.MASTER);
	}

	private static void free() {
		try {
			if (source != 0) {
				AL10.alSourceStop(source);
				AL10.alDeleteSources(source);
			}
			if (buffer != 0) AL10.alDeleteBuffers(buffer);
		} catch (RuntimeException | LinkageError ignored) {
			// the sound engine was reloaded: they are gone already
		}
		source = 0;
		buffer = 0;
	}

	private static void tick(Minecraft mc) {
		if (source == 0 && !loading && ownUntil == 0) return;
		if (ownUntil != 0 && System.currentTimeMillis() >= ownUntil) ownUntil = 0;
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || !cfg.aiSpeak || !cfg.aiPet) {
			stop();
			return;
		}
		if (source != 0 && !speaking()) free();
		else if (source != 0) {
			try {
				AL10.alSourcef(source, AL10.AL_GAIN, gain(mc));
			} catch (RuntimeException | LinkageError ignored) {
				// gone
			}
		}
	}

	/** The bubble's text for the voice: without the "(all of it: /sg ai)" hint, links and list marks. Pure (tests). */
	static String clean(String s) {
		String t = s.replaceAll("\\s*\\((alles|all of it): /sg ai\\)\\s*$", "").replaceAll("https?://\\S+", " ")
				.replaceAll("[*_#`]+", "").replace('…', '.').replaceAll("\\s+", " ").strip();
		return t.length() <= MAX_TEXT ? t : t.substring(0, MAX_TEXT);
	}

	/** A PCM WAV: rate, channels, 16-bit samples. */
	record Wav(int rate, int channels, byte[] pcm) {
		/** Reads the "fmt " and "data" chunks; null unless 16-bit PCM, mono or stereo. Pure (tests). */
		static Wav parse(byte[] b) {
			if (b == null || b.length < 44 || b[0] != 'R' || b[1] != 'I' || b[2] != 'F' || b[3] != 'F' || b[8] != 'W' || b[9] != 'A') return null;
			ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
			int rate = 0, channels = 0, bits = 0, fmt = 0;
			int p = 12;
			while (p + 8 <= b.length) {
				String id = new String(b, p, 4, StandardCharsets.US_ASCII);
				int len = bb.getInt(p + 4);
				int start = p + 8;
				if (len < 0) return null;
				if (id.equals("fmt ") && start + 16 <= b.length) {
					fmt = bb.getShort(start);
					channels = bb.getShort(start + 2);
					rate = bb.getInt(start + 4);
					bits = bb.getShort(start + 14);
				} else if (id.equals("data")) {
					int n = Math.min(len, b.length - start) & ~1;
					if (fmt != 1 || bits != 16 || (channels != 1 && channels != 2) || rate <= 0 || n <= 0) return null;
					byte[] pcm = new byte[n];
					System.arraycopy(b, start, pcm, 0, n);
					return new Wav(rate, channels, pcm);
				}
				p = start + len + (len & 1);
			}
			return null;
		}
	}
}
