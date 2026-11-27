# Spezifikation: Forge-Planer, Ironman-Planer, Dashboard

## Ziel
Ein eigener Bildschirm **„SkyGlass Dashboard“** (Befehl `/sg dashboard`, optional Taste), im Glas-Stil, mit Tabs:
1. **Forge-Planer**
2. **Ironman** (Mining-Fortschritt, Ziele)
3. **Todos** (täglich + eigene)

## 1. Forge-Planer (zuerst, „vollumfänglich“)
- **Ziel wählen:** Suche über alle Items mit Rezept (z. B. „Titanium Drill DR-X655“ = `TITANIUM_DRILL_4`, Divan's Drill,
  Gemstone Gauntlet, Divan-Rüstung, Platten, Refined-Materialien …), Menge einstellbar.
- **Baum:** aufklappbare Rezeptstruktur Ziel → Zutaten → deren Zutaten … bis zu Rohstoffen (Items ohne Rezept oder
  Basis-Materialien). Pro Knoten: Bild (`Icons.of`), Name, Menge, Forge/Craft, Forge-Dauer.
- **Rohstoff-Liste:** Summe aller Rohstoffe (z. B. Titanium, Mithril, Diamanten, Rough Gemstones, Sludge Juice, Plasma,
  Corleonite …), sortiert, mit „habe / brauche“ (siehe Integration).
- **Forge-Zeit:** Summe aller Forge-Dauern, längste Kette (kritischer Pfad), Schätzung mit N Forge-Slots (einstellbar, Standard
  aus HotM). Optional Quick-Forge-Prozent.
- **Zwischenstufen:** Was schon fertig vorhanden ist (z. B. 10 Mithril Plates), wird abgezogen und nicht weiter aufgelöst.
- **Schritt-Reihenfolge:** Liste „jetzt forgen“ (alles, wofür die Zutaten da sind), „als Nächstes sammeln“.

### Daten
`tools/data/forge_recipes.json` (aus NEU, MIT): `{ "ID": { "n": "Name", "r": [dauer_s (-1 = Crafting), anzahl, [[id, menge], ...]] } }`.
Items ohne `r` = Rohstoff. Basis-Materialien (DIAMOND, IRON_INGOT, GOLD_INGOT, COAL, REDSTONE, …) werden absichtlich nicht
aufgelöst (sonst Zyklen Block ↔ Barren). Beim Auflösen trotzdem einen Zyklus-Schutz einbauen. Fehlende Items mit
`tools/neu_forge_crawl.py` nachladen (Seed-Liste erweitern).

## 2. Ironman-Planer (danach, mit Integration)
- **Ziele** (mehrere) aus dem Forge-Planer übernehmen, z. B. „Maxed Mining-Gear“: Divan's Drill, Gemstone Gauntlet,
  Divan-Rüstung, Titanium-Accessoires …
- **Habe-Bestand automatisch:** Sacks (`data/Sacks`), Inventar, gespeicherte Storage-Seiten (`data/PageStore`), Forge-Slots
  (Forge-Menü lesen: was läuft, wann fertig), Bazaar ist für Ironman tabu.
- **Fortschritt:** pro Ziel % (gewichtet nach Rohstoffen), was fehlt, wie lange noch (Sammelrate aus Tracker/Session, Forge-Zeit).
- **Mining-Tracker:** HotM-Level/Powder (aus `HotmCalc`/Board), Commissions pro Tag, Forge-Auslastung.

## 3. Todos (täglich + eigene)
- **Automatisch** (Mining): Commissions (x/4 bzw. x/N), Forge-Slots abholen/neu belegen, „Refined Titanium forgen (Zutaten
  da)“, „noch 12.400 Titanium sammeln“, Powder-Grinding, tägliche Dinge.
- **Eigene Todos:** Text, Häkchen, täglich zurücksetzen (Zeitpunkt einstellbar), Reihenfolge per Drag, Priorität.
- Kleine HUD-Karte „Heute“ mit den nächsten 3 Todos (abschaltbar).

## Gestaltung
- Glas-Karten, Tabs oben, links Liste/Suche, rechts Details; Icons überall; Effekte nur leicht (Effects-Stufe beachten).
- FPS: Baum/Listen nur neu berechnen, wenn sich Ziel/Bestand ändert; Zeichnen gebündelt (`Glass.begin/end`).
- Alles speichern unter `config/skyglass/planner.json`.
