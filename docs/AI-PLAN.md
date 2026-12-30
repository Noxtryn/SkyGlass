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
| Stimme / Mikrofon | **erst ohne Stimme**: das Pet hört auf Text („hey <Name> …“ im Chat-Feld oder Taste); **seit 30.11. AI 10**: Push-to-talk, Sprache zu Text im Dienst (Workers AI Whisper), Vorlesen mit Stimme vom Dienst |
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
in SkyGlass `ai.AiTools`. Einstellungen: Abschnitt **AI Tools** mit drei Apps (Symbole 20–22 in `tools/icons/symbols.py`), Seiten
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

### AI 10 – Sprachassistent im Pet (Plan 30.11.2026, Wunsch des Besitzers: „implementiere und plane nun den sprachassistent im pet“)
**Entschieden (Besitzer, 30.11.2026):** Sprache zu Text **im Dienst** über Cloudflare Workers AI (Whisper), Vorlesen **mit einer Stimme
vom Dienst**, Grenze: eine Sprach-Frage zählt bei den **20 Chat-Fragen**, dazu höchstens **15 s je Aufnahme** und **40 Aufnahmen am Tag**
(auch reine Befehle wie „öffne Storage 2“). Statt Weckwort/Vosk (alter Plan) gilt Push-to-talk.

**Abwägung Sprache zu Text** (warum der Dienst):
| | Dienst (Workers AI Whisper) ✔ | Lokal (Vosk) | Groq Whisper |
|---|---|---|---|
| Kosten | ca. 0,05 Cent je Minute (Cloudflare-Konto, kein neuer Schlüssel; täglich frei: 10.000 Neurons) | 0 | 0 im Free-Plan, Minuten-Grenzen |
| Datenschutz | Ton nur bei gedrückter Taste, geht an den Dienst und Cloudflare, wird nicht gespeichert, keine Protokolle | nichts verlässt den PC | Ton geht zu Groq |
| FPS | 0: Aufnahme liest je Tick ein paar KB, WAV und Senden im Hintergrund | Erkennen kostet CPU (eigener Thread) | 0 |
| Größe/Qualität | nichts in der Jar, gutes Deutsch, Wort-Hinweise (SkyBlock-Wörter, Pet-Name) | ca. 50 MB Modell je Sprache + Native-Lib, schwach bei SkyBlock-Wörtern | gut |

**Regeln:** kein Dauer-Mithören, kein Weckwort; das Mikrofon ist nur offen, **solange die Taste gedrückt ist** (höchstens 15 s), und
dann ist ein **roter Aufnahme-Punkt** am Pet zu sehen (mit Sekunden). Aus ist Standard: erst der Schalter „Voice“ (= Einwilligung, mit
Datenschutz-Text) öffnet das Mikrofon überhaupt. Ton wird nie auf die Platte geschrieben. Antworten nur in der Sprechblase und in
`/sg ai`, nie als Chatzeile. Befehle wie beim Text-Weg (`PetCommands`, einer, auf Wort, nie Klicks).

#### AI 10.1 – Push-to-talk und Sprache zu Text ✔ (30.11.2026, nach 3.0 in `## Next`)
- Mod: `ai.PetVoice` – Taste „Talk to the pet“ (Settings > Keys, `@petTalk`, Standard ohne Taste), Aufnahme über OpenAL-Capture
  (LWJGL, in Minecraft dabei; 16 kHz mono), solange gehalten (kürzer als 0,4 s = verworfen, 15 s = Schluss), nur ohne offenes Menü.
  Danach WAV im Speicher → `POST /v1/voice` im Hintergrund → Text → `AgentPet.heard(text)`: Befehl aus der Liste oder Frage an SkyGlass AI
  (wie „hey <Name> …“). Pet: Stimmung „Zuhören“, roter Punkt + Sekunden, danach „„<gehörter Satz>““ kurz in der Blase.
- Einstellungen (SkyGlass AI > Agent Pet): „Voice (push to talk)“ aus/an mit Hinweis, was gesendet wird; „Talk to the pet“ bei Keys.
- Dienst: `src/voice.js`, `POST /v1/voice?install=&mod=&lang=` (Rohdaten `audio/wav`, ≤ 600 KB ≈ 15 s), Workers AI
  `@cf/openai/whisper-large-v3-turbo` mit Sprache und Wort-Hinweis; Grenzen 40 / 80 / 2000 („voice-“, eigene Zähler, `voiceEnabled`),
  Antwort `{text, left}`; ohne Text zählt die Aufnahme nicht. `wrangler.toml` bekommt `[ai] binding = "AI"`. `PRIVACY.md` im Repo.
- Ausrollen: Besitzer (`npx wrangler deploy` in `SkyGlass-Cloud`).

#### AI 10.2 – Antwort vorlesen ✔ (30.11.2026, 3.1)
**Entschieden (Besitzer):** Microsoft Azure Speech (Workers AI hat nur englische/spanische Stimmen, per `wrangler ai models` geprüft),
gelesen wird nur die Sprechblase. Gebaut:
- Dienst: `src/speak.js`, `POST /v1/speak {install, mod, lang, text}` → `audio/wav` (24 kHz mono, `riff-24khz-16bit-mono-pcm`),
  Kopfzeile `X-Left`; Stimmen `de-DE-SeraphinaMultilingualNeural` / `en-US-AvaMultilingualNeural` (`node tools/admin.mjs speak voice
  de <Stimme>`), Grenzen 40 / 80 / 2000 („speak-“), Fehler des Anbieters zählen nicht. Geheimnis `AZURE_SPEECH_KEY`, Gebiet
  `AZURE_SPEECH_REGION` in `wrangler.toml`; ohne Schlüssel 503 (das Pet bleibt dann still). Kosten: 500.000 Zeichen im Monat gratis.
- Mod: `ai.PetSpeech` – nach einer Antwort die Blase (≤ 150 Zeichen) an `/v1/speak`, Wiedergabe über eine OpenAL-Quelle (am Hörer,
  Lautstärke: eigener Regler „Voice volume“, Standard 80 %, mal Gesamtlautstärke – „Voice/Speech“ steht oft auf 0), Blase bleibt, solange es spricht, Mund bewegt sich bei Effects Voll; Taste „Talk to the pet“, Welt
  verlassen oder Schalter aus = Stopp. Schalter „Read answers aloud“ (Standard aus). Tests `PetSpeechTest`, `speak.test.mjs`.

#### AI 10.3 – Grenzen und Rückmeldung sichtbar
- „Voice left today“ in den Einstellungen (`/v1/status` → `voice.left`), freundliche Blase bei Grenze/aus/kein Mikrofon
  (macOS: Hinweis auf die Mikrofon-Freigabe), Admin `node tools/admin.mjs voice …` (an/aus, Grenzen).
- ✔ (30.11.2026, 3.1, Besitzer: „es soll noch besser werden“ → Folgefragen) Kurze Folgefragen: Stimme und „hey <Name> …“ hängen an den
  letzten Pet-Chat an (letzte Änderung höchstens 2 Minuten alt, nicht gelöscht; `AgentPet.followUp`), statt immer einen neuen Chat zu öffnen.

#### AI 10.4 – Das Pet findet Items ✔ (30.11.2026, 3.1, Besitzer: „hey glassy lege mir mein figstone splitter aus der storage ins inventar“)
- `PetCommands.find` erkennt „hol/leg/gib/bring/get/fetch … <Item> [aus der Storage/den Sacks] [ins Inventar]“ und „wo ist/finde/
  where is …“ (Menge vorne, „mich“ = Warp bleibt Warp). `ai.PetFind` sucht nach Namen (Tippfehler bis 1–2 Buchstaben) in Inventar,
  gesehenen Storage-Seiten (`PageStore` ec:/bp:) und Sacks (`Sacks.stored`). Storage: `/ec n` bzw. `/bp n`, das Item markiert
  (`StorageOverlay.search`, sonst `MenuSearch.preset`); Sacks: ein `/gfs <ID> <n>` nur bei „hol“ (ohne Zahl höchstens 64); Inventar:
  nur Bescheid. **Nie Klicks** – ins Inventar zieht der Spieler selbst (Automatisierung ist auf Hypixel verboten, harte Regel).
  Nichts gefunden und kein Ort genannt → Frage an SkyGlass AI. Tests `PetFindTest`.

#### AI 10.5 – Prüfen
- Tests: WAV-Kopf, Grenzen im Dienst (`service.test.mjs`), Ablauf Taste → Text → Befehl/Frage (`PetCommandsTest`), Datenschutz-Text.

### AI 12–18 – „Brain“: die KI als SkyBlock-Experte ✔ (30.11.2026, 3.1, Plan und Stand in `docs/AI-BRAIN.md`)
- Dienst: Werkzeuge (Wiki, Items, Preise, Bingo, Modrinth, Profil, Routen, SkyGlass-Hilfe), Wissensbasis, Markdown; Mod: formatierte
  Antworten, Routen laden, Kontext aus dem Spiel, Werkzeuge der Mod (SkyForge, SkyAttribute, Items) mit Knopf „Apply“.

### AI 11 – Prüfen, Doku, Release
- Tests (Regeln, Befehls-Liste, Chat-Format, Dienst), Vorschau-Bilder, Changelog. Release nur auf Wort des Besitzers.
