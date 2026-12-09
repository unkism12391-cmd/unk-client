// Everything you might want to change about the launcher lives here.
module.exports = {
  minecraftVersion: '1.21.11',
  fabricLoader: '0.20.1',

  // Minecraft versions with a UNK mod build. Each one is resources/mod/unkclient-<version>.jar,
  // except minecraftVersion above, which is resources/mod/unkclient.jar.
  unkModVersions: ['1.21.11'],

  // Modrinth projects installed for every player. Each one is fetched on first launch.
  bundledMods: [
    'fabric-api', 'sodium', 'lithium', 'entityculling', 'ferrite-core', 'immediatelyfast', 'dynamic-fps',
    'moreculling', 'badoptimizations', 'krypton', 'lazy-language-loader', 'threadtweak', 'fastquit',
    // More FPS: skip hidden leaf faces (big in forests), merge XP orbs (less lag in fights and farms).
    'cull-leaves', 'clumps',
  ],

  // Azure app "UNK Client". Sign-in fails at the Minecraft step until Mojang approves this ID.
  azureClientId: '72f8d3eb-3e87-4476-bf78-7f5bf436dc74',

  // Link to a pack.json for your own mods, so every player stays in sync. See README.md.
  packUrl: '',

  // GitHub repo (owner/name) whose Releases hold updates: latest.json, app.asar and unkclient.jar.
  updateRepo: 'unkism12391-cmd/unk-client',

  // UNK ELO server (a Supabase project): its Project URL and publishable (anon) key. Both are
  // public on purpose; the database only lets the unk-elo edge function write. Empty = ELO off.
  elo: { url: 'https://dqmxekudyqagspbbsybe.supabase.co', key: 'sb_publishable_sW7R28xR-yg7mdnJnKL9Kw_Y_IHl-WL', fn: 'swift-processor' },

  // Old update setting, no longer used.
  updateUrl: '',

  // Client ID of a Discord app you create at discord.com/developers. Discord status stays off until it's set.
  discordClientId: '',

  // Shown to everyone on the Home and Servers pages.
  featuredServers: [
    { name: 'MeowMC', address: 'eu.meowmc.fun', tag: 'EU' },
    { name: 'Stray', address: 'eu.stray.gg', tag: 'EU' },
    { name: 'PvPHQ', address: 'pvphq.com', tag: 'PvP' },
    { name: 'PvP Club', address: 'mcpvp.club', tag: 'PvP' },
    { name: 'MCPvP', address: 'mcpvp.com', tag: 'PvP' },
    { name: 'Minemen Club', address: 'minemen.club', tag: 'Practice' },
    { name: 'PvP Legacy', address: 'pvplegacy.net', tag: 'PvP' },
    { name: 'Hypixel', address: 'mc.hypixel.net', tag: 'Minigames' },
  ],
};
