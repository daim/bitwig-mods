package com.daim.skm;

import bitwig.obf.aXn; // a channel's mixer: volume, pan, mute, solo (LaE(): soloed, MRY(boolean): set solo)
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.document.core.master.device.KXR; // the mixer of a layer or chain inside a device
import com.bitwig.flt.document.core.master.device.xlG; // a device. vpw(): its name
import com.bitwig.ramona.core.bnq;                    // an object field of a document object
import com.bitwig.ramona.core.oDc;                    // a document object

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Keeps the sync track soloed while any other track is soloed.
 *
 * A SPECIAL CASE: written for one studio, where hardware is synced by the E-RM Multiclock plug-in. Its track sends
 * the sync signal to the Multiclock over an audio output; when another track is soloed, Bitwig mutes the sync track
 * and the hardware stops. The sync track is the track that holds a device whose name contains "multiclock", the
 * same rule plugins-deactivate-toggle uses. Change KEEP for another setup.
 *
 * Rule, checked after every change of a track's solo:
 *   - another track is soloed and the sync track is not: solo the sync track, and remember that this mod did it;
 *   - no other track is soloed and this mod soloed the sync track: unsolo it again.
 * A sync track the user soloed is left alone. Layers and chains inside devices (Instrument Layer, Drum Machine)
 * don't count: with Local Solo, their solo stays inside the device.
 *
 * Found in Bitwig 6.1.4 (macOS) by reading its classes:
 *   aXn  the base of every mixer (tracks, and layers/chains as KXR). Its boolean field nVd is the document field
 *        "solo" (UmF.LaE()). LaE(): soloed; MRY(boolean) -> hUR -> TMF -> lYc(boolean): lYc stores the new value
 *        and tells listeners. Every change of a solo ends there (the track mixer FNX overrides it and calls it).
 *   oDc  a document object. J_(): its parent, upC(): its object fields (bnq: MRY() count, Hnt(i) item),
 *        VpW(name): a field by name.
 */
public final class SoloKeeper {
    static final Bml.Mod MOD = Bml.mod("solo-keeps-multiclock");
    private static final String[] KEEP = {"multiclock"};
    private static final int MAX_OBJECTS = 3_000_000;

    /** Sync track mixers this mod soloed (and so may unsolo). */
    private static final Set<aXn> OURS = Collections.newSetFromMap(new WeakHashMap<>());
    /** Our own solo changes come back through the hook: they are not looked at again. */
    private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);
    private static volatile boolean warnedNoSync;

    private SoloKeeper() {}

    /** After a mixer's solo changed (aXn.lYc, at its only return). */
    @Hook(id = "solo-changed", target = aXn.class, method = "lYc(Z)V", at = At.BEFORE_RETURN)
    public static void soloChanged(@This aXn mixer) {
        if (BUSY.get() || mixer instanceof KXR) return; // our own change, or a layer inside a device
        BUSY.set(true);
        try {
            check(mixer);
        } catch (Throwable t) {
            MOD.log("failed", t);
        } finally {
            BUSY.set(false);
        }
    }

    private static void check(aXn changed) {
        oDc root = (oDc) changed;
        for (int guard = 0; root.J_() != null && guard < 256; guard++) root = root.J_();

        List<aXn> mixers = new ArrayList<>();
        Set<oDc> syncTracks = Collections.newSetFromMap(new IdentityHashMap<>());
        scan(root, mixers, syncTracks);

        List<aXn> sync = new ArrayList<>();
        boolean others = false;
        for (aXn m : mixers) {
            if (syncTracks.contains(((oDc) m).J_())) sync.add(m);
            else if (m.LaE()) others = true;
        }
        if (sync.isEmpty()) {
            if (!warnedNoSync) MOD.log("no track with a multiclock device: nothing to keep soloed");
            warnedNoSync = true;
            return;
        }
        warnedNoSync = false;
        for (aXn s : sync) {
            if (others && !s.LaE()) {
                s.MRY(true);
                OURS.add(s);
                MOD.log("soloed the sync track " + name(s));
            } else if (!others && s.LaE() && OURS.remove(s)) {
                s.MRY(false);
                MOD.log("unsoloed the sync track " + name(s));
            } else if (!others) {
                OURS.remove(s);
            }
        }
    }

    /** Walks the document once: the mixers of tracks, and the tracks that hold a multiclock device. */
    private static void scan(oDc root, List<aXn> mixers, Set<oDc> syncTracks) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<oDc> todo = new ArrayDeque<>();
        todo.push(root);
        seen.add(root);
        int visited = 0;
        while (!todo.isEmpty()) {
            oDc o = todo.pop();
            if (++visited > MAX_OBJECTS) { MOD.log("stopped after " + MAX_OBJECTS + " objects"); break; }
            if (o instanceof aXn m && !(o instanceof KXR)) mixers.add(m);
            if (o instanceof xlG d && kept(d)) {
                oDc track = track(o);
                if (track != null) syncTracks.add(track);
            }
            List<?> fields;
            try { fields = o.upC(); } catch (Throwable f) { continue; }
            if (fields == null) continue;
            for (Object f : fields) {
                if (!(f instanceof bnq field)) continue;
                int n;
                try { n = field.MRY(); } catch (Throwable t) { continue; }
                for (int i = 0; i < n; i++) {
                    Object c;
                    try { c = field.Hnt(i); } catch (Throwable t) { continue; }
                    if (c instanceof oDc child && seen.add(child)) todo.push(child);
                }
            }
        }
    }

    private static boolean kept(xlG d) {
        String n;
        try { n = d.vpw(); } catch (Throwable t) { return false; }
        if (n == null) return false;
        n = n.toLowerCase(java.util.Locale.ROOT);
        for (String k : KEEP) if (n.contains(k)) return true;
        return false;
    }

    /** The track a device sits on (through any containers and chains): the first parent with a
     *  "main_note_clip_lane", the field every track has (as in plugins-deactivate-toggle). */
    private static oDc track(oDc o) {
        int guard = 0;
        for (oDc p = o.J_(); p != null && guard++ < 256; p = p.J_()) {
            try { if (p.VpW("main_note_clip_lane") != null) return p; } catch (Throwable t) { /* no such field */ }
        }
        return null;
    }

    private static String name(aXn m) {
        try {
            if (((oDc) m).J_() instanceof com.bitwig.flt.document.core.master.TL t) return "\"" + t.ca_() + "\""; // the track's name
        } catch (Throwable t) { /* no name */ }
        return "(unnamed)";
    }
}
