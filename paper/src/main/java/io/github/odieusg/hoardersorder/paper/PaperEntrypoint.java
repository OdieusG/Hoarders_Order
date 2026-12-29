package io.github.odieusg.hoardersorder.paper;

import io.github.odieusg.hoardersorder.core.ConfigException;
import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.HoardersOrder;
import io.github.odieusg.hoardersorder.core.StackSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class PaperEntrypoint extends JavaPlugin implements TabExecutor {
    private ConfigManager config;
    private PaperStacks stacks;

    @Override
    public void onEnable() {
        getLogger().info(HoardersOrder.loadMessage("Paper", getServer().getMinecraftVersion()));
        config = new ConfigManager(getDataFolder().toPath().resolve("config.toml"));
        String configError = config.loadOrCreate();
        if (configError != null) {
            getLogger().severe(HoardersOrder.MOD_NAME
                    + " config could not be loaded, using defaults until it is fixed and reloaded: " + configError);
        }

        PluginCommand command = getCommand(HoardersOrder.MOD_ID);
        if (command == null) {
            throw new IllegalStateException(HoardersOrder.MOD_ID + " command is missing from plugin.yml");
        }
        command.setExecutor(this);
        command.setTabCompleter(this);

        Nms nms;
        try {
            nms = Nms.load();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().severe(HoardersOrder.MOD_NAME + " can't reach item data on this server version, so stacking"
                    + " is off: " + exception);
            return;
        }
        stacks = new PaperStacks(nms, new StackSettings(config));
        getServer().getPluginManager().registerEvents(new PaperListener(stacks), this);
        getServer().getScheduler().runTaskTimer(this, new PaperNormalizer(stacks, getServer()), 1L, 1L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] arguments) {
        if (!sender.hasPermission(HoardersOrder.MOD_ID + ".admin")) {
            sender.sendMessage(Component.text("You do not have permission to use this command."));
            return true;
        }
        if (arguments.length == 1 && arguments[0].equalsIgnoreCase("reload")) {
            try {
                int changed = config.reload();
                sender.sendMessage(Component.text("Reloaded " + HoardersOrder.MOD_NAME + " config; "
                        + changed + " values changed."));
            } catch (ConfigException | IOException exception) {
                sender.sendMessage(Component.text(exception.getMessage()));
            }
            return true;
        }
        if (arguments.length == 1 && arguments[0].equalsIgnoreCase("check")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text("Run this as a player holding the item to check."));
            } else if (stacks == null) {
                sender.sendMessage(Component.text("Stacking is off: see the server log."));
            } else {
                sender.sendMessage(Component.text(stacks.describe(player.getInventory().getItemInMainHand())));
            }
            return true;
        }
        if (arguments.length >= 3 && arguments[0].equalsIgnoreCase("set")) {
            String key = arguments[1];
            String value = String.join(" ", Arrays.copyOfRange(arguments, 2, arguments.length));
            try {
                Object newValue = config.set(key, value);
                String shown = ConfigManager.displayValue(newValue);
                getLogger().info(HoardersOrder.MOD_NAME + " config: " + key + " = " + shown);
                sender.sendMessage(Component.text(key + " = " + shown));
            } catch (ConfigException | IOException exception) {
                sender.sendMessage(Component.text(exception.getMessage()));
            }
            return true;
        }
        sender.sendMessage(Component.text("Usage: /" + HoardersOrder.MOD_ID + " set <key> <value> | reload | check"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] arguments) {
        if (!sender.hasPermission(HoardersOrder.MOD_ID + ".admin")) {
            return List.of();
        }
        List<String> options = arguments.length == 1 ? List.of("set", "reload", "check")
                : arguments.length == 2 && arguments[0].equalsIgnoreCase("set") ? ConfigManager.keys() : List.of();
        String prefix = arguments.length == 0 ? "" : arguments[arguments.length - 1].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
