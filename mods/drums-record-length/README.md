# Launcher: Fixed Recording Length for Drums

> **A special case, probably not for you as it is.** Built for one studio: launcher recordings of the drum tracks should end by themselves after two bars, recordings of synths should run until stopped. Bitwig has one setting for the whole project. The group name "Drums" is hard-wired; to use it elsewhere, change `GROUP` in `DrumsRecordLength.java` and build it yourself (see [BUILDING.md](../../BUILDING.md)). There is no release.

## What it does

Just before a launcher slot starts recording, the mod sets the project's **Post Recording Action** (Project panel > Clip Launcher):

- **Play Recorded**, when the slot's track is inside the group named Drums (at any depth; case, spaces and dashes ignored) and every armed track is inside it too;
- **Off** otherwise, so a synth is never cut off, also when it is armed together with drums. Deactivated tracks don't count, even when their arm is still on. A group's own arm doesn't count either (group-record keeps the Osmose group's arm on for its monitoring); the tracks inside a group do.

The **delay** stays as you set it in the Project panel (for example `2.0.0.00`, two bars): Bitwig keeps it while the action is Off. Set the action to Off in your template; the mod switches it on for drums.

Each switch is a change of the project, so it may show up as an undo step. No key, no menu: it works as soon as it is installed. What it did is written to the Patchbay session log.

Status: used in Bitwig 6.1.4 (macOS) with Patchbay 0.36.0-dev.17 (0.1.0-dev.3): two tracks inside Drums recorded together end after the delay; a recording while a track outside Drums is armed runs until stopped. Built for macOS only. Not tested on purpose yet: scene launches, recordings started from a controller or a shortcut, and the undo history.
