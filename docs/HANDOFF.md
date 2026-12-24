# Übergabe: Stand des Projekts

> **Nachtrag 24.12.2026: Version 6.5** (`CHANGELOG.md` unter `## 6.5`), auf seine Ansage: die Chat-Korrekturen vom 23.12. und die Mod-Seite der kostenlosen KI. **Im Spiel ist davon noch
> nichts getestet.**
>
> - **KI** (`docs/AI-FREE-PLAN.md`, dort auch Zahlen und Reihenfolge): Der Dienst wird erst umgeschaltet, wenn 6.5 auf GitHub steht – erst diese Version sagt den Leuten, wer ihre Fragen bekommt. Sein
>   Ja dazu ist da. Ob es schon so ist, steht in jeder Antwort des Dienstes (`by`, in der Mod die Zeile unter der Antwort). Zurück: `wrangler rollback <vorige Version>`, oder ohne neues Ausrollen
>   `node tools/admin.mjs ai off`. Das zweite braucht die Betreiber-Datei `~/.skyattribute-cloud/admin.json`, **die auf diesem PC fehlt** (`setup` legt einen neuen Schlüssel an: nur mit seinem Ja).
> - **Minimap** (`docs/MINIMAP-PLAN.md`): Phase 1 ist gebaut, von oben in Farben (`map/MapSoil`). Ihr Code liegt seit 6.5 mit im Repo und in den Jars, aber **abgeschaltet**; zu sehen ist sie nur in
>   Test-Bauten mit `-Ppreview=map`. **Vor jeder Veröffentlichung fehlt die Antwort von Hypixels Support** (Fragetext im Plan, Abschnitt 5). Darum steht sie nicht im `CHANGELOG.md`.
> - **In seinen Instanzen (26.2 und 26.3) liegt seit dem 24.12. ein Test-Bau mit Minimap**, sonst gleich wie das Release. Diese Jars nie veröffentlichen.
> - **Das Handbuch der KI** (`tools/ai/manual.mjs`) kommt jetzt aus dem echten Katalog beider Ausgaben, die Notizen der KI über die Mod sind vom 24.12.; beides geht mit dem Umschalten live.

> **Nachtrag 23.12.2026, nachts: nach v6.4** (`CHANGELOG.md` unter `## 6.5`). **6.4 ist auf GitHub erschienen** (sechs Jars, bytegleich mit dem Bau hier).
> Chatzeilen liest jeder Schritt nur noch über `ChatPipeline.plain`, nie über `getString()`: Chat Heads setzt einen Kopf als Bild in die Zeile, und den liest Minecraft als „[Name head]“ vor
> (im Protokoll steht das nicht, dort nimmt Chat Heads es heraus). Wer eine Zeile neu schreibt, gibt ihr die Bilder mit `chat/LinePictures.back` zurück. Nachgestellt in `HeadsInChatTest`, **im Spiel ungetestet**.
> Eine zusammengefasste Zeile nimmt nur ihre eigenen Reihen aus dem Chat (`ChatPipeline.takeRows`), nicht mehr über Minecrafts `refreshTrimmedMessages`: das brach alle hundert Nachrichten neu um
> und ließ einen hochgescrollten Chat ans Ende springen (`ScrolledChatTest`). „Other players' deaths“ lässt die Zeilen des eigenen Teams in Dungeon und Kuudra stehen (`ChatFilter.team`).

> **Nachtrag 23.12.2026: Version 6.4** (`CHANGELOG.md` unter `## 6.4`), alle Punkte aus seinen drei Diana-/SBO-/Party-Finder-Aufträgen am Code geprüft und die Lücken gebaut.
> **6.2 und 6.3 sind nie auf GitHub erschienen:** die Tags gibt es, aber der Lauf brach am Schritt „The prebuilt cheat jar for 26.2“ ab, weil der Zweig `prebuilt-v6.2` bzw. `-v6.3` und
> die Prüfsumme in `release/prebuilt.sha256` fehlten (`docs/EDITIONS.md`). Vor jedem Tag also: Jar bauen, Prüfsumme committen, Zweig pushen, dann der Tag. **Im Spiel ist von 6.4 noch nichts getestet.**
>
> - **Hypixels Zeichen** (Dezember 2026): Herz, Mana, Verteidigung, Pest, Magic Find, Ort … kommen als Buchstaben einer eigenen Schrift (U+E000 aufwärts; Herz = U+E010). Alte Vergleiche
>   mit ❤ ✎ ❈ finden nichts mehr. Namensschilder liest man über `NameCache.plain` (übersetzt sie), Scoreboard und Tab reinigt `BoardParser.clean`, Chatzeilen brauchen `Glyphs.none`
>   oder ein Muster, das ein Zeichen verträgt. Liste: SkyHanni-REPO `regexesModern.json` (MIT). Alt geblieben: ☠ ☄ ❄ und ♨ (Hitze).
> - **Rollen schneller** (Member nach 1 h oder beim 3. Mal …, `docs/PARTY-ROLES-PLAN.md`): **live seit 24.12.2026** mit seinem Ja (danach 10 Nutzer New → Member, 8 Member → Regular). Die Mod
>   bekommt die Stufen vom Dienst; im Spiel ist die Anzeige noch nicht gesehen.
> - **SBO Party Finder** (`party/`): nutzt nur, was SBOs Dienst ohne Schlüssel hergibt, und das Flüstern, das SBO selbst als Ersatzweg liest. SBO kann das jederzeit ändern; ein Okay von dort steht aus.
>   Eigene Parties erstellen: nein (sein Wort).
> - **Hub-Karte**: gemeint war die Karte, die im Hub hängt (`world/HubMap`, `/sg hubmap`), nicht die HUD-Karte aus 6.2 – die ist weg.
> - **Minimap pro Insel** und **KI kostenlos für Member, Claude nur für Friends und Owner, automatischer Wechsel**: siehe den Nachtrag vom 24.12. oben.

> **Nachtrag 15.12.2026: Version 5.6** für 26.2, 26.3 und 26.4 auf GitHub, auf seine Ansage. Was darin ist: `CHANGELOG.md` unter `## 5.6`; der Mining-Plan (Phasen 1 bis 4
> gebaut, 5 offen) in `docs/PHASES-MINING.md`. **Fast alles davon ist im Spiel ungetestet.** Die Texte der Chocolate Factory (`events/FactoryState`) stammen aus dem Wiki und dem
> SkyHanni-REPO, nicht aus einer Aufnahme. Modrinth und CurseForge: nichts hochgeladen.

> **Nachtrag 10.12.2026:** SkyBlock 0.28 (8.12.) schreibt den Miniboss als „MINIBOSS! A … spawned!“ – der Titel kam nicht mehr (`combat/SlayerNames.miniboss`, alle drei
> Formen mit Test). Die Slayer-Session-Karte stand nie neben der Slayer-Profit-Karte (sie trat für sie zurück, also die ganze Zeit beim Slayern); jetzt stehen beide, die
> Quest-Zeilen nur noch auf der Session-Karte. Sven Packmaster V kennt XP und Kosten (Wiki). Auf seinen Wunsch leuchten Items in Item-Rahmen nicht mehr (`data/RarityGlow`).
> Am selben Abend alle zwölf Jars gebaut (26.2, 26.3, 26.4 je privat, GitHub, Modrinth, CurseForge; Jar-Prüfung und Mixin-Prüfung ohne Fehler, 26.3 und 26.4 streng). Die private
> 26.2-Jar liegt in Nissan_200SX, MatchaDye und ReeeelRooool, eine saubere CurseForge-Jar (aus einer Kopie ohne die fünf Haken) in „SkyGlass Test“. Nichts hochgeladen, nichts committet.

> **Nachtrag 8.12.2026, abends: Minecraft 26.4** (erschienen am selben Tag; sein Ja). SkyGlass, SkyAttribute und SkyForge bauen für 26.4, alle Tests laufen dort, jeder Eingriff ins Spiel
> greift (`mixin_check --strict`). **Noch nie gestartet** – das kann nur er. Wie es gemacht ist und wie die nächste Version geht: `docs/WORKFLOW.md`, „Mehrere Minecraft-Versionen“.
> Nichts ist hochgeladen oder committet. Vor einem Release: die Änderungen in `skyattribute-src` und `skyforge-src` (auch dort uncommittet) committen und pushen und ihre Commits in
> `build.yml` eintragen.
> Nebenbei gefunden und behoben, in allen Versionen: Minecrafts hellgraue Tafel lag in Glassy unter jeder Glaskarte eines Menüs (nur ohne Texturpaket zu sehen, mit Aetherion nicht) –
> **bitte in „SkyGlass Test“ ansehen**. Der Updater hätte auf 26.4 die Jar für 26.3 geholt. Und ab 26.3 bekamen unsere eigenen Textfelder vermutlich keine Buchstaben
> (`util/Typing`) – das betrifft auch die 5.0 für 26.3, die auf CurseForge liegt.

> **Nachtrag 8.12.2026: neben anderen Mods** (`CHANGELOG.md` unter `## Next`, Phase 1 des Plans für mehr Spieler, sein Ja). Wer SkyHanni, Skyblocker, SkyOcean,
> Custom Scoreboard, Feesh, SBO oder Skysoft hat, wird einmal gefragt, wer was zeigt: `settings/OtherMods` (Logik), `settings/OtherModsScreen` (Fenster),
> `data/other_mods.json` (welche Einstellung von SkyGlass welcher Stelle in deren Einstellungsdatei entspricht; 133 Dinge). Die Namen der Stellen stammen aus den
> Einstellungsdateien auf seinem Rechner (SkyHanni 9.4.0, Skyblocker 6.11.0, SkyOcean 1.18.2, Custom Scoreboard 1.13.2, Feesh 1.18.1, SBO 0.7.2-beta.3, Skysoft 0.1.32),
> die Bedeutung aus deren Feature-Listen – kein fremder Code. Benennt eine Mod eine Stelle um, zählt, wie sie startet (`=on`). **Im Spiel ungetestet.** Zum Testen gibt es
> seit 8.12. die Prism-Instanz „SkyGlass Test“ (CurseForge-Ausgabe neben SkyHanni und Skyblocker, die fünf anderen liegen ausgeschaltet dabei). Ohne Spielstart geprüft:
> `tools/dev/mixin_check.py` – alle Mixins laden neben allen sieben Mods.

> **Nachtrag 7.12.2026, abends: Version 5.4** (`CHANGELOG.md` unter `## 5.4`; das frühere `## Next`). Auf Ansage des Besitzers ist davon **nur die Store-Ausgabe für
> 26.2 auf CurseForge** hochgeladen (online; die Seite heißt dort jetzt „SkyGlass for Hypixel SkyBlock“). Auf GitHub ist weiter v5.3 der letzte Release, nichts davon ist committet. Beworben wird nur die Store-Ausgabe; **die ESP
> bleibt in der GitHub-Ausgabe und in seiner eigenen Jar** (sein Wort vom 7.12.). Was kein ESP ist, aber am Schloss hing, geht jetzt ohne: die Plot-Grenzen
> und befallenen Plots im Garten (`GardenPests.plots`, eigener Schalter `pestPlots`), die Ringe beim Fischen (`SeaCreatures.emit`) und in der Store-Ausgabe der
> Titanium-Hinweis.

> **Nachtrag 6.12.2026:** Letzter Release ist **v5.3** (6.12.2026, auf Ansage des Besitzers). Was darin ist, steht im `CHANGELOG.md` und im
> Plan `docs/PHASES-53.md` (alle fünf Phasen und die Zusätze Farming und Themes, je mit „gebaut“, „nicht gebaut“ und warum). Das meiste davon
> war beim Release **im Spiel noch nicht getestet**. Der Rest dieser Datei ist der Stand vom 4.12.
>
> Am selben Tag dazu: **zwei Themes** (Glassy neu, Classic; `gui/Theme`, Regeln in `CLAUDE.md`, Maße in `docs/REDESIGN.md`) – gezeichnet geprüft
> mit `look/LookTest`, im Spiel ungetestet – und **Farming Weight mit Elites Ranglisten** (`garden/EliteRanks`): in den öffentlichen Ausgaben
> gesperrt, bis Elite zustimmt (`docs/ELITE.md`; die Anfrage schickt der Besitzer selbst).
>
> **Nach v5.3** (`CHANGELOG.md` unter `## 5.4`): die Fenster von Classic sind flach und modern; das HUD von
> Classic bleibt, wie es ist („sehen gut aus“). Gezeichnet geprüft, im Spiel ungetestet. Dazu (7.12.): alle Edelsteine der Tunnel in der Erz-ESP der
> Glacite Tunnels und `/sg goto <Erz oder Edelstein>` (`mining/TunnelOres`); die Wege läuft `look/WalkTest` ohne Spiel ab, im Spiel ungetestet. Ebenso neu: die Karte der Crystal Hollows mit Flächen
> statt Punkten (`HollowsMap`, `HollowsStructures.shown`/`cover`). Vorbild war auf seinen Wunsch Skyblockers Karte („1 zu 1“, er legte den
> Quellcode dazu): angesehen wurden nur das Kartenbild, die Options-Texte und die Voreinstellungen; Code und Zeichnung sind eigen (LGPL bleibt draußen).
> Ebenfalls am 7.12.: **eine** Profit-Karte (`mmm`; die alte des Trackers ist weg, sie kam im Inventar als zweite hoch) mit „Shows: Session / All time“, die
> nach einem Neustart weiterzählt; Verkauftes bleibt gezählt (`track/Moves`, geprüft mit den Sack-Zeilen aus seinem Log); das Scoreboard in Glassy mit
> Bändern, Symbolen und festen Farben (`board/BoardPanel`). Danach auf seinen Wunsch in sechs Phasen **jedes HUD im selben Look** (`ui/Widget` + `BandFace`,
> `Bands`, `Signs`, `Hues`; der alte Karten-Look ist entfernt). Die Bilder malt `look/LookTest` (`build/look/boards-*.png`, `cards-*.png`) aus dem echten Code
> (`look/Cards`). Scoreboard und die ersten Phasen liefen in seinem Spiel ohne Fehler im Log; wie es ihm gefällt, hat er noch nicht gesagt.
> Das KI-Handbuch im Dienst (`skyglass-Cloud`, `src/knowledge/manual.js`) ist live noch das vom 30.11.; neu erzeugt liegt es seit 24.12. auf dem Zweig `gratis-ki` (`docs/WORKFLOW.md`, „AI Tools“).

Stand **4.12.2026**, Version in `gradle.properties`: **4.40** (lokaler Test-Build). Letzter Release auf GitHub: **v4.9**.
Alles seit 4.9 liegt uncommittet im Arbeitsverzeichnis – rund 30 Test-Builds, **im Spiel vom Besitzer noch nicht durchgetestet**.

Lesen in dieser Reihenfolge: `CLAUDE.md` (Regeln) → diese Datei → `docs/PHASES-4X.md` (die 18 Phasen bis 5.0, mit Stand je Phase) →
`docs/RELEASE-5.0.md` (Plan für 5.0) → `docs/ARCHITECTURE.md` → `docs/WORKFLOW.md`. Der Verlauf bis 4.x steht in
`docs/HANDOFF-ARCHIVE.md` (auch: was auf Hypixel unbestätigt ist, bekannte Eigenheiten).

## Wo wir stehen

| Phase | Stand |
|---|---|
| 1–15 | gebaut (4.10–4.27), im Spiel ungetestet |
| 16 Aufräumen im Code | teilweise (4.28). Offen: `DashboardScreen`, `SetsOverlay` teilen; Bestiary-Auswahl, Crimson-Screen, Markt-Suche auf `dev.skyglass.ui` – sichtbare Umbauten, erst nach einem Test im Spiel |
| 17 Doku und Außenbild | Webseite neu (lokal), `PRIVACY.md`, `ARCHITECTURE.md`, diese Datei, README – 4.12. Offen: Herkunft der Ghost-Texturen, Jar kleiner, Loom auf feste Version |
| 18 Release 5.0 | **Modrinth: am 4.12.2026 eingereicht** (Konto Glasswright, Seite `skyglass`, Stand "Under review"; 26.2-Store-Jar). **CurseForge: am 4.12.2026 angelegt und Datei hochgeladen** (Projekt 1850953, Status "New"). GitHub offen - nur auf sein Wort; Ablauf in `docs/RELEASE-5.0.md`, Felder in `docs/STORE-LISTING.md` |

Nach Phase 16 kamen auf Zuruf dazu (4.29–4.40): das eigene Paket **SkyGlass Icons** (über 150 Menü-Icons, `packs/`), der neue Look
für Storage/Wardrobe/Equipment (`overlay/OverlayStyle`: Glas des Spielers, dunkler, kein Blau), das Such-Overlay mit Verlauf je
Markt (`gui/SignHelper`), der Fix am Accessory-Panel („Left-click to remove!“ unter der Seltenheit), das Cookie-Icon.

## Offen

**Wartet auf den Besitzer**
1. 4.40 im Spiel testen (Checkliste: `docs/PHASES-4X.md`), Fehler als Screenshot.
2. Aufzeichnungen der Bank-Menüs **innerhalb eines Kontos** (Konto, Einzahlen, Abheben, letzte Buchungen) und was „Bank Search“ sein
   soll → dann das **Bank-Overlay**. Stand 4.12.2026 abends: aufgezeichnet ist nur das erste Menü „Bank“ (zwei Konten, Upgrades;
   Namen geprüft). Ohne die Konto-Menüs wird kein Overlay gebaut: es würde Slots anklicken, die Münzen bewegen.
3. Aufzeichnungen von Power-Menü (Thaumaturgy), Collections → Namen der Icons prüfen (bisher aus dem Gedächtnis).
4. Für 5.0: 8–10 echte Screenshots (Liste in `RELEASE-5.0.md`; für die Webseite nach `site/assets/shots/`), Herkunft der
   Ghost-Texturen, Modrinth vorab fragen (KI-Regel §6), Hypixel **Production Key**, Tagesgrenze für die KI-Kosten.

**Kann ohne ihn weitergehen**
- ~~26.3 fertig portieren~~ – fertig (Stand: `docs/WORKFLOW.md`, "Mehrere Minecraft-Versionen"). Der Besitzer hat 26.3 am 4.12. in der Instanz "SkyGlass" gestartet ("es geht alles, nichts auffällig") - ebenso die Neuheiten vom 4.12.: Routen-Katalog (`nav/RouteCatalog*`, KI-Operationen search/install), HotM/HotF-Rohre (`mining/TreePipes`), Rollen-Anmeldung ohne Spielerschlüssel (No Chat Reports). Die private Ausgabe bleibt nur 26.2 (sein Wort, 4.12.). In den Stores liegen noch die Jars vom 4.12. mittags, ohne diese Neuheiten.
- Changelog `## Next` für Spieler ordnen (wird beim Release `## 5.0 - …`).
- ~~Jar kleiner, Loom auf feste Version~~ - erledigt 4.12.2026 abends: Bilder verlustfrei dichter gepackt (`tools/dev/png_squeeze.mjs`), doppelte Ghost-Textur nur noch einmal, Loom 1.19.7. Größter Rest: die beiden eingebetteten Add-on-Jars (3,4 MB).
- README-Karten für Märkte, Icons, zwei Ausgaben (heute nur Text).

## Regeln, die man leicht bricht

- **Nichts committen, taggen, pushen, releasen** ohne sein Wort. **Kein Minecraft starten.** Ein Tag wird nie verschoben.
- Jeder Build geht in **beide** Instanzen des Besitzers (über das Tausch-Skript, das auf ein laufendes Spiel wartet – nie zwei Jars).
- `src/private` nie lesen, nie anfassen. Die Adresse des Dienstes steht in keiner Datei (`-PcloudUrl=…`). Schlüssel nur als
  Worker-Secrets, nie im Chat oder in Dateien. `wrangler deploy` nur mit ausdrücklicher Erlaubnis.
- Keine privaten Daten in Repo-Dateien (Pfade mit Benutzernamen, E-Mail).
- Eigener Code; aus Skyblocker/SkyHanni nur Feature-Listen lesen, nie Quellcode; keine Jars dekompilieren.
- Keine Makros, keine Dungeons, kein Kuudra, nichts zu Rancher's Boots. Ironman-tauglich. FPS zuerst.
- Knopf-Namen für Icons und Menü-Texte nur aus **aufgezeichneten Menüs** (`debug/MenuSamples` → `config/skyglass/menus` in seiner
  Instanz) – wenn er Bilder schickt, daraus arbeiten statt nachzufragen.
- Die KI ändert nie: Soft-Cheats, Privatsphäre, Rollen, Update, Debug, Tasten und alles mit `.playersOwn()` (`settings/AiSettings`).

## Bauen und prüfen

```
gradlew build --offline -PnoPrivate -PcloudUrl=<Adresse>            GitHub-Ausgabe, alle Tests
gradlew build --offline -Pedition=legit -PcloudUrl=<Adresse>         legit, "Legit jar checked"
gradlew build --offline -PcloudUrl=<Adresse>                        Build des Besitzers (mit src/private)
SKYGLASS_CLOUD=<Adresse> tools/build_all.sh                         cheat und legit für jede Version nach dist/<version>/ (seit 6.0)
npm test                                                            im Ordner des Dienstes
```

Achtung: die Jar entsteht **vor** den Tests – nach einem roten Build nichts installieren.

## Die Webseite (`site/`)

Reines HTML/CSS/JS, kein Build; `.github/workflows/pages.yml` stellt sie auf GitHub Pages. Eine Änderung nur an `site/` ist kein
Release der Mod.

- **Am 4.12.2026 für 5.0 neu gebaut – lokal, nicht gepusht.** Sie beschreibt 5.0 (Store-Ausgabe, „New in 5“) und soll erst mit dem
  Release online gehen.
- Aufbau: Hero mit HUD-Karten über `assets/media/hero.webp` · Kacheln mit den Spiel-Icons (`assets/icons/`, gebaut mit
  `tools/pack/build.mjs`) · Insel-Leiste (`assets/media/`) · SkyGlass Icons (`assets/icon-wall.png`) · KI · zwei Ausgaben ·
  „New in 5“ · Install · FAQ.
- Der Download-Knopf holt Version und Jar von `releases/latest` (GitHub-API). Store-Links: `STORES` in `app.js` füllen – bis dahin
  sind die Knöpfe grau („with 5.0“).
- Echte Screenshots: `assets/shots/{hud,storage,auction,bazaar,settings,diana}.webp`; ein Rahmen ohne Datei wird von `app.js`
  herausgenommen.
- Weniger Bewegung: Klasse `calm` auf `<html>` (System verlangt es, oder der Knopf auf dem Hero-Bild; `localStorage` „motion“).
  **Auf dem PC des Besitzers sind die Windows-Animationen aus** – Browser zeigen dort zuerst die ruhige Fassung.
- Teilen-Bild: `node tools/site/render.mjs tools/site/og.html site/assets/og.png 1200 630 --calm`.
- Lokal ansehen: `python -m http.server 4173 --directory site`. Prüfen ohne Browser:
  `node tools/site/render.mjs site/index.html out.jpg 1280 6400 --calm`.

## Der Dienst

Cloudflare Worker (Nachbarordner `skyglass-Cloud`): SkyGlass AI (Claude, SSE-Stream, Profil des Spielers vor jeder Frage,
Werkzeuge in der Mod), Rollen/Chroma/Roster, SkyGlass-Chat, Diana-Profile, Stimme (Whisper) und Vorlesen (Azure). Der Ordner liegt
seit 24.12.2026 auf dem PC neben `Quellcode` (vorher nur auf der SD-Karte, die Kopie dort ist ab da alt). **Zuletzt ausgerollt am 24.12.2026** mit seiner
Erlaubnis: schnellere Rollen (`src/users.js`, 134 Tests grün); der Ordner ist seitdem gleich mit dem laufenden Code. Vorher lief die Fassung vom 15.12.2026, deren weiterer Owner
(`OWNER_UUID_LIST`) in keinem Ordner stand – deshalb **vor jedem Ausrollen den laufenden Code holen und vergleichen** (`wrangler init --from-dash <Name> --no-delegate-c3` in einen leeren
Ordner, dagegen `wrangler deploy --dry-run --outdir …`), dann `wrangler deploy --strict`. Von älteren Kopien (SD-Karte) nicht ausrollen: das nähme beides zurück. Was er sendet und behält: `PRIVACY.md` (dort muss jede neue Online-Funktion
eingetragen werden).

## Auf Hypixel unbestätigt

Alles seit 4.10. Besonders heikel, weil ohne Aufzeichnung gebaut: Markt-Overlay (Kaufen/Verkaufen), Crimson-Reputation, die
Money-Making-Methoden, Namen der Icons für Collections, Power-Menü und Bank. Die ältere Liste steht im Archiv.

## Stand 4.12.2026 nachts: 5.1

5.0 ist am 4.12. auf GitHub erschienen (Tag `v5.0`), 5.1 am selben Abend: das Routen-Dashboard (`docs/ROUTES-DASHBOARD.md`, R1-R6 gebaut),
HotM/HotF als Rohre, Hand in 26.3, Jar kleiner, Loom fest. **Im Spiel ungetestet** ist alles seit 5.0 - der Besitzer testet nach.
In den Stores (Modrinth, CurseForge) liegt weiter 5.0 vom Mittag; eine neue Datei dort lädt nur der Besitzer hoch.
Die private Ausgabe gibt es nur für 26.2 (sein Wort). Offen: Bank-Overlay (Aufzeichnungen der Konto-Menüs fehlen), Collections-Icons.
