# Notifications: No Update Check at Start

Bitwig asks its server for a newer version at every start and opens a message if there is one. This mod skips that request, so the message doesn't appear.

- **Check for Updates**, chosen by hand, still works.
- Package updates (sound content) are a different check and aren't changed.
- To get the message back, untick the mod and start Bitwig again.

- Mod ID: `no-startup-update-check`. Java package: `com.daim.nsu`.
- Built against Bitwig 6.1.4 (macOS). Tested on Bitwig 6.1.4 on macOS.

## How it works

Both checks, at start and from the menu, run the same task (`aAA`). The task knows whether the user asked for it (its field `hUR`). The mod notes that at the task's start and, for a check nobody asked for, replaces the call to Bitwig's update server (`Wkj.MRY`) with an empty answer. The task then shows nothing. Bitwig's log gets one line: `[no-startup-update-check] skipped the update check at start`.

## Changes

- **0.1.1**: Java package renamed to `com.daim.nsu`, author daim. No change in behaviour.
- **0.1.0**: first version.
