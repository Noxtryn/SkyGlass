package dev.skyglass.world;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/** The Hub map's window for the look test: a picture painted here, a wall of 6 x 4 frames - nothing is loaded. */
public final class HubMapStage {
	private HubMapStage() {
	}

	private static BufferedImage island() {
		BufferedImage p = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = p.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
		g.setPaint(new GradientPaint(0, 0, new Color(0x16324F), 0, 540, new Color(0x2F6690)));
		g.fillRect(0, 0, 960, 540);
		g.setColor(new Color(0xE9D8A6));
		g.fillOval(180, 90, 620, 360);
		g.setColor(new Color(0x52B788));
		g.fillOval(210, 110, 560, 310);
		g.setColor(new Color(0x2D6A4F));
		for (int i = 0; i < 40; i++) g.fillOval(260 + i * 67 % 430, 150 + i * 41 % 210, 30, 30);
		g.dispose();
		return p;
	}

	private static java.lang.reflect.Field field(String name) throws ReflectiveOperationException {
		var f = HubMap.class.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	/** With a picture on the wall, or before one was chosen. */
	@SuppressWarnings("unchecked")
	public static Screen screen(boolean chosen, int w, int h) throws ReflectiveOperationException {
		GlassConfig c = GlassConfig.get();
		c.hubMap = true;
		c.hubMapFit = 0;
		c.hubMapBoard = "";
		c.hubMapImage = chosen ? "https://i.imgur.com/AbC12xY.png" : "";
		List<MapBoards.Board> known = (List<MapBoards.Board>) field("KNOWN").get(null);
		known.clear();
		if (chosen) known.add(new MapBoards.Board(net.minecraft.core.Direction.SOUTH, 0, 0, 70, 6, 4));
		BufferedImage laid = HubMapArt.lay(island(), 372, 248, 0);
		Easel.put("/assets/skyglass/hubmap/preview", laid);
		field("previewOf").set(null, c.hubMapImage + "|0|6x4");
		field("previewW").set(null, chosen ? 372 : 0);
		field("previewH").set(null, chosen ? 248 : 0);
		HubMapScreen s = new HubMapScreen(null);
		s.width = w;
		s.height = h;
		s.init();
		return s;
	}
}
