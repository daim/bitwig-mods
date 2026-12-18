package com.daim.nsu;

import bitwig.obf.aAA; // the task that asks Bitwig's server for a newer version
import bitwig.obf.dlX; // the server's answer
import bitwig.obf.gJi; // a failed request
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import bitwig.obf.Wkj; // Bitwig's package and update service

/**
 * Skips the update check Bitwig makes at every start. The same task serves Help > Check for Updates; it is told which of
 * the two it is (hUR: true = asked for by the user), and that one still runs.
 */
public final class NoUpdateCheck {
    private static final Bml.Mod MOD = Bml.mod("no-startup-update-check");
    private static final ThreadLocal<Boolean> ASKED = ThreadLocal.withInitial(() -> true); // the task's hook and its request run on one thread

    private NoUpdateCheck() {}

    @Hook(target = aAA.class, method = "run", at = At.ENTRY, id = "note-who-asked")
    public static void noteWhoAsked(@This aAA task) {
        ASKED.set(task.hUR);
    }

    /** No answer and no error: for a check the user didn't ask for, the task then shows nothing. */
    @Hook(target = aAA.class, method = "run", at = At.REPLACE_CALL, callOwner = Wkj.class, call = "MRY", id = "skip-startup-request")
    public static dlX request(Wkj server, String version, String product, boolean preReleases) throws gJi {
        if (ASKED.get()) return server.MRY(version, product, preReleases);
        MOD.log("skipped the update check at start");
        return null;
    }
}
