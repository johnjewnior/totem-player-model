# Totem Player Model

A client-side Fabric mod for Minecraft 1.21.11 that renders Totems of Undying as a 3D player model using your nickname's Minecraft skin.

## Features

- Automatic nickname and wide/slim skin detection.
- Player model, plushie, and vanilla styles.
- Optional anvil rename lookup with style suffixes (`_Model`, `_Plushie`, `_Vanilla`).
- `K` keybind to cycle styles.
- `/totemmodel` commands and optional Mod Menu configuration.

## Installation

1. Install Fabric Loader for Minecraft 1.21.11.
2. Install Fabric API for 1.21.11.
3. Download the latest mod JAR from Releases and place it in your `.minecraft/mods` folder.

## Build

```powershell
.\gradlew.bat build
```

The compiled JAR is generated in `build/libs`.

## License

MIT
