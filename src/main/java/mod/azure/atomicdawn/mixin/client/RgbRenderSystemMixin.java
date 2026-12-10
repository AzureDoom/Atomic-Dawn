package mod.azure.atomicdawn.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import mod.azure.atomicdawn.client.effect.LightingBackend;
import mod.azure.atomicdawn.client.effect.RgbLightVolume;

@Mixin(RenderSystem.class)
public abstract class RgbRenderSystemMixin {

    @Inject(method = "bindDefaultUniforms", at = @At("TAIL"))
    private static void atomicdawn$bindVolume(RenderPass renderPass, CallbackInfo ci) {
        if (LightingBackend.canInstallNative()) {
            renderPass.setUniform("AtomicDawnLightVolume", RgbLightVolume.bind());
        }
    }
}
