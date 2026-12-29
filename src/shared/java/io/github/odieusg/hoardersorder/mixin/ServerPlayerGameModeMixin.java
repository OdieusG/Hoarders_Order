package io.github.odieusg.hoardersorder.mixin;

import io.github.odieusg.hoardersorder.stack.Uses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Splits one item off a stack before a use that would replace the whole hand. */
@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    @Inject(method = "useItem", at = @At("HEAD"))
    private void hoardersorder$beforeUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                         CallbackInfoReturnable<InteractionResult> cir) {
        Uses.beforeUse(player, hand);
    }

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void hoardersorder$beforeUseOn(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                           BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        Uses.beforeUse(player, hand);
    }
}
