# MrCrayfish's Vehicle Mod (Unofficial Fabric 26.3 Port)

I've always loved MrCrayfish's Vehicle Mod, so I ported it to Fabric 26.3 with some changes and extras, so it can live on in modern Minecraft.

This is an **UNOFFICIAL** port of [MrCrayfish's Vehicle Mod](https://curseforge.com/minecraft/mc-mods/mrcrayfishs-vehicle-mod)
(original 1.16.X branch, version 0.45.2; [original source code](https://github.com/MrCrayfish/MrCrayfishVehicleMod)) to Fabric for Minecraft 26.3.

Original work by MrCrayfish; original credits also go to Phylogeny.
**This port is not affiliated with, made, endorsed or supported by MrCrayfish or Phylogeny.**
Please do not report problems with this port to them; use the issues of this repository instead.

If MrCrayfish (or another rights holder) asks me to take this repository down, I will remove it.

## License

GNU General Public License v3.0 (see [LICENSE](LICENSE)). This is the same license as the original mod.
Nothing in this port adds other restrictions.

## Modifications (GPL-3.0 section 5a)

This is a modified version of the original. Ported to Fabric / Minecraft 26.3 and changed; latest change 2026-12-10.
Main differences from the original: ported to the Minecraft 26.3 rendering and entity systems; extra features such as
guide books (9 languages), gas pump screen, fuel gauge, fuel door hole, visible ignition, spray can paint names,
manual wheelie (Left Ctrl) and first person wheelie camera, plane first person camera, per-vehicle horn pitch and
fuel use, trailer render attach, extra config file. The in-game guide book lists the extras in its "Extras" pages.

## Building

Requirements: JDK 25.

```
./gradlew build
```

On Windows use `gradlew.bat build`. The mod jar is written to `build/libs/`.
To start a test client: `./gradlew runClient`.

## Source code

This repository contains the complete source code of this version (the `src` folder and the Gradle build files).
