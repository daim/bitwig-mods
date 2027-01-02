package com.daim.drl;

import bitwig.obf.Bie; // a launcher slot (the base of the launcher's clip slots). tp2(): record into it
import bitwig.obf.fmc; // the launcher's post-recording action: OFF, PLAY_RECORDED, ...
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.document.core.iface.WSA; // a track (document interface). VpW(): armed
import com.bitwig.flt.document.core.iface.pHd; // the project. mtS(): the post-recording action (an enum field)
import com.bitwig.flt.document.core.master.TL;  // a track or group track. ca_(): its name
import com.bitwig.ramona.core.bnq;              // an object field of a document object
import com.bitwig.ramona.core.oDc;              // a document object
import com.bitwig.ramona.core.sQv;              // an enum field of a document object

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Drums record two bars, everything else records until stopped.
 *
 * A SPECIAL CASE, written for one studio: launcher recordings on the drum tracks should end by themselves after a
 * fixed length, recordings of synths not. Bitwig has one setting for the whole project (Project panel > Clip
 * Launcher > "Post Recording Action" and its delay). Just before a launcher slot starts recording, this mod sets
 * the action: "Play Recorded" when the slot's track sits inside the group named "Drums" (at any depth) and every
 * armed track does too; "Off" otherwise (a synth armed at the same time is not cut off). The delay is left as it is
 * in the project: set it there (e.g. 2 bars). Change GROUP and DRUMS_ACTION for another setup.
 *
 * Found in Bitwig 6.1.4 (macOS) by reading its classes:
 *   WSA.VpW()  a track's arm; a deactivated track keeps it, so RYd.jFL() (activated, the controller API's
 *              Channel.isActivated()) is checked as well.
 *   pHd.mtS()  the project's enum field "post_recording_action" (fmc), the same the controller API's
 *              Transport.getClipLauncherPostRecordingAction() is bound to (TransportProxy); pHd.Bee() is its delay.
 *              No Java class carries out the action: the audio engine does, so it can only be set beforehand.
 *   Bie.tp2()  records into a launcher slot (the slot's record button: bed.TMF(Us) -> Us.tp2(); Us is implemented
 *              by yZL, a subclass of Bie). Runs on the document thread.
 *   eos.cfM(oDc, Runnable)  a document modification, as the controller API does it.
 */
public final class DrumsRecordLength {
    static final Bml.Mod MOD = Bml.mod("drums-record-length");
    private static final String GROUP = "drums";
    private static final fmc DRUMS_ACTION = fmc.valueOf("PLAY_RECORDED");
    private static final fmc OTHER_ACTION = fmc.valueOf("OFF");
    private static final int MAX_OBJECTS = 3_000_000;

    private DrumsRecordLength() {}

    /** Just before a launcher slot starts recording. */
    @Hook(id = "slot-record", target = Bie.class, method = "tp2()V", at = At.ENTRY)
    public static void slotRecord(@This Bie slot) {
        try {
            oDc s = (oDc) (Object) slot;
            Object p = s.IwV(pHd.class);
            if (!(p instanceof pHd project) || !(p instanceof oDc po)) return;
            oDc track = track(s);
            boolean drums = track != null && inGroup(track) && armedOnlyInGroup(po);
            fmc want = drums ? DRUMS_ACTION : OTHER_ACTION;
            sQv action = project.mtS();
            if (action == null || want.equals(action.getValue())) return;
            com.bitwig.flt.document.core.master.eos.cfM(po, () -> action.setValue(want));
            MOD.log("post recording action " + want.name() + " for " + name(track) + (drums ? " (group Drums)" : ""));
        } catch (Throwable t) {
            MOD.log("slot-record failed", t);
        }
    }

    /** The track a slot sits on: the first parent with a "main_note_clip_lane", the field every track has. */
    private static oDc track(oDc o) {
        int guard = 0;
        for (oDc p = o.J_(); p != null && guard++ < 256; p = p.J_()) {
            try { if (p.VpW("main_note_clip_lane") != null) return p; } catch (Throwable t) { /* no such field */ }
        }
        return null;
    }

    /** True when one of the track's parents is the group "Drums" (lower case, letters and digits only). */
    private static boolean inGroup(oDc track) {
        int guard = 0;
        for (oDc p = track.J_(); p != null && guard++ < 256; p = p.J_()) {
            if (p instanceof TL g && GROUP.equals(norm(name(g)))) return true;
        }
        return false;
    }

    /** True when no armed track lies outside the group "Drums". */
    private static boolean armedOnlyInGroup(oDc project) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<oDc> todo = new ArrayDeque<>();
        todo.push(project);
        seen.add(project);
        int visited = 0;
        while (!todo.isEmpty()) {
            oDc o = todo.pop();
            if (++visited > MAX_OBJECTS) break;
            if (o instanceof com.bitwig.flt.document.core.master.device.xlG) continue; // devices hold no tracks
            if (o instanceof WSA t) {
                boolean armed;
                try { armed = t.VpW() && t.jFL().getBoolValue(); } catch (Throwable e) { armed = false; } // armed and activated
                if (armed && inside(o, project) && !groupMaster(o) && !inGroup(o)) { MOD.log("armed outside Drums: " + name(o)); return false; }
            }
            java.util.List<?> fields;
            try { fields = o.upC(); } catch (Throwable f) { continue; }
            if (fields == null) continue;
            for (Object f : fields) {
                if (!(f instanceof bnq field)) continue;
                int n;
                try { n = field.MRY(); } catch (Throwable e) { continue; }
                for (int i = 0; i < n; i++) {
                    Object c;
                    try { c = field.Hnt(i); } catch (Throwable e) { continue; }
                    if (c instanceof oDc child && seen.add(child)) todo.push(child);
                }
            }
        }
        return true;
    }

    /** A group's own track (the object in its group's field "master_track"). Not counted: group-record keeps the
     *  Osmose group's arm on for its monitoring; when that group is really armed, the tracks inside are too. */
    private static boolean groupMaster(oDc o) {
        oDc p = o.J_();
        try {
            if (p != null && p.VpW("master_track") instanceof bnq m)
                for (int i = 0; i < m.MRY(); i++) if (m.Hnt(i) == o) return true;
        } catch (Throwable t) { /* no such field */ }
        return false;
    }

    private static boolean inside(oDc o, oDc project) {
        int guard = 0;
        for (oDc p = o; p != null && guard++ < 256; p = p.J_()) if (p == project) return true;
        return false;
    }

    private static String name(Object track) {
        try { return track instanceof TL t ? t.ca_() : String.valueOf(track); } catch (Throwable e) { return "?"; }
    }

    private static String norm(String n) {
        return n == null ? "" : n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
