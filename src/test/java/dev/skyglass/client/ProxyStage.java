package dev.skyglass.client;

import dev.skyglass.look.Easel;

/** Puts the proxies' window on the easel (cheat edition only). */
public final class ProxyStage {
	private ProxyStage() {
	}

	public static void paint(int w, int h, String as, MenuStage.Open open) throws Exception {
		dev.skyglass.net.ProxyShow.some();
		Easel e = Easel.of(w, h);
		ProxyScreen proxy = new ProxyScreen(null);
		MenuStage.size(proxy, w, h);
		proxy.init();
		open.open(e, proxy);
		e.save("menu-proxy-" + as);
	}
}
