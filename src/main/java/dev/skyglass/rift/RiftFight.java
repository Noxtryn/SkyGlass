package dev.skyglass.rift;

/** Count observed phases only. A brief loss of a nameplate does not start a new phase. */
public final class RiftFight {
	private long started = -1, phaseAt, lastBoss, lastMania = -1;
	private int manias;
	private boolean mania;
	void reset() { started = lastMania = -1; manias = 0; mania = false; }
	void sample(boolean boss, boolean attack, long now) {
		if (!boss) {
			if (now - lastBoss > 1500) reset();
			return;
		}
		if (started < 0 || now < lastBoss || now - lastBoss > 3000) {
			reset();
			started = phaseAt = now;
		}
		lastBoss = now;
		if (attack) {
			lastMania = now;
			if (!mania) { mania = true; phaseAt = now; manias++; }
		} else if (mania && now - lastMania >= 800) {
			mania = false;
			phaseAt = now;
		}
	}
	public String phase(long now) {
		if (started < 0 || now - lastBoss > 1500) return "";
		return (mania ? "Mania " + manias : "Fight") + " · " + RiftLogic.clock(Math.max(0, now - phaseAt) / 1000);
	}
	public int count() { return manias; }
}
