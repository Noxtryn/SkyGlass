# SkyGlass · Rift Helper

Öffne **Events → Rift Helper**. Für Besuchswerte muss die Rift-Sektion des SkyGlass-Scoreboards eingeschaltet sein. Die Zusammenfassung mit `/sg rift` funktioniert auch ohne Scoreboard. Die ESP-Einstellungen folgen der bestehenden Freischaltung. Im Streamer-Modus gelten die Sichtbarkeitsregeln von SkyGlass. Der Store-Build deaktiviert ESP.

## Zehn Bereiche

| Phase | Funktion | Grenzen und Prüfung |
| --- | --- | --- |
| 1 · Zeit | Restzeit, Balken, beobachtete Spitze und Zeitänderungen. Warnungen bei 5, 2 und 1 Minute sowie 30 Sekunden. | Vergleich mit der höchsten gemessenen Restzeit dieses Besuchs. Änderungen über zwei Sekunden außerhalb des normalen Countdowns zählen bei kurzen Messabständen. |
| 2 · Motes | Einnahmen, Ausgaben, Netto, Stundenrate und optionaler Inventarwert. | Die Rate beginnt nach 15 Sekunden. Bestandsänderungen zwischen zwei Messungen können sich aufheben. Der Inventarwert erfasst 36 Slots mit bekannten Grundpreisen. |
| 3 · Guide | Offene Aufgaben, Restzahlen und abholbare Belohnungen. Transferfähige Gegenstände bekommen einen Rahmen. | Nutzt englische Menü- und Gegenstandstexte. Keine Klicks werden ausgeführt. |
| 4 · Enigma | 52 hinterlegte Positionen in neun Gebieten. Nächstes fehlendes Ziel, Gebietsliste und Suche nach Namen. | Die Fundhistorie wird lokal aufgezeichnet. Alte Funde auf dem Server können fehlen. |
| 5 · West Village | Kloon-Zeilen, nächstes Terminal, Farbwahl, bestätigte Farben, gefangene Spinnen, Fliegen und Silberfische. | Zähler ab Besuchsbeginn. Bereits in früheren Besuchen gelöste Terminals können wieder erscheinen. |
| 6 · Crux und Dreadfarm | Fortschritt aus der Crux-Lore, Shy-Warnung, Volt-Zustände, Pilzzeit und Berberis. | Crux im Inventar. Mit Farming Wand braunen Pilz anvisieren. Bei Rot erscheint der Klickhinweis. |
| 7 · Mirrorverse | Tanzfolge mit 49 Schritten, nächste Bewegung, Neustart bei Fehlersignal und lokale Barriereflächen. | Die Schritte folgen den erkannten Sounds. Einstieg mitten im Tanz kann die Reihenfolge verschieben. Die Routen für Lava-Labyrinth, Upside Down und Tubulator zeigen die nächsten fünf Ziele. Mint markiert das nächste Ziel, Violett die folgenden. |
| 8 · Living Cave und Mountaintop | Living-Metal-Blöcke, Folgeposition, mittlerer Fortschritt der angelegten Teile und Timite-Timer. | Die nächste Lapis-Position ist eine Näherung. Timite wird nach Verschwinden einer anvisierten Scheibe mit Time Gun auf etwa 31 Sekunden geschätzt. |
| 9 · Colosseum | Markierungen für Blobbercysts und Bacte-Tentakel mit passenden Namen. | Keine Vorhersage von Angriffen. |
| 10 · Stillgore | Blood Effigies, Killer Spring, Blood Ichor, Twinclaws, Mania, Steak Stake und Heilhinweis bei 40 Prozent. | Warnungen verwenden nahe Beschriftungen. Andere Kämpfe in unmittelbarer Nähe können sie ebenfalls auslösen. |

## Befehle

- `/sg rift` zeigt den Besuchsbericht.
- `/sg rift gallery` öffnet die acht Timecharms. Ohne Hypixel-Profildaten sind unbekannte Einträge mit einem Fragezeichen markiert. Du kannst die Karten lokal anklicken, sobald die Profil-ID bekannt ist. API-Daten haben Vorrang. Die lokale Liste bleibt beim Wechsel erhalten.
- `/sg rift reset` leert Besuchswerte einschließlich Kloon-Farben. Die lokale Soul-Historie bleibt erhalten.
- `/sg enigma` startet oder beendet die Führung.
- `/sg enigma areas` zeigt den Stand pro Gebiet.
- `/sg enigma find Tough Bark` wählt ein bestimmtes Ziel. Bei mehreren Treffern erscheint eine Auswahlliste.

## Mirrorverse und Galerie

**Events → Rift Helper → Mirrorverse routes** nutzt 42 Wegpunkte im Lava-Labyrinth, 66 im Upside Down und 33 im Tubulator. Die Position auf der Route wird anhand des nächsten Streckenabschnitts ermittelt. Ein Sturz oder Neustart erfordert keinen manuellen Reset. Die Koordinaten stammen aus dem [SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO/tree/f2e6699bae180488fa4aaa47a28310bf1ef502ca/constants). Die MIT-Lizenz und die drei Dateiquellen liegen in den Ressourcen unter `data/mirrorverse`.

Die Galerie liest ausschließlich die bereits vorhandenen Hypixel-Profilantworten. Sie startet keine eigenen Netzwerkanfragen. Der Stand ist nach Minecraft-Konto und SkyBlock-Profil getrennt. Bei API-Daten gibt eine Zahl mit # den gemeldeten Besuch an. Lokale Markierungen ändern den Fortschritt auf dem Server nicht.

## Vergleich und Quellen

Die lokale Suche nach Dateinamen und Rift-Begriffen in Klassen und Ressourcen ergab 23 Treffer bei 151 unterschiedlichen JAR-Namen aus drei Aetherion-Instanzen. Versionsvarianten zählen separat. Die Suche erfasst auch reine Dateneinträge und beweist keine vollständige Funktionsabdeckung.

- BetterPV enthält Rift-Profilinformationen. CaribouStonks enthält eine Ubik-Erinnerung, die SkyGlass bereits unterstützt. ModernWarpMenu enthält Rift-Schnellreiseansichten.
- Catharsis, FishyAddons, Iconographic, SkyBlock Item List, Skyfall und Stella enthalten unter anderem Orts-, Gegenstands- oder Sammlungsdaten. Bei NoammAddons, Odin und SkyRuns genügte bereits ein Gebietsbegriff für einen Treffer.
- Weitere Anregungen und Abgleich mit den [SkyHanni-Funktionen](https://github.com/SkyHanniStudios/SkyHanni/blob/beta/docs/FEATURES.md#the-rift) und [Skyblocker](https://github.com/SkyblockerMod/Skyblocker).
- Referenzen für [Terminalpositionen](https://github.com/SkyHanniStudios/SkyHanni/blob/beta/src/main/java/at/hannibal2/skyhanni/features/rift/area/westvillage/kloon/KloonTerminal.kt), [Tanzschritte](https://github.com/SkyHanniStudios/SkyHanni-REPO/blob/main/constants/DanceRoomInstructions.json) und [Texturkennungen](https://github.com/SkyHanniStudios/SkyHanni-REPO/blob/main/constants/Skulls.json). Lizenzhinweis in den Ressourcen.

Für spätere Ergänzungen fehlen unter anderem eine eigene Schnellreisekarte und ein kompletter Quest-Solver. Eine Live-Prüfung führen ausschließlich die Entwickler durch.
