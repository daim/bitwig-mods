# Building

`tools/build-mod.sh <mod folder>` compiles a mod with Patchbay's mod kit and writes the installable folder and a Patchbay zip (one top folder named after the mod's ID, as **Add Mod…** expects) to `out/`.

It needs:

- A JDK 25 or later (`JAVA_HOME`, or `javac`, `java` and `jar` on the `PATH`). Patchbay's mod kit needs 25; the mods are compiled for Java 21 (`--release 21`).
- Patchbay (BML) installed; `BML` points at its install folder, e.g. `~/Library/Application Support/PatchbayLauncher/installs/BML-<version>-macos`.
- `BITWIG_JAVA`: Bitwig's `Contents/Java` folder for the Bitwig version in the mod's `built_against`, e.g. `/Applications/Bitwig Studio.app/Contents/Java`.
- The frameworks named in `build.json`'s `classpath_mods`, installed in Patchbay (their `helper.jar` is read from `$BML/mods/<id>/`).

The script makes compile-only stubs from Bitwig's jar once (`out/compile.jar`, never committed), compiles `src/`, runs the mod kit's `finish`, and packs `helper.jar`.

```sh
export BML="$HOME/Library/Application Support/PatchbayLauncher/installs/BML-0.36.0-dev.17-macos"
export BITWIG_JAVA="/Applications/Bitwig Studio.app/Contents/Java"
tools/build-mod.sh mods/duplicate-track-empty
```

A mod uses one Bitwig build's obfuscated names, the build in `built_against`; Patchbay translates them for other versions where its map packs allow.
