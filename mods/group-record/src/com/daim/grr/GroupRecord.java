package com.daim.grr;

import bitwig.obf.BPP;  // a track's arm availability. IwV(): the boolean field "arm allowed" the arm button is enabled by
import bitwig.obf.Us;   // a launcher slot (document side). Z1C(): its track, UNj(): its clip, tp2(): record, MRY(ZZ): launch
import bitwig.obf.bEe;  // the track header's buttons. MRY(dve, iKU, xlf) builds the arm button (record_arm.svg)
import bitwig.obf.bed;  // a launcher slot's widget. JqA() decides its buttons, TMF(Us) is the record button's action
import bitwig.obf.iKU;  // a track as the track header sees it. LGf(): its boolean field "arm", Nnn(): its BPP
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.document.core.iface.WSA; // a track (document interface). VpW(): armed
import com.bitwig.flt.document.core.master.TL; // a track or group. ca_(): its name
import com.bitwig.ramona.core.bnq;             // an object field of a document object (MRY(): count, Hnt(i): item)
import com.bitwig.ramona.core.lBQ;             // a boolean document field (getBoolValue / setBoolValue)
import com.bitwig.ramona.core.oDc;             // a document object. J_(): parent, veO(): path, VpW(name): field

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Group "Osmose" records like a track: its own input as audio in its own launcher slot, and the tracks inside it
 * in the same row, started and ended together. Limited to the group track named "Osmose" (GROUP); every other
 * track and group is left as Bitwig has it. What it does for the user: README.md.
 *
 *   - Arm button of the group: enabled, switching it arms the tracks inside and the group's own arm (for its
 *     monitoring on Auto); optional auto-arm on selection (settings).
 *   - Launcher cells of the group: no scene header, ▶ or hatching; empty slots get a track's buttons (stop, or
 *     record while armed). Record: the group's slot and the armed tracks' empty slots of the row record; a click
 *     on the group's recording clip launches the recorded slots inside at once, so all end on the same beat.
 *   - Stop buttons of the group (slot and track) stop the tracks inside too.
 *
 * Found in Bitwig 6.1.4 (macOS) by reading its classes and by logging a test project (29.12.2026):
 *   A group track's header and its launcher slots belong to its master track: the document object in the
 *   group's field "master_track" (named "<group> Master"); the tracks inside are in "owned_main_tracks".
 *   Slots: path ".../<track>/<lane>/.../slots#<row>" (oDc.veO()), the same below every track.
 *   bed.JqA()  shows the record button in an empty slot when its track is armed (WSA.VpW(), the only call
 *              there) and the slot is not hidden (uoz.BDm() false); the button runs bed.TMF(Us) -> Us.tp2().
 *   bEe.MRY(dve, iKU, xlf)  binds the arm button's value to iKU.LGf() and its enabled state to iKU.Nnn().IwV().
 *   lBQ.setBoolValue(boolean)  every change of a boolean field ends there (cfM(Boolean), setValue call it).
 */
public final class GroupRecord {
    static final Bml.Mod MOD = Bml.mod("group-record");
    private static final String GROUP = "osmose";

    /** The track whose arm button bEe.MRY is building (set at its entry, read by the replaced call inside). */
    private static final ThreadLocal<iKU> BUILDING = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

    private GroupRecord() {}

    // ---- arm button -------------------------------------------------------------------------------------------

    @Hook(id = "arm-button-entry", target = bEe.class, method = "MRY(Ldve;LiKU;Lxlf;)LdAd;", at = At.ENTRY)
    public static void armButtonEntry(@Arg(1) iKU track) {
        BUILDING.set(track);
    }

    /** The arm button's enabled state: for the group's master track, the enabled state of a track inside it. */
    @Hook(id = "arm-button-allowed", target = bEe.class, method = "MRY(Ldve;LiKU;Lxlf;)LdAd;", at = At.REPLACE_CALL,
          callOwner = BPP.class, call = "IwV", occurrence = 1)
    public static lBQ armAllowed(BPP availability) {
        lBQ original = availability.IwV();
        try {
            iKU track = BUILDING.get();
            BUILDING.remove();
            oDc group = groupOfMaster(track);
            if (group == null) return original;
            if (track.LGf() != null) ARM = track.LGf().TMF();
            if (track.Nnn() != null && track.Nnn().IwV() != null) ALLOWED = track.Nnn().IwV().TMF();
            MASTER = new java.lang.ref.WeakReference<>((oDc) track);
            watchSelection();
            for (oDc child : children(group)) {
                if (child instanceof iKU c) {
                    lBQ allowed = c.Nnn().IwV();
                    if (allowed != null && allowed.getBoolValue()) {
                        MOD.log("arm button of group " + name(group) + " enabled");
                        return allowed;
                    }
                }
            }
            MOD.log("group " + name(group) + ": no track inside may be armed, its arm button stays greyed out");
        } catch (Throwable t) {
            MOD.log("arm-button-allowed failed", t);
        }
        return original;
    }

    /** The group's master track (found when its arm button is built), and the descriptor of the "arm" field. */
    private static volatile java.lang.ref.WeakReference<oDc> MASTER = new java.lang.ref.WeakReference<>(null);
    private static volatile bitwig.obf.dep ARM;


    private static boolean anyChildArmed(oDc group) {
        for (oDc child : children(group)) if (child instanceof iKU c && c.LGf() != null && c.LGf().getBoolValue()) return true;
        return false;
    }

    /** The arm button's value: for the group's master, the arm of the first track inside, seen through GroupArm.
     *  Bitwig keeps a master track's own arm at off, so bound to it the button would never light up. */
    @Hook(id = "arm-button-value", target = bEe.class, method = "MRY(Ldve;LiKU;Lxlf;)LdAd;", at = At.REPLACE_CALL,
          callOwner = iKU.class, call = "LGf", occurrence = 1)
    public static lBQ armValue(iKU track) {
        lBQ original = track.LGf();
        try {
            oDc group = groupOfMaster(track);
            if (group == null) return original;
            for (oDc child : children(group)) {
                if (child instanceof iKU c && c.LGf() != null) return new GroupArm(child, c.LGf().TMF(), group);
            }
        } catch (Throwable t) {
            MOD.log("arm-button-value failed", t);
        }
        return original;
    }

    /** The arm of the first track inside the group, as the group's button sees it: reads that track's arm, and a
     *  write (a click on the button) arms or disarms every track inside the group. */
    static final class GroupArm extends lBQ {
        private final oDc group;
        GroupArm(oDc track, bitwig.obf.dep arm, oDc group) { super(track, arm); this.group = group; }
        @Override public void setBoolValue(boolean value) { armGroup(group, value); }
        @Override public void cfM(Boolean value) { armGroup(group, value != null && value); }
        @Override public void setValue(Object value) { armGroup(group, Boolean.TRUE.equals(value)); }
    }

    private static void armGroup(oDc group, boolean value) {
        if (BUSY.get()) return;
        BUSY.set(true);
        try {
            int n = 0;
            for (oDc child : children(group)) {
                if (child instanceof iKU c && c.LGf() != null && c.LGf().getBoolValue() != value) { c.LGf().setBoolValue(value); n++; }
            }
            // the group's own arm as well: Bitwig keeps it off unless "arm allowed" reads true (group-arm-allowed-read);
            // with it on, the group's monitoring Auto works as on any armed track
            oDc master = master();
            if (master instanceof iKU m && m.LGf() != null) {
                m.LGf().setBoolValue(value);
                MOD.log("group's own arm written " + value + ", reads " + m.LGf().getBoolValue());
            }
            refreshGroupSlots();
            MOD.log("group button: " + name(group) + (value ? " armed" : " disarmed") + ", " + n + " tracks inside changed");
        } catch (Throwable t) {
            MOD.log("group button failed", t);
        } finally {
            BUSY.set(false);
        }
    }

    /** The descriptor of the field "arm allowed"; for the group's master track it reads true, so that Bitwig
     *  keeps the group's own arm when this mod sets it. */
    private static volatile bitwig.obf.dep ALLOWED;

    @Hook(id = "group-arm-allowed-read", target = bitwig.obf.dep.class, method = "lYc(Lcom/bitwig/ramona/core/oDc;)Z", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.deS.class, call = "eLY", occurrence = 1)
    public static boolean boolRead(bitwig.obf.deS store, com.bitwig.ramona.core.OLR owner, int id) {
        boolean original = store.eLY(owner, id);
        bitwig.obf.dep allowed = ALLOWED;
        if (original || allowed == null || id != allowed.E3() || owner == null || owner != master()) return original;
        return true;
    }

    /** A boolean field is written (dep.MRY(owner, value): every write ends there).
     *  - The group master's arm (a click on the group's arm button): switch the tracks inside. Since the button
     *    shows "a track inside is armed", a click means: some armed -> all off, none armed -> all on.
     *  (A click on the button itself goes through GroupArm below; this catches other ways, e.g. a shortcut.) */
    @Hook(id = "group-arm-changed", target = bitwig.obf.dep.class, method = "MRY(Lcom/bitwig/ramona/core/oDc;Z)V", at = At.ENTRY)
    public static void boolWritten(@This bitwig.obf.dep field, @Arg(0) oDc owner, @Arg(1) boolean value) {
        bitwig.obf.dep arm = ARM;
        if (BUSY.get() || arm == null || field != arm || !(owner instanceof iKU)) return;
        oDc master = master();
        if (master == null) return;
        BUSY.set(true);
        try {
            oDc group = master.J_();
            if (owner == master) {
                boolean target = !anyChildArmed(group);
                int n = 0;
                for (oDc child : children(group)) {
                    if (child instanceof iKU c && c.LGf() != null && c.LGf().getBoolValue() != target) { c.LGf().setBoolValue(target); n++; }
                }
                field.MRY(master, !value); // so that Bitwig's own write after this hook is a change, and the button redraws
                MOD.log("group " + name(group) + (target ? " armed" : " disarmed") + ": " + n + " tracks inside changed");
            }
        } catch (Throwable t) {
            MOD.log("group-arm-changed failed", t);
        } finally {
            BUSY.set(false);
        }
    }

    // ---- auto-arm --------------------------------------------------------------------------------------------

    /** The checkbox in Settings > Mods > Group Record, kept in the mod's settings. Off unless ticked. */
    private static final bml.api.Settings STORE = MOD.settings();
    public static boolean autoArm() { return STORE.getBoolean("auto_arm_group", false); }
    public static void setAutoArm(Boolean on) { STORE.putBoolean("auto_arm_group", Boolean.TRUE.equals(on)); }

    /** The mod's on/off switch (Settings > Mods > Group Record). Off: no track counts as the group, so every hook
     *  falls through to Bitwig's own behaviour. Widgets Bitwig has already built keep their state until rebuilt. */
    public static boolean enabled() { return STORE.getBoolean("enabled", true); }
    public static void setEnabled(Boolean on) { STORE.putBoolean("enabled", !Boolean.FALSE.equals(on)); }

    /** The group's master track seen last, or null while the mod is switched off. */
    private static oDc master() { return enabled() ? MASTER.get() : null; }

    private static volatile boolean WATCHING, WAS_SELECTED, AUTO_ARMED;

    /** Bitwig's "auto-arm" preference arms a selected instrument or audio track, never a group. With the
     *  checkbox ticked, this does the same for the group: a timer (then Bitwig's UI thread) looks every 100 ms
     *  whether the group is in the project's channel selection; selected -> armed, deselected -> disarmed again
     *  (only if it was armed this way, and not while a group recording runs). */
    private static void watchSelection() {
        if (WATCHING) return;
        WATCHING = true;
        java.util.TimerTask[] task = {null};
        task[0] = bitwig.obf.dpN.TVZ().cfM(() -> bitwig.obf.dpN.TVZ().asyncExec(() -> {
            try {
                oDc master = master();
                if (master == null || !autoArm()) { WAS_SELECTED = false; return; }
                oDc group = master.J_();
                List<oDc> now = selectedItems(group);
                // the group counts as selected when the group itself or a track inside it is selected, so that
                // clicking "Osmose Midi" keeps the group armed and its monitoring open (dev.46)
                boolean selected = inGroupSelection(now, group, master);
                List<oDc> before = LAST_SELECTED;
                LAST_SELECTED = now;
                if (selected == WAS_SELECTED) {
                    // selection moved inside the group (group <-> track inside): Bitwig's own auto-arm may have
                    // changed arms meanwhile, so make sure the group's own arm (monitoring) is still on
                    if (selected && AUTO_ARMED && !now.equals(before) && !(anyChildArmed(group) && masterArmed(master))) {
                        armGroup(group, true);
                        MOD.log("auto-arm: selection moved inside the group, armed again");
                    }
                    return;
                }
                WAS_SELECTED = selected;
                if (selected) disarmPreviouslySelected(before, group);
                // dev.46: not only when no track inside is armed: also when the group's own arm is off, which
                // happened when coming from "Osmose Midi" (it was still armed, so nothing was done, no monitoring)
                if (selected && !(anyChildArmed(group) && masterArmed(master))) {
                    armGroup(group, true); AUTO_ARMED = true;
                    MOD.log("auto-arm: group selected, armed");
                }
                else if (selected) { AUTO_ARMED = true; MOD.log("auto-arm: group selected, was armed already"); }
                else if (!selected && AUTO_ARMED && RECORDING_ROWS.isEmpty()) { armGroup(group, false); AUTO_ARMED = false; MOD.log("auto-arm: group deselected, disarmed"); }
                else if (!selected) AUTO_ARMED = false;
            } catch (Throwable t) {
                MOD.log("auto-arm failed", t);
            }
        }), 100, 100);
    }

    private static volatile List<oDc> LAST_SELECTED = List.of();

    /** The group, its master track or a track inside the group is in the selection. */
    private static boolean inGroupSelection(List<oDc> now, oDc group, oDc master) {
        List<oDc> inside = children(group);
        for (oDc o : now) if (o == group || o == master || o.J_() == group || inside.contains(o)) return true;
        return false;
    }

    /** The group's own arm (the master track's), which switches the group's monitoring Auto. */
    private static boolean masterArmed(oDc master) {
        return master instanceof iKU m && m.LGf() != null && m.LGf().getBoolValue();
    }

    /** The project's channel selection (display_settings/channel_selection/selected_items). */
    private static List<oDc> selectedItems(oDc group) {
        List<oDc> out = new ArrayList<>();
        oDc project = group;
        while (project != null && project.J_() != null) project = project.J_();
        oDc settings = first(project, "display_settings");
        oDc selection = first(settings, "channel_selection");
        if (selection == null || !(selection.VpW("selected_items") instanceof bnq items)) return out;
        for (int i = 0; i < items.MRY(); i++) if (items.Hnt(i) instanceof oDc o) out.add(o);
        return out;
    }

    /** Bitwig's auto-arm moves the arm with the selection, but a group isn't one of its tracks, so selecting the
     *  group leaves the track selected before armed. Disarm it, as Bitwig would when selecting another track
     *  (selecting it again arms it again, by Bitwig's auto-arm). Tracks inside the group are left alone. */
    private static void disarmPreviouslySelected(List<oDc> before, oDc group) {
        if (!RECORDING_ROWS.isEmpty()) return;
        for (oDc t : before) {
            if (t == group || t.J_() == group || !(t instanceof iKU k) || k.LGf() == null || !k.LGf().getBoolValue()) continue;
            k.LGf().setBoolValue(false);
            MOD.log("auto-arm: disarmed the track selected before, " + name(t));
        }
    }

    private static oDc first(oDc o, String field) {
        try {
            return o != null && o.VpW(field) instanceof bnq f && f.MRY() > 0 && f.Hnt(0) instanceof oDc c ? c : null;
        } catch (RuntimeException e) {
            return null; // the project is being closed
        }
    }

    // ---- launcher slots ---------------------------------------------------------------------------------------

    /** The slot widgets of the group's master, so that they can pick their buttons again when the group's arm
     *  changes (Bitwig re-runs bed.JqA() when the slot's own track changes, and the master itself never does). */
    private static final java.util.Set<bed> GROUP_SLOTS =
            java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));
    private static final java.util.Map<bed, String> LAST = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static volatile java.lang.reflect.Method JQA;

    @Hook(id = "slot-buttons", target = bed.class, method = "JqA", at = At.ENTRY)
    public static void slotButtons(@This bed widget) {
        try {
            Us slot = widget.FFu();
            if (slot == null) return;
            oDc group = groupOfMaster(slot.Z1C());
            if (group == null) return;
            GROUP_SLOTS.add(widget);
            Object iw = slot.IwV(), un = slot.UNj();
            String state = "hasView=" + (slot.OzW() != null)
                    + " IwV=" + (iw == null ? "-" : iw.getClass().getSimpleName() + (iw instanceof oDc o1 ? "@" + o1.veO() : ""))
                    + " UNj=" + (un == null ? "-" : un.getClass().getSimpleName() + (un instanceof oDc o2 ? "@" + o2.veO() : ""))
                    + " LaE=" + slot.LaE() + " pYg=" + widget.pYg()
                    + " hidden=" + (slot.OzW() != null && slot.OzW().BDm()) + " groupArmed=" + anyChildArmed(group)
                    + " slot=" + slot.getClass().getSimpleName();
            if (!state.equals(LAST.put(widget, state))) MOD.log("group slot " + ((oDc) slot).veO() + ": " + state);
        } catch (Throwable t) {
            MOD.log("slot-buttons failed", t);
        }
    }

    /** Whether a track inside the group has a clip (or a recording) in the row of this slot of the group's master. */
    /** The rows (slot paths below the master, e.g. "main_note_clip_lane/launcher_slots/slots#2") in which a group
     *  recording started from the group's slot is running: there the group's slot keeps its button, to end it. */
    private static final Set<String> RECORDING_ROWS = Collections.synchronizedSet(new java.util.HashSet<>());

    private static String rowOf(oDc master, oDc groupSlot) {
        String masterPath = master.veO(), slotPath = groupSlot.veO();
        return masterPath != null && slotPath != null && slotPath.startsWith(masterPath + "/") ? slotPath.substring(masterPath.length() + 1) : null;
    }

    private static boolean rowHasClip(oDc group, oDc master, oDc groupSlot) {
        String masterPath = master.veO(), slotPath = groupSlot.veO();
        if (!slotPath.startsWith(masterPath + "/")) return false;
        String rel = slotPath.substring(masterPath.length() + 1);
        for (oDc child : children(group)) {
            if (resolve(child, rel) instanceof Us s && (s.UNj() != null || s.IwV() != null)) return true;
        }
        return false;
    }

    /** A slot of a track inside the group picks its buttons (its clip came or went): the group's slots follow. */
    @Hook(id = "child-slot-buttons", target = bed.class, method = "JqA", at = At.BEFORE_RETURN, allReturns = true)
    public static void childSlotButtons(@This bed widget) {
        if (BUSY.get()) return;
        try {
            Us slot = widget.FFu();
            oDc track = slot == null || !(slot.Z1C() instanceof oDc t) ? null : t;
            oDc master = master();
            if (track == null || master == null || track.J_() != master.J_() || track == master) return;
            BUSY.set(true);
            refreshGroupSlots();
        } catch (Throwable t) {
            MOD.log("child-slot-buttons failed", t);
        } finally {
            BUSY.set(false);
        }
    }

    private static void refreshGroupSlots() {
        try {
            java.lang.reflect.Method m = JQA;
            if (m == null) { m = bed.class.getDeclaredMethod("JqA"); m.setAccessible(true); JQA = m; }
            bed[] widgets;
            synchronized (GROUP_SLOTS) { widgets = GROUP_SLOTS.toArray(new bed[0]); }
            for (bed w : widgets) m.invoke(w);
        } catch (Throwable t) {
            MOD.log("refreshing the group's slots failed", t);
        }
    }

    /** "Is this a group slot" when the slot widget picks its buttons (bef.pYg(): a group's slots stand for the
     *  tracks inside and get no record button): for the group's master, while the group is armed, no. */
    @Hook(id = "slot-group-flag", target = bed.class, method = "JqA", at = At.REPLACE_CALL,
          callOwner = bed.class, call = "pYg", occurrence = 1)
    public static boolean slotIsGroupSlot(bed widget) {
        boolean original = widget.pYg();
        try {
            Us slot = widget.FFu();
            oDc group = slot == null ? null : groupOfMaster(slot.Z1C());
            if (original && group != null) {
                oDc master = (oDc) slot.Z1C();
                if (RECORDING_ROWS.contains(rowOf(master, (oDc) slot))) return false;
                if (slot.UNj() != null || slot.IwV() != null) return original; // the group's own clip: shown as such
                return false; // empty: buttons as on a track (record button when armed, stop button when not)
            }
        } catch (Throwable t) {
            MOD.log("slot-group-flag failed", t);
        }
        return original;
    }

    /** A group's launcher cell (bdH.IwV(Tp1), Tp1 = the group's clip in one scene) is a stack of three: the
     *  scene's launch button (bds), its name (dth, "▶ Scene 1" together) and, 23 px below, the group's slot.
     *  For this group the cell is the slot alone, at full height: its slot records and plays its own clips. */
    private static final ThreadLocal<Boolean> CELL = new ThreadLocal<>();

    @Hook(id = "group-cell-entry", target = bitwig.obf.bdH.class, method = "IwV(LTp1;)V", at = At.ENTRY)
    public static void groupCell(@Arg(0) bitwig.obf.Tp1 cell) {
        boolean ours = false;
        try {
            ours = cell != null && cell.ODA() != null && groupOfMaster(cell.ODA().TD2()) != null;
        } catch (Throwable t) {
            MOD.log("group-cell-entry failed", t);
        }
        CELL.set(ours);
    }

    @Hook(id = "group-cell-slot-inset", target = bitwig.obf.bdH.class, method = "IwV(LTp1;)V", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.dnF.class, call = "cfM(Ldve;IIII)LdnF;", occurrence = 2)
    public static bitwig.obf.dnF groupCellSlotInset(bitwig.obf.dve slot, int a, int b, int c, int d) {
        if (Boolean.TRUE.equals(CELL.get())) return bitwig.obf.dnF.cfM(slot, 0, 0, 0, 0);
        return bitwig.obf.dnF.cfM(slot, a, b, c, d);
    }

    @Hook(id = "group-cell-stack", target = bitwig.obf.bdH.class, method = "IwV(LTp1;)V", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.dXD.class, call = "cfM([Ldve;)LdXD;", occurrence = 1)
    public static bitwig.obf.dXD groupCellStack(bitwig.obf.dve[] parts) {
        boolean ours = Boolean.TRUE.equals(CELL.get());
        CELL.remove();
        if (ours && parts != null && parts.length == 3) {
            MOD.log("group cell without scene header");
            return bitwig.obf.dXD.cfM(new bitwig.obf.dve[] { parts[2] });
        }
        return bitwig.obf.dXD.cfM(parts);
    }

    /** Crash guard. A controller's launcher clip cursor builds a note editor for its clip (bos.MRY(kPd)) and
     *  hands it the clip's track side, kPd.Cuu(), into bnZ.Hnt(jFk), which fails on null. After undoing a
     *  recording in the group (Cmd+Z) that was null and crashed Bitwig, 29.12.2026 (NullPointerException
     *  "jFk.iCS()" in bnZ.Hnt, GUI Event Thread). Without a track side there is nothing to edit: skip it. */
    @Hook(id = "note-editor-no-track", target = bitwig.obf.bos.class, method = "MRY(LkPd;)V", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.bos.class, call = "Hnt(LjFk;)V", occurrence = 1)
    public static void noteEditorTrack(bitwig.obf.bos editor, bitwig.obf.jFk track) {
        if (track == null) { MOD.log("note editor: clip without track side, skipped (crash guard)"); return; }
        editor.Hnt(track);
    }

    /** A slot's stop button (bed.FzB(Us)) stops the slot's track: bed.UNj(Us) calls Us.Hnt(immediately), and
     *  bed.hUR(Us) launches the empty slot, Us.MRY(ZZ), which stops it too. On this group's slots the tracks
     *  inside are stopped along with it, at the same moment (the click), so both stop on the same beat, through their slots in the same row, as on a group's own stop button. */
    @Hook(id = "group-slot-stop", target = bed.class, method = "UNj(LUs;)V", at = At.REPLACE_CALL,
          callOwner = Us.class, call = "Hnt(Z)V", occurrence = 1)
    public static void groupSlotStop(Us slot, boolean now) {
        slot.Hnt(now);
        stopInside(slot);
    }

    @Hook(id = "group-slot-stop-launch", target = bed.class, method = "hUR(LUs;)V", at = At.REPLACE_CALL,
          callOwner = Us.class, call = "MRY(ZZ)V", occurrence = 1)
    public static void groupSlotStopLaunch(Us slot, boolean a, boolean b) {
        slot.MRY(a, b);
        if (slot.UNj() == null && slot.IwV() == null) stopInside(slot);
    }

    /** If slot is one of this group's: stops the tracks inside, each as its own stop button in the launcher
     *  does (bch.zpW(): jFk.RDJ(), jFk being the track's launcher side, iKU.xcy()). Stopping their slot of the
     *  same row (Us.Hnt) stops nothing when that slot isn't the one playing, tested 29.12.2026. */
    private static void stopInside(Us slot) {
        try {
            stopInside(slot == null ? null : groupOfMaster(slot.Z1C()));
        } catch (Throwable t) {
            MOD.log("stopInside failed", t);
        }
    }

    private static void stopInside(oDc group) { stopInside(group, false); }

    /** asClick: stop each as a click on its stop button does (jFk.LEd()), else as bch.zpW() (jFk.RDJ()). */
    private static void stopInside(oDc group, boolean asClick) {
        try {
            if (group == null) return;
            int n = 0;
            for (oDc child : children(group)) {
                if (child instanceof iKU k && k.xcy() instanceof bitwig.obf.jFk lane) { if (asClick) lane.LEd(); else lane.RDJ(); n++; }
            }
            MOD.log("group slot stop: stopped " + n + " track(s) inside");
        } catch (Throwable t) {
            MOD.log("stopInside failed", t);
        }
    }

    /** The group's stop column (btB.cfM(kWY)): the stop button of the scene header row (bcl, 23 px) above the
     *  track's stop button (bch). This group's cells have no scene header, so its stop column has none either. */
    private static final ThreadLocal<com.bitwig.flt.document.core.iface.kWY> STOP_COLUMN = new ThreadLocal<>();

    @Hook(id = "group-stop-column", target = bitwig.obf.btB.class, method = "cfM(Lcom/bitwig/flt/document/core/iface/kWY;)Ldve;", at = At.ENTRY)
    public static void groupStopColumn(@Arg(0) com.bitwig.flt.document.core.iface.kWY group) { STOP_COLUMN.set(group); }

    @Hook(id = "group-stop-header", target = bitwig.obf.btB.class, method = "cfM(Lcom/bitwig/flt/document/core/iface/kWY;)Ldve;", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.dVN.class, call = "HL", occurrence = 1)
    public static void groupStopHeader(bitwig.obf.dVN column, bitwig.obf.dve header) {
        try {
            com.bitwig.flt.document.core.iface.kWY group = STOP_COLUMN.get();
            STOP_COLUMN.remove();
            if (group != null && groupOfMaster(group.TD2()) != null) return;
        } catch (Throwable t) {
            MOD.log("group-stop-header failed", t);
        }
        column.HL(header);
    }

    /** The cell lays out (bdH.cfM(JJJJ)) and hides the slot when the cell is 25 px high or less, as the scene
     *  header takes 23 of them (a collapsed track). This group's cells have no header: keep the slot. */
    @Hook(id = "group-cell-low", target = bitwig.obf.bdH.class, method = "cfM(JJJJ)V", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.bdH.class, call = "eLY(J)J", occurrence = 1)
    public static long groupCellLow(bitwig.obf.bdH cell, long px) {
        try {
            bitwig.obf.Tp1 c = cell.Dah();
            if (c != null && c.ODA() != null && groupOfMaster(c.ODA().TD2()) != null) return 0;
        } catch (Throwable t) {
            MOD.log("group-cell-low failed", t);
        }
        return cell.eLY(px);
    }

    /** The cell's foreground (bdO.MRY(SYo)) also paints a ▶ in its top left corner (bdO.hUR, "launch the
     *  scene's clips in this group"): not on this group's cells. */
    @Hook(id = "group-cell-play", target = bitwig.obf.bdO.class, method = "MRY(Lcom/bitwig/graphics/SYo;)V", at = At.REPLACE_CALL,
          callOwner = bitwig.obf.bdO.class, call = "hUR(Lcom/bitwig/graphics/SYo;)V", occurrence = 1)
    public static void groupCellPlay(bitwig.obf.bdO cell, com.bitwig.graphics.SYo g) {
        boolean ours = false;
        try {
            bitwig.obf.Tp1 c = cell.Dah();
            ours = c != null && c.ODA() != null && groupOfMaster(c.ODA().TD2()) != null;
        } catch (Throwable t) {
            MOD.log("group-cell-play failed", t);
        }
        if (!ours) cell.hUR(g);
    }

    /** "Is this a group slot" when the slot widget picks its background (bed.wYK(): a group's empty slot is
     *  hatched, as nothing can be recorded there): for the group's master, no, since this group records. */
    @Hook(id = "slot-background", target = bed.class, method = "wYK", at = At.REPLACE_CALL,
          callOwner = bed.class, call = "pYg", occurrence = 1)
    public static boolean slotBackground(bed widget) {
        boolean original = widget.pYg();
        try {
            Us slot = original ? widget.FFu() : null;
            if (slot != null && groupOfMaster(slot.Z1C()) != null) return false;
        } catch (Throwable t) {
            MOD.log("slot-background failed", t);
        }
        return original;
    }

    /** "Is the slot's track armed" when the slot widget picks its buttons: for the group's master, the group's arm. */
    @Hook(id = "slot-armed", target = bed.class, method = "JqA", at = At.REPLACE_CALL,
          callOwner = WSA.class, call = "VpW", occurrence = 1)
    public static boolean slotTrackArmed(WSA track) {
        boolean original = track.VpW();
        try {
            oDc group = groupOfMaster(track);
            if (group != null) return anyChildArmed(group);
        } catch (Throwable e) {
            MOD.log("slot-armed failed", e);
        }
        return original;
    }

    /** The record button's highlight (bed.Hnt(Us) binds it to Us.qoU(), red while the slot records): in a slot of
     *  the group's master, the same field of the first track's slot in that row, so it turns red with theirs. */
    @Hook(id = "slot-record-highlight", target = bed.class, method = "Hnt(LUs;)Lbdg;", at = At.REPLACE_CALL,
          callOwner = Us.class, call = "qoU", occurrence = 1)
    public static lBQ recordHighlight(Us slot) {
        try {
            oDc master = slot.Z1C() instanceof oDc t ? t : null;
            oDc group = groupOfMaster(master);
            String row = group == null || !(slot instanceof oDc so) ? null : rowOf(master, so);
            if (row != null) {
                for (oDc child : children(group)) if (resolve(child, row) instanceof Us cs) return cs.qoU();
            }
        } catch (Throwable t) {
            MOD.log("slot-record-highlight failed", t);
        }
        return slot.qoU();
    }

    /** The record button: in a slot of the group's master, record (or launch, the second time) inside the group. */
    @Hook(id = "slot-record", target = bed.class, method = "TMF(LUs;)V", at = At.REPLACE_CALL,
          callOwner = Us.class, call = "tp2", occurrence = 1)
    public static void record(Us slot) {
        try {
            oDc track = slot.Z1C() instanceof oDc t ? t : null;
            oDc group = groupOfMaster(track);
            if (group != null && slot instanceof oDc s) {
                recordInGroup(group, track, s);
                return;
            }
        } catch (Throwable t) {
            MOD.log("slot-record failed, recording the slot as Bitwig does", t);
        }
        slot.tp2(); // the original call
    }

    /** The engine reports on document actions (deV.cfM(target, args)). "stop_recording_audio_slot" on the
     *  recorder of the group master's lane: the group's own audio recording ended, however it was ended (a click
     *  on its clip goes straight to the engine, no slot method runs). Then the tracks inside end theirs in the
     *  rows where a group recording runs, on Bitwig's UI thread. */
    @Hook(id = "group-recording-stopped", target = bitwig.obf.deV.class, method = "cfM(Lcom/bitwig/ramona/core/oDc;Ljava/util/List;)Ljava/lang/Object;", at = At.ENTRY)
    public static void engineAction(@This bitwig.obf.deV action, @Arg(0) oDc target) {
        if (target == null || RECORDING_ROWS.isEmpty()) return;
        try {
            // "queued_on_engine" on the lane: the click on the group's clip was taken (the stop waits for the launch
            // quantization); "stop_recording_audio_slot" on its recorder: the recording has ended (fallback).
            String name = action.WVl();
            String path = target.veO();
            if (path == null) return;
            oDc master;
            if ("queued_on_engine".equals(name) && path.endsWith("/master_track/main_note_clip_lane")) master = target.J_();
            else if ("stop_recording_audio_slot".equals(name) && path.endsWith("/master_track/main_note_clip_lane/recorder")) master = target.J_() == null ? null : target.J_().J_();
            else return;
            oDc group = groupOfMaster(master);
            if (group == null) return;
            String[] rows;
            synchronized (RECORDING_ROWS) { rows = RECORDING_ROWS.toArray(new String[0]); RECORDING_ROWS.clear(); }
            bitwig.obf.dpN.TVZ().asyncExec(() -> {
                try {
                    int n = 0;
                    for (String row : rows) n += endInside(group, row);
                    MOD.log("group " + name(group) + " (" + name + "): ended the recording on " + n + " slots inside");
                    refreshGroupSlots();
                } catch (Throwable t) {
                    MOD.log("ending the recordings inside failed", t);
                }
            });
        } catch (Throwable t) {
            MOD.log("group-recording-stopped failed", t);
        }
    }

    /** A clip in the launcher is launched (zZi is the launcher clip; these are its launch implementations; a
     *  click on a clip ends up here before the engine is asked). The group's own clip, in a row where a group
     *  recording runs: launch the slots of the tracks inside in the same moment, so that all of them end their
     *  recording at the same launch quantization. */
    @Hook(id = "clip-launch-a", target = bitwig.obf.zZi.class, method = "MRY(ZZ)V", at = At.ENTRY)
    public static void clipLaunchA(@This bitwig.obf.zZi clip) { groupClipLaunched(clip, "MRY(ZZ)"); }
    @Hook(id = "clip-launch-b", target = bitwig.obf.zZi.class, method = "cfM(ZLJOc;)V", at = At.ENTRY)
    public static void clipLaunchB(@This bitwig.obf.zZi clip) { groupClipLaunched(clip, "cfM(Z,JOc)"); }
    @Hook(id = "clip-launch-c", target = bitwig.obf.zZi.class, method = "cfM(LJOc;)V", at = At.ENTRY)
    public static void clipLaunchC(@This bitwig.obf.zZi clip) { groupClipLaunched(clip, "cfM(JOc)"); }

    private static void groupClipLaunched(bitwig.obf.zZi clip, String via) {
        if (BUSY.get() || RECORDING_ROWS.isEmpty() || !(clip instanceof oDc c)) return;
        try {
            String path = c.veO();
            int i = path == null ? -1 : path.indexOf("/master_track/");
            if (i < 0) return;
            oDc slot = c.J_();
            oDc master = slot;
            while (master != null && !(master.veO() != null && master.veO().endsWith("/master_track"))) master = master.J_();
            oDc group = groupOfMaster(master);
            if (group == null || slot == null) return;
            String row = rowOf(master, slot);
            MOD.log("group clip " + row + " launched via " + via);
            if (row == null || !RECORDING_ROWS.remove(row)) return;
            int n = endInside(group, row);
            MOD.log("group " + name(group) + " " + row + ": clip launched, ended the recording on " + n + " slots inside");
        } catch (Throwable t) {
            MOD.log("group clip launch failed", t);
        }
    }

    private static void recordInGroup(oDc group, oDc master, oDc groupSlot) {
        String masterPath = master.veO(), slotPath = groupSlot.veO();
        if (!slotPath.startsWith(masterPath + "/")) { MOD.log("slot path not below its track: " + slotPath); return; }
        String rel = slotPath.substring(masterPath.length() + 1);
        if (RECORDING_ROWS.remove(rel)) {
            // the second click: end the recordings, as on a track (their slots now hold clips, launching plays them)
            int n = endInside(group, rel);
            if (groupSlot instanceof Us gs && (gs.UNj() != null || gs.IwV() != null)) gs.MRY(false, false);
            MOD.log("group " + name(group) + " " + rel + ": recording ended, stopped " + n + " tracks inside");
        } else {
            // as on a track: the armed tracks inside record into their empty slot of this row; a slot that holds a
            // clip is left alone (not overwritten, not launched)
            List<Us> record = new ArrayList<>();
            for (oDc child : children(group)) {
                if (!(child instanceof WSA w) || !w.VpW()) continue; // only armed tracks
                if (!(resolve(child, rel) instanceof Us s)) { MOD.log("no slot " + rel + " on " + name(child)); continue; }
                if (s.UNj() == null && s.IwV() == null) record.add(s);
            }
            for (Us s : record) s.tp2();
            // the group records its own input (audio) in its own slot; Bitwig records it although it keeps a
            // group's arm off, found 29.12.2026
            if (groupSlot instanceof Us gs) gs.tp2();
            RECORDED.put(rel, record);
            RECORDING_ROWS.add(rel);
            MOD.log("group " + name(group) + " " + rel + ": recording on the group and " + record.size() + " tracks inside");
        }
        refreshGroupSlots();
    }

    /** The slots inside the group a group recording in this row started, by row. */
    private static final java.util.Map<String, List<Us>> RECORDED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Ends the recordings inside the group the group recording in row started. The group's own audio clip goes
     *  on playing (looping) as Bitwig does it; the clips recorded inside (MIDI) do not: their track is stopped as
     *  its stop button does (jFk.LEd()), which ends the recording at the same launch quantization and keeps the
     *  clip, asked for 29.12.2026. A slot whose track isn't found is launched as before. Returns how many. */
    private static int endInside(oDc group, String row) {
        List<Us> slots = RECORDED.remove(row);
        if (slots == null) return 0;
        int n = 0;
        BUSY.set(true);
        try {
            for (Us cs : slots) {
                if (cs.UNj() == null && cs.IwV() == null) continue;
                bitwig.obf.jFk lane = laneOf(group, (oDc) cs);
                if (lane != null) lane.LEd(); else cs.MRY(false, false);
                n++;
            }
        } finally {
            BUSY.set(false);
        }
        return n;
    }

    /** The launcher side (jFk, iKU.xcy()) of the track inside group that holds slot, or null. */
    private static bitwig.obf.jFk laneOf(oDc group, oDc slot) {
        String sp = slot.veO();
        if (sp == null) return null;
        for (oDc child : children(group)) {
            String cp = child.veO();
            if (cp != null && sp.startsWith(cp + "/") && child instanceof iKU k && k.xcy() instanceof bitwig.obf.jFk lane) return lane;
        }
        return null;
    }

    // ---- document helpers -------------------------------------------------------------------------------------

    /** The group (named GROUP) whose master track this is, or null. */
    private static oDc groupOfMaster(Object track) {
        if (!(track instanceof oDc t) || !enabled()) return null;
        String path = t.veO();
        if (path == null || !path.endsWith("/master_track")) return null;
        oDc group = t.J_();
        String n = name(group);
        return n != null && n.trim().equalsIgnoreCase(GROUP) ? group : null;
    }

    private static List<oDc> children(oDc group) {
        List<oDc> out = new ArrayList<>();
        if (group != null && group.VpW("owned_main_tracks") instanceof bnq f)
            for (int i = 0; i < f.MRY(); i++) if (f.Hnt(i) instanceof oDc c) out.add(c);
        return out;
    }

    /** Follows a relative path like "main_note_clip_lane/launcher_slots/slots#3" from a document object. */
    private static Object resolve(oDc from, String rel) {
        Object cur = from;
        for (String seg : rel.split("/")) {
            if (!(cur instanceof oDc o)) return null;
            int hash = seg.lastIndexOf('#');
            String field = hash < 0 ? seg : seg.substring(0, hash);
            int index = hash < 0 ? 0 : Integer.parseInt(seg.substring(hash + 1));
            if (!(o.VpW(field) instanceof bnq f) || index >= f.MRY()) return null;
            cur = f.Hnt(index);
        }
        return cur;
    }

    private static String name(Object o) {
        try { return o instanceof TL t ? t.ca_() : null; } catch (Throwable e) { return null; }
    }
}
