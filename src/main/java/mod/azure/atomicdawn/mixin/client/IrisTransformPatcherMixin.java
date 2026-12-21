package mod.azure.atomicdawn.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import mod.azure.atomicdawn.client.effect.IrisRgbShader;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.transform.TransformPatcher", remap = false)
public abstract class IrisTransformPatcherMixin {

    @ModifyVariable(method = "transform", at = @At("HEAD"), argsOnly = true, index = 5, require = 0, remap = false)
    private static String atomicdawn$patchFragment(String fragment) {
        return IrisRgbShader.patchPack(fragment);
    }
}
