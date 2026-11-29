<p align="center">
  <a href="https://noxtryn.github.io/SkyGlass/"><img src="docs/readme/banner.webp" width="100%" alt="SkyGlass - SkyBlock, refined. One mod for all of Hypixel SkyBlock, for Minecraft 26.2 with Fabric."></a>
</p>

<p align="center">
  <a href="https://noxtryn.github.io/SkyGlass/"><img src="docs/readme/btn-website.svg" height="44" alt="Website"></a>&nbsp;
  <a href="https://github.com/Noxtryn/SkyGlass/releases/latest"><img src="docs/readme/btn-download.svg" height="44" alt="Download"></a>&nbsp;
  <a href="#install"><img src="docs/readme/btn-minecraft.svg" height="44" alt="Minecraft 26.2 with Fabric"></a>&nbsp;
  <a href="#more-by-freelocs"><img src="docs/readme/btn-more.svg" height="44" alt="More by Freelocs"></a>
</p>

<p align="center">
  <b>SkyGlass</b> is a free client mod for <b>Hypixel SkyBlock</b>.<br>
  HUD, scoreboard, tab list, chat, menus, trackers and helpers for every island, all in one calm glass look.<br>
  <i>Simple outside. Rich inside.</i>
</p>

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/readme/card-scoreboard.webp" alt="SkyGlass's scoreboard card over a floating island">
      <h3>A scoreboard that knows where you are</h3>
      <p>The scoreboard and the tab list are rebuilt from the game's own lines and sorted by what you are doing. Each island brings its own lines, and they are gone when you leave.</p>
    </td>
    <td width="50%" valign="top">
      <img src="docs/readme/card-menus.webp" alt="A storage menu as glass slots, with a tooltip that shows an item's worth">
      <h3>Menus that fit</h3>
      <p>Storage, wardrobe and equipment as large glass cards. Every item shows what it is worth, on Ironman at NPC value.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/readme/card-mining.webp" alt="A mine hall with SkyGlass's commissions card">
      <h3>Mining</h3>
      <p>Commissions with the way there, powder per hour, Heart of the Mountain costs in the tooltip, the cold counted down. In the Crystal Hollows: your Nucleus crystals at a glance and a solver for the metal detector.</p>
    </td>
    <td width="50%" valign="top">
      <img src="docs/readme/card-fishing.webp" alt="A pier over lava with SkyGlass's fishing card">
      <h3>Fishing</h3>
      <p>The bite as a countdown, your sea creatures with their health, trophy fish with what each one needs, and a title when the rare one comes.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/readme/card-foraging.webp" alt="A forest of giant trees with SkyGlass's foraging card">
      <h3>Foraging and hunting</h3>
      <p>Tree progress, logs and whispers per hour, shards with every way to get them, and Trevor's way to your animal.</p>
    </td>
    <td width="50%" valign="top">
      <img src="docs/readme/card-garden.webp" alt="A farm island with SkyGlass's garden card">
      <h3>Garden</h3>
      <p>Visitors with what they ask for and what you already have, pests by plot, the composter's cheapest feed, a card for your farming speed.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/readme/card-look.webp" alt="The commissions card in glass, its bars from red over yellow to green">
      <h3>One look. Yours.</h3>
      <p>One look - frosted glass, drawn sharp at your screen's own resolution - and ten accent colours. Every card, menu and tooltip follows.</p>
    </td>
    <td width="50%" valign="top">
      <img src="docs/readme/card-keys.webp" alt="Short commands and keys that send long commands">
      <h3>Your keys, your shortcuts</h3>
      <p>Put any command on a key. Give long commands a short word: <code>/h</code> sends <code>/hub</code>.</p>
    </td>
  </tr>
</table>

**Also inside**

- **Slayer:** a boss card with the time it takes, kills until the next level, and a goal that counts the bosses down for you.
- **Planner:** an Ironman planner and a forge planner that start from what you own and tell you the next step.
- **Chat:** a glass chat with tabs for public, party and guild, and the noise filtered out.
- **One settings app:** type `/sg`. Every option stands in one place, and a search finds it.
- **It updates itself:** a new version downloads in the background and goes in when you close the game.
- **Made on Ironman, frames first:** nothing assumes you buy from the Bazaar, every card is drawn as one piece, and nothing shows
  on an island it does not belong to.

Everything that changed, version by version: [CHANGELOG.md](CHANGELOG.md).

## Install

1. **Minecraft 26.2** with **Fabric Loader 0.20.1** or newer and **Java 25**.
2. Put **Fabric API** (0.161.0+26.2 or newer) and `skyglass-<version>.jar` from
   [Releases](https://github.com/Noxtryn/SkyGlass/releases/latest) into your `mods` folder.
3. In the game, type `/sg`. The settings open, and from here on SkyGlass updates itself.

> [!WARNING]
> SkyGlass contains **ESP**: mobs, blocks and secrets highlighted through walls. Since 2.0 it is locked and hidden until you
> unlock it yourself in the settings ([how](CHANGELOG.md#20---soft-cheats-locked-streamer-mode-mod-menu-aetherion)). Hypixel
> does not allow it, and using it can get your account banned. Use at your own risk; each of these features has its own switch.

## Good to know

<details>
<summary><b>Is it allowed on Hypixel?</b></summary>

Hypixel approves no mod; every mod is used at your own risk. SkyGlass changes what your screen shows and never plays for you: no
macros, no automation. It also contains ESP features, which Hypixel does not allow. They are locked until you unlock them yourself.
</details>

<details>
<summary><b>Does it send anything about me?</b></summary>

No. SkyGlass only downloads public game data - item prices (hysky.de, falling back to Hypixel's API and moulberry.codes), Hypixel's
item list and mayor election, enchantment data from the SkyHanni-REPO, head textures from textures.minecraft.net like the game
itself - and asks GitHub for the newest version. It sends nothing about you, and there is no login.
</details>

<details>
<summary><b>Does it work on Ironman?</b></summary>

Yes. It is made by an Ironman player. Prices show at NPC value, and no feature assumes that you buy from the Bazaar or the Auction
House.
</details>

<details>
<summary><b>Which Minecraft versions does it support?</b></summary>

Minecraft 26.2 with Fabric. Other versions are not planned.
</details>

## More by Freelocs

<table>
  <tr>
    <td width="50%" valign="top">
      <a href="https://github.com/Noxtryn/SkyAttribute"><img src="docs/readme/project-skyattribute.webp" alt="SkyAttribute"></a>
      <h3><a href="https://github.com/Noxtryn/SkyAttribute">SkyAttribute</a></h3>
      <p>Shards, attributes and fusions for Hypixel SkyBlock: a lexicon, a fusion calculator, a planner and an assistant.</p>
    </td>
    <td width="50%" valign="top">
      <a href="https://github.com/Noxtryn/SkyGlass/releases/tag/aetherion-0.3.1"><img src="docs/readme/project-aetherion.webp" alt="Aetherion"></a>
      <h3><a href="https://github.com/Noxtryn/SkyGlass/releases/tag/aetherion-0.3.1">Aetherion</a></h3>
      <p>The SkyBlock texture pack: items, mining and foraging blocks, cursors and skies in one look. It needs the mods Catharsis and Entity Texture Features.</p>
    </td>
  </tr>
</table>

## For developers

- **Build:** JDK 25, then `./gradlew build` (Windows: `gradlew.bat build`). The jar is in `build/libs`.
- **Read first:** [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is built, [docs/WORKFLOW.md](docs/WORKFLOW.md) for
  building, testing and releasing, [docs/GUIDE.md](docs/GUIDE.md) for the older feature guide.
- **Website:** the page at [noxtryn.github.io/SkyGlass](https://noxtryn.github.io/SkyGlass/) lives in [`site/`](site).

## Licence

MIT. Item, chat and game data come from the NotEnoughUpdates-REPO, the SkyHanni-REPO and SkyblockRepo (all MIT; their licence
texts are in `src/main/resources/assets/skyglass/data`). All code is original. SkyGlass is not affiliated with Hypixel Inc.,
Mojang or Microsoft.

<p align="center"><sub>The pictures are illustrations, not screenshots.</sub></p>
