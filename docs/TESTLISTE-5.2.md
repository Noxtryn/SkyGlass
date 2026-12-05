# Testliste Phase 1–6 (Stand 5.12.2026)

Alles ist gebaut und in Toyota, Nissan und „SkyGlass“ (26.3) installiert. Im Spiel ist noch nichts davon getestet.
Einstellungen: `/sg`. Tasten: unter **Keys**.

## Phase 1 – Schutz vor dem falschen Klick (Inventory & Items)
- [ ] **NPC-Verkauf:** ein Item, das im Bazaar/AH viel mehr wert ist, als der NPC zahlt, hat einen gelben Rahmen. Ein normaler Klick verkauft es **nicht**, Strg+Klick verkauft es.
- [ ] **Ausgrauen:** In der Accessory Bag ist alles außer Accessories grau und nicht klickbar. Dasselbe gilt für Sack of Sacks, Potion Bag, Fishing Bag und Quiver.
- [ ] **Soulbound:** Im Handel und in „Create Auction“ sind Soulbound-Items grau.
- [ ] **Item-Sperre:** Ein gesperrtes Item lässt sich auch in „Create Auction“ nicht einlegen.
- [ ] **Hotbar-Slot sperren:** Mit der Maus über einem Hotbar-Slot Strg+L drücken. Was dort liegt, lässt sich nicht wegwerfen (Q) oder verkaufen. Noch einmal Strg+L entsperrt den Slot.
- [ ] **Zweiter Rechtsklick:** Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby Duck und eine volle Rosewater Flask werden erst beim zweiten Rechtsklick benutzt.
- [ ] **Pickaxe auf der eigenen Insel:** Ein Rechtsklick löst keine Fähigkeit aus.
- [ ] **Garden:** Mit der Angel in der Hand geht kein Crop kaputt.
- [ ] **Experimente:** Im Ultrasequencer und im Chronomatron wird ein falscher Klick nicht gesendet; Strg+Klick sendet ihn trotzdem.

## Phase 2 – Zahlen und Marken auf Slots (braucht „Level numbers on items“)
- [ ] **Bestiary:** Jede Familie zeigt ihre Stufe auf dem Icon (grün = maxed, graue 0 vor der ersten Stufe). Ein Gebiet zeigt, wie viele Familien fertig sind, und der Meilenstein steht auf seinem Icon.
- [ ] **Bestiary-Tooltip:** Der Tooltip einer Familie zeigt die Kills bis zur nächsten und bis zur letzten Stufe.
- [ ] **SkyBlock Leveling:** Jede Scheibe zeigt ihr Level (grün = erreicht, gold = das nächste, lila = der nächste Meilenstein).
- [ ] **Stats Tuning:** Das Icon zeigt die freien Punkte, auch im Thaumaturgy-Menü.
- [ ] **Sacks:** Ein volles Item hat einen roten Rahmen.

## Phase 3 – Mehr im Tooltip (Item Info > Details)
- [ ] **Personal Compactor / Deletor:** Der Tooltip listet die eingestellten Items auf; beim Deletor steht dazu, ob er an ist.
- [ ] **Gefärbte Rüstung:** Der Tooltip zeigt die Farbe als Hex-Code mit einem Farbquadrat.
- [ ] **Moby-Duck** (wächst beim Halten): Der Tooltip zeigt, wie lange du sie gehalten hast und wie lange es ungefähr bis zur Entwicklung dauert.
- [ ] **Trophy Fish:** Der Tooltip zeigt, wie viele Magmafish das Filet gibt und was sie wert sind.
- [ ] **Focus-Taste:** Unter Keys „Tooltips: only the name while held“ eine Taste setzen. Solange sie gedrückt ist, zeigt der Tooltip nur den Namen.

## Phase 4 – Alltag
- [ ] **Köcher-Warnung:** Ein kurzer Text kommt bei unter 50 Pfeilen, bei unter 10 und bei leerem Köcher (Köcher im letzten Hotbar-Slot).
- [ ] **Hand-Schwung:** Bei einem Rechtsklick mit einer Fähigkeit (Hyperion, Pickonimbus …) schwingt die Hand.
- [ ] **Leere Scheiben:** Ein Klick auf eine namenlose Glasscheibe im Menü passiert nicht. Gegenprobe: In Experimenten und der Harfe gehen Klicks normal.
- [ ] **`/bp -`** öffnet den zuletzt offenen Backpack, **`/ec -`** die zuletzt offene Ender-Chest-Seite.
- [ ] **Echtzeit auf dem Scoreboard:** Lines > Top > Real time einschalten; die Uhrzeit (HH:mm) erscheint.
- [ ] **Fullbright-Stärke:** Der Regler geht von 10 bis 100 %, und die Helligkeit ändert sich mit.

## Phase 5 – Lebensbalken (Combat)
- [ ] Unter dem Namen jedes Mobs mit „x/y❤“ ist ein dünner Balken: grün, unter der Hälfte gelb, unter einem Viertel rot.
- [ ] Hinter einer Wand ist kein Balken zu sehen.
- [ ] Der Regler für die Reichweite (Standard 24 Blöcke) wirkt.
- [ ] Der Schalter „Zahlen aus dem Namen“ nimmt „100/100❤“ aus dem Namen, der Balken bleibt.
- [ ] **FPS:** Bei vielen Mobs (Hub, Spider's Den) gibt es keinen spürbaren Einbruch.

## Phase 6 – Slayer (Combat & Slayer)
- [ ] **Items am Boden:** Während einer Quest steht über Drops im Umkreis von 12 Blöcken „Name xN · Preis“, in der Rarity-Farbe. Hinter Wänden steht nichts.
- [ ] **Maddox:** Unter Keys „Call Maddox“ eine Taste setzen. Nach einem Boss (besiegt oder FAILED) erscheint „Taste: call Maddox“, und die Taste ruft Maddox an.
- [ ] *(Schalter an)* **Kampfgeräusche:** Solange dein Boss lebt, sind die Geräusche seiner Art aus (Blaze, Spider, Wolf, Enderman, Zombie). Danach sind sie wieder da.
- [ ] *(Schalter an)* **Enderman-Partikel:** Im End ist der lila Portal-Wirbel weg.
- [ ] *(Schalter an)* **Billige Drops:** Während einer Quest verschwindet ein einfacher „RARE DROP!“ unter 100k aus dem Chat. „VERY RARE“ und Epic bleiben stehen.

## Auch neu seit 5.1
- [ ] **Graue Enchants:** Jeder Enchant hat wieder die Farbe seines Levels; Enchants, die bei dir noch nicht wirken, sind dunkler.
- [ ] **Route aufnehmen:** Tasten für Aufnahme an/aus, Punkt setzen und letzten Punkt zurücknehmen; jeder Warp setzt einen Punkt. Dazu Routen-Tasten für nächster Punkt, voriger Punkt und Stopp.

Wenn etwas nicht geht: am besten Screenshot und dazu, welche Zeile.
