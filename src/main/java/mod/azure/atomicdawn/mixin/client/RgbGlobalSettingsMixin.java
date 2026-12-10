package mod.azure.atomicdawn.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import mod.azure.atomicdawn.client.effect.LightingBackend;
import mod.azure.atomicdawn.client.effect.RgbLightVolume;

@Mixin(GlobalSettingsUniform.class)
public abstract class RgbGlobalSettingsMixin {

    @Inject(method = "update", at = @At("TAIL"))
    private void atomicdawn$uploadVolume(CallbackInfo ci, @Local(argsOnly = true, name = "cameraPos") Vec3 camera) {
        if (LightingBackend.canInstallNative() || LightingBackend.canInstallSodium()) {
            RgbLightVolume.upload(camera);
        }
    }
}
