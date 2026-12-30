# Übergabe: Stand des Projekts

> **6.6, 30.12.2026.** Nach den HUD-Optimierungen alle sechs Ausgaben erneut getestet und ohne Vorschau gebaut. Pro Minecraft-Version 1.299 Tests in cheat und 1.256 in legit bestanden. Die drei Tests für Erz-ESP entfallen in legit. Öffentlicher 26.2-Bau ohne private Teile und Paketprüfung aller sechs Jars fehlerfrei. Für CurseForge nur die drei umbenannten legit-Dateien verwenden.

> **FPS, 29.12.2026 nach der Sechserprüfung.** Stats und Scoreboard waren im Spiel die teuersten Karten. `StatsCard` hält ruhende Zifferblätter und Ringe vor, `Bands.stillMeter` die Balken von Karten und Scoreboard. Das Scoreboard formatiert Änderungen nur bei neuen Werten. Glanz und Bewegung bleiben aktiv. 26.2 und 26.3 cheat mit Vorschau je 1.299 Tests grün, Mixin-Prüfung mit aktuellen Modlisten fehlerfrei. 26.2 legit und 26.4 cheat kompilieren. Beide optimierten Test-Jars per SHA-256 bestätigt. Beide Instanzen auf 180 FPS und Drosselung nur bei minimiertem Fenster gestellt. Die FPS im Spiel nach dem Umbau sind noch offen. Vor Freigabe den Test der sechs Ausgaben und den öffentlichen Bau für diesen neuen Stand wiederholen. Die folgenden Ergebnisse für alle sechs betreffen den Stand vor der Optimierung.

> **6.6 in Vorbereitung für den 31.12.2026 (geprüft am 29.12.2026).** Spotify samt Steuerung, Glasregler, Seltenheitsfarben und Tab-Liste hat der Besitzer im Spiel bestätigt. Die Beach-Ball-Protokolle stammen vom Testserver. Vier HUD-Karten zusammen lagen im Offline-Test im Median bei 252 µs ohne und rund 304 µs mit „Flowing light“. Ohne Rangliste aus `/sg perf` blieb der Zeichencode unverändert. README-Bilder für Einstellungen und Lager mit Testdaten erneuert und `Next` gekürzt. 26.2 und 26.3 cheat mit Vorschau bestanden jeweils 1.298 Tests sowie Paket- und Mixin-Prüfung. Beide Test-Jars eingebaut und per SHA-256 bestätigt. Alle sechs Ausgaben für 26.2 bis 26.4 mit `jc/sechs.sh` fehlerfrei kompiliert und getestet (je 1.241 Tests für cheat und 1.198 für legit, ohne LookTest, WalkTest und AiLiveTest). Öffentlicher 26.2-Bau mit `rel.sh 26.2 noprivate` erfolgreich, 1.298 Tests bestanden. Jar auf Integrität, fehlende AutoTools und fehlendes Vorschau-Flag geprüft. Kein Release.

> **SkyGlass 7, Phase 2 (27.12.2026, sein Auftrag „volles Programm“):** `core/Turn` (ein Titel gleichzeitig) und `settings/Packs` (Quiet / Normal / Full je Seite, `Yours` merkt die eigene Wahl).
> Ein neuer Schalter, der einen Titel, Ton oder eine Show macht, bekommt `.loud()` (fehlt dann in Quiet); einer, der für den Spieler handelt oder anderen etwas schreibt, `.apart()` (kein Paket fasst ihn an).
> ESP (`.soft()`) bleibt immer außen vor. **Der Core (Kapsel oben) ist seit 27.12., spät abends, auf sein Wort ganz entfernt** („die anzeige komplett … entfernen und die title in der mitte wieder wie vorhin“): nicht wieder bauen; Titel stehen in der Mitte, der Weg hat seine alte schlichte Kapsel (`navHud`). **Phase 3** (am selben Abend): eine Bewegung für alles (`ui/Flow`), eigene Töne (`sound/`). **Phase 4** (derselbe Abend): `wheel/` (Glass Wheel) und `photo/` (Fotos). **Phase 5** (derselbe Abend): `race/` (Ghost Race) und `replay/` (Replay). Farm-Bahnen: nicht je Bahn (das Tempo ist fest), sondern als eigene Strecke mit `/sg race`. Alle fünf Phasen sind gebaut, im Spiel gesehen hat sie noch niemand.
> **28.12.2026: Einstellungen und alle Fenster im selben Glas** (freies Glas ohne Fensterrahmen, Leiste unten, neue Symbole, eigene Widgets): Stand und Aufbau in `docs/CONFIG-7.md`, „So ist es jetzt“. Der nächste Absatz beschreibt den Zwischenstand davor.
>
> **Einstellungen neu (sein Wunsch, `docs/CONFIG-7.md`): Phase 1 ist gebaut, am selben Abend auf sein Wort umgebaut: „anderes designen und besser strukturieren, nicht komplett minimieren“** – also nichts verstecken: sechs Bereiche oben (`settings/Front.areas()`), links Kategorien mit den Abschnitten der Seite zum Springen, rechts alles offen in zwei Spalten; Phase 2 erst nach seinem Ja. Eine neue wichtige Funktion kommt in `Front.TOP` (höchstens 6 je Bereich, `FrontTest` prüft es).
>
> **Seine Rückmeldung vom 27.12., später Abend („war gut so, ich wollte nur besser, nicht anders“):** Schrift, Farben und Aufbau bleiben, **kein Redesign**. Umgesetzt: keine Linien in Glassy-Karten
> (`Bands.hairline`/`rule` zeichnen nur in Classic), alle Balken und Ringe wie eine Flüssigkeit (`ui/Liquid`, benutzt von `GlassKit.bar`, `Glass.meter`, `Bands.meter`; `Dial.ring` ohne Zellen), Karten weichen einander
> aus (`hud/HudRoom` für alles außer der oberen Mitte, dort weiter `HudStack`; Rangfolge in `FIRST`, Dinge am Fadenkreuz bleiben), eigene Schrift weich verkleinert (`SmoothLetters.soft`, drei kleine Mixins, `oversample` 4),
> Commission-Icons neu (`tools/icons/commissions.py`, `masters` für die großen), Scoreboard einmalig auf Balanced (`boardLayoutRev` 9), selten gebrauchte Kartenzeilen weg. Im Spiel noch nicht gesehen.
>
> **Seine Rückmeldung zum Stand vom 27.12., 21:10 Uhr, und was daraus wurde:** Karten **nicht** zusammenfassen, sondern einzeln verbessern („eher nicht zusammenfügen“): der Core ist inzwischen weg (siehe oben). Oben darf nichts
> übereinander liegen (`hud/HudStack`, gilt auch für selbst gesetzte Plätze; eine neue Karte oben in der Mitte kommt dort in die Liste). Was sofort eine Reaktion braucht, steht in der Mitte: `Titles.act` oder `LuckShow.alert`; bloße Nachrichten: `Titles.news`/`show`.
> Töne: „rap stil mit bass, cleaner, hohe quality“ (erste Fassung mit 808 am selben Abend verworfen: „zu bass haltig“, „eher modern technisch episch rap“; zweite Fassung mit Synth-Stabs und Hats auch: „viel cleaner, technisch rein, euphorische Klänge, cool, nicht nervig“; dritte mit reinen Dur-Klängen auch: „immer noch kacke“; vierte Fassung nach Künstlern auch; dann vier Richtungen zum Vergleich, daraus sein Wunsch: „4 coole sound packages wo der user auswählen kann“: `sound/SoundPack` Neon (Standard), Click mit dem Rave-Drop, Rave, Choir, je 13 Töne aus `tools/dev/tones.py`). FPS/Ping/TPS/CPS und Pet-Karte: „flüssige animierung“, „technologischer“ – `gui/StatsCard`, `ui/Dial` (Ring), `ui/Roll` (rollende Ziffern), `ui/Live` (Gedächtnis je Karte).

> **Nachtrag 25.12.2026: nach v6.5** (`CHANGELOG.md` unter `## Next`), alles noch uncommittet. Es liegt samt neuem Look (Tooltip, Storage, Wardrobe, Equipment, Loadout-Menü mit zwei Seiten), glatter Schrift
> neben Iris, gleichmäßigem Mausrad, schnellen Warps, dem Hand-Item in dritter Person, farbigen Tooltips, fließendem Licht und größeren Figuren als Test-Bau mit Karte in beiden Instanzen
> (zuletzt eingelegt am 27.12. um 14:06 Uhr, beide, mit den Bossen von Etage 3 und 5, den schnellen Overlays, der Minimap im Mineshaft, der Suche nach Jasper, dem Slayer
> nur dort, wo es die Quest gibt, dem Onyx im Tooltip und den Beach Balls). Je 1171 Tests grün (26.4 und legit laufen ebenso durch), neben allen anderen
> Mods samt Iris geprüft: 0 Mixin-Fehler. Die neue Fassung lief zuerst in der abgeschotteten Testkopie von 26.3; bei ihm läuft sie seit dem 27.12., kurz nach 14 Uhr in 26.3, ohne Fehler von SkyGlass im Startprotokoll. **Wie es im Spiel aussieht, hat noch niemand bestätigt** (nur das Hand-Item in dritter Person ist im Einzelspieler gesehen,
> siehe unten). In beiden Instanzen steckt jetzt Iris (26.2: Iris 1.11.4 und deshalb Sodium 0.9.2; 26.3: Iris 1.12.3).
>
> - **Coach** (`coach/`, `docs/COACH-PLAN.md`, Daten in `assets/skyglass/coach/`): Die Voraussetzungen aller 48 Ausrüstungs-Reihen sind gegen Hypixels öffentliche Item-Liste geprüft
>   (`api.hypixel.net/v2/resources/skyblock/items`). Mit Absicht anders als dort: Revenant Armor ab Zombie 5 und Plasmaflux ab Wolf 8 (so viel braucht das Rezept, tragen darf man sie früher), Skeleton Master ab
>   Catacombs 36 (tragbar ab 12, aber ein Drop ist so gut wie seine Etage, die besten kommen aus Master 7).
> - **Die KI kennt SkyBlock 0.28 und die 61 Guides des Coach** (Werkzeug `guide` und die Suche), live seit 25.12.2026, 00:51 Uhr, mit seinem Ja. Wer einen Guide ändert, baut im Dienst neu:
>   `node tools/build-guides.mjs ../Quellcode/src/main/resources/assets/skyglass/coach`; ein Test dort vergleicht beide. Ausrollen nur mit seinem Ja.
> - **Alarm und Weg zum eigenen Slayer-Boss:** `combat/SlayerWay`. Der Weg ist ein gewöhnliches Ziel des Navigators; ein eigenes Ziel des Spielers geht immer vor.
> - **Eigenes Tooltip überall** (`tooltip/`, `docs/TOOLTIP-PLAN.md`, sein Wunsch vom 25.12.): `TipCards.swap` sitzt an der einen Stelle, durch die jedes Tooltip läuft, und macht aus allen Zeilen **eine**
>   Komponente. Welches Item gemeint ist, sagt `GlassTip.stack` (wie `GlassTip.hint` für die Farbe): wer ein Tooltip mit eigenen Zeilen zu einem Item zeigt, setzt beide direkt davor. Neue Zeilen kommen wie
>   bisher über `ItemTooltipCallback`; „Name: Wert“ in zwei Farben wird von selbst zu einer Zeile mit dem Wert rechts. **Kein Wort darf verloren gehen** (`TipReaderTest#everyWordStays`). **Edelstein-Plätze** (27.12.): Ob ein Stein drin ist, sagt die Farbe der Klammern (Qualität), nie die des Zeichens, denn Onyx ist so grau wie ein leerer Platz;
>   alle Zeilen mit Plätzen werden zusammen ausgewertet (Relic of Power: 12 in drei Zeilen), dann gelten die Daten des Items.
>   Enchant-Reihenfolge fest: Ultimate, Stacking, dann hohe Stufen zuerst. Der geschätzte Wert zählt jetzt Gemstones, Slots, Sterne und Reforge-Stein (`data/Gems`, `data/ReforgeStones`).
> - **Neuer Look für Tooltips, Storage, Wardrobe, Equipment und das Loadout-Menü** (sein Wunsch vom 25.12., nachmittags; Regeln in `docs/REDESIGN.md` „Licht“): `ui/Lux` und `overlay/OverlayStyle`. Die untere Leiste
>   und die Meldungen im Bild sind weg, `Edit`, Reiter und Suche stehen im Kopf. An Klicks und Daten hat sich nichts geändert. „Loadout“ meint bei ihm **das neue Menü mit den Seiten nebeneinander**, nicht die Karten.
>   Das Lagerbild in `docs/readme/view/storage.webp` wurde am 29.12.2026 lokal erneuert.
> - **Farbige Tooltips, ruhigeres Licht überall, „Flowing light“** (seine Wünsche vom 26.12.): Stats in ihrer Farbe und näher an Hypixels Aufbau (`tooltip/TipCard`, `StatLook`), ein weicher Schein auf jeder Karte und jedem Fenster
>   (`GlassKit.pane` → `Lux.air`, Farbe der Karte als letzter Wert), die fließende Bewegung dahinter als Schalter (`cfg.flowingLight`, Standard aus, **bei ihm an**). Regeln: `docs/REDESIGN.md` „Licht“. Neue Karten immer über `GlassKit.pane`.
> - **Größere Figuren in Wardrobe, Loadout-Karten und Inventar (E)** (`sets/PlayerFigure`, seine Wünsche vom 25. und 26.12.): ScaleMe (bei ihm 0,44) verkleinert jede Figur, die über Minecrafts
>   `extractEntityInInventoryFollowsMouse` läuft. Unsere Figur baut ihren Zustand selbst und geht daran vorbei. **ScaleMe und seine Einstellungen nicht anfassen** (sein Wort). Nachgestellt mit dem echten ScaleMe
>   außerhalb des Spiels: im Inventar so groß wie ganz ohne ScaleMe.
> - **Dungeons, nur Etage 3 und 5 (F3/M3, F5/M5), von ihm am 26.12. ausdrücklich bestellt** (die Regel „keine Dungeon-Features“ gilt für alles andere weiter):
>   - `dungeon/ProfessorFight` und `LividFight` sind reine Rechnung ohne Spiel (mit Tests), `Professor`/`Livid` holen die Daten und zeichnen, `BossFights` ist die eine Stelle, die Chat, Ticks und Welt verteilt,
>     `BossEsp` und `LividEsp` (nur cheat: `cheatOnly` in `build.gradle`, die Aufrufe stehen zwischen `// #full` und `// #end`) haben das Leuchten der Guardians, alle Ringe, Livids Bögen, DODGE, den Ort und den Zielpunkt.
>   - **Gezählt wird in Ticks des Servers** (`dungeon/ServerClock`, je Ping-Paket einer, `PingPacketMixin` liest nur): so geht der Timer bei Lag mit. Fire Freeze: Der Professor steht 175 Ticks nach „Oh? You found my
>     Guardians' one weakness?“ am Boden, der Stab braucht 100, dazu der Ping. Aus 25 seiner M3-Läufe und einem Video gemessen; **für F3 fehlt eine eigene Messung.** Jeder Lauf misst nach
>     (`config/skyglass/professor.json`, die letzten fünf je Etage, die Mitte davon zählt), `Fire Freeze: call earlier` verschiebt von Hand.
>   - **Livid, zweite Runde (sein Wort vom 26.12.: „soft cheats die einfach keiner hat“):** Der Decken-Titel war doppelt (NoammAddons **und** Odin lesen dieselbe Decke). Er schweigt jetzt, solange einer von beiden
>     seinen „Livid Solver“ an hat (`OtherMods.listed`, liest nur deren Einstellungsdatei). Neu und bei beiden nicht zu finden (Klassennamen, Texte, Einstellungen, öffentliche Listen): der Ruf **vor** der Decke
>     (`LividFight.call`: wen von den neun keiner der acht Schatten kopiert), der gelernte Platz (`LividMemory`), HOLD beim Wechsel (`LividFight.blinded`: dieselbe Blindheit wie am Anfang), WRONG mit Flugzeit und
>     Richtung (`LividAim`), STOP, Bögen für nahe Schatten, DODGE, Zielpunkt für den Bogen.
>   - **Was davon nicht gemessen ist, prüft sich selbst:** Ruf und HOLD schweigen nach einem Fehler, bis sie zweimal recht hatten; den Platz zeigt nur eine Regel, die in den letzten Läufen auf 2,5 Blöcke stimmte
>     (`his`, `always`, `middle`, `gap`). Alles in `config/skyglass/livid.json`. Grundlage: Foren und M5-Videos (die Schatten standen in zwei Kämpfen 1,2 und 1,4 s, in einem dritten etwa 0,6 s vor dem Farbwechsel da); auf Hypixel selbst noch ungesehen.
>     Mit absichtlich falscher Annahme nachgespielt: nach einem falschen Ruf steht sofort „Not Purple - Scream Livid is the real one“, danach kommt keiner mehr.
>     Gegenprobe vom 26.12. mit den Jars aus seinen Ordnern (NoammAddons 1.3.8, Odin 0.4.2 und 0.3.6, nur Namen und Texte): doppelt waren der Livid-Titel (beide) und der Fire-Freeze-Timer (nur Odin, bei ihm aus), sonst nichts.
>   - **Messprotokoll, nur im Test-Build** (`-Ppreview=map`, `dungeon/LividLog`): `config/skyglass/debug/livid-<Zeit>.log`, die letzten zwölf Kämpfe, ohne Spielernamen, geht nirgendwohin. Nach seinen nächsten Läufen
>     daraus lesen: kopieren die acht wirklich acht verschiedene, wo steht der Echte zuerst, behält er beim Wechsel seine Entity-Nummer, was fliegt (Wither-Schädel als `wither_skull`?), wie schnell sind Terminator-Pfeile.
>   - Mit Absicht nicht gebaut, weil NoammAddons oder Odin es haben: Livid leuchten lassen, Linie zu ihm, falsche ausblenden, HP, Unverwundbarkeit, Ice-Spray-Ansage, Blindheit, Splits, Masken-Timer. Einen Timer
>     für den Fire Freeze Staff haben Odin und Skyblocker auch; er hat ihn selbst bestellt, unserer rechnet Ping ab und lernt die Landung.
>   - Nachgespielt ohne Spiel, in Echtzeit durch die echten Paket-Haken (26.12.): „NOW“ auf den Server-Tick genau, auch mit 200 ms Ping und einem Server, der hängt; mit gelernter Landung ebenso, der
>     Freeze sitzt 1 bis 5 Ticks nach der Landung. Livids Titel 0,1 bis 0,2 s nach dem Farbwechsel, beim roten (Hockey) 2 s nach den Schatten; fünf ganze M5-Kämpfe mit Wechsel: Ruf 15 Ticks vor der Decke, HOLD 14 Ticks vor dem Wechsel und nicht bei Crossed Livids Blindheit, WRONG in 180 von 180 Blicken richtig. Wo die Schatten und der Echte stehen, war dabei **angenommen** (ein Ring).
>   - `other_mods.json` hat dafür **keine** Zeile: wo Skyblocker seinen Fire-Freeze-Timer einstellt, ließ sich nicht prüfen. Raten verboten.
> - **Year of the Seal: Beach Balls** (Paket `seal/`, sein Wunsch vom 27.12.: „soft cheats … leicht mit manueller unterstützung immer perfect steht und den ball trifft“, dazu Anzeigen und Hilfen zum Event).
>   Das Event ist jedes zwölfte SkyBlock-Jahr und dauert ein ganzes: gerade 25.12.2026, 14:55 bis 30.12.2026, 18:55 Uhr, das nächste rund zwei Monate später (`SbEvents.YEAR_OF_THE_SEAL`).
>   - `BallFlight` (eine Flugbahn, als Ausgleich durch alle gesehenen Orte), `BallTrack` (Abpraller, Landepunkt), `BallMemory` (`config/skyglass/beach.json`: Schwerkraft, Bremsung, Höhe und Richtung beim Abprallen) und
>     `BallSteps` (welche Tasten auf den Punkt führen) sind reine Rechnung. `BeachBall` holt die Daten (je Server-Tick, `PingPacketMixin`), `BeachView` zeichnet Ring, Bahn, Kompass und Karte.
>   - **Wie Hypixels Ball fliegt, steht nirgends**, darum wird nichts angenommen, sondern in jedem Spiel gemessen; die ersten zwei, drei Abpraller sind die ungenauesten. Geprüft gegen einen nachgebauten Server
>     (`BeachSim`: verschiedene Bälle, Ping bis 300 ms, ruckelnde Leitung, Tempo 100 bis 450 %): alle Spiele kommen über 40. **Auf Hypixel noch ungesehen.** Welches Ding den Ball trägt (Rüstungsständer, Display, Riese),
>     ist ebenfalls offen: gesucht wird nach dem Kopf aus dem SkyHanni- und dem NEU-REPO, sonst nach einem neuen Kopf, der auf und ab fliegt.
>   - **Lauf-Hilfe nur cheat** (`BallWalk`, `BallSteps`, `mixin/KeyboardInputMixin`, `mixin/SprintTapAccessor`; `cheatOnly`, `Edition.WITHOUT`, `verifyStore`): wirkt nur, solange er selbst W, A, S oder D hält, wählt nur
>     Tasten, die eine Tastatur auch hätte, keine Pakete, keine Kamera, kein Sprung. Standard aus. Sprinten nur mit seiner eigenen Sprint-Taste und nur auf langem Weg (`BallWalk.rush`), sonst ginge der Sprint bei jedem
>     kleinen Schritt an und aus; Minecrafts Doppeltipp-Sprint ist dabei aus. Von einer Stufe herunter lenkt sie weiter, ein Sprung gehört ihm.
>     **Ruhig stehen statt tänzeln:** ab etwa Speed 200 bringt ein Druck einen halben Block, für die letzten 20 cm lief der Spieler sonst aus dem Ring und wieder hinein. Darum gilt dort als richtig, was bis 12 cm neben dem Punkt
>     liegt (`BallSteps.miss`), und wer steht, bleibt bis 28 cm stehen (`near`); mit langsamen Füßen bleibt es so genau wie zuvor. Gerechnet an 960 Bällen je Tempo: bei 200 und 250 aus dem Ring je Flug 0,08/0,11 → 0,01 mal, Hin und
>     Her 0,8 → 0,5 mal, Treffer gleich. Mehr Spielraum kostet Bälle (bei Tempo 100 gemessen), nicht weiter lockern. Im echten Spiel
>     war das Hinauslaufen schon vorher selten (6 mal bei 190 Abprallern, danach 5 mal bei 74): dort kein messbarer Unterschied. **Offen:** kommt der Ball über einer Mauer herunter, steht der Spieler davor am Rand und läuft
>     auf der Stelle hin und her, weil die Schritt-Rechnung Wände nicht kennt.
>   - **Der Ball wird mit jedem Abpraller schneller** (Wiki: höchstens 187, dann fliegt er durch den Spieler). Darum sagt `BallFlight` den Ort schon nach drei Ticks statt nach vier Orten, sobald die Schwerkraft solcher Bälle
>     bekannt ist (schickt der Server nur jeden dritten Ort, sind das 0,3 s mehr zum Laufen), und jeder neue Ball rechnet wieder mit der Schwerkraft eines ersten Flugs (`Touch.pull`). Gerechnet an 120 verschiedenen Bällen:
>     bei 1 % je Abpraller schaffen alle die 40, bei 2 % 117, bei 5 % 34 (vorher 119, 108, 28). Was dann noch fällt, ist zu Fuß nicht zu holen: 14 Blöcke in einem Flug bei Tempo 100.
>   - **Orte des Balls:** nicht das Ziel der Zwischenbilder (das rutscht je Tick um einen Rundungsrest und sah wie ein neuer Ort aus), sondern der Ort, den der Server zuletzt genannt hat (`getPositionCodec().getBase()`).
>   - **Im echten Spiel gesehen (27.12., sein Wort: „teste das in einem private Server“):** eigene Kopie von 26.3 mit seinen Mods, versteckt und ohne Netz, darin ein Testserver, der den Ball wirft wie oben angenommen und
>     Pakete verzögert; der Spieler hält nur W. Tempo 100, 200, 250 und 400, Ping 75 und 160 ms, Ort nur jeden dritten Tick, Stufen und eine Mauer: jeder kleine Ball getroffen (mit der Fassung von 13:35 Uhr 93 von 93, mit der eingelegten 74 von 74, im Mittel 0,06 bis 0,14 Block neben
>     der Mitte, darunter ein Ball, der bis zum 44. Abpraller immer schneller wird), Riesenball 6 von 6 (13:35 Uhr). Ohne die Hilfe, nur mit W, fiel er sofort. Mit seiner
>     NVIDIA-Karte und Grenze 120: 119 FPS mit und ohne Anzeigen, 99 % der Bilder unter 12 ms, das längste 46 (ohne Anzeigen 36), der Ball-Teil braucht im Mittel 0,06 bis 0,12 ms je Bild. Ohne seine großen Texturpakete, ohne Shader und nur 26.3 gemessen.
>     Gefunden und behoben: Sprint sprang in der Luft an, wenn man von einer Stufe trat; die Karte lag halb unter dem Chat; war das Spiel ohne Meldung vorbei, blieben Ring und Hilfe bis zu 10 s stehen (`Game.up`, jetzt eine halbe Sekunde).
>   - **Messprotokoll, nur im Test-Build** (`BallLog`): `config/skyglass/debug/beach-<Zeit>.log`, die letzten zwölf Spiele, ohne Namen, Orte vom Startpunkt aus. Nach seinen ersten Spielen daraus lesen: Körper des Balls, wie
>     oft der Server ihn schickt, Höhe beim Abprallen, ob die Bahn passt.
>   - Lukas steht in der NPC-Liste (`/sg npc Lukas the Aquarist`); seine Preise rechnet `ShopCosts` in Bälle um. Der 62. Guide des Coach (`year-of-the-seal`) ist im Dienst noch nicht drin (Ausrollen nur mit seinem Ja).
> - **RRV und SkyRecipes in Glas** (`gui/RecipeGlass`, `gui/RecipePicture`, sein Wunsch vom 26.12.: „dark glassy rounded“): Beide zeichnen mit Minecrafts eigenen Aufrufen, darum genügt es, an unseren vorhandenen Haken
>   (`GlassUi.sprite`, `GuiGraphicsExtractorMixin`, `GuiTextRenderStateMixin`, `ScreenMixin`) ihre Bilder zu erkennen. Ein Rezeptbild wird **gelesen** (`RecipePicture`: Karte, Fächer, Pfeile aus den bekannten Grautönen) und
>   neu gezeichnet; so stimmt auch ein Rezept, das eine neue Fassung dazubringt, und ein Bild in anderen Farben (fremdes Paket) bleibt, wie es ist. Nur wo sie nackte Rechtecke malen, gibt es eigene Haken, alle mit
>   `@Pseudo` und `require = 0`: `RrvListMixin`, `RrvPagesMixin`, `RrvSlotMixin`, `SkyRecipesBoxMixin`. Kein Code von beiden gelesen oder übernommen (SkyRecipes ist GPL), nur Klassen-, Methoden- und Bildnamen.
>   Geprüft mit den echten Jars (RRV 9.0.4, SkyRecipes 0.7.0) außerhalb des Spiels: zehn Arten Rezept, Liste, Lesezeichen, Suche, Rechner. In 26.2 hat er beide nicht.
> - **Storage, Wardrobe, Sets, Loadouts: schnell, und rechts zu ziehen** (sein Wort vom 26.12.: „ich kann auf der Seite nicht scrollen rechts und die Performance ist nicht gut, optimiere vollständig alle“).
>   `overlay/Scroll` ist der Rollbalken (ziehen, daneben klicken, Rad). Drei Dinge kosteten die Bilder, und keines kommt zurück, wenn man sich an die Regeln hält:
>   - **Items:** Minecraft fragt jedes Item in jedem Bild neu, wie es aussieht, und malt Verzaubertes jedes Mal neu, auch wenn der Glanz auf 0 steht (wie bei ihm). `gui/ItemPictures` behält das Bild. In Listen und
>     Overlays nie `g.item` nehmen. Was eine andere Mod zu einem Item dazumalt, geht weiter den Weg des Spiels.
>   - **Karten:** Text, Lichter und Figuren stehen in einem Plan, der nur neu entsteht, wenn sich etwas ändert (`Overlay.Since`). Fehlt im Schlüssel etwas, wovon das Bild abhängt, bleibt Altes stehen:
>     `OverlayLookTest#nothingOldStays…` ändert eins nach dem anderen und vergleicht Punkt für Punkt mit einem frisch geöffneten Overlay. Kommt etwas dazu, das man auf einer Karte sieht, gehört es dort hinein.
>   - **Speichern:** Die gesehenen Seiten (bei ihm einige Megabyte) schrieb und las der Faden des Spiels bei jedem Seitenwechsel und alle zehn Sekunden. Jetzt macht das `data/PageFile` im Faden `SkyGlass-IO`; vor dem
>     ersten Schreiben wartet es auf das Lesen, sonst wären alte Seiten weg (`PageStoreSaveTest`).
>   Gemessen mit dem echten Zeichner von 26.3 und 26.2, seinem Paket und ImmediatelyFast, **außerhalb des Spiels**; im Spiel hat es noch niemand gesehen. Die Bilder waren dabei auf den Punkt gleich.
> - **Slayer nur dort, wo es die Quest gibt** (`Island.supportsSlayer`, sein Wort vom 27.12.: „im dungeons slayer hud????“): Ursache war nicht der Wolf unter den Glacite-Mobs, sondern `BoardReader.keepSlayer`: Wo das
>   Scoreboard die Quest nicht zeigt (gedacht für die Höhlen im Park), merkt SkyGlass sie sich und zählte sie mit jedem Combat-XP der Actionbar weiter, also auch im Dungeon und im Mineshaft. Drei Kills, und die Karte stand da.
>   Jetzt gibt es **eine Regel für Karte, Board, Alarme, Drops und Profit**: Eine Quest gilt nur auf den Inseln ihrer Mobs, im Hub (dort nimmt man sie an), auf der eigenen Insel und an unbekannten Orten. Geschätzt weitergezählt
>   wird strenger, nur wo ihre Mobs sicher leben (`Island.slayerMobs`) und nicht während Diana. Ein neuer Slayer braucht dort seine Inseln, `SlayerDoingTest` fällt sonst durch. Den ganzen Weg vom Scoreboard bis zur Karte prüft
>   `look/SlayerCardTest`; mit der alten Fassung fallen vier seiner Tests durch. Im selben Zug bleiben die Karten für Fischen, Ostereier und Säcke aus Dungeon und Kuudra heraus (`Island.run()`).
> - **Jasper und Opal in den Glacite Tunnels** (`mining/TunnelOres`, sein Wort vom 27.12.: „das stimmt nicht, Jasper gibt's auch dort“): `/sg goto jasper` stritt ihn fest ab, nur weil das SkyHanni-REPO keinen Ort dafür
>   hat. Das Wiki nennt auch nur Mineshafts und Fairy Grotto, und auf einer selbst aufgezeichneten Karte der Tunnel war kein Magenta zu sehen (alle 42 bekannten farbigen Adern schon): **bestätigt ist sein Fund
>   nicht, abgestritten wird er nicht mehr.** Jetzt sieht die Mod die geladenen Blöcke selbst an: beim Fragen alle auf einmal (`veins`), danach beim Laufen ein Neunundvierzigstel je Tick (`inSight`, 0,3 ms auf
>   einem langsamen Kern, nur solange gesucht wird). Im Mineshaft gilt das für jeden Edelstein, in den Hollows für Jasper ohne das Deko-Glas im Nucleus. Regel: Was keine Liste kennt, heißt „nicht in Sicht“, nie
>   „gibt es nicht“. Die Erz-ESP hat beide jetzt auch für Tunnel und Mineshafts (aus, bis man sie einschaltet). `WalkTest` läuft das in einer gebauten Welt ab, im Spiel ungetestet.
> - **Loadout-Menü mit zwei Seiten nebeneinander** (`sets/LoadoutMenu`, seine Wünsche vom 25.12.: erst alle Seiten, dann nur zwei; „All pages“ bleibt als Wahl für Spieler mit Loadouts auf Seite 3, und eine
>   offene Seite wird immer gezeigt): in Glassy ein Fenster im neuen Look, in Classic Hypixels Menü in breit. **Ein Klick von ihm = genau ein Klick im echten Menü**; auf einer anderen
>   Seite ist das der Pfeil. Keinen Klick aufheben und nachholen, auch wenn der zweite zu früh kommt: das wäre Automatik. Jede Seite steht immer am selben Platz, damit der zweite Klick trifft.
>   Ein Overlay mit eigenem Fenster (`Overlay.box()`) lässt den Rest des Bildschirms dem Spiel, die Leiste darüber (`QuickNav`) fragt `OverlayManager.box`.
> - **FancyCrosshair in dritter Person** (`gui/CrosshairBridge`, `OptionsMixin`, `HudMixin#skyglass$crosshair`): FancyCrosshair bricht das Zeichnen in dritter Person ab, ehe ScaleMe eingreift. Darum bekommt nur
>   dieses eine Zeichnen „erste Person“ als Antwort. In welchen Ansichten, steht in ScaleMes eigener Einstellung (nur gelesen). Mit seinen echten Einstellungen außerhalb des Spiels nachgestellt.
> - **Das Item in der Hand auch in dritter Person** (`world/ThirdPersonHand`, sein Wunsch vom 25.12.: „genau so ein Item-HUD“ wie in erster Person): das Spiel zeichnet seine eigene Hand, `VisualGameRendererMixin` beantwortet nur die
>   eine Frage nach der Ansicht in `GameRenderer.renderItemInHand` mit Ja. Darum stimmen Platz, Größe, Schwung und alles, was andere Mods an der Hand ändern, von selbst. Der leere Arm bleibt weg. Mit Shaderpack
>   zeichnet Iris die Hand selbst und fragt in `HandRenderer.canRender` alles auf einmal (`IrisHandMixin`, darf fehlen); was dort sonst noch zählt (HUD aus, Schlaf, Zuschauer), prüft `ThirdPersonHand.free`.
>   **Im echten Spiel gesehen** (25.12., auf seinen Wunsch: Kopie von 26.3 mit allen Mods, Einzelspieler, ohne Netz): Umriss des Items in beiden Ansichten auf den Bildpunkt gleich, Schwung, leere Hand und
>   AmethystShaders 2.4 ebenso richtig. 26.2 und Hypixel dabei nicht.
> - **Glatte Schrift neben Iris** (`gui/SmoothLetters`, `SmoothGlyphMixin`, sein Wunsch vom 25.12.): Buchstaben einer TTF-Schrift sind graue Bilder mit eigenen Programmen des Spiels, und die ordnet Iris nicht
>   oder nur zum Teil zu (Iris 1.11.4 kennt `TEXT_GRAYSCALE_POLYGON_OFFSET` gar nicht, das sind Schilder und schwebende Texte). Mit Iris im Spiel werden sie als farbige Bilder angemeldet und gehen den Weg der
>   Pixelschrift. Ohne Iris ändert sich nichts. Einmal beim Start entschieden, nie mittendrin: ein Buchstabe darf seine Art nicht wechseln, solange das Spiel ihn hält.
> - **Schnelle Warps mit Shader** (`world/ShaderWorlds`, sein Wunsch vom 25.12.: „keine 5 Sekunden, sondern maximal 1"): Iris baut ein Shaderpack für jede Art Welt neu (Overworld, Nether, End) und erst bei der
>   Ankunft: 5 bis 8 s, davon etwa 4 s im Treiber und (26.3) 2,5 bis 4 s in Iris selbst. Beim zweiten Mal kennen Iris und der Treiber die Programme (0,03 s in 26.3, 0,25 s in 26.2). Darum lässt die Klasse Iris jede Art
>   einmal im Ladebildschirm bauen und gleich wieder wegwerfen, nach einer Änderung am Shader dann, wenn der Spieler 5 s nicht hinsieht. Nur Aufrufe, die Iris beim Weltwechsel selbst macht, alle über Reflexion;
>   passt etwas nicht, bleibt es bei dem, was Iris tut. Im Hintergrund neben dem Spiel geht es nicht: jeder zweite Grafik-Kontext lässt das Bild stocken (gemessen, bis 389 ms). Der Ladebildschirm wartet
>   höchstens 15 s darauf, der Rest kommt beim Wegschauen. Geprüft mit AmethystShaders und Aurora in beiden Versionen, auch mit Absicht kaputten Packs: Fehler zeigt Iris erst dort, wo sie sind, und was in OpenGL
>   gebunden bleibt, ist dasselbe wie nach Iris' eigenem Aufbau. **Nur im Prüfstand mit dem echten Iris gemessen, nicht im Spiel.**
> - **Eine Raste des Mausrads ist ein Slot** (`util/WheelClicks`, `ScrollWheelHandlerMixin`): feine Räder melden eine Raste in acht und mehr Teilen und ruhen knapp neben der Raste, darum zählte das Spiel mal 0 und
>   mal 2. In seinen Instanzen kam noch Smooth Scroll dazu: dessen Touchpad-Erkennung (`Touchpad Threshold`) hielt das Rad für ein Touchpad und rechnete Nachlauf dazu, sie steht jetzt auf 0. Nachgestellt mit der
>   echten Ereignis-Schlange (SDL) und dem echten Spielcode, ohne das Spiel zu starten.
> - **Jeder Teleport gleitet gleich**, auch Wither Impact und in dritter Person: `teleport/SmoothTeleport` hält Kamera und Figur im selben Bild um denselben Betrag zurück (`CameraMixin`,
>   `EntityRenderDispatcherMixin#extractEntity`).

> **Nachtrag 24.12.2026: Version 6.5** (`CHANGELOG.md` unter `## 6.5`), auf seine Ansage: die Chat-Korrekturen vom 23.12. und die Mod-Seite der kostenlosen KI. **Auf GitHub erschienen**
> (sechs Jars). **Im Spiel ist davon noch nichts getestet.**
>
> - **KI** (`docs/AI-FREE-PLAN.md`, dort auch Zahlen und Reihenfolge): **live seit 24.12.2026, 04:40 Uhr**, mit seinem Ja: Friends und Owner bekommen Claude, alle anderen das
>   Gratis-Modell. Als Gast geprüft; Claude und die Reserve mit einer Anmeldung noch nicht. Wer geantwortet hat, steht in jeder Antwort (`by`, in der Mod die Zeile darunter).
>   Zurück: `wrangler rollback <vorige Version>` (`wrangler deployments list` nennt sie), oder ohne neues Ausrollen
>   `node tools/admin.mjs ai off`. Das zweite braucht die Betreiber-Datei `~/.skyattribute-cloud/admin.json`, **die auf diesem PC fehlt** (`setup` legt einen neuen Schlüssel an: nur mit seinem Ja).
> - **Minimap** (`docs/MINIMAP-PLAN.md`): Phasen 1 und 2 sind gebaut (große Karte: `map/MapScreen`, M oder `/sg map`), der Boden besteht seit dem 24.12. aus den echten Blöcken, ein Pixel je Block (`map/BlockWorld`).
>   Seit dem 26.12. (sein Wunsch) auch im Glacite Mineshaft, dort mit Mobs, Leichen und Ausgang (`map/MapMobs`, nur cheat); im Dungeon gibt es sie nicht.
>   Der Code von Phase 1 liegt seit 6.5 mit im Repo und in den Jars, alles danach noch uncommittet im Arbeitsverzeichnis, beides **abgeschaltet**; zu sehen ist sie nur in Test-Bauten mit `-Ppreview=map`.
>   **Hypixels offizielle Liste nennt Minimaps als nicht erlaubt** (Plan, Abschnitt 5). Darum kommt sie in kein Release und steht nicht im `CHANGELOG.md`.
> - **In seinen Instanzen (26.2 und 26.3) liegt seit dem 24.12. ein Test-Bau mit Minimap**, dazu, was in `CHANGELOG.md` unter `## Next` steht. Diese Jars nie veröffentlichen.
> - **Das Handbuch der KI** (`tools/ai/manual.mjs`) kommt jetzt aus dem echten Katalog beider Ausgaben, die Notizen der KI über die Mod sind vom 24.12.; beides ist seit dem Umschalten live.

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
> Das KI-Handbuch im Dienst (`skyglass-Cloud`, `src/knowledge/manual.js`) ist seit 24.12. neu erzeugt und live (`docs/WORKFLOW.md`, „AI Tools“).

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

Cloudflare Worker (Nachbarordner `skyglass-Cloud`): SkyGlass AI (Claude für Friends und Owner, sonst ein offenes Modell bei Cloudflare; SSE-Stream, Profil des Spielers vor jeder Frage,
Werkzeuge in der Mod), Rollen/Chroma/Roster, SkyGlass-Chat, Diana-Profile, Stimme (Whisper) und Vorlesen (Azure). Der Ordner liegt
seit 24.12.2026 auf dem PC neben `Quellcode` (vorher nur auf der SD-Karte, die Kopie dort ist ab da alt). **Zuletzt ausgerollt am 25.12.2026** mit seiner
Erlaubnis: das Wissen der KI (SkyBlock 0.28, die Guides des Coach; 186 Tests grün), am 24.12. schnellere Rollen (`src/users.js`) und die KI nach Rolle (`src/ways.js`, `src/open-chat.js`); der Ordner ist gleich mit dem laufenden Code. Vorher lief die Fassung vom 15.12.2026, deren weiterer Owner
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
