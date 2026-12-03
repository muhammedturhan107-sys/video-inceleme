# TikFinity setup (Minecraft Java 1.21.4)

This repository does not claim an unverified TikFinity profile-export format. The files in this folder are a command map to enter into TikFinity's Minecraft command actions; export one test action from your installed TikFinity version first if you need a guaranteed importable profile.

## Connection

Use TikFinity's supported Minecraft connection method for your setup (typically server address plus RCON when enabled). Do not expose RCON to the public internet. Use a strong RCON password and restrict access to the local machine/network.

## Action command map

| TikFinity event | Minecraft command |
|---|---|
| Test | `novabox status` |
| Reset box | `novabox clear` |
| Start / create 15-wide, 12-high box | `novabox create 15 12` |
| Gift: slime layer | `novabox layer 1 minecraft:slime_block 4` |
| Gift: gold layer | `novabox layer 2 minecraft:gold_block 4` |
| Gift: diamond layer | `novabox layer 3 minecraft:diamond_block 4` |

Commands require an operator-level server connection. Replace the gift triggers and values with the actual gifts in your TikFinity setup. The mod currently provides the box and layer placement foundation; TNT, follower leaderboards, rainbow visuals, and verified import/export are tracked as later implementation work, not represented as completed.
