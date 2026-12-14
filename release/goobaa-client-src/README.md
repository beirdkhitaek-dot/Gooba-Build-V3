# Goobaa Client

A Fabric client mod for Minecraft **1.21.11** (Java 21).

This repository is a deobfuscated, Yarn-mapped source build of the released
`Goobaa-Client-1.0.jar`. Class, method and field names have been remapped to
official Yarn names, so the code reads like a normal Fabric project.

## Requirements

- JDK 21
- Internet access on the first build (Gradle and Loom download Minecraft,
  Fabric Loader, Fabric API and Yarn mappings)

## Build

```bash
./gradlew build
```

On Windows:

```bat
gradlew.bat build
```

The remapped mod jar is written to `build/libs/goobaa-client-1.0.1.jar`.

## Run in IntelliJ IDEA

1. Open the project folder (the one containing `build.gradle`).
2. Set the project SDK to **JDK 21**.
3. Let Gradle import finish.
4. Run the `Minecraft Client` run configuration that Loom generates
   (or `./gradlew runClient`).

## Project layout

```
src/main/java/ru/avdeeeeeva/   Java sources
src/main/resources/            assets, shaders, sounds, mixins, access widener
libs/                          bundled libraries (nested into META-INF/jars)
```

## Notes

- Licensing, hardware fingerprinting and remote authentication code has been
  removed. The mod runs fully offline and does not require a login.
- Discord webhook delivery has been disabled in the modules that previously
  supported it. No data is sent anywhere by those modules.
- Configuration, friends, waypoints and theme data are stored under the normal
  Fabric config directory (`config/goobaa/...`), not in a fixed absolute path.
- Third-party libraries bundled in `libs/` keep their original licenses.

## Credits

Original client: goobaa. Add co-authors here and in `fabric.mod.json` if other
people contributed to your version.

## Android (PojavLauncher / ZalithLauncher / FCL)

This build runs on Android launchers. Install **Fabric Loader 0.18.4+**, **Fabric API** and
`goobaa-client-1.0.jar` into the game's `mods` folder, with **Java 21** selected.

- Android is detected automatically (launcher environment variables, `java.home`, `/system/build.prop`).
  Force it with the JVM argument `-Dgoobaa.android=true` (or `false`).
- Desktop-only parts are skipped on Android: Discord RPC, Windows dark title bar,
  the Windows media-session music HUD and AWT-font sky text.
- Open the menu with the chat command **`.gui`** (Right Shift is hard to press on a phone).
- The **Performance** module (Render > Screen) is enabled automatically on Android.
- Renderer: prefer **MobileGlues**, **Zink** or **ANGLE** in the launcher. gl4es is old and
  may fail on the client's custom core shaders; Performance pauses the shader-heavy modules for you.

### Performance module

Presets: **Balanced**, **Max FPS**, **Android**. It only ever lowers values and restores everything on disable.

- Render / simulation distance and entity distance caps
- Reduced particles, clouds off, entity shadows off, fast graphics, optional bobbing off
- *Pause Heavy Visuals*: switches off shader and effect modules, re-enables them afterwards
- *Dynamic Render Distance*: steps render distance down when FPS drops below *Target FPS*
  (down to *Min Render Distance*) and back up when there is headroom
- *FPS Limit*: optional cap to save battery and heat
