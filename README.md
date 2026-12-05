# OpenSG

I forked **EthanKeating’s OpenSG** to run back-to-back Survival Games matches on Spigot 1.8.8. I built on his original MCSG-style plugin and credit him for that foundation. I maintain the arena changes described here in **0.3.0-alpha.61**. [Original OpenSG repository](https://github.com/EthanKeating/open-sg)

## What I changed

| Area | What I kept from upstream | What I added |
|---|---|---|
| Matches | The lobby, pregame, live game, deathmatch, and cleanup phases | An in-game panel for player limits, timers, and deathmatch conditions, plus an optional postgame water bucket clutch for Elo |
| Maps and loot | The MCSG-style loot table and the starting point for map handling | World imports, a voting pool, disposable match worlds, and a shared editor for spawns, chest tiers, and blocks |
| Players | Profiles, scoreboards, and customizable messages | Persistent stats and Elo in MariaDB, lookup by public name, reset credits, kill effects, and voting-lobby flight |
| Administration | The idea of a single admin entry point | A working panel under `/sgadmin`, with separate commands and permissions for map management and editing |

## Why I maintain the fork

I wanted to run the next match on the same server and prepare arenas in-game. I found three issues in the [upstream revision I reviewed](https://github.com/EthanKeating/open-sg/tree/608414876ff8962a8ea64a62f265d27c61361137).

- **Lobby countdown.** I traced a recursive transition at zero: the lobby timer called `cancel()` to enter pregame, and the state handler called `cancel()` on that same timer before replacing it. I changed the state handler to stop the old task by ID before starting the next phase. [Original timer](https://github.com/EthanKeating/open-sg/blob/608414876ff8962a8ea64a62f265d27c61361137/src/main/java/me/eths/opensg/game/runnable/LobbyRunnable.java) · [Original state handler](https://github.com/EthanKeating/open-sg/blob/608414876ff8962a8ea64a62f265d27c61361137/src/main/java/me/eths/opensg/game/GameHandler.java) · [My state handler](src/main/java/net/survivalgames/opensg/game/GameHandler.java)
- **Round cleanup.** I found that cleanup used the deathmatch duration and requested a `RESTARTING` state with no handler to rebuild the lobby. I switched to the cleanup timer and added a round reset that returns players to the lobby, releases the match world, clears match state, and prepares a fresh vote. [Original cleanup](https://github.com/EthanKeating/open-sg/blob/608414876ff8962a8ea64a62f265d27c61361137/src/main/java/me/eths/opensg/game/runnable/CleanupRunnable.java) · [My cleanup timer](src/main/java/net/survivalgames/opensg/game/runnable/CleanupRunnable.java) · [My round reset](src/main/java/net/survivalgames/opensg/game/GameHandler.java)
- **Admin command.** I found `/opensg` in the upstream README but could find neither a declaration nor a handler in that revision. I added `/sgadmin` for the panel, `/sgmaps` for the registry, and `/sgedit` for arena editing. [Original manifest](https://github.com/EthanKeating/open-sg/blob/608414876ff8962a8ea64a62f265d27c61361137/src/main/resources/plugin.yml) · [My command manifest](src/main/resources/plugin.yml)

## Player commands

I use angle brackets for required arguments and square brackets for optional ones. By *voting lobby*, I mean the pre-match lobby on the arena server.

| Command | How I use it | Required access |
|---|---|---|
| `/stats` | I check my kills, deaths, K/D, wins, games played, rating, and division when available. | In-game · `opensg.stats.view` (default) |
| `/stats <player>` | I look up a player by public name, in-game or from the console. | `opensg.stats.view` |
| `/stats reset` or `/stats redeem` | In the lobby, I confirm a reset to spend one credit, clear my kills, deaths, wins, and games played, and return to 1400 Elo and unranked status. | In-game · access to `/stats` · one reset credit |
| `/mlg` | After winning, I can attempt one water bucket clutch over a 7×7 platform. I gain **5 Elo** if I land in my water and lose **5 Elo** if I miss or disconnect during the jump. I have until the offer closes to start, and the arena waits for me to finish. | Alive in the arena world as the eligible winner |
| `/killeffects [effect]` | I left-click to select or right-click to preview in the menu. I can also select an effect directly: `none`, `lightning`, `flame`, `smoke`, `blood`, `hearts`, or `explosion`. | [Kill-effects permission](src/main/resources/plugin.yml#L21) |
| `/fly` | I toggle personal flight in the voting lobby. I must be in Survival to enable it. | [Flight permission](src/main/resources/plugin.yml#L27) |

I can substitute `/sgstats` for `/stats` in every form, including the staff commands below.

## Staff commands

| Command | How I use it | Required access |
|---|---|---|
| `/stats reset <player>` | I queue a stats and Elo reset for an online or offline player. I can run this from the console. This form skips confirmation and spends no credit. | Access to `/stats` and `opensg.stats.reset` |
| `/stats addtokens <player> <amount>` | I grant **1–10,000** reset credits using the exact name of a player connected to this arena server. I can also run it from the console. | Access to `/stats` and the [staff reset-credit permission](src/main/resources/plugin.yml#L48) |
| `/build` | I toggle voting-lobby construction mode. I enter it from Survival with the arena editor closed. | `opensg.build` |
| `/sgsetspawn` | In the lobby world, I save my current position and facing direction as the voting lobby spawn. | `opensg.admin.maps` or `opensg.admin` |
| `/sgadmin` | I open the admin panel in-game. I see the sections my permissions allow. | At least one section permission below, or `opensg.admin` |

### Admin panel permissions

- I grant `opensg.admin.start` for **Force start** with confirmation. I can start from the lobby with players present and a playable map.
- I grant `opensg.admin.timers` for player limits, lobby and pregame timers, the grace period, and the player threshold, time limit, and countdown for deathmatch.
- I grant `opensg.admin.maps` to enable or disable maps, scan world folders, and change the size of the voting pool.
- I grant `opensg.admin` for every section. I treat `opensg.admin.panel` as full panel access because it includes `opensg.admin` as a child permission. I use `opensg.admin.start` to delegate force-start access alone.

### Map registry

I can run `/sgmaps` in-game or from the console with `opensg.admin.maps` or `opensg.admin`. I make registry changes in the lobby with the editor closed.

| Command | How I use it |
|---|---|
| `/sgmaps list` | I check each map’s ID, status, spawn count, and world, including during a match. |
| `/sgmaps scan` or `/sgmaps reload` | I use either form to scan world folders under `maps/`, import new maps, and refresh the voting pool. |
| `/sgmaps prune` | I remove entries whose world folders are missing or invalid. |
| `/sgmaps remove <id>` | I remove a registry entry and keep its world folder on disk. I can import it again with a later scan. |

### Arena editor

I use `/sgedit` in-game with `opensg.editor`. I open one map at a time while the server is in the lobby and no match arena is loaded. I can share the draft with other editors.

| Command | How I use it |
|---|---|
| `/sgedit` or `/sgedit help` | I display the editor commands and tools. |
| `/sgedit <map-id>` | I open a registered map or join its existing editing session using the ID from `/sgmaps list`. |
| `/sgedit info` | I check the number of assigned chests and spawn points in the draft. |
| `/sgedit showspawns` | I toggle the spawn markers. |
| `/sgedit tpspawn <number>` | I teleport to a numbered spawn, starting at 1. |
| `/sgedit undospawn` | I remove the last spawn point from the draft. |
| `/sgedit clearspawns` | I clear every spawn point in the draft. |
| `/sgedit build` | I toggle block editing with the additional `opensg.editor.build` permission. I save the draft to keep my changes. |
| `/sgedit save` | I save spawns, chests, and block changes as a draft and keep editing. |
| `/sgedit exit` | I save the draft and leave the session. |
| `/sgedit ready` | I mark the map as configured, save it, and close the session for everyone. I need at least one spawn for each configured player slot. |
| `/sgedit cancel` | I leave without saving again. Other editors can continue working on the shared draft. |

**How I prepare a map**

1. I copy the world folder into `maps/`, run `/sgmaps scan`, and find its ID with `/sgmaps list`.
2. I open the map with `/sgedit <map-id>`. I right-click with the compass to add a spawn at my position, or sneak and right-click to remove the nearest spawn within three blocks.
3. I assign chest tiers with the Tier I and Tier II rods.
4. I run `/sgedit ready` once I have enough spawns. If I use `/sgedit save` or `/sgedit exit`, I save a draft with the configured flag cleared.

## How I install the released plugin

1. I stop my Spigot 1.8.8 or PandaSpigot 1.8.8 server and place the released OpenSG JAR and a compatible LuckPerms JAR in `plugins/`.
2. I create a MariaDB database and a dedicated user with permission to create tables and read and write data. At startup, I rely on OpenSG to create the tables for statistics, reset credits, and kill effects.
3. Before starting the server, I set my database connection details in `plugins/OpenSG/config.yml`:

   ```yaml
   stats-db:
     host: localhost
     port: 3306
     database: opensg
     username: opensg
     password: "replace-with-my-database-password"
   ```

4. I start the server, check the console for startup or database errors, and use the [arena editor](#arena-editor) to prepare my first map.




clanker wrote the readme, as foretold in my previous release.
