package io.github.odieusg.hoardersorder.mixin;

import io.github.odieusg.hoardersorder.stack.Dispensers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before a dispenser fires, stacked gear in it becomes normal single items, so shears and flint wear out. */
@Mixin(DispenserBlock.class)
abstract class DispenserBlockMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"))
    private void hoardersorder$unstackGear(ServerLevel level, BlockState state, BlockPos pos, CallbackInfo ci) {
        Dispensers.beforeDispense(level, state, pos);
    }
}
