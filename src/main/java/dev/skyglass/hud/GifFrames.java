package dev.skyglass.hud;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.w3c.dom.Node;

final class GifFrames {
	final int width;
	final int height;
	final ArrayList<int[]> frames = new ArrayList<>();
	final ArrayList<Integer> ends = new ArrayList<>();
	int duration;

	private static String attr(Node node, String key) {
		return node.getAttributes().getNamedItem(key).getNodeValue();
	}

	private static int number(Node node, String key) {
		return Integer.parseInt(attr(node, key));
	}

	GifFrames(byte[] data, long budget) throws IOException {
		ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();

		try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
			reader.setInput(input);
			IIOMetadata stream = reader.getStreamMetadata();
			Node screen = stream.getAsTree(stream.getNativeMetadataFormatName()).getFirstChild();

			while (!screen.getNodeName().equals("LogicalScreenDescriptor")) {
				screen = screen.getNextSibling();
			}

			this.width = number(screen, "logicalScreenWidth");
			this.height = number(screen, "logicalScreenHeight");
			long pixels = (long)this.width * this.height;
			if (pixels < 1L || pixels > 2097152L || pixels > budget) {
				throw new IOException("GIF too large");
			}

			BufferedImage canvas = new BufferedImage(this.width, this.height, 2);
			Graphics2D graphics = canvas.createGraphics();

			try {
				int i = 0;

				while (true) {
					IIOMetadata meta;
					try {
						meta = reader.getImageMetadata(i);
					} catch (IndexOutOfBoundsException var36) {
						break;
					}

					if (i < 1000 && pixels * (i + 1) <= budget) {
						Node root = meta.getAsTree(meta.getNativeMetadataFormatName());
						Node descriptor = root.getFirstChild();
						int x = number(descriptor, "imageLeftPosition");
						int y = number(descriptor, "imageTopPosition");
						int w = reader.getWidth(i);
						int h = reader.getHeight(i);
						if (x + w <= this.width && y + h <= this.height) {
							int delay = 100;
							String disposal = "";

							for (Node n = descriptor; n != null; n = n.getNextSibling()) {
								if (n.getNodeName().equals("GraphicControlExtension")) {
									delay = number(n, "delayTime") * 10;
									disposal = attr(n, "disposalMethod");
								}
							}

							int[] previous = disposal.equals("restoreToPrevious") ? canvas.getRGB(x, y, w, h, null, 0, w) : null;
							graphics.drawImage(reader.read(i), x, y, null);
							this.frames.add(canvas.getRGB(0, 0, this.width, this.height, null, 0, this.width));
							this.duration += delay < 20 ? 100 : delay;
							this.ends.add(this.duration);
							if (previous != null) {
								canvas.setRGB(x, y, w, h, previous, 0, w);
							}

							if (disposal.equals("restoreToBackgroundColor")) {
								graphics.setComposite(AlphaComposite.Clear);
								graphics.fillRect(x, y, w, h);
								graphics.setComposite(AlphaComposite.SrcOver);
							}

							i++;
							continue;
						}

						throw new IOException("Invalid GIF frame");
					}

					throw new IOException("GIF memory limit");
				}
			} finally {
				graphics.dispose();
			}

			if (this.frames.isEmpty()) {
				throw new IOException("Empty GIF");
			}
		} finally {
			reader.dispose();
		}
	}
}
