package com.solr98.create_re_packager_fix;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.IntValue PACKAGE_SLOTS = BUILDER
        .comment("Number of item slots a recipe package may hold when produced by the Re-Packager.",
            "Keep this at 9 unless another mod expands Create package capacity, in which case set it to that mod's capacity.",
            "Each produced package is read back and verified before any ingredients are consumed; if the contents do not round-trip, the craft is skipped instead of voiding items.")
        .defineInRange("packageSlots", 9, 1, 256);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static int packageSlots() {
        try {
            return PACKAGE_SLOTS.get();
        } catch (RuntimeException e) {
            return 9;
        }
    }
}
