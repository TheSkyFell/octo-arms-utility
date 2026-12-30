package com.mintmachine.octoutility;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config (serverconfig/octo_arms_utility-server.toml in each world; defaultconfigs/ for new worlds). */
public final class UtilityConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue REFILL;
    public static final ModConfigSpec.BooleanValue REFILL_FROM_BACKPACKS;
    public static final ModConfigSpec.BooleanValue REFILL_FROM_BACKTANKS;
    public static final ModConfigSpec.BooleanValue REFILL_FROM_PRESSURE_THREAD;
    public static final ModConfigSpec.IntValue REFILL_PER_SECOND;

    public static final ModConfigSpec.BooleanValue BUILDER;
    public static final ModConfigSpec.IntValue TICKS_PER_BLOCK;
    public static final ModConfigSpec.IntValue AIR_PER_BLOCK;
    public static final ModConfigSpec.BooleanValue FROM_BACKPACKS;
    public static final ModConfigSpec.BooleanValue FROM_CONTAINERS;
    public static final ModConfigSpec.IntValue CONTAINER_RANGE;
    public static final ModConfigSpec.IntValue MAX_BLOCKS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("A worn Tentacle Rig takes Air from the wearer's other Create air sources, about once a second")
                .push("refill");
        REFILL = b.comment("Refill the Rig at all").define("enabled", true);
        REFILL_FROM_BACKPACKS = b.comment(
                        "From the Pressurized Air upgrades of worn Sophisticated Backpacks (Sophisticated Air Tank)")
                .define("fromBackpacks", true);
        REFILL_FROM_BACKTANKS = b.comment(
                        "From backtanks and other Create air sources worn in armor or accessory slots (an Air Tank"
                                + " slot, for example)")
                .define("fromBacktanks", true);
        REFILL_FROM_PRESSURE_THREAD = b.comment(
                        "From armor with Ars Technica's Pressure thread, whose air never runs out")
                .define("fromPressureThread", true);
        REFILL_PER_SECOND = b.comment(
                        "Most Air moved into the Rig per second. A climbing Copper Rig uses 2 per second with the"
                                + " default Octo Arms config")
                .defineInRange("airPerSecond", 10, 1, 10000);
        b.pop();

        b.comment("The Schematic Arm module: a Rig with one builds the deployed Create schematic in the wearer's"
                        + " main hand")
                .push("builder");
        BUILDER = b.comment("Let Schematic Arms build at all").define("enabled", true);
        TICKS_PER_BLOCK =
                b.comment("Ticks between two blocks (20 ticks = 1 second)").defineInRange("ticksPerBlock", 4, 1, 200);
        AIR_PER_BLOCK = b.comment("Rig Air used per block placed (creative players use none)")
                .defineInRange("airPerBlock", 1, 0, 100);
        FROM_BACKPACKS = b.comment(
                        "Take blocks from the wearer's backpacks too (worn ones and ones in the inventory), after the"
                                + " inventory")
                .define("fromBackpacks", true);
        FROM_CONTAINERS = b.comment(
                        "Take blocks from containers near the wearer (chests, barrels, Create vaults...), after the"
                                + " backpacks.",
                        "Only containers the wearer may use: outside spawn protection, and with Open Parties and"
                                + " Claims, unclaimed or in the wearer's (or their party's) claims")
                .define("fromNearbyContainers", false);
        CONTAINER_RANGE = b.comment("How far from the wearer containers count, in blocks")
                .defineInRange("containerRange", 8, 1, 32);
        MAX_BLOCKS = b.comment("Largest schematic a Schematic Arm takes on, in blocks (bigger ones belong to a"
                        + " Schematicannon). 0 = no limit")
                .defineInRange("maxBlocks", 50000, 0, 10_000_000);
        b.pop();

        SPEC = b.build();
    }

    private UtilityConfig() {}

    /** The value, or the default before the server config is loaded (a client in the menu, unit tests). */
    public static boolean get(ModConfigSpec.BooleanValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static int get(ModConfigSpec.IntValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }
}
