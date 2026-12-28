package io.github.odieusg.hoardersorder.forge;

import com.mojang.logging.LogUtils;
import io.github.odieusg.hoardersorder.HoardersOrderCommands;
import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.HoardersOrder;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge entrypoint for Forge's older event bus (Minecraft 1.21.5 and earlier). */
@Mod(HoardersOrder.MOD_ID)
public final class ForgeEntrypoint {
    public ForgeEntrypoint() {
        ConfigManager config = ForgeCommon.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                HoardersOrderCommands.register(event.getDispatcher(), config, LogUtils.getLogger()::info));
    }
}
