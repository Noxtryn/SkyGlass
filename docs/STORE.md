# Die Store-Ausgabe (Modrinth, CurseForge)

Seit 4.27 kommen aus einem Code zwei öffentliche Ausgaben: **GitHub** (wie bisher) und **Store**. Sein eigener Build (mit
`src/private`) ist die GitHub-Ausgabe plus die privaten Teile.

```
gradlew build -Pstore=modrinth -PcloudUrl=https://…     ->  build/libs/skyglass-soft-<version>-modrinth.jar
gradlew build -Pstore=curseforge -PcloudUrl=https://…   ->  build/libs/skyglass-soft-<version>-curseforge.jar
node tools/build/all.mjs --cloud https://…               ->  alle Ausgaben nach dist/<version>/ (docs/WORKFLOW.md)
```

## Was anders ist

| | Store |
|---|---|
| ESP / Soft-Cheats | aus, nicht entsperrbar, Einstellungen unsichtbar. Erz-, Mineshaft-, Dungeon-, Safari-, Pilz- und Frozen-Treasure-ESP sowie alle Glows sind leere Klassen |
| Durch Wände | nie: `src/store/.../GizmoInstanceMixin` nimmt „immer oben“ nie an – auch für Wegpunkte, Burrow-Marken und die Werkzeuge in der Jar |
| Updater | keiner; die Plattform aktualisiert |
| Online (Rollen, SkyGlass-Chat, Namens-Looks) | erst nach der Frage beim ersten Start (`StoreWelcome`); die KI fragt wie immer vor der ersten Frage |
| Beschreibung in `fabric.mod.json` | ohne ESP |
| Ghosts | ein neuer Spieler sieht sie wie bei Hypixel (`Edition.start`), ein Aussehen kann er wählen |

**Ehrlich:** Funktionen, die gemischt sind (z. B. Slayer, Ghosts, Foraging), enthalten noch Code ihrer ESP-Teile. Er läuft nie
(`world/Soft` sagt immer „gesperrt“, der Zeichen-Block fehlt, nichts kann glühen oder durch Wände erscheinen), steht aber in der Jar,
ebenso die Texte der versteckten Einstellungen.

## So wird gebaut

- `// #full` … `// #end` im gemeinsamen Code: fehlt in der Store-Ausgabe.
- Jede Datei in `src/store/java` ersetzt die gleichnamige aus `src/main/java`.
- Der Build prüft die Jar (`verifyStore`) und bricht ab, wenn private Teile, der Updater, Glow-Mixins oder eine nicht ersetzte Klasse
  darin sind. GitHub Actions baut und prüft sie bei jedem Push; sie hängt **nie** an einem GitHub-Release (der Updater darf dort nur die
  volle Jar finden).

## Regeln der Plattformen (gelesen 4.12.2026)

- **Modrinth** (Stand 13.8.2026): §3 keine Cheats, nichts, was durch Blöcke sehen lässt – erfüllt die Store-Ausgabe. §1.11 Daten an
  fremde Server nur mit klarer Offenlegung – Text unten. §6.1 Kennzeichnung „Contains AI-generated content“. **§6.2: Projekte, die ganz
  oder überwiegend KI-Ausgabe sind, dürfen nicht öffentlich erscheinen, und keine KI-Bilder auf der Projektseite.** Der Code dieser Mod
  ist zum großen Teil mit KI geschrieben: eine Ablehnung ist wahrscheinlich. Nicht verschweigen. Vor dem Hochladen dort nachfragen.
- **CurseForge** (Stand 22.10.2026): keine eigene Cheat-Regel (EULA/Nutzungsbedingungen gelten), Bilder, die täuschen könnten, brauchen
  einen sichtbaren Hinweis, fremde Inhalte brauchen Erlaubnis, keine externen Download-Links für Dateien.

## Offen vor dem Einreichen (er)

1. Screenshots **aus dem Spiel** (keine KI-Bilder).
2. Herkunft der Ghost-Texturen klären oder das Ghost-Paket aus der Store-Jar nehmen.
3. Die Store-Jar einmal selbst im Spiel testen (eigene Instanz ohne die volle Jar).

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
  your game and your SkyBlock profile. Answers come from Claude by Anthropic through the author's service. Optional voice input and
  read-aloud use Cloudflare and Microsoft Azure.
- Item data, prices and similar lists are downloaded from public sources. Details: PRIVACY.md.

**License:** MIT. **Source:** https://github.com/Noxtryn/SkyGlass

**Disclosure:** Contains AI-generated content - large parts of the code were written with AI assistance.
