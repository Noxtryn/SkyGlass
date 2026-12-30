# Die zwei Ausgaben: cheat und legit

Seit 6.0 kommen aus einem Code genau zwei Ausgaben, je Minecraft-Version eine Jar. Der Name sagt beides.

| Datei | AutoTools | ESP / Soft-Cheats | wohin |
|---|---|---|---|
| `skyglass-<v>+mc26.2-cheat.jar` | ja (`src/private`) | ja | GitHub |
| `skyglass-<v>+mc26.3-cheat.jar`, `…+mc26.4-cheat.jar` | nein | ja | GitHub |
| `skyglass-<v>+mc26.2-legit.jar`, `…26.3…`, `…26.4…` | nein | nein | GitHub |
| `skyglass-<v>+mc26.2.jar`, `…26.3.jar`, `…26.4.jar` | nein | nein | Modrinth, CurseForge: **dieselbe Datei** wie `-legit`, nur ohne das Wort |

```
tools/build_all.sh                     ->  dist/<version>/github und dist/<version>/modrinth-curseforge
gradlew build -Pmc=26.3 -Pedition=legit -PcloudUrl=https://…   ->  eine einzelne (ohne -Pedition: cheat)
```

Prüfsummen-Dateien (`.sha256`) gibt es im Release nicht mehr. Der Updater nimmt die Prüfsumme, die GitHub selbst zu jeder Datei nennt.

## Was in legit fehlt

| | legit |
|---|---|
| ESP / Soft-Cheats | nicht vorhanden, Einstellungen unsichtbar. Erz-, Mineshaft-, Dungeon-, Safari-, Pilz- und Frozen-Treasure-ESP sowie alle Glows sind leere Klassen; `dungeon/BossEsp` (Leuchten der Guardians, Ringe für TNT und Tränke) und `dungeon/LividEsp` (Bögen für nahe Schatten, DODGE, sein Platz, Zielpunkt für den Bogen) fehlen ganz |
| Durch Wände | nie: `src/legit/.../GizmoInstanceMixin` nimmt „immer oben“ nie an – auch für Wegpunkte, Burrow-Marken und die Mods in der Jar |
| **Automatik (seit 6.0)** | nichts handelt von selbst: kein gehaltener Angriff (`HoldAttack`), kein Nachfüllen aus den Säcken (`MiningRefill`), kein zweiter Warp-Versuch (`WarpRetry`), keine automatischen Party-Zeilen und -Antworten (`PartyCatch`, `DianaParty`), keine von selbst angenommene Einladung (`PartyBoard`), keine Lauf-Hilfe zum Beach Ball (`seal/BallWalk` und seine beiden Mixins fehlen ganz; Ring, Bahn und Karte sind Anzeige und bleiben) |
| Updater | keiner; die Plattform aktualisiert, auf GitHub von Hand |
| Online (Rollen, SkyGlass-Chat, Namens-Looks) | erst nach der Frage beim ersten Start (`StoreWelcome`); die KI fragt wie immer vor der ersten Frage |
| Ghosts | ein neuer Spieler sieht sie wie bei Hypixel (`Edition.start`), ein Aussehen kann er wählen |

**Maßstab** (Hypixel „Allowed Modifications“, 22.12.2026 über Suchergebnisse gelesen, die Seite selbst lässt sich nicht automatisch abrufen):
verboten ist, was eine Spielhandlung automatisiert (Makros, Auto-Klicker, Zielhilfen), was verändert, wie der Client mit dem Server spricht,
und was Verborgenes zeigt. Es gibt keine vollständige Liste und keine Freigabe auf Anfrage.

**Bewusst geblieben (Grauzone):** Tasten für Harp und Schokoladenfabrik (ein Tastendruck = ein Klick), Löser, die nur markieren (Terminals,
Rätsel), Helligkeit, Klick-Sperren für geschützte Items, Farm-Tasten (eine Taste = eine Aktion). Wer ganz sicher gehen will, schaltet sie aus.

**Ehrlich:** Gemischte Funktionen (z. B. Slayer, Ghosts, Foraging) enthalten noch Code ihrer ESP-Teile. Er läuft nie (`world/Soft` sagt immer
nein, der Zeichen-Block fehlt, nichts kann glühen oder durch Wände erscheinen), steht aber in der Jar, ebenso die Texte versteckter Einstellungen.

## So wird gebaut

- `// #full` … `// #end` im gemeinsamen Code: fehlt in legit.
- Jede Datei in `src/legit/java` ersetzt die gleichnamige aus `src/main/java`.
- Einstellungen, die legit nicht hat, stehen auch in `Edition.WITHOUT` (die Frage nach anderen Mods lässt sie dann aus).
- `verifyStore` prüft die legit-Jar und bricht ab, wenn private Teile, der Updater, Glow-Mixins, Automatik oder eine nicht ersetzte Klasse darin sind.
- **26.2-cheat im Release:** die AutoTools liegen nicht im Repo, GitHub kann diese Jar nicht bauen. Sie wird hier gebaut, auf den Zweig
  `prebuilt-v<version>` gelegt, und `release/prebuilt.sha256` im getaggten Stand nennt ihre Prüfsumme. Der Release-Lauf nimmt nur genau diese Datei.
- `tools/build_all.sh` bricht ab, wenn SkyAttribute oder SkyForge in `libs/nested` (andere Versionen: `libs/nested/mc<version>`) oder für 26.2
  `src/private` fehlen, und prüft danach jede Jar: SkyAttribute und SkyForge in jeder, in 26.2-cheat die AutoTools (jede dort angemeldete Klasse
  muss in der Jar sein).

## Regeln der Plattformen (gelesen 4.12.2026)

- **Modrinth** (Stand 13.8.2026): §3 keine Cheats, nichts, was durch Blöcke sehen lässt – erfüllt legit. §1.11 Daten an
  fremde Server nur mit klarer Offenlegung – Text unten. §6.1 Kennzeichnung „Contains AI-generated content“. **§6.2: Projekte, die ganz
  oder überwiegend KI-Ausgabe sind, dürfen nicht öffentlich erscheinen, und keine KI-Bilder auf der Projektseite.** Der Code dieser Mod
  ist zum großen Teil mit KI geschrieben: eine Ablehnung ist wahrscheinlich. Nicht verschweigen. Vor dem Hochladen dort nachfragen.
- **CurseForge** (Stand 22.10.2026): keine eigene Cheat-Regel (EULA/Nutzungsbedingungen gelten), Bilder, die täuschen könnten, brauchen
  einen sichtbaren Hinweis, fremde Inhalte brauchen Erlaubnis, keine externen Download-Links für Dateien.

## Offen vor dem Einreichen (er)

1. Screenshots **aus dem Spiel** (keine KI-Bilder).
2. Herkunft der Ghost-Texturen klären oder das Ghost-Paket aus der legit-Jar nehmen.
3. Die legit-Jar einmal selbst im Spiel testen (eigene Instanz ohne die volle Jar).

## Projektseite (Englisch, zum Kopieren)

**Title:** SkyGlass
**Summary:** An all-in-one Hypixel SkyBlock mod in one calm glass design.

**Description:**

SkyGlass brings Hypixel SkyBlock's information into one consistent, quiet interface: a clean scoreboard and tab list, chat tools,
item prices and tooltips, storage, wardrobe and market views, trackers and planners (including Ironman goals and the forge),
helpers for mining, farming, fishing, foraging, events and the Crimson Isle, waypoints and routes, and an optional AI assistant.
SkyAttribute and SkyForge are included. Minecraft 26.2, Fabric.

This edition contains no ESP and draws nothing through walls. It does not automate anything. Use of any mod on Hypixel is at your own
risk.

**What it sends (all optional parts ask first):**

- Online features (off until you say yes at the first start): your Minecraft name and id, confirmed by Mojang (your session token never
  leaves the game), your play time with the mod, your role's name look, chat lines you send to the SkyGlass chat, and - if you share it -
  your Diana numbers and the names of what you wear.
- SkyGlass AI (asks before the first question): your question, the chat, an attached screenshot and, if enabled, what the mod sees of
  your game and your SkyBlock profile. Answers come from an open model at Cloudflare or Groq, or from Claude by Anthropic, through
  the author's service. Optional voice input and
  read-aloud use Cloudflare and Microsoft Azure.
- Item data, prices and similar lists are downloaded from public sources. Details: PRIVACY.md.

**License:** MIT. **Source:** https://github.com/Noxtryn/SkyGlass

**Disclosure:** Contains AI-generated content - large parts of the code were written with AI assistance.

## Proxy (22.12.2026)

Den SOCKS5-Proxy (Knopf im Titelmenü) gibt es nur in cheat, für alle drei Minecraft-Versionen. In legit fehlen Klassen, Mixins und Knopf (`cheatOnly` in
`build.gradle`, geprüft in `verifyStore`). Aufbau: `docs/CLIENT-PLAN.md`.
