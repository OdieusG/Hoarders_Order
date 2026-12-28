package io.github.odieusg.hoardersorder.mixin;

import io.github.odieusg.hoardersorder.stack.Normalizer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** Checks player inventories and open containers once per server tick (or per check_interval_ticks). */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerTickMixin {
    @Inject(method = "tickServer", at = @At("TAIL"))
    private void hoardersorder$normalize(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Normalizer.tick((MinecraftServer) (Object) this);
    }
}
