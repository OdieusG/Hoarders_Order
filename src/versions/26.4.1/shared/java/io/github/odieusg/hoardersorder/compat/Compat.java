package io.github.odieusg.hoardersorder.compat;

import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;

import net.minecraft.commands.arguments.IntegerArgument;
import com.mojang.brigadier.arguments.ArgumentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.server.permissions.Permissions;

/** Small API differences between Minecraft versions (26.x side). */
public final class Compat {
    private Compat() {
    }

    public static boolean isOperator(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static ArgumentType<Integer> intArg(int min) {
        return IntegerArgument.integer(min);
    }

    /** Who may use the operator-only /hoardersorder commands (gamemaster, like vanilla). */
    public static Predicate<CommandSourceStack> operatorRequirement() {
        return Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));
    }

    public static boolean isOperator(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static ArgumentType<String> greedyString() {
        return StringArgument.greedyString();
    }

    /** The hotbar slot the player is holding. */
    public static int selectedSlot(Inventory inventory) {
        return inventory.getSelectedSlot();
    }
}
