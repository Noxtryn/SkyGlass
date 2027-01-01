# Privacy – SkyGlass

SkyGlass runs on your computer. Almost everything it does stays there. Only these parts talk to the internet:

## SkyGlass AI and the Agent Pet

- **Off until you allow it.** The first question asks whether questions may go out (Settings > SkyGlass AI > Privacy).
- **What goes out with a question:** your question, the chat so far (at most 12 messages), a screenshot only if you attach one, and -
  if "Send what SkyGlass knows" is on - what SkyGlass sees of your game right now: your island, Ironman, the game language, your
  scoreboard (place, purse, bits, powder, slayer quest), your own tab-list widgets (skills, stats, pet, collection, commissions ... -
  never the lists of other players), the armour you wear, the item you hold and the SkyBlock items in your hotbar, your open todos, the goals you set in SkyAttribute
  and SkyForge, and your Minecraft name and SkyBlock profile name.
- **What the AI may ask your mod while it answers** (same switch): SkyForge and SkyAttribute - their planners answer from your goals
  and what you own - and how many of an item you have and where (inventory, sacks, the storage pages SkyGlass has seen). A change
  there is only proposed; you apply it with a button under the answer. With "SkyGlass AI may work the mod" on, it can also look up
  SkyGlass's settings and their values, your saved routes' names and the places of your island, and change settings, HUD cards and
  the shown way - each with Undo.
- **Where it goes:** the SkyGlass service (a Cloudflare Worker run by the author) and the AI model that answers. Your SkyGlass role decides
  which one, and every answer says who wrote it:
  - **Free model** (everyone): an open model (Gemma or GLM) that runs at Cloudflare, where the service runs too.
  - **Claude** by Anthropic (players with the role Friend, and the author).
  - **Reserve** (the same players, while Claude cannot answer): an open model (GPT-OSS) at Groq.

  An open model gets your question, the chat and what the mod sees of your game, but not your Minecraft name. If you had allowed questions
  before the open models were there, SkyGlass asks you once more.
- **What the service looks up to answer:** the community SkyBlock wiki (hypixelskyblock.minecraft.wiki), Coflnet (prices), Modrinth (mods
  and packs), Hypixel's public API, an open collection of mining routes on GitHub, and - only when Claude answers - the web. With your Minecraft name
  (sent only while "Send what SkyGlass knows" is on) it reads your SkyBlock profile from Hypixel's API before it answers (Mojang turns
  the name into an id): skills and other numbers, purse and bank, pets, collections, armour, equipment, tools and weapons, the accessory
  bag and, when asked, the museum - what your API settings on Hypixel allow. That summary goes to the model with the question; the service
  keeps the profile in memory for ten minutes and stores none of it. Those sites see the service's request - an
  item name, a search word, your Minecraft name at Mojang and Hypixel - never your computer.
- **What the companies behind the models keep** (their own rules, read on 24 December 2026): Cloudflare keeps neither questions nor answers and
  trains nothing with them. Groq keeps them only when it looks into errors or abuse, for up to 30 days. Anthropic deletes them within 30 days,
  later only when a question breaks its usage policy or the law asks for it.
- **What is kept:** nothing of the question or the answer on the service. It counts questions per day with a random installation id
  and a hashed address; if you are signed in for Roles (below), the sign-in goes along with the question so that your role's number
  of questions applies, and the count is then kept under a hash of your account instead. All of these counts are deleted with the
  day. Your chats are saved only on your computer (`config/skyglass/chats/`).

## Roles, Chroma and Diana profiles

- **On unless you switch it off** (Settings > Roles > "Show me to other SkyGlass users"). The first time, a line on the screen says
  so. Off: nothing is sent, and your entry on the service is deleted.
- **Signing in** is a proof with your account's own chat key: Mojang has signed that key for your account, SkyGlass signs one line
  with it, and the service checks both signatures. What is sent: your account id and name, the public half of that key with
  Mojang's signature, and SkyGlass's signature. Your session and the private key never leave the game; the service only learns
  that the account is yours.
- **What the service keeps about you:** your Minecraft account id and name, when you first signed in and were last seen, how often
  you came back, the time played with SkyGlass, the version of the mod, your role, your achievements, the look you gave your name (Chroma) - and, with "My
  Diana numbers and what I wear on my profile" on, the numbers of your Diana card and the names of the armour you wear and the item
  you hold. No address, no chat, nothing about who is near you.
- **Who sees it:** everyone who uses SkyGlass gets the list of users with role and name look (that is how the diamond before a name
  and its colours are drawn). Your Diana profile is shown to SkyGlass users who ask for it by your name (`/sg diana profile`); for it
  the service may read the Diana creatures of your bestiary from Hypixel's API. The author sees the whole list (name, role, play
  time, first and last visit, how often you came back, version) and can give roles.

- **The SkyGlass chat** (`/sgc`): what you write there goes to the service and from there to everyone who uses SkyGlass, with your
  name and role; the service keeps the lines for a day. While you are signed in, the mod asks the service every few seconds for
  new lines - that is also how the others learn that you came online. Both have a switch (Settings > Roles > "SkyGlass chat").

## Voice (push to talk)

- **Off until you switch it on** (Settings > SkyGlass AI > Agent Pet > "Voice (push to talk)"). Switching it on is your consent.
- **The microphone is only on while you hold the key** "Talk to the pet" (at most 15 seconds). A red **REC** dot above the pet shows it
  the whole time. There is no listening in the background and no wake word.
- **What goes out:** only that recording (sound, 16 kHz mono), the game language and the pet's name (so names are spelled right). It
  is never written to your disk.
- **Where it goes:** the SkyGlass service, which has Cloudflare Workers AI (Whisper) turn it into text and sends back only the text.
  The sound and the text are not stored; the service counts recordings per day (40). What you said then goes on like a typed
  question (see above).

## Read answers aloud

- **Off until you switch it on** (Settings > SkyGlass AI > Agent Pet > "Read answers aloud").
- **What goes out:** only the text in the pet's bubble (at most 400 characters) and the game language, to the SkyGlass service, which
  has a Microsoft Azure voice speak it and sends back the sound. Nothing is stored; the service counts readings per day (40) and the
  characters of all readings in a month. Once the month's free characters are used up, the voice of your own computer reads instead.

## Looking up another player

- **Diana profile of someone else** (`/sg diana profile <name>`): the name you typed goes to Mojang's public name service, which
  answers with that account's id; name and id then go to the SkyGlass service, which answers with that player's Diana profile if
  they share one. Your own profile needs no such lookup.

## Party lines (Diana, fishing)

- Burrow and rare-mob waypoints, "this mob is dead", rare catches and the answers to party commands (`!burrows`, `!since` ...) are ordinary
  lines in Hypixel's party chat (an answer goes where it was asked: party or co-op), sent by your own game: whoever reads that chat sees them,
  and so does Hypixel. They are written the way the SBO mod reads and writes them. Nothing of it passes the SkyGlass service. Each has its own
  switch in the settings.

## SBO Party Finder

- **Only while its window is open** (`/sg party`): SkyGlass asks SkyblockOverhaul's public service (api.skyblockoverhaul.com) for the
  parties its players have listed, every 15 seconds. That request says nothing about you; the service sees your address, like any website.
- **When you press "Join" or "Fits me"**, your Minecraft name goes to that service, which answers with your SkyBlock numbers as it keeps
  them (from Hypixel's public API) - the same question SBO's own mod asks. It is asked again after ten minutes at the earliest.
- **"Join" writes one private message to the leader** in Hypixel's chat: they learn that you want to join, and their SBO mod looks up your
  numbers. Nothing of all this passes the SkyGlass service, and SkyGlass lists no party of yours.

## Minecraft connection (26.2, 26.3 and 26.4)

- Fabric loads SkyGlass's mod ID and version from its local jar. SkyGlass does not send its metadata, a mod list or a SkyGlass
  plugin message through the Minecraft connection. The `minecraft:brand` message and channel registrations come from Minecraft
  and Fabric.
- If the optional Hypixel Mod API is installed, SkyGlass subscribes to location updates. The API can send a `hypixel:register`
  message with the subscribed event IDs. SkyGlass also uses ordinary game traffic for commands, party chat and its HUD's latency
  measurement. The server sees that traffic and the player's in-game actions.

## Farming weight and ranks (a build of one's own only)

- **Not in the public editions** (GitHub, Modrinth, CurseForge): Elite asks public projects for their permission first. Until they have
  given it, those editions have neither the card nor the request. "Weight / h" on the milestone card asks nobody: it is worked out on
  your computer.
- **Where it is in:** on unless you switch it off (Settings > Farming > "Farming weight and rank"). While you farm on the Garden, or
  look at the leaderboards, SkyGlass asks eliteskyblock.com for your farming weight and your places - with your Minecraft account's id
  and your SkyBlock profile's id, a few times an hour. Elite reads that profile from Hypixel's public API and shows it on its site, like
  every profile somebody looks up there. Their privacy policy: https://eliteskyblock.com/privacy.

## Waypoint routes from the web

- **Only when you ask for one:** opening the route catalog (it reads the list of public routes, and the version of those you installed),
  clicking a route or installing one (yourself, or SkyGlass AI when you ask it for a route), or pasting a waypointermod.com link,
  downloads that list or route from
  waypointermod.com. The site sees the request (your address, like any website you open) - nothing about your account or your game.

## Your picture on the Hub's map

- With a link (`/sg hubmap`), SkyGlass downloads that picture from the address you entered; the site sees the request, nothing about your
  account or your game. A copy stays in `config/skyglass/`. A file of yours is only read on your computer. No one else sees the picture.

## The wiki key

- Pressing the wiki key over an item opens the community wiki (hypixelskyblock.minecraft.wiki) in your browser, with the item's
  plain name as the search word. Only then, and only that name.

## Other online parts

These download public data. Each site sees the request itself, including your address and what was requested. Price and item feeds,
the GitHub updater use the product name `SkyGlass` as their HTTP user agent.

- **Prices:** hysky.de (Bazaar, lowest BINs, averages, NPC and motes prices), with Hypixel's public API and moulberry.codes as a
  fallback. Kept in `config/skyglass/prices.json`.
- **Item list and the mayor:** Hypixel's public API (no key, nothing about your profile).
- **Enchantment data:** one file from the SkyHanni-REPO on GitHub.
- **Player-head pictures of items:** Mojang's texture server (textures.minecraft.net), the same one the game itself uses.
- **Updates (GitHub edition):** SkyGlass asks GitHub for the latest release and downloads it. The store edition has no updater.

## Now playing (the music card)

Off until you switch it on. The song comes from your own computer (Windows' or Linux' media controls), never from an account. On Linux the cover is loaded from Spotify's
picture server (`i.scdn.co`) when Spotify names one there: Spotify sees the request for that picture and your address, nothing else.

## The store edition (Modrinth, CurseForge)

- Roles, the SkyGlass chat and name looks are **off until you say yes** on the first start; everything else on this page is the
  same. It has no ESP and no updater.

## What stays on your computer

- Your settings, profiles, trackers, routes, storage pages, chats with the AI (`config/skyglass/`).
- **Other SkyBlock mods you have** (SkyHanni, Skyblocker, SkyOcean, Custom Scoreboard, Feesh, SBO, Skysoft): to show nothing twice, SkyGlass looks in
  their settings files which of their features are on. It never writes to these files, and nothing of them is sent anywhere.
- The debug recorder (`/sg debug start`) writes what the game sent and what SkyGlass did to a file in `config/skyglass/` - it is
  sent nowhere; you decide whether to share it.

Questions: open an issue on github.com/Noxtryn/SkyGlass.
