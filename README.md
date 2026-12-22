<p align="center">
  <a href="https://noxtryn.github.io/SkyGlass/"><img src="docs/readme/banner.webp" width="100%" alt="SkyGlass - SkyBlock, refined. One mod for all of Hypixel SkyBlock, for Minecraft 26.2, 26.3 and 26.4."></a>
</p>

<p align="center">
  <a href="https://noxtryn.github.io/SkyGlass/"><img src="docs/readme/btn-website.svg" height="44" alt="Website"></a>&nbsp;
  <a href="https://github.com/Noxtryn/SkyGlass/releases/latest"><img src="docs/readme/btn-download.svg" height="44" alt="Download"></a>&nbsp;
  <a href="#install"><img src="docs/readme/btn-minecraft.svg" height="44" alt="Minecraft 26.2, 26.3 and 26.4 with Fabric"></a>&nbsp;
  <a href="#more-by-freelocs"><img src="docs/readme/btn-more.svg" height="44" alt="More by Freelocs"></a>
</p>

<p align="center">
  <b>SkyGlass</b> is a free client mod for <b>Hypixel SkyBlock</b> - one mod for the whole game.<br>
  HUD and scoreboard, menus and storage, helpers for every island and an AI that knows your profile, in one calm look.<br>
  <b>SkyAttribute</b> and <b>SkyForge</b> come inside: one jar, three tools.
</p>

<p align="center">
  <img src="docs/readme/scenes/hero.webp" width="100%" alt="SkyGlass's HUD cards coming in over a SkyBlock island">
</p>

## Tour

Every moving picture here is SkyGlass itself: its own cards and windows, drawn by the mod's code, over the islands they belong to.

### Cards that know where you are

Each island brings its own cards, and they leave with you. In the mines: commissions with a guide, powder, the forge and the Crystal
Hollows map. In the Garden: crops per hour, pests, visitors, contests and the composter. On the water and in the woods: bites, rare
sea creatures, trophy fish, trees, shards and the hunt.

<img src="docs/readme/scenes/islands.webp" width="100%" alt="Mining, Garden, fishing and foraging cards over their islands">

### Everything you own, in one window

Every backpack and Ender Chest page side by side, with a search that finds an item wherever it is - and every item in the game in a
list of its own, with prices, recipes and uses. Nothing assumes you buy from the Bazaar: SkyGlass is made on Ironman.

<img src="docs/readme/scenes/storage.webp" width="100%" alt="The storage window and the item list">

### One app for every setting

Type `/sg`. Every switch stands once, sorted by island and skill, and a search finds it in a word. Profiles switch your whole setup
with a click. If you keep another SkyBlock mod, SkyGlass asks once who shows what, so nothing is there twice.

<img src="docs/readme/scenes/settings.webp" width="100%" alt="The settings app: a skill page, the search and the look">

### Two looks, both finished

**Glassy** is smoked glass like a gauge, with its own type. **Classic** is the game's own font with a shadow - the way SkyBlock mods
have always looked. One switch changes every card and window.

<img src="docs/readme/scenes/themes.webp" width="100%" alt="The same HUD in the Glassy look and in the Classic look">

### An assistant that knows your game

Ask SkyGlass AI in your own words, in German or English. It reads your SkyBlock profile, looks things up in the wiki, prices and the
web, shows every step while it works, and changes settings or HUD cards on your word - each with Undo. Type `/sg ai`.

<img src="docs/readme/scenes/ai.webp" width="100%" alt="SkyGlass AI's window">

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>On your screen</h3>
      <ul>
        <li>A scoreboard and tab list rebuilt from the game's own lines, sorted by what you do</li>
        <li>Health and mana bars, health bars over mobs with Hypixel's numbers</li>
        <li>A chat with tabs for public, party and guild, and the noise filtered out</li>
        <li>Money making: one card for what you grind right now, with coins per hour and your goal</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>On the islands</h3>
      <ul>
        <li><b>Mining:</b> commissions with the way, powder, forge, cold, Nucleus crystals, metal detector</li>
        <li><b>Farming:</b> crop milestones, pests, visitors, contests, composter, farming weight</li>
        <li><b>Fishing:</b> bite countdown, sea creatures with health, trophy fish, bait counted with your sack</li>
        <li><b>Foraging and hunting:</b> trees, whispers, shards, Critter Safari, Trevor</li>
        <li><b>Diana:</b> the next burrow without the spade again, Mob and Treasure apart, several chains, party waypoints</li>
        <li><b>Combat:</b> slayer bosses and minibosses, the Crimson Isle's reputation and quests</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Items and menus</h3>
      <ul>
        <li>Storage, wardrobe and equipment as large windows, every item with its worth (NPC value on Ironman)</li>
        <li>The Auction House and Bazaar with the price under every offer and a search that remembers</li>
        <li>SkyGlass Icons: 120+ menu icons in two styles - coloured tiles or modern symbols - as their own resource pack</li>
        <li>Press O: one list of everything you own, and it takes you there</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>AI and tools</h3>
      <ul>
        <li><b>SkyGlass AI</b> with sources under every answer; plans become todos</li>
        <li><a href="https://github.com/Noxtryn/SkyAttribute">SkyAttribute</a> (shards, attributes, fusions) and <a href="https://github.com/Noxtryn/SkyForge">SkyForge</a> (forge planner) inside</li>
        <li><b>Glassy</b>, a little glass pet: write <code>hey Glassy …</code> and it opens a page, a menu or a warp</li>
        <li>Roles, Chroma names and the SkyGlass chat</li>
      </ul>
    </td>
  </tr>
</table>

Your keys and short commands, an Ironman planner, a self-updating jar, and frames first: every card is drawn as one piece, and
nothing shows on an island it does not belong to. Everything that changed, version by version: [CHANGELOG.md](CHANGELOG.md).

## Install

1. **Minecraft 26.2, 26.3 or 26.4** with **Fabric Loader 0.20.1** or newer and **Java 25**.
2. Put **Fabric API** and the SkyGlass jar for your version from [Releases](https://github.com/Noxtryn/SkyGlass/releases/latest)
   into your `mods` folder: `+mc26.2`, `+mc26.3` or `+mc26.4` in its name is your Minecraft version, `-legit` or `-cheat` the
   edition (below). Never both at once. SkyAttribute and SkyForge are inside - if you still have their own jars there, you can remove them.
3. In the game, type `/sg`. The settings open, and from here on the cheat edition updates itself.

**Two editions.**

| | `-legit` | `-cheat` |
|---|---|---|
| Where | GitHub, Modrinth, CurseForge (there without the word in its name) | GitHub only |
| ESP, outlines through walls | no | yes |
| Things that act by themselves (hold attack, refill from sacks, automatic party lines, repeated warps) | no | yes |
| AutoTools | no | only for 26.2 |
| Updates | your launcher, or by hand | by itself |

> [!WARNING]
> The cheat edition does what Hypixel does not allow: it shows mobs, blocks and secrets **through walls**, and for 26.2 it has
> **AutoTools** that play for you. Using it can get your account banned. Hypixel approves no mod - the legit edition is used at your
> own risk, too.

## Good to know

<details>
<summary><b>Is it allowed on Hypixel?</b></summary>

Hypixel approves no mod; every mod is used at your own risk. The legit edition changes what your screen shows and never plays for you:
no ESP, no macros, nothing that acts by itself. The cheat edition has ESP and automation, which Hypixel does not allow.
</details>

<details>
<summary><b>Does it send anything about me?</b></summary>

SkyGlass downloads public game data - item prices (hysky.de, falling back to Hypixel's API and
moulberry.codes), Hypixel's item list and mayor election, enchantment data from the SkyHanni-REPO, head textures from
textures.minecraft.net like the game itself - and asks GitHub for the newest version. Waypoint routes come from waypointermod.com,
only when you open the catalog or paste a link.

When you ask SkyGlass AI, SkyAttribute or SkyForge something - and only after you allowed it once - the question goes to the
SkyGlass service and to Claude by Anthropic, with the chat so far, a screenshot if you attached one, and what SkyGlass sees of your
game: island, Ironman status, game language, your scoreboard and your own tab-list widgets (purse, skills, stats, pet ...), your
armour and held item, your todos, your SkyAttribute and SkyForge goals and their last chat, and your Minecraft name and profile name
so your profile can be read (all of that can be switched off). To answer, the service looks things up - the community SkyBlock
wiki, Coflnet for prices, Modrinth, Hypixel's API, the web - and Claude may ask SkyForge, SkyAttribute and your item counts in the
mod; a change there is only proposed and you apply it with a button. Nothing of your questions is stored there.

Roles, Chroma and Diana profiles sign in with your Minecraft account. Messages sent with <code>/sgc</code> go through the SkyGlass
service to other SkyGlass users. The switches and the data each feature uses are described in [PRIVACY.md](PRIVACY.md).

Talking to the Agent Pet is off until you switch on "Voice". Then the microphone is on only while you hold its key (at most 15
seconds, with a red REC dot); that recording goes to the SkyGlass service, Cloudflare turns it into text, and neither is stored.
Details: [PRIVACY.md](PRIVACY.md).
</details>

<details>
<summary><b>Does it work on Ironman?</b></summary>

Yes. It is made by an Ironman player. Prices show at NPC value, and no feature assumes that you buy from the Bazaar or the Auction
House.
</details>

<details>
<summary><b>Does the AI know everything?</b></summary>

No. It searches the web for what may have changed and names its sources, but it can be wrong - check what matters. SkyAttribute and
SkyForge compute their numbers themselves; their assistants only pick what to show.
</details>

<details>
<summary><b>Which Minecraft versions does it support?</b></summary>

Minecraft 26.2, 26.3 and 26.4 with Fabric, each with a jar of its own.
</details>

## More by Freelocs

<table>
  <tr>
    <td width="50%" valign="top">
      <a href="https://github.com/Noxtryn/SkyAttribute"><img src="docs/readme/project-skyattribute.webp" alt="SkyAttribute"></a>
      <h3><a href="https://github.com/Noxtryn/SkyAttribute">SkyAttribute</a> <sub>inside SkyGlass</sub></h3>
      <p>Shards, attributes and fusions for Hypixel SkyBlock: a lexicon, a fusion calculator, a planner and an assistant.</p>
    </td>
    <td width="50%" valign="top">
      <a href="https://github.com/Noxtryn/SkyForge"><img src="docs/readme/project-skyforge.webp" alt="SkyForge"></a>
      <h3><a href="https://github.com/Noxtryn/SkyForge">SkyForge</a> <sub>inside SkyGlass</sub></h3>
      <p>The forge planner: every forge and crafting recipe, a goal planner without the Bazaar, your forge slots and timers, and an assistant.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <a href="https://github.com/Noxtryn/SkyGlass/releases/tag/aetherion-0.3.1"><img src="docs/readme/project-aetherion.webp" alt="Aetherion"></a>
      <h3><a href="https://github.com/Noxtryn/SkyGlass/releases/tag/aetherion-0.3.1">Aetherion</a></h3>
      <p>The SkyBlock texture pack: items, mining and foraging blocks, cursors and skies in one look. It needs the mods Catharsis and Entity Texture Features.</p>
    </td>
  </tr>
</table>

## For developers

- **Build:** JDK 25, then `./gradlew build` (Windows: `gradlew.bat build`). The jar is in `build/libs`. To put SkyAttribute and
  SkyForge inside, build them from their repositories first and lay their jars into `libs/nested/` (see
  [docs/WORKFLOW.md](docs/WORKFLOW.md), "AI Tools"); GitHub's build does this by itself.
- **Read first:** [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is built, [docs/WORKFLOW.md](docs/WORKFLOW.md) for
  building, testing and releasing, [docs/GUIDE.md](docs/GUIDE.md) for the older feature guide.
- **Website:** the page at [noxtryn.github.io/SkyGlass](https://noxtryn.github.io/SkyGlass/) lives in [`site/`](site); its moving
  scenes and this README's are made by [`tools/media`](tools/media/media.mjs) from the offline painter's pictures.

## Licence

MIT - SkyGlass, SkyAttribute and SkyForge alike. Item, chat and game data come from the NotEnoughUpdates-REPO, the SkyHanni-REPO
and SkyblockRepo (MIT), farming weight from Elite's farming-weight (MIT). Three things are not MIT: the list of rare catches is data from
Feesh (Apache-2.0), how Diana's spade trail and burrows behave was measured with the help of SBO's source (Apache-2.0; facts only, no
code), and the letters of the Glassy theme are Russo One by Jovanny Lemonad (SIL Open Font License 1.1). Every licence text and
notice is in `src/main/resources/assets/skyglass/data` and `.../font`. All code is original. The AI is
Claude by Anthropic, reached through the SkyGlass service. SkyGlass is not affiliated with Hypixel Inc., Mojang, Microsoft or
Anthropic.

<p align="center"><sub>The cards and windows are drawn by SkyGlass's own code outside the game; the islands behind them are illustrations.</sub></p>
