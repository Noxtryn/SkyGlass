# Elite (eliteskyblock.com): Farming Weight und Ranglisten

Stand 6.12.2026. Code: `garden/FarmWeight` (Rechnung), `garden/EliteRanks` (Abfrage), `garden/RanksScreen` (Fenster), die Karte in
`garden/GardenHud`.

## Was wo geht

- **Gewicht pro Stunde** (Milestone-Karte) – in **allen** Ausgaben. Die Zahlen der Formel sind aus Elites eigenem Paket
  `farming-weight` (MIT, `data/farming_weight.json` mit Lizenz); gerechnet wird auf dem PC, niemand wird gefragt.
- **Gesamtgewicht, Rang, wer als Nächstes kommt, Ranglisten** – nur in einem eigenen (privaten) Build. Elites Bedingungen
  (https://eliteskyblock.com/apiterms, geändert am 4.12.2026) verlangen für öffentliche Projekte **vorher eine Erlaubnis**. Solange
  `EliteRanks.PERMITTED` auf `false` steht, haben die öffentlichen Ausgaben weder Schalter noch Abfrage (Test
  `thePublicEditionsDoNotAskElite`).

## Was die Bedingungen noch verlangen (umgesetzt)

- Ein anklickbarer Link überall, wo ihre Daten stehen: im Fenster unten links; auf der Karte der Fuß „eliteskyblock.com“ – anklickbar, sobald
  der Chat offen ist (nur dann ist die Maus frei).
- Ein ehrlicher User-Agent mit Adresse: `SkyGlass/<version> (+https://github.com/Noxtryn/skyglass; a personal build)`.
- Nur die eigenen Daten, nur auf Veranlassung des Spielers, wenig Anfragen: Gesamtgewicht höchstens alle 30 Minuten, ein Rang alle 10, eine
  Rangliste alle 5. Nach 403 oder 429 ist eine halbe Stunde Ruhe.
- Nichts verdienen damit, keine Daten sammeln.

## Um Erlaubnis fragen

Der Besitzer schickt das selbst ab: https://eliteskyblock.com/contact (oder deren Discord).

> Hi! I make SkyGlass, a free and open source (MIT) Fabric client mod for Hypixel SkyBlock: https://github.com/Noxtryn/skyglass - also on
> Modrinth and CurseForge. I would like to show players their own farming weight, their rank and the next player ahead while they farm,
> plus a small window with your farming leaderboards (weight, crops, pests).
>
> Each player's client would ask for that player only, after they switched it on: the profile at most every 30 minutes, a rank at most
> every 10, a leaderboard at most every 5, with a clear user agent and half an hour of silence after a 403 or 429. The window has a
> clickable link to eliteskyblock.com. The HUD card names eliteskyblock.com at its foot; a HUD cannot be clicked while playing, but a click
> on the card opens your site as soon as the chat is open. Is that credit enough for you?
>
> Until you say yes, no public version of the mod contacts your API. May I use it this way, and is there anything you want changed?

## Wenn sie Ja sagen

1. `EliteRanks.PERMITTED = true` (und den Test anpassen), den User-Agent ohne „a personal build“.
2. `weightHud` startet dann in den öffentlichen Ausgaben **aus**: wer es einschaltet, stimmt zu, dass seine Spieler-ID an Elite geht.
3. `PRIVACY.md` (Abschnitt „Farming weight and ranks“) und `docs/STORE-LISTING.md` nachziehen.
4. `weightHud` in `data/other_mods.json` eintragen (Gruppe „Garden“): SkyHanni zeigt es mit `garden.eliteFarmersLeaderboards.enabled=on`. Solange es gesperrt
   ist, lehnt `OtherModsTest` die Zeile ab.
