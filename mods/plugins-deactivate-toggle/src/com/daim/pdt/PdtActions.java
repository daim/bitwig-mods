package com.daim.pdt;

import bitwig.obf.aBW;
import bitwig.obf.aCp;
import bitwig.obf.Qe;   // a boolean value: Grk() reads, MRY(boolean) sets
import bitwig.obf.fN;   // a track's monitor mode: OFF, AUTO, ON
import bitwig.obf.ynF;  // a track with a monitor mode (PMs() reads, cfM(fN) sets)
import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.api.Bml;
import bml.api.Settings;
import com.bitwig.flt.document.core.iface.pHd;
import com.bitwig.flt.document.core.master.WSA;
import com.bitwig.flt.document.core.master.device.AxS;
import com.bitwig.flt.document.core.master.device.IG1;
import com.bitwig.flt.document.core.master.device.xlG;
import com.bitwig.ramona.core.bnq;
import com.bitwig.ramona.core.oDc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * "Deactivate / Restore All Plug-ins", one toggle.
 *
 * A SPECIAL CASE: written for one studio, where hardware drum machines are synced by the E-RM Multiclock plug-in
 * and heard through the audio interface's direct monitoring. "Jam mode" (first run) takes every latency out of
 * the project so live playing is in time; the run back restores the project for recording. Hard-wired to that
 * setup: KEEP (devices never touched), MONITOR_ONLY_IN_JAM (track names), the Time Shift on the multiclock track.
 * Change those for another setup.
 *
 * First run: deactivates every active plug-in device of the project (CLAP, VST3, VST2), every HW Instrument and
 * every HW FX that is not on the master track, as Alt+A does, so they add no latency, and remembers exactly
 * those. Next run: reactivates exactly the remembered ones. Devices that were already deactivated stay
 * deactivated. Bitwig's other devices, and everything on the master but plug-ins, are never touched (the
 * master's HW FX feed the speakers). Devices whose name contains "multiclock" are never touched either: the
 * E-RM Multiclock plug-in sends the sync signal to the hardware.
 *
 * Jam mode also activates the Time Shift devices on the track(s) of such a multiclock device (it moves the sync
 * signal earlier, so live playing is in time), and the toggle back deactivates every Time Shift there: Time
 * Shift is off for recording, whatever state it was in before. Packaging.core.Wkj.LGf is Time Shift's device ID.
 *
 * Found in Bitwig 6.1.4 (macOS) by reading its classes:
 *   IG1  the common base of the plug-in devices: xWe (CLAP), i3D (VST3), sHo (VST2); the DAWproject exporter
 *        sorts them by these classes. Built-in devices are AxS, not IG1.
 *   AxS  a built-in device. AVR().Hnt(): its device ID; packaging.core.Wkj.Scv is HW Instrument's ID and .BDm
 *        HW FX's (they are registered there with the names "HW Instrument" and "HW FX").
 *   the master track: the object in a document object's field "master_track".
 *   xlG  a device. Pgx(): activated (exported to DAWproject as Device.loaded); vpw(): its device name.
 *   WSA  (document.core.master) MRY(devices): deactivate, Hnt(devices): activate; each is one undo step
 *        named "deactivate" / "activate" (Fwn.lYc / Fwn.TMF), the same as the device menu's command.
 *   oDc  a document object. upC(): its object fields (bnq), veO(): its path in the document, J_(): its parent.
 *
 * Remembering: in this Bitwig session by object (exact). Also in the mod's settings as path + device name, so
 * the toggle still restores after the project was saved, closed and opened again, or Bitwig restarted. After a
 * reload only remembered plug-ins that are deactivated right now are reactivated.
 */
public final class PdtActions implements ActionProvider {
    static final Bml.Mod MOD = Bml.mod("plugins-deactivate-toggle");
    private static final String KEY = "remembered";
    private static final String SEP = "\u001f";
    private static final int MAX_OBJECTS = 3_000_000;

    private static final String KEY_ON = "activated";

    /** What one run changed in a project: devices it deactivated, Time Shift devices it activated. */
    record Done(Set<xlG> off, Set<xlG> on) {
        /** Jam mode is on while one of these is still as this mod left it. */
        boolean jam() {
            try {
                for (xlG d : off) if (!d.Pgx()) return true;
                for (xlG d : on) if (d.Pgx()) return true;
            } catch (Throwable t) { /* a device went away */ }
            return false;
        }
    }

    /** Per project: what this mod changed in this Bitwig session. */
    static final Map<Object, Done> SESSION = Collections.synchronizedMap(new WeakHashMap<>());

    @Override
    public void declare(Actions actions) {
        actions.action("pdt_toggle", "Deactivate / Restore All Plug-ins")
               .onRun(context -> run(context.widget()));
    }

    private static void run(Object window) {
        try {
            if (!(window instanceof aCp pw) || pw.Dah() == null) return;
            aBW view = pw.Dah();
            pHd project = view.mtS();
            if (!(project instanceof oDc po)) return;

            Scan scan = scan(po);
            Set<String> storedOff = load(KEY);
            Set<String> storedOn = load(KEY_ON);

            // back: what this session changed, else what the settings remember (after a reload)
            List<xlG> reactivate = new ArrayList<>();
            List<xlG> switchOff = new ArrayList<>();
            Done done = SESSION.get(project);
            if (done != null) {
                for (xlG d : scan.targets) if (done.off.contains(d) && !d.Pgx()) reactivate.add(d);
                for (xlG d : scan.timeShifts) if (done.on.contains(d) && d.Pgx()) switchOff.add(d);
            }
            String source = "this session";
            if (reactivate.isEmpty() && switchOff.isEmpty()) {
                source = "the saved list";
                for (xlG d : scan.targets) if (!d.Pgx() && storedOff.contains(key(d))) reactivate.add(d);
                for (xlG d : scan.timeShifts) if (d.Pgx() && storedOn.contains(key(d))) switchOff.add(d);
            }

            if (!reactivate.isEmpty() || !switchOff.isEmpty()) {
                // back to normal: every Time Shift on the multiclock track goes off, remembered or not
                for (xlG d : scan.timeShifts) if (d.Pgx() && !switchOff.contains(d)) switchOff.add(d);
                if (!switchOff.isEmpty()) WSA.MRY(switchOff);     // deactivate the Time Shift again, one undo step
                int bypassed = switchOffAfterJam(scan.offAfterJam); // before activating, so it comes back switched off
                if (!reactivate.isEmpty()) WSA.Hnt(reactivate);   // activate, one undo step
                for (xlG d : reactivate) storedOff.remove(key(d));
                for (xlG d : switchOff) storedOn.remove(key(d));
                save(KEY, storedOff);
                save(KEY_ON, storedOn);
                SESSION.remove(project);
                int monOff = monitor(scan.monitored, false);
                JamLabel.repaintAll();
                MOD.log("switched off " + bypassed + " of " + scan.offAfterJam.size() + " HW Instruments on the S-760 track");
                MOD.log("monitoring off on " + monOff + " of " + scan.monitored.size() + " drum machine tracks (" + trackNames(scan.monitored) + ")");
                MOD.log("back to normal (from " + source + "): reactivated " + reactivate.size() + " devices"
                        + (reactivate.isEmpty() ? "" : " (" + names(reactivate) + ")")
                        + ", deactivated " + switchOff.size() + " Time Shift on the multiclock track");
                return;
            }

            List<xlG> active = new ArrayList<>();
            for (xlG d : scan.targets) if (d.Pgx()) active.add(d);
            List<xlG> shifts = new ArrayList<>();
            for (xlG d : scan.timeShifts) if (!d.Pgx()) shifts.add(d);
            if (scan.timeShifts.isEmpty()) MOD.log("no Time Shift device on a track with a multiclock device: nothing to switch on there");
            else if (shifts.isEmpty()) MOD.log("the Time Shift on the multiclock track was already active: it stays on now and goes off with the toggle back");
            List<xlG> alreadyOn = new ArrayList<>();
            for (xlG d : scan.timeShifts) if (d.Pgx()) alreadyOn.add(d);
            if (active.isEmpty() && shifts.isEmpty()) {
                MOD.log("nothing to do: " + scan.targets.size() + " plug-ins and HW devices in the project, none active, none remembered");
                return;
            }
            Set<xlG> off = Collections.newSetFromMap(new IdentityHashMap<>());
            off.addAll(active);
            Set<xlG> on = Collections.newSetFromMap(new IdentityHashMap<>());
            on.addAll(shifts);
            on.addAll(alreadyOn); // the toggle back switches these off too
            SESSION.put(project, new Done(off, on));
            for (xlG d : active) storedOff.add(key(d));
            for (xlG d : shifts) storedOn.add(key(d));
            for (xlG d : alreadyOn) storedOn.add(key(d));
            save(KEY, storedOff);
            save(KEY_ON, storedOn);
            if (!active.isEmpty()) WSA.MRY(active); // deactivate, one undo step
            if (!shifts.isEmpty()) WSA.Hnt(shifts); // activate the Time Shift, one undo step
            int monOn = monitor(scan.monitored, true);
            JamLabel.repaintAll();
            MOD.log("monitoring on on " + monOn + " of " + scan.monitored.size() + " drum machine tracks (" + trackNames(scan.monitored) + ")");
            int left = scan.targets.size() - active.size();
            MOD.log("jam mode: deactivated " + active.size() + " devices" + (left > 0 ? " (" + left + " were already deactivated, left alone)" : "")
                    + (active.isEmpty() ? "" : " (" + names(active) + ")") + ", activated " + shifts.size() + " Time Shift on the multiclock track");
        } catch (Throwable f) {
            MOD.log("failed", f);
        }
    }

    /** After a reload: what the saved lists say this mod changed in the project (for the toolbar's JAM). */
    static Done rebuild(oDc project) {
        Scan scan = scan(project);
        Set<String> storedOff = load(KEY);
        Set<String> storedOn = load(KEY_ON);
        Set<xlG> off = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<xlG> on = Collections.newSetFromMap(new IdentityHashMap<>());
        for (xlG d : scan.targets) if (!d.Pgx() && storedOff.contains(key(d))) off.add(d);
        for (xlG d : scan.timeShifts) if (d.Pgx() && storedOn.contains(key(d))) on.add(d);
        return new Done(off, on);
    }

    /** The devices to deactivate (active or not), and the Time Shift devices on the multiclock track(s). */
    private record Scan(List<xlG> targets, List<xlG> timeShifts, List<ynF> monitored, List<xlG> offAfterJam) {}

    /** Walks the document from the project down, each object once. */
    private static Scan scan(oDc project) {
        List<xlG> candidates = new ArrayList<>();
        List<xlG> shifts = new ArrayList<>();
        List<ynF> monitored = new ArrayList<>();
        Set<oDc> masters = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<oDc> todo = new ArrayDeque<>();
        todo.push(project);
        seen.add(project);
        int visited = 0;
        while (!todo.isEmpty()) {
            oDc o = todo.pop();
            if (++visited > MAX_OBJECTS) { MOD.log("stopped after " + MAX_OBJECTS + " objects"); break; }
            try {
                if (o.VpW("master_track") instanceof bnq m) for (int i = 0; i < m.MRY(); i++) if (m.Hnt(i) instanceof oDc t) masters.add(t);
            } catch (Throwable t) { /* no such field */ }
            if (o instanceof ynF t && o instanceof com.bitwig.flt.document.core.master.TL ch && monitoredName(ch) && inGroup(o) && inside(o, project)) monitored.add(t);
            if (o instanceof xlG d && inside(o, project)) {
                if (wanted(o)) candidates.add(d);
                else if (TIME_SHIFT.equals(id(d))) shifts.add(d);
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
        List<xlG> out = new ArrayList<>();
        Set<oDc> clockTracks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (xlG d : candidates) {
            if (kept(d)) { // e.g. the E-RM Multiclock plug-in: it sends the sync signal to the hardware
                oDc track = track((oDc) d);
                if (track != null) clockTracks.add(track);
                continue;
            }
            if (d instanceof IG1 || !inside((oDc) d, masters)) out.add(d);
        }
        List<xlG> timeShifts = new ArrayList<>();
        for (xlG d : shifts) if (clockTracks.contains(track((oDc) d))) timeShifts.add(d);
        if (masters.isEmpty()) MOD.log("master track not found: HW FX are left alone everywhere");
        List<xlG> offAfterJam = new ArrayList<>();
        for (xlG d : candidates) if (HW_INSTRUMENT.equals(id(d)) && offAfterJamTrack(track((oDc) d))) offAfterJam.add(d);
        return new Scan(masters.isEmpty() ? pluginsAndInstruments(out) : out, timeShifts, monitored, offAfterJam);
    }

    /** The track a device sits on (through any containers and chains), or null: the first parent with a
     *  "main_note_clip_lane", the field every track has (see duplicate-track-empty). */
    private static oDc track(oDc o) {
        int guard = 0;
        for (oDc p = o.J_(); p != null && guard++ < 256; p = p.J_()) {
            try { if (p.VpW("main_note_clip_lane") != null) return p; } catch (Throwable t) { /* no such field */ }
        }
        return null;
    }

    /** Without a known master: plug-ins and HW Instruments only, no HW FX (they might feed the speakers). */
    private static List<xlG> pluginsAndInstruments(List<xlG> devices) {
        List<xlG> out = new ArrayList<>();
        for (xlG d : devices) if (d instanceof IG1 || HW_INSTRUMENT.equals(id(d))) out.add(d);
        return out;
    }

    /** The drum machines synced by the multiclock, and the audio track of the S-760 played by the MPC3000
     *  ("S-760 (MPC)"): these tracks monitor only in jam mode, so a recording is never heard out of sync.
     *  Matched in the track name, lower case, letters and digits only ("TR-808" too). */
    private static final String[] MONITOR_ONLY_IN_JAM = {"mpc3000", "tr808", "sp1200", "s760mpc"};

    private static boolean monitoredName(com.bitwig.flt.document.core.master.TL track) {
        String n;
        try { n = track.ca_(); } catch (Throwable t) { return false; } // the track's name (ApiChannel.getTitle)
        if (n == null) return false;
        n = n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
        for (String k : MONITOR_ONLY_IN_JAM) if (n.contains(k)) return true;
        return false;
    }

    /** Only tracks inside the group "Drums" (through any parent group) switch their monitoring: a track with
     *  the same name elsewhere in the project is left alone. Compared like the track names: lower case, letters
     *  and digits only, the whole name. */
    private static final String MONITOR_GROUP = "drums";

    private static boolean inGroup(oDc track) {
        int guard = 0;
        for (oDc p = track.J_(); p != null && guard++ < 256; p = p.J_()) {
            if (!(p instanceof com.bitwig.flt.document.core.master.TL g)) continue;
            String n;
            try { n = g.ca_(); } catch (Throwable t) { continue; }
            if (n != null && n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "").equals(MONITOR_GROUP)) return true;
        }
        return false;
    }

    /** The track of the S-760 played from Bitwig ("S-760", an HW Instrument): leaving jam mode switches its HW
     *  Instrument off with the device's on/off switch (not deactivated), so its audio input is not heard while
     *  the S-760 is played by the MPC3000 on the audio track "S-760 (MPC)". The whole name, letters and digits
     *  only, must be "s760": "S-760 (MPC)" is not matched. */
    private static final String OFF_AFTER_JAM_TRACK = "s760";

    private static boolean offAfterJamTrack(oDc track) {
        if (!(track instanceof com.bitwig.flt.document.core.master.TL ch)) return false;
        String n;
        try { n = ch.ca_(); } catch (Throwable t) { return false; }
        if (n == null) return false;
        return n.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "").equals(OFF_AFTER_JAM_TRACK);
    }

    /** Turns the on/off switch of these devices off (xlG.sgy(): the "enabled" value, exported to DAWproject as
     *  Device.enabled; Qe.Grk() reads, Qe.MRY(boolean) sets, as ApiBooleanValueAtom does), one undo step. */
    private static int switchOffAfterJam(List<xlG> devices) {
        List<xlG> change = new ArrayList<>();
        for (xlG d : devices) { try { if (((Qe) (Object) d.sgy()).Grk()) change.add(d); } catch (Throwable e) { /* gone */ } }
        if (change.isEmpty()) return 0;
        try {
            com.bitwig.flt.document.core.master.eos.cfM(change, () -> { for (xlG d : change) ((Qe) (Object) d.sgy()).MRY(false); });
        } catch (Throwable e) {
            MOD.log("could not switch the HW Instrument off", e);
            return 0;
        }
        return change.size();
    }

    /** Sets the monitor mode of these tracks (as the speaker button next to the input does), one undo step. */
    private static int monitor(List<ynF> tracks, boolean on) {
        fN mode = fN.valueOf(on ? "ON" : "OFF");
        List<ynF> change = new ArrayList<>();
        for (ynF t : tracks) { try { if (t.PMs() != mode) change.add(t); } catch (Throwable e) { /* gone */ } }
        if (change.isEmpty()) return 0;
        try {
            com.bitwig.flt.document.core.master.eos.cfM(change, () -> { for (ynF t : change) t.cfM(mode); }); // a document modification
        } catch (Throwable e) {
            MOD.log("could not set the monitor mode", e);
            return 0;
        }
        return change.size();
    }

    private static String trackNames(List<ynF> tracks) {
        StringBuilder b = new StringBuilder();
        for (ynF t : tracks) { try { b.append(b.length() == 0 ? "" : ", ").append(((com.bitwig.flt.document.core.master.TL) t).ca_()); } catch (Throwable e) { /* gone */ } }
        return b.toString();
    }

    /** Never deactivated: devices whose name contains one of these (lower case). */
    private static final String[] KEEP = {"multiclock"};

    private static boolean kept(xlG d) {
        String n;
        try { n = d.vpw(); } catch (Throwable t) { return false; }
        if (n == null) return false;
        n = n.toLowerCase(java.util.Locale.ROOT);
        for (String k : KEEP) if (n.contains(k)) { MOD.log("kept active: " + d.vpw() + " (" + ((oDc) d).veO() + ")"); return true; }
        return false;
    }

    private static final UUID HW_INSTRUMENT = com.bitwig.flt.packaging.core.Wkj.Scv;
    private static final UUID HW_FX = com.bitwig.flt.packaging.core.Wkj.BDm;
    private static final UUID TIME_SHIFT = com.bitwig.flt.packaging.core.Wkj.LGf;

    /** A plug-in, a HW Instrument or a HW FX. */
    private static boolean wanted(oDc o) {
        if (o instanceof IG1) return true;
        UUID id = o instanceof xlG d ? id(d) : null;
        return id != null && (id.equals(HW_INSTRUMENT) || id.equals(HW_FX));
    }

    private static UUID id(xlG d) {
        if (!(d instanceof AxS a)) return null;
        try { return a.AVR().Hnt(); } catch (Throwable t) { return null; }
    }

    /** True when one of the object's parents is one of the given objects. */
    private static boolean inside(oDc o, Set<oDc> any) {
        int guard = 0;
        for (oDc p = o; p != null && guard++ < 256; p = p.J_()) if (any.contains(p)) return true;
        return false;
    }

    /** True when the object belongs to the project (its parents lead there), not only referenced from it. */
    private static boolean inside(oDc o, oDc project) {
        int guard = 0;
        for (oDc p = o; p != null && guard++ < 256; p = p.J_()) if (p == project) return true; // J_(): the parent (field IwV, as veO() uses it)
        return false;
    }

    private static String key(xlG d) {
        String name;
        try { name = d.vpw(); } catch (Throwable t) { name = "?"; }
        return ((oDc) d).veO() + SEP + name;
    }

    private static String names(List<xlG> devices) {
        Set<String> n = new LinkedHashSet<>();
        for (xlG d : devices) { try { n.add(d.vpw()); } catch (Throwable t) { n.add("?"); } }
        return String.join(", ", n);
    }

    private static Set<String> load(String name) {
        Set<String> out = new LinkedHashSet<>();
        String s = MOD.settings().get(name, "");
        for (String line : s.split("\n")) if (!line.isBlank()) out.add(line);
        return out;
    }

    private static void save(String name, Set<String> keys) {
        Settings s = MOD.settings();
        s.put(name, String.join("\n", keys));
        s.flush();
    }
}
