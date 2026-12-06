package mod.azure.atomicdawn.mixin.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mod.azure.atomicdawn.client.effect.DynamicLights;

@Mixin(LightEngine.class)
public abstract class DynamicBlockLightMixin {

    @Inject(method = "getLightValue", at = @At("RETURN"), cancellable = true)
    private void atomicdawn$dynamicLight(BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        int original = cir.getReturnValue();
        int combined = DynamicLights.sample(this, pos, original);
        if (combined != original) {
            cir.setReturnValue(combined);
        }
    }
}
