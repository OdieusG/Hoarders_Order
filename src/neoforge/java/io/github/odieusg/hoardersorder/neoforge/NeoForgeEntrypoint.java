package io.github.odieusg.hoardersorder.neoforge;

import com.mojang.logging.LogUtils;
import io.github.odieusg.hoardersorder.BuildInfo;
import io.github.odieusg.hoardersorder.HoardersOrderCommands;
import io.github.odieusg.hoardersorder.HoardersOrderCommon;
import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.HoardersOrder;
import io.github.odieusg.hoardersorder.stack.StackRuntime;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(HoardersOrder.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus) {
        HoardersOrderCommon.logStartup(LogUtils.getLogger()::info, "NeoForge", BuildInfo.MINECRAFT_VERSION);
        ConfigManager config = new ConfigManager(FMLPaths.CONFIGDIR.get().resolve(HoardersOrder.MOD_ID + ".toml"));
        String configError = config.loadOrCreate();
        if (configError != null) {
            LogUtils.getLogger().error(HoardersOrder.MOD_NAME
                    + " config could not be loaded, using defaults until it is fixed and reloaded: {}", configError);
        }
        StackRuntime.init(config);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                HoardersOrderCommands.register(event.getDispatcher(), config, LogUtils.getLogger()::info));
    }
}
