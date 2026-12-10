package mod.azure.atomicdawn.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import mod.azure.atomicdawn.client.effect.IrisRgbShader;
import mod.azure.atomicdawn.client.effect.IrisRgbVolume;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.opengl.GlShaderBindings", remap = false)
public abstract class IrisRgbBindingsMixin {

    @Shadow
    @Final
    public int program;

    @ModifyArg(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/renderpearl/backend/opengl/GlStateManager;glShaderSource(ILjava/lang/String;)V"
        ),
        index = 1,
        remap = false
    )
    private String atomicdawn$patchSource(String source) {
        return IrisRgbShader.patch(source);
    }

    @Inject(method = "bind", at = @At("RETURN"), remap = false)
    private void atomicdawn$bindVolume(CallbackInfo ci) {
        IrisRgbVolume.onUse(program);
    }
}
