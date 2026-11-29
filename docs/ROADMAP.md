# SkyGlass roadmap

Goal: the basic features of Skyblocker and SkyHanni, re-built in SkyGlass's own glass style (no code copied; data only from MIT-licensed SkyHanni-REPO and public price services), released step by step.
Each step is tested in the dev client and shipped on its own.

| Step | Version | Content | State |
|---|---|---|---|
| 0 | 1.4.x | Glass HUD, scoreboard, tab list, chat, storage, sets, inventory, rarity, Mineshaft ESP, commission HUD, FPS/Ping/TPS, boss bars, teleport preview + smooth teleport | done |
| 1 | 1.5.0 | Chat compacting + filter, reward blocks in one line (tree gifts, powder / loot chests, commissions), powder chest helper (box, timer, lock), darker tooltips, event times (computer time) | done |
| 2 | 1.6.0 | Item prices (Bazaar, lowest BIN, NPC) in tooltips, search overlay for AH / Bazaar / Museum signs with core-letter matching, sign calculator, museum helper, level numbers on items, event times in SkyBlock's calendar menu | done |
| 3 | 1.7.0 | Pathfinding (A* on the loaded world, glass path line), waypoints (`/sg wp`, chat coordinates), fairy souls, Garden pests (plots, infested plots, vacuum direction) with paths, commission navigation | done |
| 4 | 1.8.0 | Crystal Hollows map (areas, structures found by zone name and block scan, player, waypoints), area walls, powder grinding counters on the map; curved path line | done |
| 4b | 1.8.1 | HUD editor (drag & drop, size), enchantment colours + hidden descriptions, item info with Skyblocker's prices, all Crystal Hollows structures with ESP at their height, commission guide (path to the next ore / metal / gemstone / mob, sticky per slot, skips commissions that do not count here) | done |
| 5 | 1.9.0 | Item pickup log (inventory + sacks), session profit tracker (items x price, per hour, slayer costs, powder chests), sack message values; Crystal Hollows structures by block scan; feature map (docs/FEATURES-MAP.md) | done |
| 5b | 1.10.0 | Estimated item value, chest value, profit tracker per scenario, metal detector + wishing compass solvers, commission guide refresh on the Commissions menu | done |
| 6 | 1.11 - 1.38 | Slayer (boss card, highlights, alerts, kill times), fishing (dashboard, sea creatures, trophy fish), Garden (pests, visitors, farming), Dungeons basics (starred mobs, keys, reward chests), Diana, End, foraging / hunting, mining effects, damage numbers | done |
| 7 | 1.39 - 1.41 | Luck moments, icons from SkyblockRepo, slayer session card + boss ESP, settings screen, effects level, reforge helper, geyser square, FPS work (one GUI element per card) | done |
| 8 | 1.42.0 | Hoppity's Hunt (eggs, rabbits, eggs card), Chocolate Factory (stray rabbits, best upgrade, stats card), Rift time titles + motes per hour | done |
| 9 | 1.43.0 | Dashboard (`/sg dashboard`) with the forge planner: recipe tree, raw materials with "have", forge time (all, longest chain, with N slots, Quick Forge), steps (ready now, collect next, full order) | done |
| 9b | 1.43.1 | Commission guide: no flicker at a vein (anchored vein), Glacite commission title only when it is the last one doable in the tunnels | done |
| 10 | 1.44.0 | Ironman planner on the dashboard (goals, maxed mining gear preset, stock read from sacks / storage / inventory, forge slots from the tab list, HotM / powder / commissions of the day) + todos (automatic, own, daily, drag to sort, "Today" HUD card) | done |
| 10b | 1.45.0 | Themes (Glassy, Solid, Classic, Minimal) for everything incl. item tooltips; all 8,999 items + 3,038 recipes (forge, crafting, NPC shop) in the planner; "have" counted up through compacted forms; tracker mining items by data | done |
| 10c | 1.46.0 | Themes with their own shapes (SkySupra: navy + gold frame and gems; Bare: no backgrounds; Block: flat with a stripe); ghost grinding in the Mist (drops fly into the inventory, ghost card with per hour, since-Sorrow, bag of cash, MF, combo; ghost outlines; moments + recap) | done |
| R1 | 1.47.0 | **Redesign phase 1** (docs/REDESIGN.md): design system `ui` + new Settings app (sidebar, search, large titles, groups, real controls, sub pages, live preview) | done |
| R2 | 1.48.0 | Clean-up: only Glassy + SkySupra; features vs options, only essentials on (research), one main switch per island/skill, "What do you play?" sheet, Ironman switch, cards only where they belong, backup + "bring back my old features" | done |
| R3 | 1.49.0 | New layout for the HUD info cards: one widget template (`ui/Widget`) for ghosts, sacks, profit, today, end, slayer session, farming, foraging, diana, shards, hoppity; commissions header, power orb capsule, pickup log colours | done |
| R4 | 1.50.0 | Sacks panel beside every sack menu, as big as the menu: total, this sack / all, search, scroll list | done |
| R5 | 1.51.0 | Cupertino theme: dark material, hairlines, rounder corners, colour only in titles | done |
| R5b | 1.52.0 | Base features: recipe panel (R/U, have/need), quick-nav dock, wiki key, ability ready, event reminders, /sg remind, cleaner screen | done |
| R5c | 1.53.0 | Extras: item list with search, Ctrl+F menu search, page flip, fuel bar, anvil pairs, minion card, bazaar/AH titles, aliases + command keys, hide players / XP orbs | done |
| R5d | 1.54.0 | Accessory Power panel beside the Accessory Bag (missing families, upgrades, recombobulator, recipes), pet XP in tooltips | done |
| R5e | 1.55.0–1.55.2 | Data features: shop value (coins per Bit, Copper, Mote …), clean enchantment lists, tuning points, star costs, Hunting Box, protected trees, Hideonleaf route, every honeyhive, composter | part |
| R5f | 1.56.0 | Mining II: ore & gemstone ESP, break timer with ping offset, cold, corpse keys, Scatha / worm fishing, Crystal Nucleus card | done |
| R5g | 1.56.1–1.56.29 | Ghost looks, fishing (bite timer, smooth bobber), whip beam, board effects, the big clean-up, charge / vitality card | done |
| R5h | 1.56.30 | Check: read the owner's menu / board dumps, fix everything still unconfirmed, dump in the own inventory, `/sg status` | next |
| R6 | 1.57.0 | The "island": one pill at the top for every title and reminder, queued by priority; no new information | next |
| R7 | 1.58.0 | Scoreboard and tab list in the new style, plus the missing lines (garden milestone ETA, pests, bits, quiver colour …) | next |
| R7b | 1.59.0 | Core: context (features sleep outside their island), performance page, ESP main switch, data per SkyBlock profile, update notice | next |
| R7c | 1.60.0 | Menu data: numbers, frames and one tooltip line per menu (Heart of the Forest, Bestiary, Garden, RNG meter, minions, NPC shops …) | next |
| R7d | 1.61.0 | Item and chat data: evolving items, Kat, compactor, backpack preview; tidier player lines, pet drops, short coins | next |
| R7e | 1.62.0 | Cards beside menus move into the menu itself (owner's decision); feature freeze on 17 Dec | next |
| R8 | 2.0.0 | Bug rounds, `v2.0.0-rc.1` on 20 Dec, README with pictures, launch on 26 Dec | next |

Sources of the feature lists: Skyblocker's README feature list and SkyHanni's `docs/FEATURES.md` (read for what exists, not how it is coded).
