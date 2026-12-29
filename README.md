# Bitwig mods

Mods for [Bitwig Studio](https://www.bitwig.com/), loaded with [Patchbay](https://github.com/shaboogen-dev/Patchbay).

| Mod | What it does |
|---|---|
| [Track: Duplicate without Events](mods/duplicate-track-empty) | Duplicates the selected track with its devices and settings, but without clips and automation, in one undo step (two while the transport plays). |
| [Fades: Straight by Default](mods/fades-straight-default) | A fade you drag out of an audio event's edge in the arranger starts straight instead of as an S-curve. Off until ticked in Settings > Mods > Fades; needs the framework mod Settings (`preferences-composition-framework`). Crossfades and Auto-Fade stay S-curves. |
| [Plug-ins: Deactivate / Restore All](mods/plugins-deactivate-toggle) | *Special case, source only:* one shortcut deactivates all plug-ins and HW devices for latency-free jamming with hardware synced by an E-RM Multiclock, and restores them for recording. Hard-wired to one studio's track and device names. |
| [Solo: Keep the Multiclock Track Playing](mods/solo-keeps-multiclock) | *Special case, source only:* while any other track is soloed, the track with the E-RM Multiclock plug-in is soloed too, so the sync signal keeps going out. Finds the track by the device name "multiclock". |
| [Group: Record into the Group and the Tracks Inside](mods/group-record) | *Special case, source only:* a group named "Osmose" records like a track: its own input as an audio clip and the MIDI of the track inside in the same scene, in one click, ended and stopped together. |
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
