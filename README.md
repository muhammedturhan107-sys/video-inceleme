# NOVA TikTok Box — Fabric 1.21.4

A configurable Minecraft Java Fabric server mod foundation for a three-layer TikTok box.

## Build

- Minecraft 1.21.4
- Fabric Loader 0.16.10+
- Fabric API 0.119.3+1.21.4
- Java 21 / Gradle 8.12

Run `gradle build`. The JAR is produced in `build/libs/`. GitHub Actions builds it on each push; download the artifact from the Actions run.

## Commands

- `/novabox create <width> <height>` — create a square box centered on the command position.
- `/novabox layer <1|2|3> <block-state> <height>` — select a replacement block and layer height.
- `/novabox wall <block-state>` — select the wall material for the next box.
- `/novabox status` — show current settings.
- `/novabox clear` — clear the box volume.

Inside the box, right-click placement is intercepted and replaced with the configured block for that vertical layer, regardless of the held block. This is an initial implementation foundation, not the complete Tikoyun feature set. TNT gift actions, follower/gifter leaderboard, rainbow effects, a full-fill victory sequence, remote placement tuning, and a verified TikFinity import/export profile are not yet implemented.

See `TIKFINITY/README.md` for the current command-action mapping and integration limitations.
