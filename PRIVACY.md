# Privacy – SkyGlass

SkyGlass runs on your computer. Almost everything it does stays there. Only these parts talk to the internet:

## SkyGlass AI and the Agent Pet

- **Off until you allow it.** The first question asks whether questions may go out (Settings > SkyGlass AI > Privacy).
- **What goes out with a question:** your question, the chat so far (at most 12 messages), a screenshot only if you attach one, and -
  if "Send what SkyGlass knows" is on - what SkyGlass sees of your game right now: your island, Ironman, the game language, your
  scoreboard (place, purse, bits, powder, slayer quest), your own tab-list widgets (skills, stats, pet, collection, commissions ... -
  never the lists of other players), the armour you wear and the item you hold, your open todos, the goals you set in SkyAttribute
  and SkyForge, and your Minecraft name and SkyBlock profile name.
- **What Claude may ask your mod while it answers** (same switch): SkyForge and SkyAttribute - their planners answer from your goals
  and what you own - and how many of an item you have and where (inventory, sacks, the storage pages SkyGlass has seen). A change
  there is only proposed; you apply it with a button under the answer.
- **Where it goes:** the SkyGlass service (a Cloudflare Worker run by the author) and Claude by Anthropic. To answer, the service
  looks things up: the community SkyBlock wiki (hypixelskyblock.minecraft.wiki), Coflnet (prices), Modrinth (mods and packs),
  Hypixel's public API, an open collection of mining routes on GitHub, and the web through Claude's search. With your Minecraft name
  it may read your SkyBlock profile from Hypixel's API (Mojang turns the name into an id). Those sites see the service's request - an
  item name, a search word, your Minecraft name at Mojang and Hypixel - never your computer.
- **What is kept:** nothing of the question or the answer on the service. It counts questions per day with a random installation id
  (no name, no account) and a hashed address that is deleted with the day. Your chats are saved only on your computer
  (`config/skyglass/chats/`).

## Roles, Chroma and Diana profiles

- **On unless you switch it off** (Settings > Roles > "Show me to other SkyGlass users"). The first time, a line on the screen says
  so. Off: nothing is sent, and your entry on the service is deleted.
- **Signing in** is a proof with your account's own chat key: Mojang has signed that key for your account, SkyGlass signs one line
  with it, and the service checks both signatures. What is sent: your account id and name, the public half of that key with
  Mojang's signature, and SkyGlass's signature. Your session and the private key never leave the game; the service only learns
  that the account is yours.
- **What the service keeps about you:** your Minecraft account id and name, when you first signed in and were last seen, the time
  played with SkyGlass, the version of the mod, your role, your achievements, the look you gave your name (Chroma) - and, with "My
  Diana numbers and what I wear on my profile" on, the numbers of your Diana card and the names of the armour you wear and the item
  you hold. No address, no chat, nothing about who is near you.
- **Who sees it:** everyone who uses SkyGlass gets the list of users with role and name look (that is how the diamond before a name
  and its colours are drawn). Your Diana profile is shown to SkyGlass users who ask for it by your name (`/sg diana profile`); for it
  the service may read the Diana creatures of your bestiary from Hypixel's API. The author sees the whole list (name, role, play
  time, last visit, version) and can give roles.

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
  has a Microsoft Azure voice speak it and sends back the sound. Nothing is stored; the service counts readings per day (40).

## Other online parts

These only download public data; nothing about you goes with them.

- **Prices and the mayor:** public data from the Hypixel API and community price lists.
- **Updates:** SkyGlass asks GitHub for the latest release and downloads it.
- **Aetherion:** downloaded from GitHub only when you turn on "Use Aetherion".

Questions: open an issue on github.com/Noxtryn/SkyGlass.
