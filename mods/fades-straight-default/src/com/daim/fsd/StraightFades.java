package com.daim.fsd;

import bitwig.obf.DYF; // the audio event editor: the drag operations on fades
import bitwig.obf.nZ;  // a fade's shape: SLOPE (straight with a neutral curve) or S_CURVE (Bitwig's default)
import bitwig.obf.uXp; // an audio event's fades: dK_()/cfM(double) fade-in time, UNj()/MRY(double) fade-out time,
                       // hUR()/cfM(nZ) fade-in shape, bB_()/MRY(nZ) fade-out shape, cfM(boolean)/MRY(boolean) neighbours
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fades you drag out of an audio event's edge (and the crossfades that come with them) start straight instead of
 * as Bitwig's S-curve. Auto-Fade, Reset Fades and fades that already exist are not touched.
 *
 * Found in Bitwig 6.1.4 (macOS) by reading its classes:
 *   A new audio event (U3q) starts with both fade shapes S_CURVE and a neutral curve of 1.0. XYe computes the
 *   fade's gain: with shape SLOPE and curve 1.0 it is exactly position / length, a straight line. ALT-click on a
 *   fade toggles between the two shapes ("Toggle Fade In Shape").
 *   Dragging a fade's length runs DYF.cfM(List, oDc, double, boolean, Bz) "Adjust Fade-In Time" (operation
 *   adjust_fade_in_time, event selection iGx) and the fade-out counterpart "Adjust Fade-Out Time". Both open one
 *   undo step and call a worker: DYF.cfM(Collection, double, boolean, OjS, OHZ) for the fade-in,
 *   DYF.cfM(Collection, double, boolean, Bz, OHZ) for the fade-out. The worker also sets the neighbour's opposite
 *   fade when the drag makes a crossfade. The preview while dragging runs the same workers. Auto Fade has a loop
 *   of its own and doesn't use them.
 * So: at the worker's entry, note which fades of the events and their neighbours have length 0; at its return,
 * give those that now have a length the shape SLOPE. Inside the worker, so it is part of the same undo step.
 */
public final class StraightFades {
    static final Bml.Mod MOD = Bml.mod("fades-straight-default");
    private static final nZ SLOPE = nZ.valueOf("SLOPE");

    /** Fades without length at the worker's entry: event -> {fade-in was 0, fade-out was 0}. One per thread, as
     *  the worker doesn't call itself. */
    private static final ThreadLocal<Map<uXp, boolean[]>> BEFORE = new ThreadLocal<>();

    /** The checkbox in Settings > Mods > Fades, kept in the mod's settings. Off unless ticked. */
    private static final bml.api.Settings STORE = MOD.settings();
    private static final String KEY = "enabled";

    public static boolean enabled() { return STORE.getBoolean(KEY, false); }
    public static void setEnabled(Boolean on) { STORE.putBoolean(KEY, Boolean.TRUE.equals(on)); }

    private StraightFades() {}

    @Hook(id = "fade-in-before", target = DYF.class, method = "cfM(Ljava/util/Collection;DZLOjS;LOHZ;)V", at = At.ENTRY)
    public static void fadeInBefore(@Arg(0) Collection<?> events) { before(events); }

    @Hook(id = "fade-in-after", target = DYF.class, method = "cfM(Ljava/util/Collection;DZLOjS;LOHZ;)V", at = At.BEFORE_RETURN)
    public static void fadeInAfter() { after(); }

    @Hook(id = "fade-out-before", target = DYF.class, method = "cfM(Ljava/util/Collection;DZLBz;LOHZ;)V", at = At.ENTRY)
    public static void fadeOutBefore(@Arg(0) Collection<?> events) { before(events); }

    @Hook(id = "fade-out-after", target = DYF.class, method = "cfM(Ljava/util/Collection;DZLBz;LOHZ;)V", at = At.BEFORE_RETURN)
    public static void fadeOutAfter() { after(); }

    private static void before(Collection<?> events) {
        if (!enabled()) { BEFORE.remove(); return; }
        try {
            Map<uXp, boolean[]> zero = new IdentityHashMap<>();
            if (events != null) for (Object o : events) {
                if (!(o instanceof uXp e)) continue;
                note(zero, e);
                for (uXp n : neighbours(e)) note(zero, n);
            }
            BEFORE.set(zero);
        } catch (Throwable t) {
            BEFORE.remove();
            MOD.log("failed", t);
        }
    }

    private static void after() {
        Map<uXp, boolean[]> zero = BEFORE.get();
        BEFORE.remove();
        if (zero == null) return;
        try {
            for (Map.Entry<uXp, boolean[]> z : zero.entrySet()) {
                uXp e = z.getKey();
                if (z.getValue()[0] && e.dK_() > 0 && e.hUR() != SLOPE) e.cfM(SLOPE);
                if (z.getValue()[1] && e.UNj() > 0 && e.bB_() != SLOPE) e.MRY(SLOPE);
            }
        } catch (Throwable t) {
            MOD.log("failed", t);
        }
    }

    private static void note(Map<uXp, boolean[]> zero, uXp e) {
        if (zero.containsKey(e)) return;
        boolean in = e.dK_() <= 0, out = e.UNj() <= 0;
        if (in || out) zero.put(e, new boolean[] {in, out});
    }

    /** The events before and after (a crossfade changes the neighbour's opposite fade). */
    private static List<uXp> neighbours(uXp e) {
        List<uXp> out = new ArrayList<>(4);
        for (boolean b : new boolean[] {false, true}) {
            try { uXp n = e.cfM(b); if (n != null) out.add(n); } catch (Throwable t) { /* none */ }
            try { uXp n = e.MRY(b); if (n != null) out.add(n); } catch (Throwable t) { /* none */ }
        }
        return out;
    }
}
