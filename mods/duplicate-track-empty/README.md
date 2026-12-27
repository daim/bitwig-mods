# Track: Duplicate without Events

Duplicates the selected track the way Bitwig's own **Duplicate** does, with its devices, settings, routing, colour and name, and leaves the copy empty: no clips in the arranger (comping takes included), no clips in the clip launcher, no automation. Usually one undo step: a single **Undo** removes the copy. While the transport plays, see below: two steps.

- Mod ID: `duplicate-track-empty`. Java package: `com.daim.dte`.
- Built against Bitwig 6.1.4 (macOS). Tested on Bitwig 6.1.4 on macOS; the fix for a running transport (0.2.4) is not tested yet.
- Needs **Framework: Actions and Menus** 0.7.0-dev.1 or later, which comes with Patchbay.

## Use

1. Assign a key: **Settings > Shortcuts**, search for "Duplicate Track without Events" (under **General**). The mod has no key of its own. Bitwig's default keymap has Cmd+Shift+D (Ctrl+Shift+D) on "Duplicate as Alias"; give one of the two another key if you want both.
2. Select one track and press the key, or run the action from the Commander.

It runs only when exactly one track is selected and that track is not a group track. Otherwise nothing happens, and Bitwig's log says why (`[duplicate-track-empty] not run: ...`).

## How it works

All in one undo step (the project's own begin and end of an undoable change, as the controller API uses them):

| Step | How |
|---|---|
| The selected track | the project's `display_settings / channel_selection / selected_items` |
| Duplicate | as the controller API's `Track.duplicate()`: select the track in the channel selection, then duplicate the selection |
| Arranger clips | the arrangement timeline's own action `delete_all_events`, also on each comping take lane |
| Launcher clips | each slot's delete, as the controller API's `ClipLauncherSlot.deleteClip()` |
| Automation | the track's own action `delete_all_automation_lanes` |

Bitwig's general delete and duplicate of document objects refuse tracks and clips (a class cast inside Bitwig), so they aren't used.

Each run is logged with what the copy lost and what is left on it (should be 0).

## While the transport plays

Duplicating a track makes Bitwig's audio engine rebuild for a moment. Deleting the copy's clips during that moment crashed the engine while the transport was playing (Bitwig 6.1.4, macOS). So when the engine isn't ready right after the duplicate, the mod waits until it has been ready for two checks in a row (every 50 ms, up to 10 s), then clears the copy. That second part is its own undo step with the same name: **Undo** once brings the clips back on the copy, twice removes the copy. If the copy is gone by then, nothing is cleared; if the engine isn't ready within 10 s, the copy keeps its clips. Both are logged.

## Changes

- **0.2.3**: renamed to "Track: Duplicate without Events", so Patchbay lists it under Arranger like other track mods. The action in Settings > Shortcuts keeps its name and ID.
- **0.2.2**: author written in lower case (daim). No change in behaviour.
- **0.2.1**: Java package renamed to `com.daim.dte`. No change in behaviour; the action ID and assigned keys stay.
- **0.2.0**: first working version.
