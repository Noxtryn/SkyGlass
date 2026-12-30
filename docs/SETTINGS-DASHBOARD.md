> Seit 28.12.2026 überholt: Symbole ohne Kachel aus `tools/icons/symbols.py`, Aufbau in `CONFIG-7.md`.

# Einstellungen: Kategorien, Icons, Profile (2.4, Plan und Stand)

> **Neu sortiert und neues Aussehen (5.12.2026, Besitzer: „alle Features neu sortieren … übersichtlicher … eine wunderschöne
> moderne Config-GUI“).** Die Seitenleiste hat sieben Bereiche:
>
> | Bereich | Kategorien (Tabs) |
> |---|---|
> | SkyGlass | General (General · Keys), Appearance (Look · Visuals · Performance), HUD (HUD & Widgets · Scoreboard · Tab List), Notifications, Chat |
> | Items & Money | Items (Menus · Tooltips · Items · Storage & Sets), Money (Trackers & Planner · Money Making Methods) |
> | Islands & Skills | Mining, Combat, Fishing, Farming, Foraging, Desert, The End, Crimson Isle, Dungeons, Events (› Diana) |
> | Tools | Navigation (Navigation · Waypoints), Bestiary |
> | AI | SkyGlass AI, SkyAttribute, SkyForge |
> | You | Roles (Roles · Chroma); Profiles öffnen sich über die Profil-Karte oben |
> | More | Aetherion, About (› Debug) |
>
> Keine Seite hat mehr als 60 Zeilen (Test `SettingsOrderTest`; vorher 85 auf „Inventory & Items“, 40 Diana-Zeilen in Events).
> Diana ist eine Unterseite von Events mit den Gruppen Burrows, Rare mobs, Chat and sound, Warps, Party; ihre Funktionen folgen weiter
> dem Haupt-Schalter von Events. Notifications hat ein eigenes Icon (Glocke, Zelle 25 im Blatt).
>
> **Aussehen:** Fenster bis 800 × 500. Jede Seite der Seitenleiste beginnt mit einer Karte (Hauch der Kategorie-Farbe, Icon 32 px,
> Titel groß, Satz darunter); bei Inseln und Skills steht dort der Haupt-Schalter mit „N of M features on“, sein Satz unter der Karte.
> Gruppen-Überschriften mit einem Punkt in der Kategorie-Farbe (wie die HUD-Karten), Soft-Cheats mit einem orangen „ESP“, Links zu
> Unterseiten mit „3 of 12 on“. Die Profil-Karte oben ist eine eigene kleine Karte; Bereichs-Überschriften in Großbuchstaben.
> Alte Kategorie-Namen (Look, Visuals, HUD & Widgets, Waypoints, Chroma) öffnen die neuen.

> **Änderung 30.11.2026 (Besitzer, nach 2.4):** kein Handy-Look. Die Kategorien stehen wieder in der **Seitenleiste links** (mit den
> neuen Icons, unter den Überschriften SkyGlass / Islands & Skills / More); oben ein **runder Profil-Kreis mit dem Skin-Kopf** des
> Spielers, seinem Namen und dem aktiven Profil (Klick → Profile). Home-Bildschirm, Widgets und Dock (Abschnitt 2) sind entfallen;
> die 15-Klick-Geste liegt auf „SkyGlass“ unten in der Seitenleiste. Struktur (1), Profile (3), Icons (4) gelten weiter.

Wunsch des Besitzers (30.11.2026): die Config zusammenfassen, eine klare Struktur, eigene moderne Icons im Apple-Stil (1024 × 1024),
ein hochauflösender, interaktiver Screen wie ein Dashboard, „wie ein Apple-Handy“, mit Profilen. Leitsatz: **außen einfach, innen stark.**

## 1. Struktur: Apps statt 28 Seiten

Vorher: eine Seitenleiste mit 28 Seiten unter vier Überschriften. Jetzt: ein **Home-Bildschirm** mit Apps. Eine App fasst
zusammengehörige Seiten zusammen; hat sie mehrere, wechselt man oben in der App über einen Segment-Schalter (wie in iOS).

| Bereich | App | Seiten darin |
|---|---|---|
| SkyGlass | **General** | General, Keys |
| | **Look** | Appearance, Notifications |
| | **Screen** | HUD & Widgets, Scoreboard, Tab List |
| | **Chat** | Chat |
| | **Items** | Inventory & Items, Storage & Sets |
| | **Travel** | Navigation |
| | **Money** | Trackers & Planner, Money Making Methods |
| | **Profiles** | (eigene Ansicht, siehe 3.) |
| Islands & Skills | **Mining**, **Combat**, **Fishing**, **Farming**, **Foraging**, **Desert**, **The End**, **Dungeons**, **Events** | je ihre Seite |
| More | **Aetherion**, **About** (mit Debug) | |
| (Extra-Teile) | je eine App mit Puzzle-Icon | ihre Seite |

Nichts geht verloren: jede Einstellung steht weiter genau einmal im `settings/Catalog` (Seite, Gruppe, Bedienelement). Die Apps sind
nur eine Schicht darüber (`Catalog.apps()`), die Seiten bleiben, die Suche findet alles wie vorher.

## 2. Home-Bildschirm (Dashboard)

- **Kopfzeile:** SkyGlass-Logo und Titel, in der Mitte die Suche (Spotlight: tippen → Ergebnisse aus allen Apps), rechts der
  Profil-Chip (Farbe + Anfangsbuchstabe + Name) und „Done“.
- **Widgets** (drei Karten, interaktiv):
  - **Profile** – aktives Profil groß, wie viele Funktionen an sind; Klick öffnet Profiles.
  - **Look** – Akzentfarben direkt anklickbar, Glasdichte als Regler zum Ziehen: der Bildschirm ändert sich sofort.
  - **Right now** – die Insel, auf der du bist, mit ihrer App (ein Klick öffnet sie) und der Update-Stand.
- **App-Raster:** Icons mit Namen darunter, in drei Bereichen. Eine ausgeschaltete Insel-App ist blass und sagt „Off“; ein rotes
  Pünktchen heißt „Update da“ (About). Maus darüber: das Icon hebt sich leicht (Feder-Animation).
- **Dock** unten: bis zu fünf angeheftete Apps (Rechtsklick auf eine App heftet an / löst).

## 3. Profile

- Mehrere komplette Einstellungs-Sätze, z. B. „Main“, „Streaming“, „Ironman“, „Mining Grind“. Wechseln mit einem Klick.
- **Was ein Profil umfasst:** alle Einstellungen (Funktionen an/aus, Look, HUD-Positionen, Tasten, Aliase …).
- **Was immer bleibt (Spielerdaten, nie pro Profil):** Slayer-Bestzeiten/Level/Ziele, Accessory Bag, Pet-Items, Freunde, gelernte
  Warps/Kontakte, Honeyhives, Menü-Titel, Suchverlauf, Hinweise – und die Soft-Cheat-Sperre (global, wie bisher).
- Neues Profil: Kopie des aktuellen, die Start-Einstellungen, oder eine Vorlage (Streaming = Streamer-Modus an, ruhige Effekte;
  Ironman = NPC-Preise; Minimal = nur das Nötigste). Umbenennen (Klick auf den Namen, tippen, Enter), Farbe wählen, duplizieren,
  löschen (nicht das aktive).
- Dateien: `config/skyglass/profiles/<id>.json` je Profil, `profiles.json` mit Liste und aktivem Profil. `config.json` bleibt die
  laufende Config (Updater, Addons und alles andere lesen sie wie bisher).

## 4. Icons

- 21 App-Icons im Apple-Stil: Squircle, kräftiger Verlauf, weißes Symbol, feiner Glanz oben. Eigene Zeichnungen (SVG) in
  `tools/icons/apps.html`; Master in 1024 × 1024 unter `docs/brand/app-icons/` (`node tools/icons/render-apps.mjs`).
- Im Spiel ein Atlas `textures/gui/apps.png` (192 px je Icon, weich gefiltert): eine 1024er-Textur je Icon würde ohne Mipmaps beim
  Verkleinern flimmern und viel Grafikspeicher kosten – 192 px sind auf jeder GUI-Skala scharf.

## 5. Technik

- `settings/App` (Name, Icon, Farbe, Seiten), `Catalog.apps()` / `Catalog.homeSections()`.
- `settings/SettingsScreen`: zwei Ansichten – `HOME` (Dashboard) und `APP` (Seite in voller Breite, Segmente für die Seiten der App,
  Unterseiten mit „‹ Zurück“). Zeilen, Menüs, Dialoge, Suche und Tasten bleiben wie vorher (eine Stelle).
- `config/Profiles`: Liste, Wechsel, Anlegen, Umbenennen, Löschen. `GlassConfig.adopt(...)` setzt eine geladene Config ein.
- FPS: alles in `Glass.begin/end`-Stapeln, Icons aus einem Atlas (ein Textur-Wechsel), Layout nur bei Änderung.

## 6. Bewusst nicht drin

- Kein freies Verschieben der Icons (Ordnung kommt aus der Struktur, Apple-einfach); nur das Dock ist frei.
- Keine Widgets mit Spielwerten (keine neue HUD-Karte, Regel vom 27.11.).
