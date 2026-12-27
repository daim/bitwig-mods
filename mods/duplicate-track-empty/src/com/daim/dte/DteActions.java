package com.daim.dte;

import bitwig.obf.aBW;
import bitwig.obf.aCp;
import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.api.Bml;
import com.bitwig.flt.document.core.iface.kWY;
import com.bitwig.flt.document.core.iface.pHd;
import com.bitwig.ramona.core.bnq;
import com.bitwig.ramona.core.oDc;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * "Duplicate Track without Events": duplicates the selected track as Bitwig's Duplicate does (devices,
 * settings, routing, colour, name), then deletes on the copy its arranger clips, its launcher clips and
 * the events of its automation lanes. One undo step. Only for one selected track that is not a group.
 *
 * Found in Bitwig 6.1.4 (macOS) by logging the document's named fields:
 *   selection: project / display_settings / channel_selection / selected_items
 *   tracks:    track group / main_tracks (a group track holds its own main_tracks)
 *   arranger:  track / main_note_clip_lane / arrangement_timeline / events
 *   launcher:  track / main_note_clip_lane / launcher_slots / slots / clip
 *   takes:     track / take_note_clip_lanes / arrangement_timeline / events
 *   automation: track / automation_lanes / lanes / (arrangement_timeline / events, launcher_slots / slots / clip)
 * One undo step: pHd.cfM(name, false) begins it, pHd.cfM(false) ends it (as the controller API does).
 * While the audio engine rebuilds after the duplicate (g2L.YxM() false, e.g. while the transport plays), the copy
 * is cleared later, in a second undo step: deleting its clips at once crashed the engine. dpN.TVZ(): the app;
 * cfM(Runnable, delay, period) a timer, asyncExec(Runnable) the UI thread.
 * Duplicate: as the controller API's Track.duplicate(), through the channel selection (project.wIw().E3():
 * select the track, then duplicate). Clearing the copy: the arrangement timeline's action delete_all_events,
 * the slots' Us.Ucl() (ClipLauncherSlot.deleteClip()), the track's action delete_all_automation_lanes.
 * (pHd.Hnt / pHd.MRY, the document's duplicate and delete, refuse tracks and clips: ClassCastException.)
 */
public final class DteActions implements ActionProvider {
    static final Bml.Mod MOD = Bml.mod("duplicate-track-empty");
    private static final String UNDO = "Duplicate Track without Events";

    @Override
    public void declare(Actions actions) {
        actions.action("dte_duplicate_empty", UNDO)
               .onRun(context -> run(context.widget()));
    }

    private static void run(Object window) {
        try {
            if (!(window instanceof aCp pw) || pw.Dah() == null) return;
            aBW view = pw.Dah();
            pHd project = view.mtS();
            if (project == null || !(project instanceof oDc po)) return;
            List<oDc> selected = selectedTracks(po);
            if (selected.size() != 1) { MOD.log("not run: " + selected.size() + " tracks selected, needs exactly one"); return; }
            oDc track = selected.get(0);
            if (track.VpW("main_tracks") != null) { MOD.log("not run: " + track + " is a group track"); return; }
            if (!(project.VpW() instanceof oDc root)) return;

            Map<oDc, Boolean> before = new IdentityHashMap<>();
            for (oDc t : allTracks(root)) before.put(t, true);

            oDc copy;
            project.cfM(UNDO, false); // begin the undo step
            try {
                // duplicate as the controller API's Track.duplicate() does: through the editor's channel
                // selection (project.wIw().E3()): select the track, then duplicate the selection
                Object sel = project.wIw().E3();
                if (!(sel instanceof bitwig.obf.iCC selection)) { MOD.log("no channel selection: " + sel); return; }
                selection.eLY((com.bitwig.ramona.core.OLR) track);
                selection.lnY();
                if (!selection.fuN()) { MOD.log("Bitwig can't duplicate " + track); return; }
                selection.rC();
                List<oDc> added = new ArrayList<>();
                for (oDc t : allTracks(root)) if (!before.containsKey(t)) added.add(t);
                if (added.size() != 1) { MOD.log("copy not found: " + added.size() + " new tracks"); return; }
                copy = added.get(0);
                if (engineReady(project)) { clear(track, copy); return; } // one undo step, as before
            } finally {
                project.cfM(false); // end the undo step
            }
            // The audio engine is still building the copy (this is the case while the transport plays). Deleting its
            // clips now crashed the engine (27.12.2026, exit code 139, right after "isEngineReadyChanged(true->false)").
            // So the copy is cleared once the engine is ready again, in a second undo step of the same name.
            later(project, root, track, copy);
        } catch (Throwable f) {
            MOD.log("failed", f);
        }
    }

    private static final long TICK_MS = 50;
    private static final int MAX_TICKS = 200; // 10 s

    /** Clears the copy on the UI thread once the engine has been ready for two ticks in a row. */
    private static void later(pHd project, oDc root, oDc track, oDc copy) {
        MOD.log("engine busy after duplicating " + track + ": clearing the copy once it is ready");
        int[] ticks = {0, 0}; // ticks waited, ticks ready in a row
        java.util.TimerTask[] task = {null};
        task[0] = bitwig.obf.dpN.TVZ().cfM(() -> bitwig.obf.dpN.TVZ().asyncExec(() -> { // a timer, then the UI thread
            if (task[0] == null) return;
            try {
                ticks[0]++;
                ticks[1] = engineReady(project) ? ticks[1] + 1 : 0;
                if (ticks[1] < 2 && ticks[0] < MAX_TICKS) return;
                task[0].cancel();
                task[0] = null;
                if (ticks[1] < 2) { MOD.log("engine not ready after " + (MAX_TICKS * TICK_MS / 1000) + " s: the copy keeps its clips"); return; }
                if (!allTracks(root).contains(copy)) { MOD.log("the copy is gone (undo?): nothing to clear"); return; }
                project.cfM(UNDO, false);
                try { clear(track, copy); } finally { project.cfM(false); }
            } catch (Throwable f) {
                if (task[0] != null) { task[0].cancel(); task[0] = null; }
                MOD.log("failed", f);
            }
        }), TICK_MS, TICK_MS);
    }

    /** True when the project's audio engine is connected and ready (g2L.YxM(): fields Esj and vWZ, Esj is the
     *  value logged as FloatDocument.isEngineReadyChanged). Unknown project class: assumed ready, as before. */
    private static boolean engineReady(pHd project) {
        try {
            return !(project instanceof com.bitwig.flt.document.core.master.g2L g) || g.YxM();
        } catch (Throwable t) {
            return true;
        }
    }

    /** Deletes on the copy its arranger clips, launcher clips and automation. */
    private static void clear(oDc track, oDc copy) {
        oDc lane = one(copy, "main_note_clip_lane");
        // arranger clips: the arrangement timeline's own action delete_all_events (also for comping takes)
        int arranger = list(one(lane, "arrangement_timeline"), "events").size();
        boolean ok = runAction(one(lane, "arrangement_timeline"), "delete_all_events");
        for (oDc take : list(copy, "take_note_clip_lanes")) ok &= runAction(one(take, "arrangement_timeline"), "delete_all_events");
        // launcher clips: as the controller API's ClipLauncherSlot.deleteClip() does (Us.Ucl() on the slot)
        int launcher = 0;
        for (oDc slot : list(one(lane, "launcher_slots"), "slots")) {
            if (one(slot, "clip") == null) continue;
            if (slot instanceof bitwig.obf.Us us) { us.Ucl(); launcher++; }
            else { MOD.log("slot is no Us: " + slot.getClass().getName()); ok = false; }
        }
        // automation: the track's own action delete_all_automation_lanes
        int lanes = list(one(copy, "automation_lanes"), "lanes").size();
        ok &= runAction(copy, "delete_all_automation_lanes");
        int left = list(one(lane, "arrangement_timeline"), "events").size() + list(one(copy, "automation_lanes"), "lanes").size();
        for (oDc slot : list(one(lane, "launcher_slots"), "slots")) if (one(slot, "clip") != null) left++;
        MOD.log("duplicated " + track + ": the copy lost " + arranger + " arranger clips, " + launcher + " launcher clips, "
                + lanes + " automation lanes; left on the copy: " + left + (ok ? "" : " (an action was missing)"));
    }

    /** Runs a document object's named action (no arguments); false when it has none of that name. */
    private static boolean runAction(oDc o, String name) {
        if (o == null) return true; // nothing there to clear
        Object a = o.LGf(name);
        if (!(a instanceof com.bitwig.ramona.core.cuN action)) { MOD.log("no action " + name + " on " + o.getClass().getSimpleName()); return false; }
        action.run();
        return true;
    }

    private static List<oDc> selectedTracks(oDc project) {
        oDc settings = one(project, "display_settings");
        oDc selection = one(settings, "channel_selection");
        return list(selection, "selected_items");
    }

    private static List<oDc> allTracks(oDc group) {
        List<oDc> out = new ArrayList<>();
        collect(group, out, 0);
        return out;
    }

    private static void collect(oDc group, List<oDc> out, int depth) {
        if (depth > 8) return;
        for (oDc t : list(group, "main_tracks")) {
            if (t == group) continue;
            out.add(t);
            if (t.VpW("main_tracks") != null) collect(t, out, depth + 1);
        }
    }

    private static int addEvents(oDc timeline, List<oDc> out) {
        List<oDc> items = list(timeline, "events");
        out.addAll(items);
        return items.size();
    }

    private static int addLauncherClips(oDc slots, List<oDc> out) {
        int n = 0;
        for (oDc slot : list(slots, "slots")) {
            oDc clip = one(slot, "clip");
            if (clip != null) { out.add(clip); n++; }
        }
        return n;
    }

    /** The objects in a named object field (a list, or one object). */
    private static List<oDc> list(oDc o, String name) {
        List<oDc> out = new ArrayList<>();
        if (o == null || !(o.VpW(name) instanceof bnq field)) return out;
        for (int i = 0; i < field.MRY(); i++) if (field.Hnt(i) instanceof oDc c) out.add(c);
        return out;
    }

    private static oDc one(oDc o, String name) {
        List<oDc> l = list(o, name);
        return l.isEmpty() ? null : l.get(0);
    }
}
