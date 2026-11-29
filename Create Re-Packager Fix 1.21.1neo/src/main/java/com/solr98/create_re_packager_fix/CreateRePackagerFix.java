package com.solr98.create_re_packager_fix;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

@Mod(CreateRePackagerFix.MOD_ID)
public class CreateRePackagerFix {
    public static final String MOD_ID = "create_re_packager_fix";

    public CreateRePackagerFix(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
