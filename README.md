# MMCE Observer

MMCE Observer is a Minecraft Forge 1.12.2 helper mod for Modular Machinery Community Edition machine building.

The mod adds observer goggles that can be equipped in the helmet slot. When worn, nearby MMCE functional hatches are shown with in-world labels and colored outlines, making large multiblock structures easier to inspect and debug.

## Features

- Adds `mmceobserver:observer_goggles`.
- Shows functional hatch labels at the center of matching blocks.
- Keeps labels facing the player's view.
- Uses colored outlines for input, output, and neutral hatches.
- Supports display range switching.
- Supports text display mode switching with the `Y` key.
- Includes compatibility handling for The One Probe dropped-item HUD conflicts.

## Build

Use JDK 11 to run Gradle:

```powershell
.\gradlew.bat build
```

The built jar is generated under `build/libs/`.
