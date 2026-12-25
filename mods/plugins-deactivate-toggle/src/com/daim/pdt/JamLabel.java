package com.daim.pdt;

import bitwig.obf.aBW; // a project window's content panel
import bitwig.obf.dpN; // Bitwig's UI event loop
import bitwig.obf.dve; // the base of all widgets
import bitwig.obf.iok; // a colour
import com.bitwig.ramona.core.oDc;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The toolbar's "JAM" sign: drawn while jam mode is on in this window's project (plug-ins and HW devices
 * deactivated, Time Shift on the multiclock track active), empty otherwise. Painting as bo's Painted widget
 * does (bo-project-panel-plugins), with the macOS 6.1.4 names: iG_/mK_/ni_ the preferred, minimum and maximum
 * size (geom.SYo, layout units), cfM(graphics.SYo) paints, kH_().cfM(MrC(), this) the font, jbi() repaints,
 * ZTl() in a window.
 */
final class JamLabel extends dve {
    private static final String TEXT = "JAM";
    private static final long WIDTH = 56;  // layout units; eLY() turns them into the widget's units
    private static final long HEIGHT = 22;
    private static final iok FILL = iok.cfM(230, 160, 20);   // amber
    private static final iok INK = iok.cfM(20, 20, 20);

    /** The labels in the windows (weakly). */
    private static final Set<JamLabel> ALL = Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));
    /** Projects already looked up in the saved lists after a reload. */
    private static final Map<Object, Boolean> REBUILT = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile boolean ticking;

    private final aBW view;
    private boolean shownJam;

    JamLabel(aBW view) {
        this.view = view;
        ALL.add(this);
        startTicking();
    }

    /** Repaint every label (after a toggle). */
    static void repaintAll() {
        JamLabel[] labels;
        synchronized (ALL) { labels = ALL.toArray(new JamLabel[0]); }
        for (JamLabel l : labels) {
            try { l.jbi(); } catch (Throwable t) { /* gone */ }
        }
    }

    /** Once a second on the UI thread: repaint a label whose state changed (e.g. after Undo). */
    private static void startTicking() {
        if (ticking) return;
        ticking = true;
        try {
            dpN.TVZ().cfM(() -> dpN.TVZ().asyncExec(JamLabel::tick), 1000L, 1000L); // a timer, then the UI thread
        } catch (Throwable t) {
            ticking = false;
            PdtActions.MOD.log("no timer for the JAM sign", t);
        }
    }

    private static void tick() {
        JamLabel[] labels;
        synchronized (ALL) { labels = ALL.toArray(new JamLabel[0]); }
        for (JamLabel l : labels) {
            try {
                if (l.ZTl() && l.jam() != l.shownJam) l.jbi();
            } catch (Throwable t) { /* gone */ }
        }
    }

    /** Jam mode in this window's project. */
    private boolean jam() {
        Object project = view.mtS();
        if (!(project instanceof oDc po)) return false;
        PdtActions.Done done = PdtActions.SESSION.get(project);
        if (done == null && REBUILT.putIfAbsent(project, Boolean.TRUE) == null) {
            done = PdtActions.rebuild(po); // after a reload: from the saved lists, once per project
            if (!done.off().isEmpty() || !done.on().isEmpty()) PdtActions.SESSION.put(project, done);
        }
        return done != null && done.jam();
    }

    @Override
    public com.bitwig.base.geom.SYo iG_() { return new com.bitwig.base.geom.SYo(eLY(WIDTH), eLY(HEIGHT)); } // preferred size

    @Override
    public com.bitwig.base.geom.SYo mK_() { return new com.bitwig.base.geom.SYo(eLY(WIDTH), eLY(HEIGHT)); } // minimum size

    @Override
    public com.bitwig.base.geom.SYo ni_() { return new com.bitwig.base.geom.SYo(eLY(WIDTH), eLY(HEIGHT)); } // maximum size

    @Override
    public dve MJ() { return this; } // Bitwig's typed self

    /** The theme's bold alert font (as project-preview's name: "Alert Bold"), else its label font, at this
     *  widget's scale; null before the widget is in a window. jk_() is the theme (Windows jl_), Ai() its fonts. */
    private com.bitwig.graphics.Hpk font() {
        bitwig.obf.efu f = null;
        try { f = jk_().Ai().cfM("Alert Bold"); } catch (Throwable t) { /* no such font */ }
        if (f == null) try { f = jk_().Ai().tp2(); } catch (Throwable t) { /* none */ }
        bitwig.obf.dnf window = kH_();
        return f == null || window == null ? null : window.cfM(f, this);
    }

    private static boolean said;
    private static void once(String what) { if (!said) { said = true; PdtActions.MOD.log(what); } }

    @Override
    public void cfM(com.bitwig.graphics.SYo g) { // paint
        try {
            shownJam = jam();
            if (!shownJam) return;
            double w = Sxo(), h = yiX(); // the widget's width and height, in the drawing's units
            com.bitwig.graphics.Hpk font = font();
            g.qoU();                                      // save
            g.MRY(0, 0, w, h);                            // rectangle
            g.Hnt(FILL);
            g.wGc();                                      // fill
            if (font == null) { once("no font for the JAM sign"); g.ucQ(); return; }
            g.cfM(font);
            double tw = font.cfM(TEXT).IwV();             // text width
            double ascent = font.cfM().cfM();             // font ascent
            g.cfM(Math.round((w - tw) / 2), Math.round((h + ascent * 0.72) / 2), TEXT, INK); // capitals centred, as project-preview
            g.ucQ();                                      // restore
        } catch (Throwable t) {
            PdtActions.MOD.log("could not draw the JAM sign", t);
        }
    }
}
