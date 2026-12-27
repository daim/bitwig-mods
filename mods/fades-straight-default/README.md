# Fades: Straight by Default

A fade you drag out of an audio event's edge in the arranger starts **straight** instead of as Bitwig's S-curve. The same goes for the crossfade a drag makes with the neighbouring event.

Not changed:

- **Auto-Fade** and **Reset Fades** keep Bitwig's own shape.
- **Fades that already have a length** keep theirs, also when you drag them longer or shorter.
- **ALT-click** on a fade still toggles between straight and S-curve, and the curve can still be bent by dragging the fade line.

## How it works

Bitwig gives every new audio event S-curve fades of length 0. Its two shapes are SLOPE and S_CURVE; with SLOPE and the neutral curve of 1.0, which is what a new event has, the fade's gain rises in a straight line.

Dragging a fade runs "Adjust Fade-In Time" or "Adjust Fade-Out Time", one undo step each, which call one worker method each (the preview while dragging calls the same). The mod notes at the worker's start which fades of the events, and of their neighbours, have length 0, and at its end gives those that now have a length the shape SLOPE. That is inside Bitwig's undo step: one Undo takes back the fade and its shape together. Auto-Fade has a loop of its own and is not touched.

- Mod ID: `fades-straight-default`. Java package: `com.daim.fsd`. No key, no menu.
- Built against Bitwig 6.1.4 (macOS). Not tried in Bitwig yet.
