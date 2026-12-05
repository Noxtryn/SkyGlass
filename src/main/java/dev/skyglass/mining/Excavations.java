package dev.skyglass.mining;

import java.util.List;

/**
 * The Fossil Excavator's digs (5.2, phase 12): what one "EXCAVATION COMPLETE" block's rewards are worth (the corpse profit's prices - on
 * Ironman what the NPC pays) minus the Suspicious Scrap it took, and the digs and their net worth since the game started. The chat's
 * one line for the block says both.
 */
public final class Excavations {
	private Excavations() {
	}

	private static int digs;
	private static double net;

	/** {this dig's net, digs so far, their net} - the dig counted. {@code rewards}: the block's reward lines, plain. */
	public static double[] add(List<String> rewards) {
		double sum = 0;
		for (String r : rewards) sum += CorpseProfit.lineValue(r);
		double v = sum - dev.skyglass.data.ItemValue.unit("SUSPICIOUS_SCRAP");
		digs++;
		net += v;
		return new double[] {v, digs, net};
	}
}
