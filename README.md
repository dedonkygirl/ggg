# Nexus Client (Fabric 1.21.1)

Client-side utility mod for **Minecraft Java 1.21.1**, **Fabric Loader 0.16+**, **Java 21**.
Works on desktop and on **PojavLauncher (Android)**.

## Getting the JAR (goes in your `mods` folder)

You need a compiled JAR. This project builds it for you on GitHub, no coding needed:

1. Create a free account at github.com and make a **new repository** (private is fine).
2. Upload everything in this folder to it (drag and drop the files, keep the folder structure,
   including the hidden `.github/workflows/build.yml`).
3. Open the **Actions** tab. The "Build Nexus Client" workflow runs automatically (about 3-5 minutes).
4. Open the finished run and download the artifact **nexus-client-jar**. Unzip it.
   The file `nexus-client-1.0.0.jar` is your mod. Do NOT use the `-sources` jar.

Building on a PC instead: install JDK 21 and Gradle 8.10+, then run `gradle build` in this folder.
The JAR appears in `build/libs/nexus-client-1.0.0.jar`.

## Installing

Put these in your Minecraft 1.21.1 `mods` folder:

1. `nexus-client-1.0.0.jar`
2. **Fabric API** for 1.21.1 (download from modrinth.com/mod/fabric-api, pick version 0.105.0+1.21.1 or newer 1.21.1 build)

PojavLauncher: create a 1.21.1 profile with Fabric Loader 0.16.x (via Pojav's mod installer or
Fabric installer), use Java 21, and copy the two jars into that profile's `mods` folder.

## Opening the GUI

- Desktop: press **Right Shift** (rebind in Controls > Nexus Client).
- Any device: open the **pause menu**, there is a **Nexus** button in the top-left.
- Any device: chat command `/nexus` (also `/nexus touch`, `/nexus desktop`, `/nexus auto`,
  `/nexus list`, `/nexus toggle <module name>`).
- PojavLauncher: the GUI automatically uses the **touch layout** (large rows, switches, +/- buttons,
  scroll buttons). You can also map Right Shift to an on-screen button in Pojav's control editor.

Desktop GUI: left click a module to toggle, right click to expand its settings, drag panel headers,
mouse wheel scrolls a panel, drag sliders. Keybinds: expand a module, click "Keybind", press a key.

## Modules

Render: Player ESP, Chest ESP, Shulker ESP, Spawner ESP, Freecam, Fullbright, Chunk Border ESP
World: Chunk Finder, Chunk Scanner, Loaded Chunk Finder
Player: Player Finder, Player Tracker
HUD: Player Coordinates, Distance Display

Settings and enabled modules are saved to `config/nexus.json` (Freecam always starts off).

## Notes and limits

- The client only knows about chunks and entities the server has sent. All chunk/block/player
  features work within your render distance; players out of range show only in the tab list.
- Many multiplayer servers prohibit ESP/freecam style mods and will ban for them. Use on servers that allow it.
- If a module throws an error it is disabled automatically and a message is shown, instead of crashing.
