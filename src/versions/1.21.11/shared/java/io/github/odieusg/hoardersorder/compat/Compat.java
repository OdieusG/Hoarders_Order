package io.github.odieusg.hoardersorder.compat;

import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.server.permissions.Permissions;

/** Small API differences between Minecraft versions (Minecraft 1.21.11). */
public final class Compat {
    private Compat() {
    }

    public static boolean isOperator(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static ArgumentType<Integer> intArg(int min) {
        return IntegerArgumentType.integer(min);
    }

    /** Who may use the operator-only /hoardersorder commands (gamemaster, like vanilla). */
    public static Predicate<CommandSourceStack> operatorRequirement() {
        return Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));
    }

    public static boolean isOperator(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static ArgumentType<String> greedyString() {
        return StringArgumentType.greedyString();
    }

    /** The hotbar slot the player is holding. */
    public static int selectedSlot(Inventory inventory) {
        return inventory.getSelectedSlot();
    }
}
