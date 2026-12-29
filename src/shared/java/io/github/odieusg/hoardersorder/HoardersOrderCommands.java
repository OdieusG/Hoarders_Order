package io.github.odieusg.hoardersorder;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.odieusg.hoardersorder.compat.Compat;
import io.github.odieusg.hoardersorder.core.ConfigException;
import io.github.odieusg.hoardersorder.core.ConfigManager;
import io.github.odieusg.hoardersorder.core.HoardersOrder;
import io.github.odieusg.hoardersorder.stack.StackRuntime;
import io.github.odieusg.hoardersorder.stack.Stacks;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.function.Consumer;

/** /hoardersorder set &lt;key&gt; &lt;value&gt;, reload, and check (describes the held item). Operators only. */
public final class HoardersOrderCommands {
    private HoardersOrderCommands() {
    }

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher,
            ConfigManager config,
            Consumer<String> logger
    ) {
        LiteralArgumentBuilder<CommandSourceStack> setCommand = Commands.literal("set");
        for (String key : ConfigManager.keys()) {
            setCommand.then(Commands.literal(key)
                    .then(Commands.argument("value", Compat.greedyString())
                            .executes(context -> set(context.getSource(), config, logger, key,
                                    context.getArgument("value", String.class)))));
        }
        dispatcher.register(Commands.literal(HoardersOrder.MOD_ID)
                .requires(Compat.operatorRequirement())
                .then(setCommand)
                .then(Commands.literal("reload").executes(context -> reload(context.getSource(), config)))
                .then(Commands.literal("check").executes(context -> check(context.getSource()))));
    }

    private static int set(CommandSourceStack source, ConfigManager config, Consumer<String> logger,
                           String key, String value) {
        if (!Compat.isOperator(source)) {
            source.sendFailure(Component.literal("You do not have permission to use this command."));
            return 0;
        }
        try {
            Object newValue = config.set(key, value);
            String shown = ConfigManager.displayValue(newValue);
            logger.accept(HoardersOrder.MOD_NAME + " config: " + key + " = " + shown);
            source.sendSuccess(() -> Component.literal(key + " = " + shown), false);
            return 1;
        } catch (ConfigException | IOException exception) {
            source.sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static int reload(CommandSourceStack source, ConfigManager config) {
        if (!Compat.isOperator(source)) {
            source.sendFailure(Component.literal("You do not have permission to use this command."));
            return 0;
        }
        try {
            int changed = config.reload();
            source.sendSuccess(() -> Component.literal("Reloaded " + HoardersOrder.MOD_NAME + " config; "
                    + changed + " values changed."), false);
            return 1;
        } catch (ConfigException | IOException exception) {
            source.sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static int check(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Run this as a player holding the item to check."));
            return 0;
        }
        String text = Stacks.describe(player.getMainHandItem(), StackRuntime.settings());
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
