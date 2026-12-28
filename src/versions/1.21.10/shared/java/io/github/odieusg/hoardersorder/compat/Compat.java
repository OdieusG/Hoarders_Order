package io.github.odieusg.hoardersorder.compat;

import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.arguments.StringArgumentType;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;

/** Small API differences between Minecraft versions (Minecraft 1.21.10). */
public final class Compat {
    private Compat() {
    }

    public static boolean isOperator(ServerPlayer player) {
        return player.hasPermissions(2);
    }

    public static ArgumentType<Integer> intArg(int min) {
        return IntegerArgumentType.integer(min);
    }

    /** Who may use the operator-only /hoardersorder commands (permission level 2, like vanilla). */
    public static Predicate<CommandSourceStack> operatorRequirement() {
        return Compat::isOperator;
    }

    public static boolean isOperator(CommandSourceStack source) {
        return source.hasPermission(2);
    }

    public static ArgumentType<String> greedyString() {
        return StringArgumentType.greedyString();
    }

    /** The hotbar slot the player is holding. */
    public static int selectedSlot(Inventory inventory) {
        return inventory.getSelectedSlot();
    }
}
