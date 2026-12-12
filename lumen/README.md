# Lumen (Fabric 1.21.11, client-side)

Open the GUI with **Right Shift**. Waypoints: `/wp add <name>`, `/wp del <name>`, `/wp list`.

## Getting the jar from your GitHub repo
1. Copy everything in this folder into the root of your repo (keep `.github/workflows/build.yml`).
2. Commit + push to `main`/`master`.
3. GitHub -> **Actions** -> latest "build" run -> **Artifacts** -> `lumen-jar` (zip containing `lumen-1.0.0+1.21.11.jar`).
4. For a permanent download link: `git tag v1.0.0 && git push --tags` — the jar is attached to a GitHub Release.

Drop the jar in `.minecraft/mods` with Fabric Loader 0.18.x and Fabric API for 1.21.11.
