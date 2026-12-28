package io.github.odieusg.hoardersorder.mixin;

import io.github.odieusg.hoardersorder.core.Action;
import io.github.odieusg.hoardersorder.core.SlotKind;
import io.github.odieusg.hoardersorder.stack.Stacks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dropped items get the stackable form as they appear, so a mined empty shulker box or a broken minecart comes
 * back stackable and merges on the ground and on pickup.
 */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
    @Inject(method = "setItem", at = @At("HEAD"))
    private void hoardersorder$stackable(ItemStack stack, CallbackInfo ci) {
        if (!(((ItemEntity) (Object) this).level() instanceof ServerLevel)) {
            return;
        }
        Action action = Stacks.decide(stack, SlotKind.ITEM_ENTITY);
        // Only changes that keep the whole stack in this one entity.
        if (action.changes() && action.extras() == 0) {
            Stacks.apply(stack, action);
        }
    }
}
