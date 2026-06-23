# MountPlugin

Minecraft Paper plugin for taming and riding living creatures with custom movement, mount menus, saddles, passive effects, and special abilities.

## Stack

- Java 21
- Maven
- Paper API 1.21.1
- Optional: ProtocolLib 5.3.0 for owner-only glowing

## Build

```powershell
mvn clean package
```

The plugin jar is created in `target/`. Use the shaded jar if both jars are present.

## Local Test

1. Build the jar with `mvn clean package`.
2. Copy the jar from `target/` into a Paper 1.21.1 server `plugins/` folder.
3. Optionally install ProtocolLib for owner-only glowing behavior.
4. Start the server and check the console for `MountPlugin enabled`.
5. In game, test:
   - right-click or `/mount` on a living creature within range
   - taming flow
   - sneak + right-click mount menu
   - saddle requirement before controlled riding
   - WASD, jump, flying, and water movement
   - special ability with empty-hand right-click
   - `/unmount`, shift dismount, logout, plugin reload/disable cleanup

## Git Workflow

```powershell
git init
git add .
git commit -m "Initial MountPlugin project"
git branch -M main
git remote add origin https://github.com/<your-github-name>/mountplugin.git
git push -u origin main
```

For each change:

```powershell
git checkout -b codex/<short-change-name>
mvn clean package
git status
git add .
git commit -m "<short clear message>"
git push -u origin codex/<short-change-name>
```

Then open a pull request on GitHub and verify the GitHub Actions build passes.

## Notes For Future Work

Before publishing a release, replace placeholder identity values such as `me.yourname` and `YourName` with the final plugin namespace and author name.
