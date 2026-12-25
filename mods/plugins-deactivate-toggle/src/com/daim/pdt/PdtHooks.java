package com.daim.pdt;

import bitwig.obf.aBW; // a project window's content panel
import bitwig.obf.aCf; // the window toolbar
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dve; // the base of all widgets
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;

/**
 * Puts the JAM sign into the window toolbar. The toolbar is built in aCf.MRY(aBW, aCp, boolean) on the UI
 * thread (as slim-toolbar describes it); its 7th dWb.HL call adds the right row's spacer, after the Add and
 * Edit menus. The sign goes in just before that spacer. (Not together with slim-toolbar, which replaces the
 * same call.)
 */
public final class PdtHooks {
    private PdtHooks() {}

    private static volatile aBW building;

    @Hook(id = "note-window", target = aCf.class, method = "MRY(LaBW;LaCp;Z)V", at = At.ENTRY)
    public static void noteWindow(@Arg(0) aBW view) {
        building = view;
    }

    @Hook(id = "add-jam-sign", target = aCf.class, method = "MRY(LaBW;LaCp;Z)V", at = At.REPLACE_CALL,
            callOwner = dWb.class, call = "HL(Ldve;)V", occurrence = 7)
    public static void addJamSign(dWb row, dve spacer) {
        try {
            aBW view = building;
            if (view != null) row.HL(new JamLabel(view));
        } catch (Throwable t) {
            PdtActions.MOD.log("could not add the JAM sign", t);
        }
        row.HL(spacer);
    }
}
