# Plug-ins: Deactivate / Restore All

> **A special case, probably not for you as it is.** This mod was built for one studio: hardware drum machines (MPC3000, TR-808, SP-1200) synced by an E-RM Multiclock plug-in in Bitwig, and heard through the audio interface's **direct monitoring**. Playing along live needs as little latency as possible ("jam mode"), recording needs everything back on. Several parts are hard-wired to that setup: the device name "multiclock", the track names MPC3000, TR808, SP1200 and S-760 (MPC) and their group Drums, and the JAM sign's place in the toolbar. To use it elsewhere, change the constants `KEEP`, `MONITOR_ONLY_IN_JAM` and `MONITOR_GROUP` in `PdtActions.java` and build it yourself (see [BUILDING.md](../../BUILDING.md)). There is no release.

## What it does

One toggle for the whole project:

- **First run:** deactivates, as the device menu's Deactivate (Alt+A) does, every active plug-in device (CLAP, VST3, VST2), every HW Instrument and every HW FX that is not on the master track (for example the ones on FX tracks). A deactivated device adds no latency. One undo step.
- **Next run:** reactivates exactly the devices the first run deactivated. Devices that were already deactivated before stay deactivated. One undo step.

**Time Shift for the sync track:** put a Time Shift device (set to a negative time) on the track with the multiclock plug-in. Jam mode activates it, so the sync signal goes out earlier and live playing is in time; the toggle back deactivates it, whatever state it was in before.

**Monitoring of the synced drum machines:** on the tracks named MPC3000, TR808, SP1200 and S-760 (MPC) (case, spaces, dashes and brackets ignored; S-760 (MPC) is the audio track of a sampler played by the MPC3000), and only inside a group named Drums (at any depth; tracks with these names elsewhere are left alone), jam mode sets the monitor mode to On and the toggle back to Off, so they are heard through Bitwig only while jamming, never out of sync while recording.

**The S-760 track after jam mode:** on the way back, the HW Instrument on the track named S-760 (the whole name, case, spaces and dashes ignored; not S-760 (MPC)) is reactivated like the others, but with its on/off switch turned off, so its audio input stays silent while the MPC3000 plays the S-760 on the audio track S-760 (MPC). Turn it on by hand to play the S-760 from Bitwig. A separate undo step.

**JAM in the toolbar:** while jam mode is on in a window's project, the window toolbar shows an amber JAM sign, right of the Edit menu: don't record then. Not together with slim-toolbar, which rebuilds the same part of the toolbar.

Bitwig's other devices (EQ+, Tool, ...) are never touched, and on the master track only plug-ins are: its HW FX often feed the speakers. If the master track can't be found, no HW FX is touched at all. A device whose name contains "multiclock" is never touched: the E-RM Multiclock plug-in sends the sync signal to the hardware.

The list of deactivated devices is kept in this Bitwig session and also in the mod's settings, so the toggle still restores them after the project was saved and opened again or Bitwig was restarted. After a reload a plug-in is recognised by its place in the project and its name: if you move tracks or devices in between, the moved ones may not be found and have to be reactivated by hand.

No key of its own: assign one in **Settings > Shortcuts**, under General: "Deactivate / Restore All Plug-ins". What it did is written to the Patchbay session log.

Status: used in Bitwig 6.1.4 (macOS) with Patchbay 0.36.0-dev.17. Built for macOS only. Saving, restarting and then restoring has not been tested on purpose yet.
