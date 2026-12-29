package com.daim.grr;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** The mod's checkboxes on the Settings > Mods page: the mod itself (on by default) and auto-arm (off by default). */
public final class GroupRecordSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the page every mod shares: this exact ID
        Section section = preferences.section(mods, "group-record", "Group Record");
        preferences.checkbox("enabled", "Enable Group Record (recording into the group Osmose)")
                   .in(section)
                   .value(GroupRecord::enabled, GroupRecord::setEnabled);
        preferences.checkbox("auto_arm_group", "Auto-arm the group Osmose when it is selected")
                   .in(section)
                   .value(GroupRecord::autoArm, GroupRecord::setAutoArm);
    }
}
