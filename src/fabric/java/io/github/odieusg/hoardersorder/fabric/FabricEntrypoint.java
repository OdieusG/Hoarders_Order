package io.github.odieusg.hoardersorder.fabric;

import com.mojang.logging.LogUtils;
import io.github.odieusg.hoardersorder.BuildInfo;
import io.github.odieusg.hoardersorder.HoardersOrderCommands;
import io.github.odieusg.hoardersorder.HoardersOrderCommon;
import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.HoardersOrder;
import io.github.odieusg.hoardersorder.stack.StackRuntime;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        HoardersOrderCommon.logStartup(LogUtils.getLogger()::info, "Fabric", BuildInfo.MINECRAFT_VERSION);
        ConfigManager config = new ConfigManager(
                FabricLoader.getInstance().getConfigDir().resolve(HoardersOrder.MOD_ID + ".toml"));
        String configError = config.loadOrCreate();
        if (configError != null) {
            LogUtils.getLogger().error(HoardersOrder.MOD_NAME
                    + " config could not be loaded, using defaults until it is fixed and reloaded: {}", configError);
        }
        StackRuntime.init(config);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                HoardersOrderCommands.register(dispatcher, config, LogUtils.getLogger()::info));
    }
}
