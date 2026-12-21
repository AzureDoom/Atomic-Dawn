package mod.azure.atomicdawn.mixin.client;

import net.irisshaders.iris.gl.uniform.FloatSupplier;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.shaderpack.IdMap;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import mod.azure.atomicdawn.client.effect.IrisLightUniforms;
import mod.azure.atomicdawn.client.effect.IrisRgbVolume;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisFrameUniformsMixin {

    @Inject(method = "addNonDynamicUniforms", at = @At("TAIL"), require = 0, remap = false)
    private static void atomicdawn$addDynamicLights(
        UniformHolder uniforms,
        IdMap idMap,
        PackDirectives directives,
        FrameUpdateNotifier notifier,
        CallbackInfo ci
    ) {
        for (int i = 0; i < IrisLightUniforms.COUNT; i++) {
            int index = i;
            uniforms.uniform4f(
                UniformUpdateFrequency.PER_FRAME,
                IrisLightUniforms.POSITION + i,
                () -> IrisLightUniforms.position(index)
            );
            uniforms.uniform4f(
                UniformUpdateFrequency.PER_FRAME,
                IrisLightUniforms.COLOR + i,
                () -> IrisLightUniforms.color(index)
            );
        }
        uniforms.uniform1f(
            UniformUpdateFrequency.PER_FRAME,
            "AD_IrisCoastalFog",
            (FloatSupplier) IrisRgbVolume::coastalFog
        );
    }
}
