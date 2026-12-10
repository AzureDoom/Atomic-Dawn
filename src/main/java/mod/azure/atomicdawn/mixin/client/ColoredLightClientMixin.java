package mod.azure.atomicdawn.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mod.azure.atomicdawn.client.effect.LightingBackend;

@Pseudo
@Mixin(targets = "dev.coloredlight.client.ColoredLightClient", remap = false)
public abstract class ColoredLightClientMixin {

    @Inject(method = "active()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void atomicdawn$preferOwnLighting(CallbackInfoReturnable<Boolean> cir) {
        if (LightingBackend.suppressColoredLight()) {
            cir.setReturnValue(false);
        }
    }
}
