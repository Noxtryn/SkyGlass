# Diana in der Party, Rollen, Chroma – Plan (1.12.2026)

Wunsch des Besitzers (1.12.2026): Diana mit Freunden in der Party spielen, ein Rollen-System für alle, die SkyGlass benutzen, und
seine Chroma-Mod als Light-Fassung in SkyGlass. Gebaut wird in Phasen; nach jeder Phase fragt Claude „Phase X?“.

**Geänderte Regel:** `docs/DIANA-PLAN.md` verbot Party-Befehle auf fremde Nachrichten. Auf Wunsch des Besitzers gilt ab heute:
**Auskunfts-Befehle** (`!burrows`, `!since` …) sind erlaubt – SkyGlass antwortet mit einer Party-Zeile aus den eigenen Zahlen.
Weiter verboten: Befehle, die etwas **tun** (`!warp`, `!allinv`, Auto-Invite, Requeue). Jede dieser Funktionen hat einen Schalter.

## Teil A – Diana in der Party

| Phase | Inhalt | Braucht | Stand |
|---|---|---|---|
| **P1 – Party-Wegpunkte und `!`-Befehle** | Mob eines Party-Mitglieds als Wegpunkt mit Mob- und Spielername (Box, Strahl mit der 5-Block-Regel, Titel, Ton); welche Mobs, wählt man in den Einstellungen · eigenes Mob geht automatisch als eine Party-Zeile raus (Schalter) · `!playtime !burrows !since !chim !mobs !profit !stats` im Party-Chat | – | ✔ gebaut 1.12., im Spiel ungetestet |
| **P2 – Loot-Roll** | Loot eines seltenen Mobs als 3-Sekunden-Roll ohne Hintergrund (Item-Reihe läuft, mittlerer Slot markiert, bleibt auf dem echten Loot stehen); die Chatzeile des Drops kommt erst danach; das Item dreht sich ins Inventar; Titel bei Chimera, Looting VII und den anderen großen Drops. Zeigt nur an, was der Server schon vergeben hat | – (ausgelöst vom Loot selbst: Drop-Zeile oder Item im Inventar) | ✔ gebaut 1.12., im Spiel ungetestet |
| **P3 – Profil eines Mitspielers** | `/sg diana profile <Name>`: Dashboard im Stil der anderen Fenster – seine Diana-Karte (Profit, Burrows/h, Spielzeit, Mobs, „Chimera aus N Inquisitoren“, Chance je Item in %), Bestiary, Ausrüstung | SkyGlass-Cloud: jeder Nutzer lädt seine Diana-Zahlen hoch (Schalter, im README genannt); Bestiary und Ausrüstung holt der Worker über die Hypixel-API. **Der Besitzer muss den Worker neu ausrollen** | ✔ gebaut 1.12. (Ausrüstung als Namen aus der Mod, Bestiary über Hypixel), ungetestet |
| **P4 – Mehr für die Party** | Party-Übersicht (wer hat welches Mob gespawnt, Loot-Share-Zähler je Mitspieler) · Kill-Zeit · „Inquisitor fast tot“ an die Party (Taste) · Erfolge · Crown of Avarice · Vergleich der Session mit dem Mitspieler | P3 für den Vergleich | ✔ gebaut 1.12., ungetestet: `/sg diana who`, Erfolge, `/sg diana hp` (Taste), Crown of Avarice auf der Karte, eigener Vergleich im Profil. Kill-Zeit gab es schon (Titel „DOWN after N s“ in `DianaMobs`) |

## Teil B – Rollen

Jeder, der SkyGlass benutzt, hat eine Rolle. Sie steigt mit der Zeit seit der ersten Anmeldung **und** der Spielzeit mit der Mod.

> **Schneller aufsteigen (23.12.2026, sein Wunsch):** aktive Spieler sollen eher eine Rolle bekommen, Member schon nach einer Stunde **oder** beim dritten Mal. Die
> neuen Zahlen stehen unten in der Spalte „neu ab“. Sie gelten, **sobald der Dienst damit ausgerollt ist** (`src/users.js` dort, vorbereitet und getestet, nicht
> ausgerollt); bis dahin gilt „bisher ab“. Die Mod selbst muss dafür nicht neu: der Dienst nennt ihr die Stufen (`steps` in seinen Antworten, gelesen in `roles/RolesCloud`). Er
> zählt dafür mit, wie oft jemand wiederkam (`visits`, eine Zahl; ein neuer Besuch nach 30 Minuten Pause). Eine höhere Rolle heißt auch mehr KI-Fragen am Tag.
Vor dem Namen steht ein Diamant ◆ in der Farbe der Rolle – in Tab-Liste, Namensschild, Chat und Scoreboard, sichtbar für alle
SkyGlass-Nutzer.

| Rolle | neu ab | bisher ab | Farbe | Schrift |
|---|---|---|---|---|
| New | Anmeldung | Anmeldung | Grau `#9AA5B1` | normal |
| Member | 1 h oder das 3. Mal | 3 Tage und 5 h | Grün `#5BEA6A` | normal |
| Regular | 5 Tage und 10 h | 14 Tage und 25 h | Blau `#4DA3FF` | normal |
| Veteran | 14 Tage und 35 h | 30 Tage und 75 h | Violett `#B07CFF` | normal |
| Elite | 30 Tage und 100 h | 60 Tage und 200 h | Gold `#FFC93A` | normal |
| Legend | 60 Tage und 250 h | 120 Tage und 500 h | Verlauf Orange → Pink | Farbverlauf |
| Mythic | 120 Tage und 500 h | 240 Tage und 1000 h | Verlauf Cyan → Violett → Pink, bewegt | Farbverlauf |
| Friend | vom Besitzer vergeben | vom Besitzer vergeben | Verlauf Pink → Weiß | **fett** |
| Owner | nur der Besitzer | nur der Besitzer | Verlauf Rot → Gold, bewegt | **fett** |

| Phase | Inhalt | Braucht | Stand |
|---|---|---|---|
| **R1 – Register** | Worker: Nutzerliste (UUID, Name, erste Anmeldung, Spielzeit, Rolle). Anmeldung mit Nachweis über Mojangs Session-Server (wie Essential: der Worker prüft, dass die UUID echt ist; das Zugangs-Token geht nie an den Worker) | Worker neu ausrollen, `OWNER_UUID` setzen | ✔ gebaut 1.12. (Worker: `src/users.js`, `src/roles.js`, 95 Tests grün), nicht ausgerollt |
| **R2 – Abzeichen** | ◆ und Farbe in Tab, Namensschild, Chat, Scoreboard; Liste der Nutzer im Lobby wird gebündelt abgefragt und gecacht (FPS) | R1 | ✔ gebaut 1.12. (`roles/Badges`; Scoreboard: Party-Liste), im Spiel ungetestet |
| **R3 – Besitzer-Menü** | Fenster nur für den Besitzer: alle Nutzer, Rolle, Fortschritt; Rolle vergeben (Friend, jede Stufe). Der Worker lässt das nur für die Besitzer-UUID zu | R1 | ✔ gebaut 1.12. (`/sg roles` > Users), ungetestet |
| **R4 – Fortschritt und Erfolge** | eigene Seite: aktuelle Rolle, Balken bis zur nächsten, Erfolge (erste Chimera, 1000 Burrows, 100 h …), die den Aufstieg beschleunigen | R1 | ✔ gebaut 1.12. (12 Erfolge), ungetestet |

## Teil C – Chroma Light

| Phase | Inhalt | Braucht | Stand |
|---|---|---|---|
| **C1 – Chroma in SkyGlass** | eigene Kategorie „Chroma“: den eigenen Namen gestalten (Farbe, Verlauf, Bewegung, Zeichen davor/danach), aufgeräumte Einstellungen | – (der Quellcode liegt nicht auf diesem PC: eigener Code nach der Funktionsliste der Mod, ohne Schriftarten, Schatten und Effekte) | ✔ gebaut 1.12., ungetestet |
| **C2 – Rechte je Rolle** | je höher die Rolle, desto mehr geht: New feste Farbe · Member eigene Farbe · Regular zwei Farben · Veteran Verlauf · Elite bewegter Verlauf · Legend Zeichen · Mythic alles; Friend und Owner alles und fett | R1, C1 | ✔ gebaut 1.12. |
| **C3 – Für andere sichtbar** | die Gestaltung liegt im Worker beim Nutzer und wird mit den Abzeichen ausgeliefert | R2 | ✔ gebaut 1.12. |

## Offene Fragen an den Besitzer (vor R1 / C1)

1. **Daten:** Für Rollen und Profile meldet sich jede Installation beim Worker (UUID, Name, Spielzeit, Diana-Zahlen). Das muss im
   README stehen und abschaltbar sein – wer es abschaltet, hat kein Abzeichen. Einverstanden?
2. **„Meine Version mit Auto Tools, die die Leiste nicht haben soll, trotzdem verbunden“:** Was ist mit „Leiste“ gemeint – die
   Chroma-Leiste oder die Rollen-Anzeige?
3. **Chroma-Mod:** In welchem Ordner liegt ihr Quellcode?
