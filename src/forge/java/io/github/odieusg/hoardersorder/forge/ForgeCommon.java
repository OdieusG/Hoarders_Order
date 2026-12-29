package io.github.odieusg.hoardersorder.forge;

import com.mojang.logging.LogUtils;
import io.github.odieusg.hoardersorder.BuildInfo;
import io.github.odieusg.hoardersorder.HoardersOrderCommon;
import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.HoardersOrder;
import io.github.odieusg.hoardersorder.stack.StackRuntime;
import net.minecraftforge.fml.loading.FMLPaths;

/** Start-up shared by every Forge version; the per-version entrypoint registers the command. */
final class ForgeCommon {
    private ForgeCommon() {
    }

    static ConfigManager init() {
        HoardersOrderCommon.logStartup(LogUtils.getLogger()::info, "Forge", BuildInfo.MINECRAFT_VERSION);
        ConfigManager config = new ConfigManager(FMLPaths.CONFIGDIR.get().resolve(HoardersOrder.MOD_ID + ".toml"));
        String configError = config.loadOrCreate();
        if (configError != null) {
            LogUtils.getLogger().error(HoardersOrder.MOD_NAME
                    + " config could not be loaded, using defaults until it is fixed and reloaded: {}", configError);
        }
        StackRuntime.init(config);
        return config;
    }
}
