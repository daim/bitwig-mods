# Fades: Straight by Default

With **Settings > Mods > Fades > Straight fades by default** ticked, a fade you drag out of an audio event's edge in the arranger starts **straight** instead of as Bitwig's S-curve. The checkbox is **off by default**: until you tick it, Bitwig behaves as without the mod. It needs the framework mod Settings (`preferences-composition-framework`).

**Crossfades stay S-curves.** The mod also tries to straighten the neighbour's fade when a drag makes a crossfade, but in Bitwig 6.1.4 crossfades came out as S-curves in the first test; they are made another way, and that is left as it is.

Not changed:

- **Auto-Fade** and **Reset Fades** keep Bitwig's own shape.
- **Fades that already have a length** keep theirs, also when you drag them longer or shorter.
- **ALT-click** on a fade still toggles between straight and S-curve, and the curve can still be bent by dragging the fade line.

## How it works

Bitwig gives every new audio event S-curve fades of length 0. Its two shapes are SLOPE and S_CURVE; with SLOPE and the neutral curve of 1.0, which is what a new event has, the fade's gain rises in a straight line.

Dragging a fade runs "Adjust Fade-In Time" or "Adjust Fade-Out Time", one undo step each, which call one worker method each (the preview while dragging calls the same). The mod notes at the worker's start which fades of the events, and of their neighbours, have length 0, and at its end gives those that now have a length the shape SLOPE. That is inside Bitwig's undo step: one Undo takes back the fade and its shape together. Auto-Fade has a loop of its own and is not touched.

- Mod ID: `fades-straight-default`. Java package: `com.daim.fsd`. No key, no menu; one checkbox in Settings, off by default.
- Built against Bitwig 6.1.4 (macOS). Used in Bitwig 6.1.4 (macOS): dragged fades come out straight, Auto-Fade stays an S-curve, crossfades stay S-curves.
