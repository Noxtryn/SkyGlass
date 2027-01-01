# Icons im SkyGlass-Stil

Stand 1.1.2027. Auftrag des Besitzers: alle Icons neu, im Stil des SkyGlass-Base-Packs, „komplett anders, besonders und hochwertig", dazu neue Icons für
Slayer, Dungeons, Rift, Einstellungen, HUDs und mehr. Ablauf: Phase 1 nachschauen und planen (dieses Blatt), Phase 2 alle vorhandenen neu zeichnen,
**Freigabe des Stils**, Phase 3 die neuen Icons, **Freigabe**, Phase 4 als 6.7 veröffentlichen.

## Der Stil

- Volle, ruhige Körper statt Linien: große Flächen, runde Ecken, keine Kontur, keine Textur.
- Licht oben links, Schatten unten rechts, wie bei Mithril, Tungsten und den Base-Items.
- Höchstens drei Farben je Icon. Eine Form, die auch bei 9 Pixeln im HUD lesbar bleibt.
- Jedes Motiv selbst gezeichnet (`SkyGlass-Textures/source/sg_art.py`), nichts aus Spiel, Wiki oder anderen Packs. Keine Köpfe, keine Logos.
- Die Symbole der Einstellungen und der HUD-Zeilen werden vom Spiel gefärbt: dieselben Körper in Weiß, die Flächen nur über Helligkeit.

## Bestand (Phase 2)

| Bogen | Zahl | wo man ihn sieht |
|---|---|---|
| Menü-Icons (`skyglass_menu_icons`) | 122 | SkyBlock-Menü, Auktionshaus, Bazaar, Bank, Profil, Skills |
| `gui/commissions.png` | 39 | Kommissionskarte, Mining-Karten |
| `gui/farming.png` | 34 | Farming-Karten, Garten |
| `gui/signs.png` | 64 | Zeilen von Scoreboard und HUD-Karten |
| `gui/symbols.png` | 39 und Zusätze | Einstellungen, Coach, Knöpfe |

## Neu (Phase 3)

Die Zahlen hinter den Gruppen sind die geplanten Icons. Fehlt ein Name hier, bleibt das Item des Spiels stehen.

- **Slayer (20):** Revenant, Tarantula, Sven, Voidgloom, Inferno, Riftstalker · Quest läuft, Boss da, Boss besiegt, Miniboss, Tier I bis V · XP, RNG-Meter, Kosten, Seltener Drop, Maddox.
- **Dungeons (30), nur was F3/M3 und F5/M5 brauchen:** Professor, Livid, Wächter, Master Mode · Healer, Mage, Berserk, Archer, Tank · Secret, Schlüssel (Wither, Blut), Krypta, Rätsel, Falle, Punktzahl, Tode, Zeit, Fire Freeze, Spirit Leap · Segen: Power, Life, Wisdom, Stone, Time · Truhen: Holz, Gold, Diamant, Smaragd, Obsidian, Bedrock.
- **Essenzen (12):** Wither, Undead, Dragon, Spider, Ice, Gold, Diamond, Crimson, Forest, Fossil, Safari, Sun Gecko.
- **Rift (16):** Motes, Rift-Zeit, Enigma-Seele, Timecharm, Infusion, Vampir, Mirrorverse, Wyld Woods, Black Lagoon, Living Cave, Colosseum, Stillgore, Mountaintop, West Village, Dreadfarm, Plaza.
- **Ereignisse (16):** Diana (Spur, Grabung, Inquisitor), Hoppity (Ei, Kaninchen, Schokolade), Jerry, Spuk, Neues Jahr, Traveling Zoo, Mining Fiesta, Fishing Festival, Dark Auction, Jacob, Bürgermeister, Wahl.
- **Foraging und Jagd (14):** Galatea, Feige, Mangrove, Baumgeschenk, Forest Whispers, Agatha · Shard, Fusion, Lasso, Netz, Landfalle, Wasserfalle, Black Hole, Hunting Box.
- **Angeln (10):** Wasser, Lava, Trophy Fish, Sea Creature, seltener Fang, Hai, Köder, Hotspot, Wurm, Doppelhaken.
- **Crimson Isle und End (10):** Magier, Barbar, Ruf, Miniboss, Magma-Boss, Kristalle, Drache, Golem, Zealot, Auge.
- **Garten (8):** Besucher nach Seltenheit, Greenhouse, Mutation, Sprühplatte, Schädlingsarten als Gruppe, Jacobs Ticket, Medaillen, Biene.
- **Orte fürs Reisen (18):** Hub, Insel, Garten, Gold Mine, Deep Caverns, Dwarven Mines, Crystal Hollows, Glacite Tunnels, Mineshaft, Spider's Den, End, Crimson Isle, Park, Galatea, Backwater Bayou, Jerry's Workshop, Rift, Dungeon Hub.
- **Werte (16):** Leben, Defense, Mana, Stärke, Crit Chance, Crit Damage, Ferocity, Magic Find, Speed, Mining Speed, Mining Fortune, Pristine, Breaking Power, Farming Fortune, Sea Creature Chance, Pet Luck.
- **Einstellungen und HUD (14):** je ein Seiten-Icon, das heute doppelt vergeben ist (STAR steht für fünf Seiten, EYE für vier): Diana, Rift, Crimson, Ereignisse, KI, Minimap, GIF, Chroma, Rollen, Mausrad, Dungeon, Spinne, Ende, Bestiarium.

Zusammen rund **184 neue Icons**. Reihenfolge nach Nutzen: Slayer und Dungeons, HUD und Einstellungen, Essenzen und Werte, Rift, Jagd und Angeln, Orte, Ereignisse.

## Stand nach Phase 3 (1.1.2027)

185 neue Icons sind gezeichnet (`SkyGlass-Textures/source/sg_icons3.py`, Übersicht `previews/Icons-Phase-3.png`). Alle 185 liegen weiß als Zellen 64 bis 248 in `gui/signs.png`
(Konstanten in `ui/Signs.java`, gleiche Reihenfolge wie `GROUPS`). 79 davon liegen zusätzlich farbig im Pack, weil ein Knopf im SkyBlock-Menü sie trägt (`menu_skins.tsv`).

- **Eingebaut:** Slayer-Karte und Scoreboard, Essenzen, Dungeon-Zeilen mit Klassen, Rift-Zeilen, Ereignisse, Crimson-Ruf, End, Angeln, Foraging, Hunting Box, Hoppity, Diana, Coach, Werte in Tooltips, Orte im Glass Wheel,
  dazu in den Menüs Slayer, RNG-Meter, Essenz-Shops, Bestiary-Orte, Kalender, Stats und Chocolate Factory.
- **Nur gezeichnet, noch ohne Platz:** Tier I bis V, Miniboss, Professor, Livid, Wächter, Master Mode, Schlüssel, Falle, Fire Freeze, Leap, Segen, die meisten Rift-Orte, Wasser, Lava, Hai, Köder, Hotspot, Doppelhaken, Magma-Boss,
  Kristall, Greenhouse, Mutation, Ticket und die 14 für Einstellungen (jede App hat seit Phase 2 schon ein eigenes). Keine neuen Karten nur für ein Icon.
- **Namen aus Spielwissen, nicht aufgezeichnet:** die langen Namen in Fast Travel, Maddox im Abiphone, die Truhen nach einem Run.

## Ablage

Menü-Bilder gehören ins SkyGlass-Pack, damit ein Pack sie ersetzen kann. Alles, was die Mod selbst zeichnet (HUD, Einstellungen), bleibt als Bogen in der Mod:
es muss auch ohne das Pack da sein. Neue Zellen kommen immer ans Ende eines Bogens, nie dazwischen, sonst verrutschen die Nummern.

Quellen: hypixelskyblock.minecraft.wiki (Slayer, Classes, Dungeon Blessing, Essence, The Rift, Attributes, Event). Nur Namen und Tatsachen, keine Bilder.
