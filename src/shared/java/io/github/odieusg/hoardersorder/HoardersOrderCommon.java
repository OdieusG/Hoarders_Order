package io.github.odieusg.hoardersorder;

import io.github.odieusg.hoardersorder.core.HoardersOrder;
import java.util.function.Consumer;

public final class HoardersOrderCommon {
    private HoardersOrderCommon() {
    }

    public static void logStartup(Consumer<String> logger, String loader, String minecraftVersion) {
        logger.accept(HoardersOrder.loadMessage(loader, minecraftVersion));
    }
}
