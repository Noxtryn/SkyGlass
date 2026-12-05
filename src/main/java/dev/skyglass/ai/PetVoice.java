package dev.skyglass.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;

/**
 * The Agent Pet's voice (AI 10.1, 30.11.2026, the owner's wish: "sprachassistent im pet"): push to talk. The microphone is open only
 * while the player holds the key "Talk to the pet" (Settings > Keys, {@code @petTalk}), at most 15 s, and only with "Voice" switched on
 * (the consent) and no menu open; meanwhile the pet shows a red recording dot. The sound (16 kHz mono, in memory, never on disk) then
 * goes to the SkyGlass service ({@code POST /v1/voice}, Whisper on Cloudflare), which sends back only the text; the pet treats that like
 * "hey <name> …" ({@link AgentPet#heard}). No listening in the background, no wake word.
 * <p>FPS: one tick reads the few KB the microphone gathered (OpenAL capture, already in Minecraft); the WAV and the request run in the
 * background.
 */
public final class PetVoice {
	/** The key in {@link GlassConfig#keybinds}. */
	public static final String KEY = "@petTalk";
	static final int RATE = 16000;
	static final long MAX_MS = 15000, MIN_MS = 400;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

	enum State {
		IDLE, RECORDING, SENDING
	}

	private static volatile State state = State.IDLE;
	private static long device, startedAt;
	private static boolean held;
	private static ByteArrayOutputStream pcm;
	private static final short[] CHUNK = new short[RATE];

	private PetVoice() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(PetVoice::tick);
	}

	static boolean recording() {
		return state == State.RECORDING;
	}

	static boolean sending() {
		return state == State.SENDING;
	}

	/** Milliseconds recorded so far (for the dot's seconds). */
	static long recordedMs() {
		return state == State.RECORDING ? System.currentTimeMillis() - startedAt : 0;
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		Map<String, Integer> binds = cfg.keybinds;
		Integer key = binds == null ? null : binds.get(KEY);
		boolean down = key != null && key >= 0 && cfg.aiPet && mc.player != null && dev.skyglass.util.Mc.keyDown(key);
		boolean free = mc.gui.screen() == null;
		if (state == State.RECORDING) {
			pull();
			boolean full = System.currentTimeMillis() - startedAt >= MAX_MS;
			if (!free) cancel(); // a menu or the chat opened: nothing goes out
			else if (!down || full) finish(mc);
		} else if (down && !held && free) {
			start(mc);
		}
		held = down;
	}

	private static void start(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		boolean de = AgentPet.de();
		if ((!cfg.aiVoice || !AiCloud.available()) && AiNotify.openUnread(mc)) return;
		if (!cfg.aiVoice) {
			AgentPet.set(AgentPet.Mood.LISTEN, 4000, de ? "Schalte erst „Voice“ ein (Einstellungen > SkyGlass AI)." : "Turn on \"Voice\" first (Settings > SkyGlass AI).");
			return;
		}
		if (!AiCloud.available()) {
			AgentPet.set(AgentPet.Mood.IDLE, 4000, de ? "Diese SkyGlass-Fassung hat keinen Online-Dienst." : "This build of SkyGlass has no online service.");
			return;
		}
		if (state == State.SENDING || AiChats.busy()) {
			AgentPet.set(AgentPet.Mood.THINK, 3000, de ? "Einen Moment, ich denke noch nach." : "One moment, I am still thinking.");
			return;
		}
		PetSpeech.stop(); // the talk key also silences the pet
		long d;
		try {
			d = ALC11.alcCaptureOpenDevice((CharSequence) null, RATE, AL10.AL_FORMAT_MONO16, RATE);
		} catch (RuntimeException | LinkageError e) {
			d = 0;
		}
		if (d == 0) {
			AgentPet.set(AgentPet.Mood.IDLE, 5000, de ? "Ich finde kein Mikrofon." : "I can't find a microphone.");
			return;
		}
		device = d;
		pcm = new ByteArrayOutputStream(RATE * 2 * 4);
		ALC11.alcCaptureStart(device);
		startedAt = System.currentTimeMillis();
		state = State.RECORDING;
		AgentPet.set(AgentPet.Mood.LISTEN, MAX_MS + 1000, null); // the red REC pill above the pet shows it
	}

	/** Moves what the microphone gathered into the buffer. */
	private static void pull() {
		if (device == 0) return;
		int n = ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES);
		while (n > 0) {
			int k = Math.min(n, CHUNK.length);
			ALC11.alcCaptureSamples(device, CHUNK, k);
			for (int i = 0; i < k; i++) {
				pcm.write(CHUNK[i] & 0xFF);
				pcm.write((CHUNK[i] >> 8) & 0xFF);
			}
			n -= k;
		}
	}

	private static void close() {
		if (device == 0) return;
		try {
			ALC11.alcCaptureStop(device);
			ALC11.alcCaptureCloseDevice(device);
		} catch (RuntimeException | LinkageError ignored) {
			// already gone
		}
		device = 0;
	}

	private static void cancel() {
		close();
		pcm = null;
		state = State.IDLE;
		AgentPet.set(AgentPet.Mood.IDLE, 0, null);
		AgentPet.hush();
	}

	private static void finish(Minecraft mc) {
		pull();
		close();
		long ms = System.currentTimeMillis() - startedAt;
		byte[] raw = pcm.toByteArray();
		pcm = null;
		boolean de = AgentPet.de();
		if (ms < MIN_MS || raw.length < RATE / 5) {
			state = State.IDLE;
			if (AiNotify.openUnread(mc)) return; // a short tap leads to the answer that waits
			AgentPet.set(AgentPet.Mood.LISTEN, 3500, de ? "Halte die Taste, während du sprichst." : "Hold the key while you talk.");
			return;
		}
		state = State.SENDING;
		AgentPet.set(AgentPet.Mood.THINK, 20000, "…");
		String q = "install=" + AiCloud.install() + "&mod=" + enc(SkyGlass.version()) + "&lang=" + (de ? "de" : "en") + "&name=" + enc(AgentPet.name());
		HttpRequest req;
		try {
			req = AiCloud.signed(HttpRequest.newBuilder(URI.create(AiCloud.url() + "/v1/voice?" + q)).timeout(Duration.ofSeconds(25))
					.header("Content-Type", "audio/wav").header("User-Agent", "SkyGlass/" + SkyGlass.version() + " (Fabric mod)")
					.POST(HttpRequest.BodyPublishers.ofByteArray(wav(raw, RATE)))).build();
		} catch (RuntimeException e) {
			state = State.IDLE;
			AgentPet.set(AgentPet.Mood.IDLE, 4000, de ? "Das hat nicht geklappt." : "That did not work.");
			return;
		}
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).handle((res, err) -> {
			String text = null, why;
			if (err != null) why = de ? "Der Dienst ist gerade nicht erreichbar." : "The service can't be reached right now.";
			else {
				JsonObject o;
				try {
					o = JsonParser.parseString(res.body()).getAsJsonObject();
				} catch (RuntimeException e) {
					o = null;
				}
				int code = res.statusCode();
				if (code == 200 && o != null && o.get("text") != null) text = o.get("text").getAsString().strip();
				why = switch (code) {
					case 200 -> de ? "Ich habe nichts verstanden." : "I didn't catch that.";
					case 429 -> de ? "Für heute ist meine Stimme aufgebraucht." : "No voice left for today.";
					case 503 -> de ? "Sprechen ist gerade aus." : "Voice is off right now.";
					default -> de ? "Das habe ich nicht verstanden - nochmal?" : "I couldn't make that out - again?";
				};
			}
			String heard = text, msg = why;
			mc.execute(() -> {
				state = State.IDLE;
				if (heard == null || heard.isEmpty()) AgentPet.set(AgentPet.Mood.IDLE, 4000, msg);
				else AgentPet.heard(mc, heard);
			});
			return null;
		});
	}

	private static String enc(String s) {
		return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
	}

	/** 16-bit mono PCM (little endian) with a WAV header. Pure (tests). */
	static byte[] wav(byte[] pcm, int rate) {
		byte[] out = new byte[44 + pcm.length];
		java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(out).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + pcm.length).put("WAVE".getBytes(StandardCharsets.US_ASCII));
		b.put("fmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2)
				.putShort((short) 2).putShort((short) 16);
		b.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(pcm.length).put(pcm);
		return out;
	}
}
