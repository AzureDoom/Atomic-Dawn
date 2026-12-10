package mod.azure.atomicdawn.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mod.azure.atomicdawn.client.effect.DynamicLights;

@Pseudo
@Mixin(targets = "dev.coloredlight.client.DynamicLights", remap = false)
public abstract class ColoredLightMixin {

    @Inject(method = "present()Z", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void atomicdawn$reportEmitters(CallbackInfoReturnable<Boolean> cir) {
        if (DynamicLights.hasColoredEmitters()) {
            cir.setReturnValue(true);
        }
    }

    @ModifyVariable(method = "publish([I)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0, remap = false)
    private static int[] atomicdawn$appendEmitters(int[] original) {
        return DynamicLights.appendColored(original);
    }
}
