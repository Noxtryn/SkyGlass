# Das SkyGlass-Tooltip

Stand 26.12.2026. Wunsch des Besitzers: ein eigenes Tooltip **überall**, „gut formatiert, einfach simple, wie bei Apple“, sehr modern, mit
eigenen Bausteinen für Gemstone-Slots, Enchants und Fortschritt. Stacking-Enchants stehen immer direkt hinter dem Ultimate Enchant, jede
Enchant-Stufe hat ihre eigene Farbe, und der geschätzte Wert zählt Gemstones mit. Iconographic war nur Anregung (öffentliche Beschreibung
gelesen, kein Code, keine Bilder); Aufbau, Farben und Zeichnungen sind eigene.

## Grundsatz

Hypixels Text bleibt die Quelle, SkyGlass ordnet ihn nur neu. **Kein Wort geht verloren:** Was der Leser nicht erkennt, steht als Text an
seiner Stelle. **Die Farben sind die, die Spieler von Hypixel kennen** (26.12.: „mehr Farben, aber übersichtlicher und näher am eigentlichen Standard-Design“): Name und Wert
eines Stats in der Farbe des Stats, Kosten, Fähigkeiten und Enchants in ihrer. Dafür liegt sonst fast nichts mehr auf der Karte: keine Kacheln, Bänder und Schilder außer
dem Feld um eine höchste Enchant-Stufe.

## Aufbau, von oben nach unten

1. **Kopf** – Item auf einer Kachel in der Rarity-Farbe, Name in der Rarity-Farbe, darunter wie bei Hypixel „MYTHIC DUNGEON SWORD“ in Großbuchstaben, gleich dahinter
   die Sterne (Master-Sterne rot). Bei Pets steht die Stufe als Text rechts.
2. **Gemstones** – mittig in der Linie unter dem Namen, wie die Steine eines Rings (sein Wunsch vom 25.12., vorher links unter den Werten). Geschliffene
   Steine in Fassungen: Farbe = Stein, Rand = Qualität, leer = hohl, gesperrt = Schloss. Rechts am Ende der Linie steht die Qualität, wenn alle gleich sind,
   sonst wie viele von wie vielen besetzt sind.
3. **Werte** – Zeichen, Name und Zahl in der Farbe des Stats (`tooltip/StatLook`, die Zahl etwas heller), linksbündig, die Zahl direkt hinter dem längsten Namen. Woher sie
   kommt (Potato, Reforge, Gems, Dungeon) steht klein in eigenen Spalten dahinter, abschaltbar. In Classic sind die Namen grau wie bei Hypixel.
4. **Enchants** – Ultimate zuerst, direkt dahinter die Stacking-Enchants mit Zähler und Balken bis zur nächsten Stufe, dann der Rest in
   zwei Spalten (ab neun Stück in dreien), hohe Stufen zuerst. Die Zahl hat die Farbe der Stufe; die höchste Stufe steht zusätzlich in einem gefüllten Feld, damit
   man sie auch ohne Farbe erkennt.
5. **Fähigkeiten** – Name, direkt dahinter die Taste („RIGHT CLICK“) in Gelb, Text auf Kartenbreite umbrochen, Mana und Cooldown in einer Zeile.
6. **Kleingedrucktes** – Voraussetzungen rot, Soulbound und „kann reforged werden“ leise.
7. **Preise und Infos** – Name links, der Wert in einer gemeinsamen Spalte direkt dahinter, der geschätzte Wert zuletzt in Gold, seine Teile als kleine Tabelle darunter.

Menü-Symbole ohne Rarity (Skills, Bazaar, SkyBlock-Menü) behalten ihre Zeilen; Hypixels gestrichelte Balken werden echte Balken,
„Click to …“ steht in Hypixels Gelb am Ende. Tooltips ohne Item (Knöpfe, Chat) bekommen dieselbe Fläche und Schrift.

## Aussehen (seit 25.12. nachmittags, ruhiger seit 26.12.)

Sein zweiter Wunsch dazu: moderner, mit Zielrichtung „euphorisch“ wie die großen Spiele-Seiten im Netz. Übernommen ist nur die Bildsprache (`ui/Lux`, Regeln in
`docs/REDESIGN.md` „Licht“): fast schwarzer Grund, das Item steht im Licht seiner Rarity, eine feine Kante in derselben Farbe. Am 26.12. wollte er es minimaler: ein Schein statt
drei, keine laufenden Farben in Namen, keine glänzenden Schilder. Mit „Flowing light“ (Standard aus) wandert der Schein langsam hinter der Schrift. Der Grund ist so dicht,
dass Knöpfe darunter nicht durch die Schrift scheinen. **Classic** hat nichts davon.

## Farben der Stufen

Einmal um den Farbkreis, alle gleich hell (OKLCH), jede mindestens 6,9 : 1 gegen das dunkle Glas:
I Grau · II Eis · III Grün · IV Türkis · V Blau · VI Violett · VII Rosa · VIII Koralle · IX Orange · X Gold.
Grün, Blau, Violett, Orange/Gold liegen in der Reihenfolge, die Spieler von Loot-Farben kennen. Ultimate bleibt pink mit Stern.

## Technik

- `tooltip/TipCards` hängt an der einen Stelle, durch die jedes Tooltip läuft (`setTooltipForNextFrameInternal`), und tauscht die Zeilen
  gegen **eine** eigene Komponente. Platzierung, Hintergrund und Scroll-Mods bleiben, wie sie sind.
- `tooltip/TipReader` macht aus Zeilen Teile (reine Logik, ohne Zeichnen testbar), `tooltip/TipCard` misst einmal und zeichnet dann nur
  noch: alle Flächen ein Element, alle Zeichen ein Element. Neu gebaut wird nur, wenn sich Item, Text oder Einstellungen ändern.
- Gemstones, Sterne und Zähler kommen aus den Item-Daten (`data/Gems`), erst dann aus dem Text.
- **Classic:** Rahmen und Schrift bleiben Minecrafts, nur die Ordnung ist neu.
- Loadouts-Menü: geordnet ja, zusätzliche Zeilen nein (Wunsch vom 1.56.1).

## Geschätzter Wert (`data/ItemValue`)

Neu dabei: Gemstones, freigeschaltete Slots, Sterne samt Master Stars, Reforge-Stein, Silex, Wet Book, Jalapeño, Divan's Powder Coating.
Stacking-Enchants zählen mit dem Buch der Stufe I, höhere gibt es nicht zu kaufen. Slots und Sterne brauchen Hypixels Item-Liste, die kurz
nach dem Beitreten geladen ist.

## Einstellungen (`Tooltips`)

„SkyGlass tooltips“ (aus = Hypixels Text wie bisher) und „Stats: where they come from“. Alle bisherigen Schalter (Stufen als Zahlen,
Regenbogen, Beschreibungen ausblenden, Preise …) gelten weiter.

## Offen

- Im Spiel ansehen (Farben, Breite, lange Texte). Geprüft ist es mit erfundenen Items (`TipReaderTest`, Bilder: `TipCardTest`) und, nur auf
  seinem Rechner, mit 1841 aufgezeichneten Item-Texten: kein Wort verloren, kein Fehler, im Schnitt niedriger als Minecrafts Tooltip.
- Farben der Gem-Symbole im Text (Reserve, wenn die Item-Daten fehlen) sind nicht im Spiel bestätigt.
