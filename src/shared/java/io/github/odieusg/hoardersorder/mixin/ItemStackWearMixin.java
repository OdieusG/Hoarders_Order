package io.github.odieusg.hoardersorder.mixin;

import io.github.odieusg.hoardersorder.stack.Wear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** Splits one item off a stack of gear just before it takes wear (mining, fighting, shooting, shearing...). */
@Mixin(ItemStack.class)
abstract class ItemStackWearMixin {
    @Inject(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V",
            at = @At("HEAD"))
    private void hoardersorder$splitBeforeWear(int amount, LivingEntity entity, EquipmentSlot slot, CallbackInfo ci) {
        if (!entity.level().isClientSide()) {
            Wear.beforeDamage((ItemStack) (Object) this, entity);
        }
    }

    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"))
    private void hoardersorder$splitBeforeWear(int amount, ServerLevel level, ServerPlayer player,
                                               Consumer<Item> onBreak, CallbackInfo ci) {
        Wear.beforeDamage((ItemStack) (Object) this, player);
    }
}
