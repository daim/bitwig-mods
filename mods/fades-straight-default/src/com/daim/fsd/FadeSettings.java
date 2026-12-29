package com.daim.fsd;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** The mod's checkbox on the Settings > Mods page. Off by default: then Bitwig behaves as without the mod. */
public final class FadeSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the page every mod shares: this exact ID
        Section section = preferences.section(mods, "fades-straight-default", "Fades");
        preferences.checkbox("straight_fades", "Straight fades by default")
                   .in(section)
                   .value(StraightFades::enabled, StraightFades::setEnabled);
    }
}
