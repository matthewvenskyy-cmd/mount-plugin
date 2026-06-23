# MountPlugin AI Guardrails

Use this file as the working checklist for AI agents editing this plugin.

## Project Intent

MountPlugin lets players tame and ride living Minecraft entities on Paper 1.21.1. It supports ground, flying, and aquatic movement, saddle/menu handling, special abilities, passive rider effects, and optional ProtocolLib-powered owner-only glowing.

## Hard Requirements

- Keep the plugin compatible with Java 21 and Paper API `1.21.1-R0.1-SNAPSHOT` unless the user explicitly asks to upgrade.
- Treat ProtocolLib as optional. The plugin must still load and work without ProtocolLib installed.
- Do not commit generated build output: `target/`, `.class`, server worlds, logs, or local IDE files.
- Keep all Bukkit/Paper API calls on the main server thread unless a change clearly proves thread-safety.
- Do not break the public commands declared in `src/main/resources/plugin.yml`: `/mount` and `/unmount`.
- If command classes exist, verify they are registered in `onEnable()` with `getCommand(...).setExecutor(...)`.
- Preserve safe cleanup on disable/logout/dismount: passengers removed, AI restored where appropriate, inputs/sessions cleared, data saved.
- Be careful with hostile mobs, especially creepers. They must not explode while being tamed/ridden.
- Do not make a mount globally destructive by default. Explosions, projectiles, and AoE abilities must avoid damaging the rider and should have sane cooldowns.
- Keep tamed-mount ownership checks intact. A player should not control another player's tamed mount unless that behavior is intentionally designed.
- Keep saddle gating intact for non-player mounts unless the user explicitly changes the gameplay design.
- Avoid broad rewrites of movement logic. Ground, flying, and water movement have different constraints and should be tested separately.

## Critical Manual Test Matrix

Run these tests on a local Paper 1.21.1 server after meaningful code changes:

- Plugin loads with no console errors.
- Plugin loads both with and without ProtocolLib.
- `/mount` works on a nearby living entity.
- `/unmount` works while mounted and gives a clear message when not mounted.
- Right-click taming starts and completes.
- Sneak + right-click opens the mount menu.
- Saddle can be equipped and is required before normal controlled riding.
- WASD and jump work for land mobs.
- Flying mobs can move forward, strafe, rise, descend/glide, and rotate correctly.
- Aquatic mobs behave in water and do not fly upward on land.
- Empty-hand right-click triggers special ability only when mounted.
- Ability cooldown messages work.
- Rider logout, death, shift dismount, plugin disable, and server stop do not leave broken passengers or permanent AI disable.
- Tamed mount data persists after server restart.

## Code Review Checklist

- Build passes with `mvn clean package`.
- No new warnings or errors on server startup.
- `plugin.yml` version, main class, commands, permissions, and dependencies match code.
- New entity-specific logic is covered in `MountAbilities`, movement speed/jump logic, and manual tests when applicable.
- User-facing messages are readable in game and not corrupted by encoding issues.
- No secrets, tokens, server IPs, or private paths are committed.

## Recommended Workflow

1. Read `README.md`, `pom.xml`, `plugin.yml`, and the files related to the requested change.
2. Make the smallest focused code change.
3. Run `mvn clean package`.
4. Manually test on Paper 1.21.1 using the matrix above.
5. Check `git status` and ensure only intended source/config/docs files are staged.
6. Commit with a short imperative message.
7. Push to a feature branch and open a pull request.
