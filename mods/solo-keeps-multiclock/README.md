# Solo: Keep the Multiclock Track Playing

> **A special case, probably not for you as it is.** This mod was built for one studio: hardware synced by the E-RM Multiclock plug-in in Bitwig. The plug-in's track sends the sync signal to the Multiclock over an audio output, so when another track is soloed, Bitwig mutes it and the hardware stops. The sync track is found by the device name "multiclock", the same rule [plugins-deactivate-toggle](../plugins-deactivate-toggle/README.md) uses. To use it elsewhere, change the constant `KEEP` in `SoloKeeper.java` and build it yourself (see [BUILDING.md](../../BUILDING.md)). There is no release.

## What it does

- **You solo any other track:** the track that holds a device whose name contains "multiclock" is soloed too, so the sync signal keeps going out.
- **You take the last other solo off:** the mod unsolos the sync track again, so nothing stays soloed by itself.
- **You soloed the sync track yourself:** the mod leaves it alone.
- **Exclusive Solo** (Settings > Behavior) would take the sync track's solo off with the next click: the mod solos it again at once.

Only tracks count. Layers and chains inside a device (Instrument Layer, Drum Machine) don't: with Local Solo, the default, their solo stays inside the device and doesn't mute the sync track. (With Local Solo off, soloing a layer mutes other tracks, and this mod doesn't notice.)

No key, no menu: it works as soon as it is installed. What it did is written to the Patchbay session log.

Status: used in Bitwig 6.1.4 (macOS) with Patchbay 0.36.0-dev.17: soloing and unsoloing other tracks works. Built for macOS only. Not tested on purpose yet: undo of a solo, Exclusive Solo, and opening a project that was saved with solos on.
