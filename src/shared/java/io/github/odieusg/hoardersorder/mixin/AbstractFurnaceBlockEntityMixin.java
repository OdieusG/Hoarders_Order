package io.github.odieusg.hoardersorder.mixin;

import io.github.odieusg.hoardersorder.stack.Uses;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hoppers put filled buckets into a furnace's fuel slot one at a time, so every empty bucket comes back. */
@Mixin(AbstractFurnaceBlockEntity.class)
abstract class AbstractFurnaceBlockEntityMixin {
    @Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
    private void hoardersorder$oneBucketOfFuel(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Uses.blocksFuel((Container) (Object) this, slot, stack)) {
            cir.setReturnValue(false);
        }
    }
}
