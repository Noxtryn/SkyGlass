# SkyGlass als Client: Menü, Proxy, Dark und Light

Bestellt am 22.12.2026, Korrektur nach dem Entwurf: „nur proxy oben als button mit extra fenster und besser high quality im glassy style“.
Gebaut am 22.12.2026, liegt in `CHANGELOG.md` unter `## Next`. Im Spiel noch nicht geprüft.

## Wo was steht

| Teil | Stelle |
|---|---|
| Tausch von Titel- und Pausenmenü | `client/Menus`, `mixin/GuiMixin` |
| Titelmenü, Pausenmenü | `client/HomeScreen`, `client/PauseMenu` |
| Knopf und Zeichen | `client/GlassButton`, `client/Icon` |
| Bild dahinter (3D-Kristalle) | `client/Scenery`, eigenes Bild: `gui/MenuBackdrop` |
| Dark und Light | `gui/Tone` (alle Farben werden an einer Stelle übersetzt) |
| Proxy-Fenster (nur cheat) | `client/ProxyScreen` |
| Proxy (nur cheat) | `net/Proxies`, `net/ProxyEntry`, `net/Socks5Handler`, drei Mixins `Proxy…`, `ServerNameResolverMixin` |

## Regeln

- Die Menüs erben von Minecrafts eigenen. Das Spiel und andere Mods legen ihre Knöpfe zuerst an, beim ersten Zeichnen bekommt jeder Platz und Glas.
  Deshalb keine Aktion nachbauen, sondern den Knopf übernehmen (`GlassButton.of(look, icon, source)`). Bei einem Fehler kommt Minecrafts Menü zurück.
- Neue Oberflächen in den Farben des Dark-Modus schreiben. Weiß, das weiß bleiben soll: `Tone.WHITE`. Schrift auf Akzentfläche: `Tone.on`.
- Der Proxy geht nie heimlich direkt. Server auf diesem PC und im Heimnetz laufen immer ohne ihn. Zugangsdaten nie in Log, Config oder Export.
- In legit gibt es keinen Proxy: `src/legit/.../net/Proxies` ist leer, `build.gradle` (`cheatOnly`) lässt den Rest weg und prüft das.

## Ansehen und prüfen ohne Spiel

`gradlew test --tests "dev.skyglass.look.LookTest.theMenus"` → `build/look/menu-*.png`, dazu `ProxyTest` (echter SOCKS5-Server auf localhost) und `ToneTest`.
