# UNK Client

A Minecraft launcher and PvP client for **Minecraft 1.21.11 (Fabric)**: ranked Elo with a tier list, a chess.com-style Game Review with an optional AI coach, and a built-in phone for chatting, calling and partying with friends.

**[Download the latest release](https://github.com/unkism12391-cmd/unk-client/releases/latest)** (`UNK-Client-Setup.exe`, Windows). It updates itself.

## Features

- **Ranked Elo and UNK Tier List**: queue kills on any player count, Wood to Netherite tiers, player profiles, Ranked on/off.
- **Game Review**: every exchange of a fight graded Brilliant to Blunder, top things to fix, trends.
- **Ask the Coach** (optional, bring your own Anthropic API key): chat with an AI coach about a fight, by typing or by voice.
- **UNK Phone**: friends, chat, voice calls, POV sharing, Do Not Disturb / Appear Offline, see and join friends' servers, pop-up phone with custom ringtones.
- **Parties and group chats**, with a Party HUD that shows where everyone is.
- **40+ built-in mods**: HUD (FPS, CPS, keystrokes, armor, potions, totems...), crosshair editor, zoom, freelook, minimap and world map, waypoints, fight tracker and more.
- **Emotes and cosmetics** other UNK players can see.
- **Tools**: brewing tree, recipe finder, stats history graphs, screenshot manager.

## Project layout

| Folder | What it is |
|---|---|
| `launcher/` | The Electron launcher (sign-in, instances, UNK Phone, ELO, coach, updater). |
| `mod/` | The Fabric mod that runs in game (Yarn mappings, Fabric Loom). |
| `supabase/` | The ELO server: database SQL and the edge function. |
| `installer/`, `tools/` | Build, install and publish scripts (Windows / PowerShell). |

## Building

Needs Windows, PowerShell, Java 21+, Gradle, Python 3 and Node.js.

```powershell
cd launcher; npm install; cd ..
.\tools\build.ps1            # builds dist\app.asar and dist\unkclient.jar
.\tools\build.ps1 -Install   # also installs into %LOCALAPPDATA%\Programs\UNK Client
```

`tools\publish.ps1 -Version x.y.z -Notes "..."` builds and publishes a GitHub release that every UNK Client picks up.

## Running your own ELO server

`launcher/src/config.js` points at the official UNK ELO server. To run your own: create a Supabase project, run `supabase/schema.sql`, `ranked-rules.sql`, `admin.sql` and `any-player.sql` in order, deploy `supabase/functions/unk-elo` with JWT verification off and a `UNK_SECRET` secret, then put your Project URL, publishable key and function name in `config.js`.

## License

[MIT](LICENSE). Some launcher sounds and pictures from the released app aren't included in this repository.
