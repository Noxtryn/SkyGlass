# Store-Seiten: jedes Feld mit seinem Wert

Für die Store-Ausgabe (ohne ESP) auf **Modrinth** und **CurseForge**, Version 5.0. Regeln und Technik: `docs/EDITIONS.md`. Die Jars
kommen aus `tools/build_all.sh` und liegen in `dist/<Version>/modrinth-curseforge/`.

Was mit **(er)** markiert ist, kann nur der Besitzer: Konto, Anmelden, Bedingungen annehmen, auf „Submit“ drücken.

## Entschieden (4.12.2026, Besitzer)

- Seitenname **SkyGlass**, Adresse `skyglass` (die Jar heißt `skyglass-<Version>+mc<Minecraft>.jar`). **Auf CurseForge seit 7.12.2026 „SkyGlass for Hypixel
  SkyBlock“** (Adresse unverändert): die Suche dort geht nach dem Titel, „hypixel skyblock“ kam von Platz 32 auf 4. Auf Modrinth bleibt „SkyGlass“, dort
  darf im Titel nur der Name stehen (Content Rules).
- Ghost-Paket bleibt in den Store-Jars. **22.12.2026 nachgeprüft:** bis 6.0 waren einzelne Bilder darin doch nicht eigen (Granit von Mojang, Glas aus einem anderen
  Pack, der Staubsauger ein Produktfoto). Seitdem alles selbst gezeichnet (`tools/ghost_pack.py`, `tools/art/vacuum.html`).
- Konten gab es noch keine – er legt sie selbst an. **Erst Modrinth einreichen**, CurseForge danach.
- Icon der Seiten: `docs/store/icon.png` (selbst gezeichnet; das ChatGPT-Logo nicht – Modrinth erlaubt keine KI-Bilder auf der Seite).
- Galerie: nur echte Screenshots aus dem Spiel (`site/assets/media` ist KI-Kunst und darf nicht hinein).
- KI-Hinweis ehrlich angeben (Modrinth §6); eine Ablehnung ist möglich.

## Stand (4.12.2026)

| Plattform | Stand |
|---|---|
| **Modrinth** | Projekt `skyglass` (Konto Glasswright), Version 5.0 (26.2-Store-Jar), Icon, Banner + 7 Galerie-Bilder, alle Hinweise - **eingereicht, "Under review"** |
| **CurseForge** | Projekt "SkyGlass", Nummer 1850953 (das Konto hat schon "ThePrisons" - nicht anfassen), Datei "SkyGlass 5.0 (Fabric 26.2)", Logo, 8 Bilder mit Titel und Beschreibung - **Status "New"**, wartet auf einen Moderator. Dort entschieden: Weitergabe an Dritte erlaubt, Kommentare aus. Als Abhängigkeit nur Fabric API (Pflicht) und Mod Menu (optional): die Suche nimmt dort nur Projekt-Nummern (Fabric API 306612, Mod Menu 308702) |

Bilder der Seiten: `docs/store/gallery/` (aus `docs/store/gallery.html` und `banner.html` gerendert - echte Screenshots des Besitzers
aus `docs/store/raw/`, zugeschnitten auf dunklem Grund; nichts erzeugt). Dateien hochladen kann nur der Besitzer: das Browser-Fenster
lässt keine Dateiauswahl zu. CurseForge lehnt Benutzernamen mit "ass" ab (also auch "Glasswright"); beim Projektnamen "SkyGlass"
nicht.

**Dateien auf CurseForge (7.12.2026):** "SkyGlass 5.4 (Fabric 26.2)" am 7.12. hochgeladen und freigegeben (5.3 gab es dort nicht, ihre Neuheiten stehen im Text von 5.4), davor 5.2 und 5.0 für
26.2; für 26.3 liegt dort noch 5.0. Das Formular übernimmt die Angaben der letzten Datei; der Text geht als formatierter Text in den Editor (vorher "WYSIWYG"
wählen), die Jar zieht der Besitzer hinein.

**26.3:** auf CurseForge am 4.12.2026 als zweite Datei hochgeladen - "SkyGlass 5.0 (Fabric 26.3)", Release, auf Wunsch des Besitzers,
**obwohl 26.3 nie gestartet wurde** (die 26.2-Datei ist dort seit 4.12. "Approved"). Auf Modrinth am selben Tag als Version
`5.0+mc26.3` angelegt (Release, Game version 26.3, dieselben fünf Abhängigkeiten); das Projekt war da noch "Under review".

**26.4 (seit 8.12.2026 gebaut, noch nirgends hochgeladen):** eine eigene Datei wie 26.3 – "SkyGlass <Version> (Fabric 26.4)", Game version 26.4, Jar
`skyglass-<Version>+mc26.4.jar`; auf Modrinth Version number `<Version>+mc26.4`. **Erst, wenn der Besitzer sie einmal gespielt hat**, und auf sein Wort. Am
8.12. fand die Suche "skyblock" auf CurseForge für 26.4 noch keine einzige Mod: wer dort zuerst steht, wird gesehen. Dann auch unten bei den Anforderungen die Versionen nennen,
die es wirklich gibt.

## Modrinth

**Wo:** modrinth.com → anmelden **(er)** → oben rechts „+“ → *Create a project*.

### 1. Create a project
| Feld | Wert |
|---|---|
| Name | `SkyGlass` |
| URL | `skyglass` (falls vergeben: `skyglass-mod`) |
| Visibility | Public (sichtbar wird es erst nach der Prüfung) |
| Summary | `All-in-one Hypixel SkyBlock mod in one calm glass look: HUD, menus, markets, trackers, helpers for every island.` |

### 2. General (Settings → General)
| Feld | Wert |
|---|---|
| Icon | `docs/store/icon.png` (512 × 512, selbst gezeichnet) |
| Client-side | Required |
| Server-side | Unsupported |

### 3. Tags
| Feld | Wert |
|---|---|
| Categories | Utility · Game Mechanics · Decoration (höchstens 3 als „featured“: Utility zuerst) |

### 4. Description
Der Text aus „Beschreibung“ unten (Markdown).

### 5. License
| Feld | Wert |
|---|---|
| License | MIT License |

### 6. Links
| Feld | Wert |
|---|---|
| Issue tracker | `https://github.com/Noxtryn/SkyGlass/issues` |
| Source code | `https://github.com/Noxtryn/SkyGlass` |
| Wiki | leer |
| Discord | leer (oder seine Einladung) |

### 7. Gallery
Echte Screenshots, je mit Titel: HUD in the Dwarven Mines · Storage · Auction House · Bazaar · Settings · SkyBlock menu with
SkyGlass Icons · SkyGlass AI · Diana. Eins als „Featured“.

### 8. Version (Versions → Create a version)
| Feld | Wert |
|---|---|
| Datei | `dist/<Version>/modrinth-curseforge/skyglass-<Version>+mc26.2.jar` |
| Version number | `5.0` |
| Version title | `SkyGlass 5.0` |
| Release channel | Release |
| Loaders | Fabric |
| Game versions | 26.2 |
| Environment | Client |
| Dependencies | Fabric API – Required · Mod Menu – Optional |
| Changelog | Abschnitt `## 5.0` aus `CHANGELOG.md`, ohne die Zeilen zu ESP |

Die 26.3-Jar wird später eine **eigene Version** derselben Seite: Version number `5.0+mc26.3`, Game versions 26.3.

### 9. Moderation
Unter *Moderation* die Liste abhaken und **Submit for review (er)**. Hinweis an die Prüfer (Feld „Message“, falls gefragt):

> This is the store edition of SkyGlass: it contains no ESP and never draws anything through walls (the build checks the jar for
> that). The full edition with ESP is only on GitHub. Large parts of the code were written with AI assistance; all gallery images are
> real in-game screenshots. Online features are opt-in and described in the description and in PRIVACY.md.

## CurseForge

**Wo:** curseforge.com → anmelden **(er)** → authors.curseforge.com → *Create a project* → Minecraft → **Mods**.

### 1. Projekt
| Feld | Wert |
|---|---|
| Project name | `SkyGlass for Hypixel SkyBlock` (bis 7.12.2026 `SkyGlass`), Slug `skyglass` |
| Summary | wie bei Modrinth |
| Description | der Text unten (der Editor nimmt Markdown; sonst als formatierter Text einfügen) |
| Logo | `docs/store/icon.png` (quadratisch, mindestens 400 × 400) |
| Main category | Utility & QoL |
| Additional categories | Map and Information · Addons > Skyblock (seit 7.12.2026) |
| License | MIT License |
| Source | `https://github.com/Noxtryn/SkyGlass` |
| Issues | `https://github.com/Noxtryn/SkyGlass/issues` |
| Wiki | leer |
| Allow mod distribution (in Modpacks) | Ja |

### 2. Datei (Files → Upload file)
| Feld | Wert |
|---|---|
| Datei | `dist/<Version>/modrinth-curseforge/skyglass-<Version>+mc26.2.jar` |
| Display name | `SkyGlass 5.0 (Fabric 26.2)` |
| Release type | Release |
| Changelog | wie bei Modrinth (Typ: Markdown) |
| Game version | 26.2 |
| Modloader | Fabric |
| Java version | Java 25 |
| Environment | Client |
| Related projects | Fabric API – Required dependency · Mod Menu – Optional dependency |

### 3. Bilder
Dieselben echten Screenshots. Ein Bild, das kein Screenshot ist, braucht einen sichtbaren Hinweis – besser gar keins.

## Beschreibung (Englisch, für beide)

**Auf den Seiten noch nicht eingetragen (8.12.2026):** der Punkt „Beside the mods you have“. Er gehört zur ersten Version nach 5.4; vorher stimmt er nicht.

```markdown
**SkyGlass** brings all of Hypixel SkyBlock into one calm glass look - one mod instead of four.

## What you get

- **Screen:** a scoreboard that sorts itself, a quiet tab list, health and mana bars, a chat with channels and without spam.
- **Markets:** the Auction House and the Bazaar as glass windows - the price under every offer, a comparison card, your inventory
  beside it, a search that remembers.
- **Items and storage:** every backpack and Ender Chest page in one view, wardrobe and equipment at a glance, item prices and
  Accessory Power where you look.
- **Mining, fishing, farming, foraging, combat:** commissions with the way there, bite timer, visitors and pests, tree progress,
  slayer sessions with cost and profit.
- **Diana and events:** the next burrow, party waypoints, loot and profit, reminders before an event starts.
- **Money making:** one card for what you grind right now, with coins per hour and your own goal.
- **SkyGlass Icons:** more than 120 icons for SkyBlock's menus, as their own resource pack.
- **Planner:** an Ironman planner and a forge planner that start from what you own. SkyAttribute and SkyForge are inside.
- **SkyGlass AI (optional):** ask in your own words; it reads your SkyBlock profile, looks things up, shows every step, and can change
  the mod's settings for you - each change with Undo.
- **Beside the mods you have:** SkyHanni, Skyblocker, SkyOcean, Feesh … SkyGlass sees what they already show, asks once and leaves it to
  them. Nothing is there twice, and you lose nothing you are used to.
- **One settings app:** type `/sg`. Every option stands in one place, and a search finds it.

Made on Ironman: nothing assumes that you buy from the Bazaar. Frames first: cards show only on their island.

## This edition

This is the store edition. **It contains no ESP and draws nothing through walls, and it automates nothing.** Hypixel approves no
mod; use of any mod there is at your own risk.

## What it sends

- **Online features** (roles, SkyGlass chat, name looks) are **off until you say yes at the first start**: then the SkyGlass service
  gets your Minecraft name and id (confirmed by Mojang - your session never leaves the game), your play time with the mod, the look of
  your name, the lines you write in the SkyGlass chat and, if you share it, your Diana numbers and the names of what you wear.
- **SkyGlass AI** asks before your first question: then your question, the chat, a screenshot if you attach one and - if enabled -
  what the mod sees of your game and your SkyBlock profile go to the SkyGlass service and to the AI model that answers (an open
  model at Cloudflare or Groq, or Claude by Anthropic). Optional voice
  input and read-aloud use Cloudflare and Microsoft Azure.
- Item data and prices are downloaded from public sources (hysky.de, Hypixel's public API, GitHub).

Everything in detail: [PRIVACY.md](https://github.com/Noxtryn/SkyGlass/blob/main/PRIVACY.md).

## Requirements

Minecraft 26.2 · Fabric Loader 0.20.1 or newer · Fabric API · Java 25.

## Credits and licence

MIT. Item and game data from the NotEnoughUpdates-REPO, the SkyHanni-REPO and SkyblockRepo (MIT), farming weight from Elite's
farming-weight (MIT), rare-catch data from Feesh (Apache-2.0), letters: Russo One by Jovanny Lemonad (SIL OFL 1.1). Contains AI-generated content: large parts of the code were written with AI assistance.
Not affiliated with Hypixel Inc., Mojang or Microsoft.
```
