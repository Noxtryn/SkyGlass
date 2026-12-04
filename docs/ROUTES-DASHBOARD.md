# Routen-Dashboard – Plan

Stand 4.12.2026 abends. Wunsch des Besitzers: aus dem Wegpunkt-Fenster (`/sg wp`) und der Routen-Anzeige ein **einzigartiges
Dashboard** machen – Karten statt Zeilen, im Katalog jede Route mit einem **bewegten Banner ihres Materials**, dazu eine
**logische, menschliche Routen-Mechanik**: ein technischer Pfad in der Welt, der sich an den Spieler anpasst.
Das ist ein ausdrücklicher Auftrag, also sind hier neue Oberflächen und eine HUD-Karte erlaubt (`CLAUDE.md`, Regel zu HUDs).

**Stand:** R1 ist gebaut (4.12.2026 abends, im Spiel ungetestet): `nav/RouteScreen` ist das neue Fenster, `nav/RouteArt` sagt, welches
Material eine Route hat; `RouteCatalogScreen` und `RouteEditScreen` gibt es nicht mehr. **R2 ist gebaut** (Weg A, live gezeichnet: `nav/RouteBanner`, sechs Szenen, Schalter „Motion“; die FPS-Messung steht aus, weil ich das
Spiel nicht starte). **R3 ist gebaut** (`nav/RoutePath`: Laufen / Warp / Wand / Fern, aus `Pathfinder` und `Sight`; Schalter `routePath`; „Sprung“ ist
keine eigene Art geworden - Sprünge sind Teil des Lauf-Pfads). **R5 ist gebaut** (`nav/RouteHud`, vorgezogen auf Wunsch des Besitzers; die Rundenzeit dafür steckt in `Route.lap`; „im Kampf weg“
gibt es nicht - die Mod kennt keinen Kampf-Zustand). **R4 ist gebaut** (`nav/RouteBrain`: Art der Route, Laufrichtung, Erreicht nur mit Sicht, Wieder-Einstieg, Pause auf anderer Insel,
Tempo, kürzere Reihenfolge als Kopie; **nicht** gebaut: der Vorschlag eines engeren Radius - dafür fehlt eine verlässliche Messgröße).
**R6 ist gebaut**, bis auf „Route hochladen“: die Seite hat kein Formular dafür (Routen kommen dort aus der Waypointer-Mod oder aus
Discord). Der Worker muss für die neuen KI-Befehle (start, stop, describe, install + start) ausgerollt werden.
Jede Phase ist ein Test-Build; danach „Phase R(n+1)?“.

## Was es heute gibt (Ausgangslage)

| Teil | Heute | Datei |
|---|---|---|
| Bibliothek | Liste mit Zeilen, Vanilla-Knöpfe | `nav/RouteScreen`, `RouteEditScreen` |
| Katalog | Liste mit Zeilen, Suche, Insel-Filter, Vorschau-Zeile, Updates | `nav/RouteCatalogScreen`, `RouteCatalog` |
| Folgen | nächster Punkt nach Index, Auto-Skip, drei Kästen mit Text in der Welt | `nav/Route` |
| Anzeige | eine kleine HUD-Zeile | `Route.renderHud` |
| Wegfindung | Laufen mit Sprüngen, Flug-Modus, Sichtlinie – bisher nur für `/sg nav` | `nav/Pathfinder`, `Navigator`, `Sight` |

## Grundsätze

1. **Nur anzeigen, nie handeln.** Kein Laufen, kein Zielen, kein Klicken – der Pfad ist eine Zeichnung. (Harte Regel: keine Makros.)
2. **FPS zuerst.** Banner bewegen sich nur auf sichtbaren Karten; Pfade werden einmal je Abschnitt neben dem Spiel-Thread berechnet
   und gecacht; jede Karte bleibt ein GUI-Element (`Glass.begin/end`). Bei `Effects = Minimal` stehen die Banner still.
3. **Ein Ort je Sache.** Ein Fenster für alles, eine Klasse je Aufgabe (`RouteArt`, `RoutePath`, `RouteBrain`, `RouteHud`).
4. **Nur mit `dev.skyglass.ui`** gebaut (keine Vanilla-Knöpfe mehr), ein Akzent, kurze Wörter.
5. **26.2 und 26.3 gleich.** Was nur in einer Version geht, wird nicht gebaut.
6. **Routen gehören ihren Autoren.** Weiter nur Zeiger im Jar; Banner zeigen das Material, nicht fremde Bilder.

## Die Banner – woher die „Videos“ kommen

Minecraft kann keine Videodateien abspielen. Zwei Wege, beide ohne KI-Bilder:

| | A. Live gezeichnet (Empfehlung) | B. Echte Clips als Zusatzpaket |
|---|---|---|
| Was | Der echte Block / das echte Item des Materials, in der Karte gerendert: langsame Drehung, Lichtkante, Glas davor, ein paar Funken in der Materialfarbe | 2–3 Sekunden aus dem Spiel, vom Besitzer aufgenommen, als Bildfolge |
| Größe | 0 MB – nur Code | etwa 1 MB je Material; nicht im Jar, wird wie Aetherion bei Bedarf geladen |
| Aufwand für ihn | keiner | je Material ein Clip aufnehmen |
| Neue Materialien | gehen von selbst (Name → Item) | brauchen einen neuen Clip |

Plan: **A bauen** (Phase R2). **B** nur, wenn er Clips liefert – dann legt sich der Clip über die Live-Szene.
Woher die Karte ihr Material kennt: aus der Material-Liste (`route_picks.json`), sonst aus Wörtern im Titel („ruby“, „fig“), sonst
aus der Insel (Crystal Hollows → Edelstein-Szene, Galatea → Wald-Szene).

## Phasen

### R1 – Ein Fenster: das Dashboard
- `/sg wp` öffnet **ein** Fenster mit Seitenleiste: **Aktiv · Bibliothek · Katalog · Editor**.
- **Karten statt Zeilen:** Banner oben, darunter Titel, Autor, Insel, Punkte, Weglänge; bei eigenen Routen auch letzte Rundenzeit.
- Suche über allem, Filter als Chips (Insel, Material, „installiert“, „Update“).
- „Aktiv“ zeigt die laufende Route groß: Fortschritt, Runde, Karte der Punkte von oben (kleiner Grundriss aus den Koordinaten).
- Der Editor wird Teil des Fensters (Punktliste links, Felder rechts) statt eigener Bildschirm.
- Daten und Dateien bleiben wie sie sind (`routes.json`), nur die Oberfläche ist neu. In R1 stehen die Banner noch still (Farbfläche + Item).

### R2 – Bewegte Banner
- `nav/RouteArt`: Material erkennen, Szene wählen, zeichnen (Weg A oben).
- Bewegt wird nur, was sichtbar ist und unter der Maus liegt oder ausgewählt ist; der Rest atmet langsam (billig) oder steht.
- Schalter „Bewegte Banner“ im Fenster; `Effects = Minimal`: Standbild.
- Messung vorher/nachher mit 20 Karten im Bild (FPS im Changelog nennen).

### R3 – Der technische Pfad in der Welt
- `nav/RoutePath`: zwischen dem Spieler und den nächsten Punkten wird der **echte Weg** gezeichnet, nicht die Luftlinie durch die Wand.
- Jeder Abschnitt bekommt seine Art, aus der Welt gelesen: **Laufen** (durchgezogen), **Sprung** (Bogen), **Sichtlinie / Warp** (gestrichelt, gerade),
  **Wand dazwischen** (Punkt-Linie mit „graben“-Marke). Arten kommen aus `Pathfinder` und `Sight`.
- Vorschau auf die nächsten drei Punkte, nach hinten ausblendend; kleine Pfeile laufen in Gehrichtung; Abstands-Marken alle 10 Blöcke.
- Der nächste Punkt als feine Säule mit Ring am Boden statt Kasten; Farbe aus der Route.
- Berechnung neben dem Spiel-Thread, einmal je Abschnitt, Cache bis sich die Welt dort ändert; feste Obergrenze je Frame.

### R4 – Menschliche Routen-Logik
- `nav/RouteBrain` entscheidet, was „der nächste Punkt“ ist – nicht mehr nur der Index:
  - **Einstieg:** am nächsten Punkt und **in der Richtung, in die du läufst** (läufst du die Route rückwärts, dreht sie sich um).
  - **Art der Route erkennen:** *Runde* (Schleife), *Strecke* (Anfang bis Ende), *Sammlung* (Reihenfolge egal: Relikte, Bienenstöcke) –
    bei einer Sammlung ist der nächste Punkt der nächste erreichbare, Besuchtes wird abgehakt.
  - **Verlassen und zurück:** gehst du weg (Verkaufen, Tod, Warp), pausiert die Route und nimmt dich beim Zurückkommen am passenden Punkt wieder auf.
  - **Überspringen mit Verstand:** was du im Vorbeigehen schon erreicht hast, zählt; ein Punkt hinter einer Wand wird nicht „erreicht“.
- **Tempo:** Rundenzeit, Schnitt der letzten Runden, Rest-Zeit bis zur Runde; Erreich-Radius passt sich an (wer sauber trifft, bekommt einen
  engeren Radius angeboten).
- **Vorschlag statt Zwang:** „Diese Route ist in anderer Reihenfolge 12 % kürzer“ → als Kopie speichern (2-opt über die Punkte), nie das Original ändern.

### R5 – Eine HUD-Karte, die mitdenkt
- `nav/RouteHud` ersetzt die heutige Zeile: Pfeil und Abstand zum nächsten Punkt, Fortschritts-Ring, Rundenzeit.
- **Passt sich an:** im Rhythmus klein (nur Ring und Zahl); weit weg oder vom Weg ab größer, mit Richtungspfeil und „zurück zur Route“;
  im Menü und im Kampf weg.
- Verschiebbar im HUD-Editor wie jede Karte; ein Schalter (an/aus), keine Unter-Einstellungen.

### R6 – Katalog und KI abrunden
- Katalog-Karten zeigen „passt zu dir“: Insel freigeschaltet, Länge, ob die Route Warp-Abschnitte hat (aus R3 gelesen).
- Die KI kann eine Route erklären („wo geht es los, was brauche ich“) und zwei Routen vergleichen.
- Eigene Route teilen: als Text kopieren gibt es; neu ein Knopf, der die Waypointer-Seite zum Hochladen öffnet (kein eigener Upload).

## Was er entscheiden oder liefern muss

| Was | Wann |
|---|---|
| Banner: Weg A reicht, oder zusätzlich echte Clips (B)? | vor R2 |
| Soll die alte Listen-Ansicht als Umschalter bleiben? (Vorschlag: nein) | vor R1 |
| Bildschirmfotos oder Beispiele, wie „technischer Pfad“ aussehen soll, falls er ein Vorbild hat | vor R3 |

## Risiken

- **FPS:** viele bewegte Karten und Pfad-Linien. Gegenmittel stehen in den Grundsätzen; R2 und R3 werden gemessen.
- **Pfad in fremden Welten:** die Wegfindung kennt nur geladene Blöcke – weit entfernte Abschnitte bleiben Luftlinie, bis man näher ist.
- **Gizmo-Zeichnen** unterscheidet sich zwischen 26.2 und 26.3 kaum, wird aber in beiden gebaut und von ihm in beiden gestartet.
- **Umfang:** R1–R5 sind je ein voller Arbeitsschritt; R6 ist klein.
