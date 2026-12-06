package mod.azure.atomicdawn.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import mod.azure.atomicdawn.client.effect.DynamicLights;

@Pseudo
@Mixin(targets = "dev.coloredlight.client.DynamicLights", remap = false)
public abstract class ColoredLightMixin {

    @ModifyVariable(method = "publish", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private static int[] atomicdawn$appendEmitters(int[] original) {
        return DynamicLights.appendColored(original);
    }
}
