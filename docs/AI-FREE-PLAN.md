# KI kostenlos für alle, Claude für Friends und Owner – Plan (23.12.2026)

Wunsch des Besitzers, wörtlich: „Plane die komplette Nutzung der ki von skyglass skyforge skyattribute sowie dem sprachassistent auf kostenlose
Möglichkeiten und schalte nur für Freunde und owner die private api Nutzung für Claude ein sowie ein automatischer Wechsel zu einem anderen
Anbieter bei 0€ Guthaben aber besser als der gratis Service für die ganzen member“.

Alle Preise und Grenzen sind am 23.12.2026 auf den Seiten der Anbieter nachgelesen (Quellen unten).

**Stand 24.12.2026: Schritte 1 bis 3 sind gebaut und getestet.** Die Mod-Seite erscheint mit 6.5, der Dienst wird direkt danach umgeschaltet (sein Ja vom 24.12.2026). Bis dahin
bekommt weiter jeder Claude. Ob es schon so ist, steht in jeder Antwort des Dienstes (`by`).

| Teil | Stand |
|---|---|
| Dienst (Kette je Rolle, Wechsel, Reserve, Zähler) | fertig auf dem lokalen Zweig `gratis-ki` des Dienstes, 177 Tests grün; geht nach 6.5 live |
| Messung | gemacht, Ergebnis in Abschnitt 2 |
| Was die KI über SkyGlass weiß | neu auf demselben Zweig: Das Handbuch der Einstellungen (live noch vom 30.11.) kommt jetzt aus dem echten Katalog, die Notizen über die Mod nennen die zwei Ausgaben, `/sg party`, `/sg hubmap` und das SkyGlass Pack statt Aetherion. Gilt für alle Modelle, auch für Claude |
| Mod (Zeile „wer antwortet“, neue Erlaubnis, Ersatzstimme, `PRIVACY.md`) | in 6.5 |

**Reihenfolge beim Ausrollen:** erst SkyGlass 6.5 veröffentlichen (die Erlaubnis und `PRIVACY.md` nennen Cloudflare und Groq), **danach am selben Tag** den Dienst.
Andersherum gingen Fragen an Modelle, von denen die Mod noch nichts sagt. Zurück geht es jederzeit, dann bekommt wieder jeder Claude: `wrangler rollback <vorige
Version>`, oder ohne neues Ausrollen `node tools/admin.mjs ai off` (braucht die Betreiber-Datei `~/.skyattribute-cloud/admin.json`, die auf seinem jetzigen PC fehlt). `ai` zeigt jeden Weg und was vom Gratis-Topf übrig ist, `ai open` probiert Claude sofort wieder (nach dem Aufladen).

## 1. Das Ergebnis in einer Tabelle

| Wer | Zuerst | Wenn das leer ist | Wenn auch das leer ist |
|---|---|---|---|
| **Owner, Friends** | Claude (private API) | **Reserve:** `gpt-oss-120b` bei Groq, gratis, nur für sie | der Weg der Member |
| **Member** (New bis Mythic) | Gratis-Modell bei Cloudflare | Gratis-Modelle bei OpenRouter (Schritt 4) | SkyForge und SkyAttribute antworten mit ihren Regeln, der Chat sagt ehrlich „für heute aufgebraucht“ |
| **Gäste** (nicht angemeldet) | wie Member, kleinste Zahl | – | wie Member |

Der Dienst entscheidet das anhand der Rolle des angemeldeten Minecraft-Kontos, nie die Mod. Eine veränderte Mod bekommt also kein Claude.

**Ohne neue Konten und ohne Kosten möglich:** Cloudflare ist schon angebunden (Whisper läuft dort), der Zugang zu Groq liegt noch im Dienst.

## 2. Was „kostenlos“ heute wirklich hergibt

| Anbieter | Gratis | Urteil |
|---|---|---|
| **Cloudflare Workers AI** | 10.000 „Neuronen“ am Tag, neu um 0 Uhr UTC, danach Fehler statt Rechnung (auf dem Gratis-Tarif). Trainiert nicht mit den Inhalten | **Basis für alle Member** |
| **Groq** | je Modell 10 Fragen/Minute, **100 am Tag**, 8.000 Token/Minute, für das ganze Konto (Ende November waren es noch 1.000) | zu klein für alle, genau richtig als **Reserve für Friends und Owner** |
| **OpenRouter** | 50 Anfragen am Tag; **1.000 am Tag, sobald einmal 10 $ gekauft wurden** | guter zweiter Schritt, kostet einmalig 10 $ |
| **Google Gemini** | – | **scheidet aus:** gratis ist für Nutzer in der EU verboten, und die Bedingungen verbieten Apps, die wahrscheinlich auch unter 18-Jährige nutzen |
| **Mistral** | keine Gratis-Anfragen über die API mehr | scheidet aus |
| **Cerebras** | nur eine Probe: 5 $ für 30 Tage | scheidet aus |
| **Claude** | keine Gratis-Stufe, Guthaben ab 5 $ | bleibt der private Teil |

### Gemessen am 24.12.2026 (28 SkyBlock-Fragen, deutsch und englisch, mit den echten Modellen)

| Modell | Brauchbare Antworten | Zeit | Verbrauch je Frage | Ein Satz wird ein Plan (SkyForge, SkyAttribute) |
|---|---|---|---|---|
| **Gemma 4 26B** – das Hauptmodell | 27 von 28 | 1 bis 10 s, meist 1 bis 4 s | im Schnitt 33 Neuronen | 10 von 10 richtig, meist unter 1 s |
| **GLM 4.7 Flash** – Ersatz, wenn Gemma ausfällt | 25 von 28 | 2 bis 25 s, zwei Mal 45 s ohne Antwort | im Schnitt 26 Neuronen | 5 von 10 richtig |

Das sind rund **250 bis 300 kostenlose Fragen am Tag** für alle zusammen (9.000 Neuronen für Antworten, 1.000 bleiben dem Mikrofon). Der Dienst schlägt vorher selbst
nach (Wiki, Items, Preise, Profil) und gibt dem Modell nur, was es braucht; darum sind es mehr als die 50 bis 180, die am 23.12. gerechnet waren. Fragen mit
Screenshot gehen immer an Gemma. `gpt-oss-120b`, die Reserve, lief nur bei Cloudflare zur Probe (brauchbar, 2.000 bis 3.600 Token je Frage). **Bei Groq selbst ist
nichts gemessen:** Ob der Zugang noch gilt, zeigt sich erst nach dem Ausrollen (`node tools/admin.mjs ai`).

**Ehrliche Alternative:** Claude Haiku 5.5 kostet nach der gleichen Rechnung nur 0,90 bis 2,50 $ je 1.000 Fragen. Mit einem festen Deckel von zum Beispiel 10 Cent
am Tag wären das für alle Member höchstens rund 3 $ im Monat, mit deutlich weniger Aufwand. Das ist nicht, was er bestellt hat, darum steht es hier nur als Möglichkeit.

## 3. Der automatische Wechsel

Der Dienst merkt sich je Anbieter einen von drei Zuständen. Der Spieler merkt davon nur eine kleine Zeile unter der Antwort: „Claude“, „Reserve“ oder „Gratis-Modell“.

| Was Claude antwortet | Bedeutung | Was der Dienst tut |
|---|---|---|
| 402 `billing_error`, oder 400 mit „credit balance is too low“ | **Guthaben 0** | dieselbe Frage geht sofort an die Reserve, alle weiteren auch. Einmal je Stunde ein winziger Test; ist wieder Guthaben da, geht es von selbst zurück zu Claude |
| 400 „You have reached your specified … usage limits“ | eigenes Ausgabenlimit erreicht | wie Guthaben 0, bis zu dem Zeitpunkt, der in der Meldung steht |
| 429 mit `enforced_spend_limit_reached` | Monatsgrenze des Kontos | Reserve bis zum Ersten des nächsten Monats |
| 529, 5xx, Zeit abgelaufen | kurz gestört | nur diese Frage geht zur Reserve; nach drei Störungen in Folge fünf Minuten Pause |
| 401, 403 | Schlüssel falsch oder abgelaufen | Reserve, und der Owner sieht es in SkyGlass AI in Rot |
| Tagesbudget des Dienstes verbraucht (`cost.js`) | selbst gesetzte Grenze | Reserve bis Mitternacht |

Eine Frage zählt immer nur einmal, egal wie viele Anbieter sie gebraucht hat. Zusätzlich bekommt der Schlüssel in der Claude Console einen eigenen Workspace mit
Monatslimit: Selbst ein Fehler im Dienst kann dann nicht mehr ausgeben.

**Besser als der Gratis-Dienst der Member** ist die Reserve durch das deutlich größere Modell (120B statt rund 30B) und weil die 100 Fragen am Tag nur für Friends und Owner
da sind. Sie braucht eine kurze Anleitung, denn Groq nimmt gratis höchstens 8.000 Token je Minute. Mit Schritt 4 wird die Reserve stärker: Dann antwortet ein großes
Bezahl-Modell aus demselben 10-$-Guthaben, mit einem Tagesdeckel.

## 4. Was sich für die einzelnen Teile ändert

| Teil | Heute | Danach (Member) | Danach (Friends, Owner) |
|---|---|---|---|
| **SkyGlass AI** (Chat) | Claude mit Websuche | Gratis-Modell mit unseren eigenen Werkzeugen: Wiki, Items, Preise, Bingo, Mods. **Keine freie Websuche** | Claude wie heute |
| **SkyForge, SkyAttribute** (ein Satz wird ein Plan) | Claude | Gratis-Modell; die Mods prüfen jeden Plan selbst und nehmen sonst ihre Regeln | Claude wie heute, ohne Guthaben das Gratis-Modell (nie Groq) |
| **Mikrofon** (Sprache zu Text) | Whisper bei Cloudflare | bleibt: 100 Aufnahmen zu 6 Sekunden kosten rund 470 der 10.000 Neuronen | dasselbe |
| **Vorlesen** | Azure-Stimme | Azure-Gratisstufe F0: 500.000 Zeichen im Monat, das sind über 1.200 volle Antworten. Danach die Stimme des eigenen Computers (Minecrafts Erzähler): gratis, ohne Netz, klingt einfacher | dasselbe |

Die Fragen je Tag bleiben nach Rolle (New 2, Member 5 … Mythic 15). Die schnelleren Rollen aus 6.4 heißen auch mehr Fragen; darum erst messen, dann die Zahlen anheben.

## 5. Datenschutz und Regeln

- `PRIVACY.md` nennt jeden Anbieter und was er bekommt: die Frage und den Spielstand-Kontext. An offene Modelle geht kein Spielername mit.
- Wer die KI schon erlaubt hatte, wird nach dem Update einmal neu gefragt, weil ein anderer Anbieter die Fragen liest. Die Reserve bei Groq antwortet nur SkyGlass ab
  6.5, denn ältere Versionen nennen Groq nicht.
- **Noch offen:** Die Hinweise in SkyForge und SkyAttribute selbst nennen weiter nur Claude; deren Quellcode liegt nicht auf diesem PC.
- Groq: „Zero Data Retention“ im Konto einschalten. OpenRouter: jede Anfrage mit `data_collection: "deny"`, sonst dürfen manche Gratis-Anbieter mit den Texten trainieren.
  Dadurch können einzelne Gratis-Modelle wegfallen; das zeigt erst der Vergleich in Schritt 2. Ein Konto bei OpenRouter gibt es laut Bedingungen erst ab 18.
- Anthropic verlangt für Produkte, die auch Minderjährige nutzen, eigene Schutzmaßnahmen (unter anderem den Hinweis, dass eine KI antwortet). Das steht schon in der Mod;
  die Seite vor dem Ausrollen einmal ganz durchgehen.
- Jede Antwort sagt ehrlich, welches Modell sie geschrieben hat.

## 6. Schritte (1 bis 3 gebaut, siehe Stand oben)

1. **Dienst:** Kette je Rolle, Sicherung mit den Zuständen aus 3., Reserve bei Groq, Member bei Cloudflare, `node tools/admin.mjs providers` zeigt den Stand. Tests mit
   gespielten Antworten für jede Zeile der Tabelle. Preisliste um Opus 5.6 und Sonnet 5.6 ergänzen (sonst rechnet `cost.js` sie wie das teuerste Modell).
2. **Messen:** 30 echte SkyBlock-Fragen, deutsch und englisch, mit bekannten Antworten aus dem Wiki, an GLM-4.7-Flash, Gemma 4 und `gpt-oss-120b`. Ergebnis: Treffer, Zeit,
   Neuronen je Frage. Erst danach wird umgeschaltet, vorher bleibt alles, wie es ist.
3. **Mod:** Zeile „Claude / Reserve / Gratis-Modell“, Hinweis in den Einstellungen, Erzähler als Ersatzstimme, `PRIVACY.md`.
4. **Wahlweise, einmalig 10 $:** OpenRouter als zweiter Weg für Member (1.000 Anfragen am Tag) und als stärkere Reserve für Friends und Owner. Nie unter 1 $ fallen lassen: bei
   negativem Guthaben sperrt OpenRouter auch die Gratis-Modelle.

Claude selbst: `claude.js` schaltet das Denken mit `between_tools` ab. Das versteht nur Sonnet 5.5. Beim Wechsel auf Sonnet 5.6 fällt das weg, dort hilft nur `effort: low`;
für die kurzen Pläne mit 8 Sekunden Frist also erst messen.

## 7. Was nur er tun kann

- Den Dienst ausrollen (seine Anmeldung bei Cloudflare).
- In der Claude Console einen Workspace mit Monatslimit anlegen und dem Dienst einen Schlüssel daraus geben.
- Entscheiden: Schritt 4 (einmalig 10 $) ja oder nein, und wer „Friend“ ist (`docs/PARTY-ROLES-PLAN.md`).

## Quellen (23.12.2026)

Claude: [Preise](https://platform.claude.com/docs/en/about-claude/pricing), [Fehler](https://platform.claude.com/docs/en/api/errors),
[Limits](https://platform.claude.com/docs/en/api/rate-limits), [Produkte für Minderjährige](https://support.claude.com/en/articles/9307344) (nur Auszüge gelesen) ·
Cloudflare: [Preise](https://developers.cloudflare.com/workers-ai/platform/pricing/), [Daten](https://developers.cloudflare.com/workers-ai/platform/data-usage/) ·
Groq: [Limits](https://console.groq.com/docs/rate-limits), [Daten](https://console.groq.com/docs/your-data) ·
OpenRouter: [Limits](https://openrouter.ai/docs/api/reference/limits), [Bedingungen](https://openrouter.ai/terms) ·
Google: [Bedingungen](https://aistudio.google.com/docs/terms) · Mistral: [Tarife](https://docs.mistral.ai/deployment/ai-studio/tier) ·
Cerebras: [Limits](https://inference-docs.cerebras.ai/support/rate-limits) · Azure: [Sprache](https://azure.microsoft.com/en-us/pricing/details/speech/)
