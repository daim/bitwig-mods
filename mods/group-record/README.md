# Group: Record into the Group and the Tracks Inside

> **A special case, probably not for you as it is.** This mod was built for one studio: an Expressive E Osmose played through Bitwig. The Osmose sends MIDI and returns its sound over two inputs of the audio interface. Both should be recorded in one click, as an audio clip and a MIDI clip in the same scene, and stopped together. The mod does this with a group track named "Osmose": the group records the audio (its own input), the track inside it records the MIDI. It works on that one group only, found by its name. To use it elsewhere, change the constant `GROUP` in `GroupRecord.java` and build it yourself (see [BUILDING.md](../../BUILDING.md)). There is no release.

## Setup it expects

- A group track named **Osmose** (case and surrounding spaces ignored). Its audio input is the interface input the Osmose's sound arrives on (here Tascam 7/8). Monitoring on Auto.
- Inside it, an instrument track that records the Osmose's MIDI (here "Osmose Midi"); more tracks inside work too. The mod doesn't need an HW Instrument on it, but playing the clips back does: without one (out to the Osmose, Use MPE, ±96, no audio return), not all notes reached the Osmose.

Every other group and track is left as Bitwig has it.

## What it does

**Arm button of the group.** Bitwig shows it greyed out on a group. Here it is enabled and red when armed. Switching it arms or disarms the tracks inside the group and the group itself, so its monitoring on Auto turns on while armed, as on an audio track.

**Launcher slots of the group,** in the arranger's clip launcher. They look and work like the slots of a track:

- No "▶ Scene" header, no ▶ and no hatching in the group's cells.
- An empty slot shows the stop button ■ while the group is not armed, and the record button ● while it is armed, also with the track collapsed to its smallest height.
- **●:** the group records its input as an audio clip in its own slot; every armed track inside records into its slot of the same row, if that slot is empty (a clip already there is left alone). While recording, the dot is red.
- **A click on the group's recording clip** ends all of these recordings at once: the tracks inside are stopped at the moment of the click, so they end on the same launch quantization as the group's clip. The group's audio clip then plays (loops); the clips recorded inside stay stopped.
- **■ in a group slot** stops the tracks inside too, at the same moment. The **group track's stop button** (left of the slots) stops only the group's own clip, as on any group.

**Settings > Mods > Group Record:**

- *Enable Group Record (recording into the group Osmose)*, on by default. Off: the group behaves as any group again. Restart Bitwig after switching it, as parts Bitwig has already drawn keep their state until they are rebuilt.
- *Auto-arm the group Osmose when it is selected*, off by default. For Bitwig's "auto-arm" of instrument and audio tracks, which leaves groups out: selecting the group, or a track inside it, arms the group (its own arm too, which opens its monitoring) and disarms the track selected before; moving between the group and the tracks inside keeps it armed, so a MIDI clip on the track inside stays audible through the group; selecting a track outside disarms the group again (not while it records).

What it did is written to the Patchbay session log, with the prefix `[group-record]`.

## Known limits

- Latency: the audio is recorded as it arrives, without the latency compensation an HW Instrument device would add. For playing the MIDI clip back through the Osmose, an HW Instrument (MIDI out only, with its latency) on the MIDI track can do that.
- Only the arranger's clip launcher was looked at. The launcher in the mixer and other views may still show the group's scene header.
- The mod reaches into Bitwig's internal (obfuscated) classes, found by reading them and by logging. A new Bitwig version will most likely need the hooks to be found again.

## Status

Auto-arm as described above (0.2.0-dev.46) used on 02.01.2027. Used in Bitwig 6.1.4 (macOS) with Patchbay 0.36.0-dev.17, 29.12.2026: arm, recording audio and MIDI, stopping by the group's clip, monitoring on Auto, auto-arm, the slots' look and the stop button ■ work. Built for macOS only. Not tested on purpose yet: the enable switch, and recording into a row where a track inside already has a clip.
