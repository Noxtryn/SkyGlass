# Einstellungen neu: „außen fünf Dinge, innen alles“ (Plan, 27.12.2026 – Phase 1 gebaut, Phase 2 bis 4 je nach seinem Ja)

> **Stand 28.12.2026, gebaut:** nach seinem Bild vom Entwurf: „alles glassy durchsichtiger wie bei dem Design hier, das fand ich bis jetzt am besten“. Kein Fenster mehr, freie Glasflächen über der weichen Welt. Was weiter unten dagegen spricht, ist überholt.

## So ist es jetzt
- **HUD-Balken (29.12.2026).** `Bands.stillMeter` hält im Glassy-Design die Geometrie ruhender Balken mit `Glass.kept` vor. Position, Breite, Füllstand, Farbe und Pixelgröße gehören zum Schlüssel. Während der Bewegung und in Classic zeichnet `Bands.meter` direkt.
- **Rückgängig.** Rechts in der unteren Leiste nimmt „Undo“ jeweils eine Änderung zurück. `SettingsHistory` hält die letzten 20 Schritte im Speicher. Ein Reglerzug, eine Paketwahl oder das Verschieben einer HUD-Karte zählt jeweils einmal. Das gilt auch für den separaten HUD-Editor. Ersetzen der Konfiguration, etwa beim Profilwechsel oder Zurücksetzen, leert den Verlauf. Profilaktionen und externe Aktionen lassen sich damit nicht rückgängig machen. Die KI behält ihren eigenen Verlauf.
- **Kurznamen und Suche.** `ShortNames` liefert die Anzeige, der Katalogtitel bleibt die Kennung. Beide Namen und die Inselkürzel sind suchbar. Längere Erklärungen erscheinen beim Darüberfahren. Breite Bedienelemente bekommen bei Bedarf eine eigene Zeile.
- **Coach und Planer.** Nach Freigabe der beiden Entwürfe entfällt der Außenrahmen. Die Kopfzeile und im Planer die Rezeptliste behalten eigene Glasflächen.
- **Fensterprüfung.** KI, Routen, Party Finder, NPCs, Rollen, Item-Suche, Item-Liste, Ranglisten, Greenhouse und Diana-Profil behalten ihren Rahmen. `LookTest.readableWindows` zeichnet die zwölf Ansichten mit Testdaten in Glassy und Classic, hell und dunkel, über Schnee und Höhle bei 640 × 360 und 480 × 270. Die Messung wie bei den Overlays verlangt mindestens 3 ∶ 1 für die erfassten Wörter. `Tone` berücksichtigt den grauen Hintergrund heller Glasflächen in Höhlen. `Controls.searchField` zeichnet die Lupe auch beim editierbaren Diana-Suchfeld. Die Rezeptsuche im Planer nutzt `Controls.search` mit Löschknopf.
- **Gefüllte Menüs.** Unter 75 % Glasdichte wird `GlassKit.sheet` langsamer transparent, damit die Schrift über Schnee lesbar bleibt. Die HUD-Regler bleiben unverändert. `SheetLookTest` zeichnet sechs Menüs in beiden Themes über Schnee und Höhle mit 20 % und 100 % Seltenheitsfarbe. Classic verwendet eine neutrale Fläche für das Vanilla-Menü. Texte brauchen mindestens 3 ∶ 1 Kontrast. Bei Stapelzahlen prüft der Test die Schattenkante auf dem Item.
- **Markt.** Ab 19 Pixeln Zeilenhöhe stehen Preise unter den Angeboten. Bei schmalem Rand zeigt die Preiskarte die Beträge unter der Beschriftung. Unter 36 Pixeln Kartenbreite entfällt die Karte. `OverlayLookTest.marketPrices` prüft Gesamt- und Stückpreis sowie Textgrenzen bei 480 × 270 und 960 × 600. Die Positionen der Slots und ihre Klickflächen bleiben gleich.
- **Startseite** (`settings/Dashboard`, steht bei `Front.NOW`): Titel und Ort links, Profil / Edit / Kreuz rechts; Ort (4 Schalter), HUD-Bild, Look; darunter zwei Felder „Islands“ und „SkyGlass“ mit allen Kategorien als Symbol mit Namen.
- **Leiste unten** (`SettingsScreen.dock`): Home, HUD, Look, Items, Search. Suche = großes Feld oben in der Mitte (`findView`), die Seite dahinter wird so lange nicht gezeichnet.
- **Eigene Widgets**: `Edit` → verschieben, Größe, löschen, „Add widget“ (Name, Farbe, Größe, bis 6 Einstellungen). Gespeichert in `GlassConfig.dashboard` (`config/DashWidget`, Kennung „Seite / Titel“), `null` = Startauswahl.
- **Seite:** wächst aus ihrem Symbol; Farbkarte (`hero`) mit Beispielkarte (`settings/Samples`), ab drei Gruppen Themen-Felder (`CHOSEN`, „All“ = alle), Gruppen offen in zwei Spalten, höchstens 760 breit.
- **Flächen:** `Glass.pane` (klar; `dense` für das, was über anderen Flächen liegt). Farbkarten mit weißer Schrift nehmen helle Farben zurück (`Dashboard.tile`). Graue Schrift ist auf klarem Glas heller (`Texts.clear`). `Glass.asIs` = behält im hellen Modus seine Farben.
- **Overlays im selben Stil (28.12.2026):** `OverlayStyle.window` zeichnet in Glassy nichts mehr; Karten, Knöpfe, Reiter und Suchfeld sind `Glass.pane`, dahinter `Theme.veil` wie im Menü. Leise Wörter über `OverlayStyle.quiet`. Auktionshaus und Bazaar nutzen denselben Kopf (`premium()`). Truhen, Karten neben Menüs und RRV: `GlassKit.sheet` (dichter, weil die Welt dahinter scharf ist). Das wandernde Licht läuft nur noch in der gewählten Karte. HUD-Karten bleiben bei `GlassKit.pane`. Geprüft über Schnee und Höhle: `OverlayLookTest.readable…`.
- **Lesbarkeit ist geprüft:** `LookTest.theSettingsOverBrightAndDarkWorlds` misst jedes Wort über Schnee und in der Höhle, dunkel und hell; unter 3 : 1 wird er rot (`Easel.faint`). Kleine Schrift nie direkt auf die Welt, immer in eine Fläche.
- **Tempo:** ruhende Flächen, Schalter und Farbkarten werden einmal gebaut und gemerkt (`Glass.kept`). Die Startseite wächst, wenn Platz ist (`TALLER`, `ICON_MORE`).
- **Symbole:** eine Hand, ohne Kachel: `tools/icons/symbols.py` → `textures/gui/symbols.png`, Farbe in `App.COLORS`. Neue Kategorie = neues Symbol ans passende Ende der Liste und eine Farbe.
- **Glas:** `Theme.soften(g)` vor jedem Fenster, `Theme.soft()` macht `Glass.window` und `OverlayStyle.window` klar; ohne „Background blur“ und in Classic bleibt alles dicht. Schrift der Fenster und des Glassy-HUDs: `Letters.QUIET` (Inter).
- **HUD-Bild** (`settings/HudPicture`): die Karten, die beim Öffnen auf dem Schirm waren, als Skizze; ziehen verschiebt, Klick öffnet Schalter und Größe. Neue HUD-Karte = Zeile in `HudPicture.SWITCH` (Test prüft es).
- **Themes als Bilder** auf Look (echte Karte je Theme). **Kurze Namen** nur für die Anzeige in `settings/ShortNames`; der Titel bleibt Kennung für Suche, Widgets und KI. Reihenfolge der Themen: `Page.last(...)`.
- **HUD im selben Glas (28.12.2026, sein Wunsch):** `GlassKit.pane` verwendet direkt `Glass.pane` mit der Transparenz aus Einstellungen und Ender Chest. Die Abdunklung von `Theme.veil` bleibt beim Spielen innerhalb der runden Karten. Der Rest des Bildschirms bleibt scharf und unverändert. `GlassKit.sheet` bleibt für Inventare dichter. Glas-Farben immer durch `Theme.body(grau)`: dort wirken „Glass tint“ (Farbton bei gleicher Helligkeit) und „Darken glass surfaces“. „Flowing light“ über `Lux.drift`, nur auf Flächen ab 70 x 24. Geprüft in `LookTest.theLookSettingsReachEveryGlass`.
- **HUD-Lesbarkeit:** `LookTest.hudCardsStayReadable` misst Farming, Erntefortschritt, Profit, Pests und Scoreboard in Glassy vor Schnee und in der Höhle. Der Test wartet die Einblendung des Scoreboards ab. Bei 25 % und 75 % Glasdichte müssen die gemessenen Texte in beiden Dunkelstufen mindestens 3 zu 1 Kontrast erreichen.
- **Glasdichte** (`Theme.paneAlpha`) reagiert auch unter 75 %. Bei 75 % liegt die Deckkraft vor scharfer Welt bei 212/255 am oberen Rand, bei 100 % ist die Fläche undurchsichtig. Über der weichgezeichneten Welt bleibt das Glas bei Standarddichte transparenter. Der Dunkelmodus ändert den Farbton, ohne die Deckkraft anzuheben. Test in `LookTest.densityChangesHudSheetsAndSettingsBelowTheirOldFloor`.
- **Glassy** zeigt getrennte Glasflächen mit Symbolen und kurzen Statusangaben. Scoreboard-Gruppen haben jeweils ein eigenes Symbol. Das HUD bleibt als Ganzes verschiebbar. Profitkarten richten Stückzahlen und Beträge in Spalten aus. Ein schmaler Balken unter jedem Item zeigt seinen Anteil am Gewinn. Die Tab-Liste hat pro Spalte eine einzelne Glasschicht mit linksbündigem Titel.
- **Seltenheit:** `Rarity.shown` (nur Anzeige) kennt auch Pets, Shards, Attribute, Coupons; `Rarity.of` bleibt streng, daran hängen Berechnungen.
- **Farbige Symbole:** `tools/icons/duo.py` → `farming.png`, `commissions.png`, `signs.png`.
- **Raucherpause** unter Keys → Stream. `#` auf der deutschen Tastatur startet die achtminütige Anzeige oben mittig mit freistehender Schrift und einem goldenen Ring um die Uhr und beendet sie beim zweiten Druck. Der lokale Timer läuft unabhängig von Spielticks. Bei ausgeschalteten Effekten oder Classic bleibt der Rauch ruhig. Der Eintrag `@streamBreak` wird mit Revision 27 einmalig angelegt, wenn die Taste in SkyGlass frei ist. Im Chat und in Menüs löst die Taste nichts aus.
- **Gemstone sound** unter Mining → While you mine. Die Hörprobe „Hear gemstone sound“ wechselt pro Klick zwischen Grundklang, tiefem, mittlerem und hohem Kristallton. Beim Abbau mischt SkyGlass die vier Varianten ohne direkte Wiederholung. Jede enthält denselben Bass-Kick. Bei einem kürzlich anvisierten Edelstein ersetzt der Effekt den räumlichen Glasbruch an genau diesem Block. Für die Hörprobe und den Abbau gelten die Lautstärken für Blöcke und SkyGlass. Der Effekt läuft unabhängig vom Break Timer. Zuletzt anvisierte Edelsteine zählen noch 500 ms nach dem Zielwechsel. Blockwechsel und Partikeleffekt lösen den Ton pro Block nur einmal aus.
- **Musik:** `hud/NowPlaying`, unter Linux über `hud/Mpris` (`busctl`, einmal je Sekunde, nur bei eingeschalteter Karte). Die Karte lässt sich im HUD-Editor und in der HUD-Vorschau verschieben, auch ohne laufenden Song, solange „Now playing“ eingeschaltet ist. Das Cover bleibt in seiner Originalauflösung bis 2048 × 2048 Pixel und steht links, sein Farbton bestimmt das Licht. Bei fehlendem Bild erscheinen fünf Balken. Spotify zeigt den Fortschritt in Grün. Bei einem fehlgeschlagenen Abruf versucht Linux es nach 30 Sekunden erneut.
- **Offen:** Namen weiterer Seiten.

Auftrag: „minimalistisches bestes Spielerlebnis, übersichtlich, wie Apple es macht … neues Design bzw. Erweiterung, evtl. Weiterleitung an ein Website-Dashboard“.
(Überholt am 28.12.: Die HUDs haben jetzt dasselbe Glas.) Heute: rund 50 Seiten, 442 Funktionen, 267 Schalter, über 20 Einträge in der Seitenleiste.

## Aufbau
| Bereich | Inhalt |
|---|---|
| **Now** (Start) | Die Insel, auf der du bist: Paket (Quiet / Normal / Full) und die 4 bis 6 wichtigsten Schalter. Kein Suchen mehr. |
| **Islands** | Kacheln je Tätigkeit mit ihrem Paket. Darin die wichtigsten Schalter, der Rest hinter „Every setting“. |
| **Screen** | Bild des eigenen HUD in klein. Karte anklicken = ihre Einstellungen (an/aus, Größe, Inhalt). |
| **Look** | Thema, Akzent, Glas, Bewegung, Töne; jede Änderung sofort zu sehen. |
| **Browser** | Dashboard im eigenen Browser (unten). |
| Suche | Immer da; der Schalter steht direkt im Ergebnis. |

Regeln: höchstens 6 Zeilen auf der ersten Ebene, ein Akzent, kurze Namen, Erklärung erst beim Darüberfahren. Nichts fällt weg: der Katalog bleibt, es ist eine Schicht darüber.
Was vorn steht, sagt `settings/Front.TOP`; `FrontTest` prüft die 6 Zeilen und dass jede Einstellung erreichbar ist.

## Browser-Dashboard
- Läuft im Spiel selbst, nur auf 127.0.0.1, startet erst auf Knopfdruck, endet mit dem Spiel. Kein Server im Netz, nichts wird hochgeladen.
- Einmaliger Schlüssel in der Adresse, Prüfung von Host und Origin (keine fremde Seite darf Einstellungen ändern), nur feste Befehle, nie Chat oder Klicks im Spiel.
- Inhalt: HUD-Editor in groß, alle Einstellungen, Session (Replay-Daten), Coach. Einträge in `PRIVACY.md`.

## Extras
Teilen eines Looks als kurzer Code (ohne Spielerdaten) · „Undo“ für die letzten Änderungen · Rechtsklick auf eine HUD-Karte im Editor öffnet genau ihre Einstellung.

## Phasen
1. Now, Islands, Suche mit Schaltern (gebaut; HUD und Appearance stehen bis Phase 2 als eigene Einträge in der Seitenleiste, alles Übrige unter „More“). 2. Screen (HUD-Bild) und Look mit Vorschau. 3. Browser-Dashboard. 4. Extras. Je Phase ein Test-Build.
