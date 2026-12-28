package io.github.odieusg.hoardersorder.core;

import java.util.List;

/** Typed, read-through view of the [stacking] settings. Values change live on set/reload. */
public class StackSettings {
    private static final String PREFIX = ConfigManager.SECTION + ".";
    private final ConfigManager config;

    public StackSettings(ConfigManager config) {
        this.config = config;
    }

    public boolean gearEnabled() { return bool("enable_pristine_gear_stacking"); }
    public int gearMaxStack() { return integer("pristine_gear_max_stack"); }
    public boolean allowEnchanted() { return bool("allow_matching_enchanted_stacking"); }
    public boolean shulkerEnabled() { return bool("enable_empty_shulker_stacking"); }
    public int shulkerMaxStack() { return integer("empty_shulker_max_stack"); }
    public boolean enabled(Category category) { return bool(category.enableKey()); }
    public int maxStack(Category category) { return integer(category.maxStackKey()); }
    public boolean minecartEnabled() { return bool("enable_empty_minecart_stacking"); }
    public int minecartMaxStack() { return integer("empty_minecart_max_stack"); }
    public int checkIntervalTicks() { return Math.max(1, integer("check_interval_ticks")); }

    @SuppressWarnings("unchecked")
    public List<String> blacklist() { return (List<String>) config.get(PREFIX + "blacklist_item_ids"); }

    @SuppressWarnings("unchecked")
    public List<String> extraItems() { return (List<String>) config.get(PREFIX + "extra_item_ids"); }

    private boolean bool(String key) {
        return (Boolean) config.get(PREFIX + key);
    }

    private int integer(String key) {
        long value = (Long) config.get(PREFIX + key);
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value));
    }
}
