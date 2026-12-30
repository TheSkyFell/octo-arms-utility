package com.mintmachine.octoutility.build;

import java.util.Locale;

/** What a Schematic Arm is doing, as the wearer's HUD shows it. */
public enum BuildState {
    OFF,
    BUILDING,
    /** Blocks are left, none within the Rig's Reach. */
    OUT_OF_REACH,
    /** Blocks within Reach wait for items the wearer doesn't have. */
    MISSING,
    /** Blocks within Reach can't go in yet: nothing to hang on, something standing there, sand with air under it. */
    WAITING,
    NO_AIR,
    /** The wearer isn't holding the schematic being built. */
    HOLD_SCHEMATIC,
    /** The worn Rig has no Schematic Arm (or no Rig is worn). */
    NO_ARM,
    DONE;

    private static final BuildState[] ALL = values();

    public static BuildState of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : OFF;
    }

    public String key() {
        return "octo_arms_utility.status." + name().toLowerCase(Locale.ROOT);
    }
}
