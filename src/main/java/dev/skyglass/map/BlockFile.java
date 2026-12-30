package dev.skyglass.map;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * What was seen of an island, on the disk (24.12.2026): its chunks one after the other, packed. Only heights and colours are in it, no blocks - any version of
 * the game can read it.
 */
final class BlockFile {
	private BlockFile() {
	}

	/** "SGM" and the number of this way to write it. */
	private static final int HEAD = 0x53474D01;
	/** More chunks than that no island has. */
	private static final int MOST = 60_000;

	/** Writes it beside the old file and then moves it over that one. */
	static void save(Path file, Map<Long, BlockTile> tiles) throws IOException {
		Files.createDirectories(file.getParent());
		Path part = file.resolveSibling(file.getFileName() + ".tmp");
		Deflater packer = new Deflater(6);
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(part), packer, 1 << 16), 1 << 16))) {
			out.writeInt(HEAD);
			out.writeInt(tiles.size());
			for (Map.Entry<Long, BlockTile> e : tiles.entrySet()) {
				out.writeLong(e.getKey());
				write(out, e.getValue());
			}
		} finally {
			packer.end();
		}
		try {
			Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** Reads it; empty when there is none. */
	static Map<Long, BlockTile> load(Path file) throws IOException {
		Map<Long, BlockTile> out = new HashMap<>();
		if (!Files.exists(file)) return out;
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file)), 1 << 16))) {
			if (in.readInt() != HEAD) throw new IOException("not a map of this version");
			int n = in.readInt();
			if (n < 0 || n > MOST) throw new IOException(n + " chunks");
			for (int i = 0; i < n; i++) out.put(in.readLong(), read(in));
		}
		return out;
	}

	/** How many floors each column has, how high they and their roofs are - as differences, they are mostly small -, and the colours part by part: so it packs well. */
	private static void write(DataOutputStream out, BlockTile t) throws IOException {
		byte[] many = new byte[256];
		for (int k = 0; k < 256; k++) many[k] = (byte) (t.from[k + 1] - t.from[k]);
		out.write(many);
		int n = t.y.length, before = 0;
		byte[] colours = new byte[4 * n];
		for (int k = 0; k < 256; k++) for (int i = t.from[k]; i < t.from[k + 1]; i++) {
			int above = i == t.from[k] ? before : t.y[i - 1];
			out.writeShort(t.y[i] - above);
			if (i == t.from[k]) before = t.y[i];
		}
		for (int i = 0; i < n; i++) out.writeShort(t.roof[i] == BlockTile.SKY ? 0 : t.roof[i] - t.y[i]);
		for (int i = 0; i < n; i++) for (int part = 0; part < 4; part++) colours[part * n + i] = (byte) (t.rgb[i] >> 8 * part);
		out.write(colours);
	}

	private static BlockTile read(DataInputStream in) throws IOException {
		byte[] many = new byte[256];
		in.readFully(many);
		short[] from = new short[257];
		for (int k = 0; k < 256; k++) {
			int next = from[k] + (many[k] & 0xFF);
			if (next > Short.MAX_VALUE) throw new IOException("too many floors");
			from[k + 1] = (short) next;
		}
		int n = from[256], before = 0;
		short[] y = new short[n], roof = new short[n];
		int[] rgb = new int[n];
		for (int k = 0; k < 256; k++) for (int i = from[k]; i < from[k + 1]; i++) {
			y[i] = (short) (in.readShort() + (i == from[k] ? before : y[i - 1]));
			if (i == from[k]) before = y[i];
		}
		for (int i = 0; i < n; i++) {
			int up = in.readShort();
			roof[i] = up == 0 ? BlockTile.SKY : (short) (y[i] + up);
		}
		byte[] colours = new byte[4 * n];
		in.readFully(colours);
		for (int i = 0; i < n; i++) for (int part = 0; part < 4; part++) rgb[i] |= (colours[part * n + i] & 0xFF) << 8 * part;
		return new BlockTile(from, y, roof, rgb);
	}
}
