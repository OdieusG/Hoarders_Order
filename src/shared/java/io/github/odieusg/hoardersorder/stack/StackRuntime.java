package io.github.odieusg.hoardersorder.stack;

import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.StackSettings;

/** Holds the loaded config for the Minecraft-side code. Set once by the loader's entrypoint. */
public final class StackRuntime {
    private static StackSettings settings;

    private StackRuntime() {
    }

    public static void init(ConfigManager config) {
        settings = new StackSettings(config);
    }

    public static StackSettings settings() {
        return settings;
    }

    public static boolean ready() {
        return settings != null;
    }
}
