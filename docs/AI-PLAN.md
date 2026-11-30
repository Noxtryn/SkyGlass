# SkyGlass AI – Plan (Stand 30.11.2026)

Wunsch des Besitzers (30.11.2026): ein KI-Assistent für **alles in SkyBlock** in SkyGlass, eine Kategorie **„AI Tools“**, in der
**SkyAttribute** (Shards) und **SkyForge** (Forge) als eigene Kategorien stecken, ein **komplettes Chat-System** (Chats, Bilder,
Projekte; der SkyGlass-Assistent sieht auch, was mit SkyAttribute und SkyForge geschrieben wurde), Anbindungen (Todos besprechen und
planen, „was muss ich für dieses Bingo machen und wie geht es am schnellsten“, „wie bekomme ich X“), und ein **Agent Pet** unten rechts
(leise lebendige Bewegung wie Atmen, Name frei wählbar, „Hey <Name> …“, kann einen Chat anlegen oder dich hinführen, z. B. „öffne Storage
Seite 2“; später reden). Das normale SkyBlock-Pet-Widget wandert dafür nach rechts direkt über das Scoreboard.

**Dienst:** seit 30.11.2026 im eigenen Ordner `SkyGlass-Cloud` neben `skyglass-src` (früher `SkyAttribute/cloud`); Worker-Name und
Adresse bleiben `skyattribute-cloud`. Alle Verweise unten auf `SkyAttribute/cloud` meinen diesen Ordner.

## Entscheidungen (Besitzer, 30.11.2026)

| Frage | Entscheidung |
|---|---|
| Stimme / Mikrofon | **erst ohne Stimme**: das Pet hört auf Text („hey <Name> …“ im Chat-Feld oder Taste), Stimme in einer späteren Phase |
| Wissen | Claude (Sonnet 5.5, über den vorhandenen Cloud-Dienst) **mit Websuche**, **20 Fragen je Tag und Spieler** für den freien Chat |
| Einbau SkyAttribute/SkyForge | **in der SkyGlass-Jar mitgeliefert** (Fabric jar-in-jar); die Einzel-Jars gibt es weiter |
| Befehle des Pets | **ja, einzelne Befehle auf das Wort des Spielers**: nur Öffnen-Befehle aus einer festen Liste (Storage/Ender Chest, Backpack, Warp, Menüs), genau einer je Satz, sichtbar im Verlauf, nie von selbst, nie wiederholt, nie Klicks in Menüs |
| Kosten | Schlüssel nur im Dienst (`ANTHROPIC_KEY`), nie in einer Jar; Websuche ca. 1 Cent je Suche, freie Antwort ca. 1–3 Cent |

## Regeln, die gelten bleiben

- SkyGlass zeichnet über `Glass`/`GlassKit`, Farben aus `gui/Theme`, keine Chatzeilen von SkyGlass (Antworten des Assistenten stehen im
  eigenen Chat-Fenster, nicht im Minecraft-Chat), Effects Aus/Minimal/Voll (das Pet atmet bei „Aus“ nicht).
- Keine neuen HUD-Karten außer dem Pet selbst (ausdrücklicher Wunsch); keine Automatisierung, keine Klicks, keine Pakete.
- Jede neue Funktion, die auch für SkyAttribute/SkyForge passt, kommt dort auch hinein.
- Gearbeitet wird an SkyGlass erst, wenn keine andere Sitzung gerade daran arbeitet (am 30.11. lief „Commission path finder
  Anpassung“ mit ungespeicherten 2.6-Änderungen, u. a. an `PetHud`/`HudLayout`).

**Repos (30.11.2026):** `Noxtryn/SkyAttribute` und `Noxtryn/SkyForge` (öffentlich), `Noxtryn/SkyGlass-Cloud` (privat). SkyGlass' GitHub-Build
holt beide Mods an festen Commits (`.github/workflows/build.yml`, `ref:`) und legt sie in die eine Jar; Geheimnis `CLOUD_URL` nötig.

## Phasen

### AI 1 – SkyAttribute und SkyForge in SkyGlass (jar-in-jar), Kategorie „AI Tools“ ✔ (30.11.2026, SkyGlass 2.6)
Gebaut: `build.gradle` nimmt `libs/nested/skyattribute.jar` und `skyforge.jar` (nicht im Repo, tragen die Cloud-Adresse) nach
`META-INF/jars/`, `fabric.mod.json` bekommt `"jars"` beim Bauen; ohne sie baut und läuft SkyGlass wie vorher. Brücke: Fabric-Einstieg
`skyglass` in beiden Mods (`compat.SkyGlassBridge`, eine `Function<Object,Object>`: Screen → Dashboard, „name“/„version“/„chats“),
in SkyGlass `ai.AiTools`. Einstellungen: Abschnitt **AI Tools** mit drei Apps (Icons 20–22 in `tools/icons/apps.html`), Seiten
„SkyGlass AI“ (Öffnen, Fragen übrig, Einwilligung, Kontext an/aus) und je eine für SkyAttribute/SkyForge (Öffnen, Version).
- `build.gradle`: beide Jars als `include` (Fabric nested jars), feste Versionen; SkyGlass startet ohne sie genauso.
- Einstellungen-App: neue Kategorie **AI Tools** (eigenes Icon) mit drei Einträgen: **SkyGlass AI**, **SkyAttribute**, **SkyForge**
  (öffnen deren Dashboard). Tasten- und Befehls-Kollisionen prüfen (K, N, G, J, Dumps).
- Gemeinsames Wissen: eine kleine Brücke (Fabric-Entrypoint `skyglass-ai`), über die SkyGlass die Werkzeuge und Chats der beiden Mods
  findet, ohne ihren Code zu kennen.

### AI 2 – Chats speichern, für alle drei Mods ✔ (30.11.2026, SkyForge 0.16.1, SkyAttribute rc.7)
Gebaut: Format **„skyglass-chat“ v1** in `config/<mod>/chats/<id>.json`, Klassen `chat.ChatLog` + `chat.ChatStore` (in SkyForge und
SkyAttribute gleich, SkyGlass bekommt dieselben): `{"format":"skyglass-chat","version":1,"id":"20261130-153012-a1b2","mod":"skyforge",
"title":"…","project":"","created":ms,"updated":ms,"messages":[{"role":"user|assistant","text":"…","at":ms,"via":"rules|local|key|cloud",
"items":["ID",…]}]}` – `items` = Item-IDs (SkyForge) bzw. Shard-IDs (SkyAttribute); Leser ignorieren unbekannte Felder (später
`images`); IDs nur `[a-z0-9-]`; höchstens 400 Nachrichten, 6000 Zeichen je Text. Gespeichert wird je Nachricht (ganze Datei, atomar); der
letzte Chat kommt nach einem Neustart zurück, wenn er höchstens 24 Stunden alt ist (Text und Bilder, keine Knöpfe).
- Einheitliches Format: `config/<mod>/chats/<id>.json` (Titel, Zeit, Projekt, Nachrichten mit Text/Blöcken/Bild-Verweisen).
- SkyAttribute und SkyForge speichern ihre Chats darin (bisher nur im Speicher); SkyGlass liest sie (nur lesen) und zeigt sie in Projekten.

### AI 3 – Chat-System in SkyGlass ✔ (30.11.2026, SkyGlass 2.6)
Gebaut: `ai.AiScreen` (`/sg ai`): Seitenleiste mit neuem Chat, Suche, Projekten (`ai.Projects`, `config/skyglass/ai/projects.json`,
Zuordnung `mod/id`, auch für Chats von SkyA/SkyF) und Chats aller drei Mods (fremde nur lesen, mit Knopf zum Öffnen der Mod); Kopf mit
Projekt-Menü, Umbenennen, Löschen (zweiter Klick); Blasen, Quellen als Links, Bildschirmfoto (+, neuestes F2-Bild, als JPEG ≤ 1280 px
in `config/skyglass/chats/img/`), „Searching and thinking…“, Fragen übrig heute, Einwilligung beim ersten Mal (`aiConsent`). Dienst-Weg
`ai.AiCloud` (`/v1/chat`, Bild als `image` an der letzten Frage), `ai.ChatRequest` (Grenzen wie der Dienst), `ai.AiChats` (Zustand,
auch für das Pet). Tests `AiChatTest`, `ChatLogTest`.
- Fenster „SkyGlass AI“: Seitenleiste mit Chats und **Projekten** (Ordner; ein Projekt kann Chats aus allen drei Mods enthalten),
  neuer Chat, umbenennen, löschen, suchen.
- Nachrichten als Blasen mit Text, Listen, Item-Bildern, Knöpfen; **Bilder**: Screenshot anhängen (F2-Bild oder „aktuelles Bild“), lokal
  gespeichert, an Claude nur mit Einwilligung.

### AI 4 – Freier Chat im Cloud-Dienst (Claude mit Websuche) ✔ (30.11.2026, Dienst; Ausrollen: Besitzer)
Gebaut in `SkyAttribute/cloud`: `POST /v1/chat` (`src/chat.js`, Prüfung `validateChat`), Anfrage
`{"v":1,"install":"<32 hex>","mod":"2.6","app":"skyglass","context":"<≤1500>","messages":[{"role":"user","text":"…"},…]}` (≤12
Nachrichten, abwechselnd, letzte vom Spieler), Antwort `{text, sources:[{title,url}], searches, left, cut?}`; Fehler wie bei
`/v1/plan` (429 limit, 503 rate/busy/off, 504 timeout, 422 refused). Websuche `web_search_20260209` (höchstens 3), Anleitung im
Zwischenspeicher, Kontext der Mod dahinter, `pause_turn` bis zu zwei Mal, Frist 45 s, Rückgabe der Frage bei Ablehnung ohne Antwort.
Grenzen 20 / 40 / 1000 (Zähler „chat-“, getrennt), `GET /v1/status` zeigt `chat.left`. Admin: `node tools/admin.mjs chat …`.
- Neuer Weg `/v1/chat` für die App `skyglass`: Claude Sonnet 5.5 mit Websuche (Server-Werkzeug), Anleitung „Hypixel-SkyBlock-Experte,
  ehrlich, nennt Quellen, Ironman beachten“, Verlauf gekürzt, eigene Grenze **20 je Tag und Spieler** (getrennt von den 50 Plan-Fragen).
- Gegen Missbrauch: nur SkyBlock-Themen, feste Höchstlängen, Grenzen je Installation und Adresse.

### AI 5 – Anbindungen (Werkzeuge der Mods für die KI) – Teil 1 ✔ (30.11.2026)
Teil 1 gebaut: die Brücke kann `"context"` (SkyForge: Ziele, nächste drei Aufgaben, Slots; SkyAttribute: aktive Ziele, je höchstens
600 Zeichen), `AiCloud.context()` hängt das an, dazu den letzten Chat mit SkyAttribute und SkyForge (höchstens 7 Tage alt; Titel, letzte
Frage, letzte Antwort, kurz). Alles hinter dem Schalter „Send what SkyGlass knows“ (`aiContext`) und der Einwilligung; zusammen
höchstens 1500 Zeichen (Grenze des Dienstes). **Offen (Teil 2):** echte Werkzeuge mit Runden (Claude fragt die Mod, die Mod antwortet,
höchstens drei Runden) – braucht einen Umbau von `/v1/chat` (Fortsetzungs-Marke, damit eine Frage nur einmal zählt).
- Claude darf Werkzeuge der Mod aufrufen, die Mod führt sie lokal aus und schickt das Ergebnis zurück (höchstens drei Runden): Todos
  (lesen, vorschlagen → Apply), Items/Rezepte (NEU-Daten), Bestand, Forge-Plan (SkyForge), Shards (SkyAttribute), Insel, Profil.
- Der SkyGlass-Assistent sieht die Chats aus SkyAttribute und SkyForge (Zusammenfassung im Kontext, nur mit Einwilligung).

### AI 6 – Todos mit der KI ✔ (30.11.2026)
Gebaut: Anleitung im Dienst (Block „TODOS:“ mit „- Aufgabe“, „(daily)“ für tägliche, höchstens 8, keine schon offenen); die Mod löst ihn
aus der Antwort (`ai.AiTodos.split`), zeigt die Aufgaben mit Knopf „Add N todos to SkyGlass“ → `PlannerStore.todos` (ohne Doppelte),
„Undo“ nimmt genau diese wieder heraus (solange das Spiel läuft); die offenen Todos gehen als Kontext mit (höchstens 12, 400 Zeichen).
Tests `AiTodosTest`. Dienst-Änderung braucht `npx wrangler deploy`.
- Besprechen, planen, aufteilen: die KI schlägt Todos vor, Apply legt sie in SkyGlass an (Undo); tägliche Todos, Reihenfolge.

### AI 7 – Agent Pet (ohne Stimme) ✔ (30.11.2026)
Gebaut: Bilder des Besitzers (7, ChatGPT) → `tools/brand/pet-atlas.html` stellt sie frei (nur Weiß, das den Rand berührt) und richtet sie
gleich aus → `textures/gui/agent_pet.png` (6 Zustände à 256 px: Ruhe, Augen zu, Sprechen, Zuhören, Nachdenken, Freude; weich gefiltert),
Master 1024 px in `docs/brand/agent-pet/` (dazu die Pixel-Fassung). `ai.AgentPet`: unten rechts (HUD-Element „agentpet“, verschiebbar),
Atmen (Bauch ±1,8 %, 4 s) ab Effects Minimal, Blinzeln und leichtes Schwanken nur bei Voll, still bei Aus; Sprechblase aus Glas links
daneben. „hey <Name> …“ (oder „<Name>: …“) im Chat wird abgefangen (`ClientSendMessageEvents.ALLOW_CHAT`, nicht gesendet): leer → öffnet
SkyGlass AI; Befehl aus der Liste → ausführen; sonst Frage an SkyGlass AI in einem neuen Chat, Anfang der Antwort in der Blase.
Einstellungen: Agent Pet an/aus, Name (Standard „Glassy“, `PetNameScreen`), Größe. Tests `PetCommandsTest` (auch `forPet`).
- Unten rechts, eigenes Bild (ChatGPT-Prompts: docs/brand/AGENT-PET-PROMPTS.md, Eingang `brand-incoming/`), Name frei wählbar.
- Leise Bewegung: Atmen (Bauch hebt sich ~1,5 %, 4 s), Blinzeln, minimales Schwanken; Effects „Aus“ = still, „Minimal“ = nur Atmen.
- Aktivieren: Taste, Klick, oder „hey <Name> …“ im Chat-Feld (wird nicht an den Server geschickt). Kurze Sprechblase; längere Antworten
  öffnen einen neuen Chat.

### AI 8 – Befehle des Pets ✔ (30.11.2026)
Gebaut: `ai.PetCommands` – Ender-Chest-/Storage-Seite 1–9 (`/ec n`), Backpack 1–18 (`/bp n`), Menüs (storage, pets, wardrobe, sacks,
sbmenu, hotm, collection, skills, craft, trades, equipment, ec, bz, ah), Warps nur mit Reise-Wort (hub, home, garden, dungeon_hub,
mines, forge, deep, gold, barn, desert, park, spider, end), SkyGlass-Fenster (Einstellungen, Planer, SkyGlass AI, SkyForge,
SkyAttribute). Erkennung nur, wenn der ganze Satz ein Befehl ist (Fragen bleiben Fragen), genau einer, nie Klicks.
- Feste Liste: Ender-Chest-/Storage-Seite n, Backpack n, Warp <Ort>, SkyGlass-Seiten, Profil-Menüs. Erkennung durch die Regeln (de/en),
  das Modell darf nur aus dieser Liste wählen. Genau ein Befehl je Satz, sichtbar im Verlauf. Nie Klicks, nie wiederholt.

### AI 9 – Pet-Widget über das Scoreboard ✔ (30.11.2026)
Gebaut: `hud/PetHud` sitzt rechtsbündig direkt über dem Scoreboard (folgt dessen Platz über `HudLayout.last("board")`); ohne Board oben
rechts. Vom Spieler verschobene Plätze bleiben.
- Das SkyBlock-Pet-Widget (`hud/PetHud`) wandert nach rechts direkt über das Scoreboard (folgt dessen Höhe), damit unten rechts Platz
  für das Agent Pet ist. Erst wenn die 2.6-Arbeit der anderen Sitzung gespeichert ist.

### AI 10 – Stimme (später)
- Weckwort und Spracherkennung lokal (Vosk, de/en, offline), Antworten vorlesen; erst nach Entscheidung des Besitzers.

### AI 11 – Prüfen, Doku, Release
- Tests (Regeln, Befehls-Liste, Chat-Format, Dienst), Vorschau-Bilder, Changelog. Release nur auf Wort des Besitzers.
