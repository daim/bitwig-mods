# Bitwig mods

Mods for [Bitwig Studio](https://www.bitwig.com/), loaded with [Patchbay](https://github.com/shaboogen-dev/Patchbay).

| Mod | What it does |
|---|---|
| [Track: Duplicate without Events](mods/duplicate-track-empty) | Duplicates the selected track with its devices and settings, but without clips and automation, in one undo step. |
| [Plug-ins: Deactivate / Restore All](mods/plugins-deactivate-toggle) | *Special case, source only:* one shortcut deactivates all plug-ins and HW devices for latency-free jamming with hardware synced by an E-RM Multiclock, and restores them for recording. Hard-wired to one studio's track and device names. |
| [Notifications: No Update Check at Start](mods/no-startup-update-check) | Bitwig no longer looks for a new version at every start, so its update message doesn't appear. Check for Updates in the menu still works. |

## Install

Download `<mod-id>-<version>.zip` from the [Releases](https://github.com/daim/bitwig-mods/releases) page and add it in Patchbay with **Add Mod…**. To build from source, see [BUILDING.md](BUILDING.md).

## Layout

| Folder | What |
|---|---|
| `mods/<mod-id>/` | A mod's source: `mod.json`, `build.json`, `src/` (Java), `package/` (files copied into the mod unchanged), `README.md`. |
| `<mod-id>/mod.json` | The finished `mod.json` of each released mod, for Patchbay Launcher. |
| `tools/` | The build script. |

## License

MIT, see [LICENSE](LICENSE).
