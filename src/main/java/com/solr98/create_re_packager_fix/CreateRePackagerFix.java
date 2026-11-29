package com.solr98.create_re_packager_fix;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(CreateRePackagerFix.MOD_ID)
public class CreateRePackagerFix {
    public static final String MOD_ID = "create_re_packager_fix";

    public CreateRePackagerFix() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
