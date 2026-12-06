package mod.azure.atomicdawn.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.minecraft.client.renderer.BindGroupLayouts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import mod.azure.atomicdawn.client.effect.LightingBackend;

@Mixin(BindGroupLayouts.class)
public abstract class RgbBindGroupLayoutsMixin {

    @WrapOperation(
        method = "<clinit>", at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/pipeline/BindGroupLayout$Builder;withUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/pipeline/UniformType;)Lcom/mojang/renderpearl/api/pipeline/BindGroupLayout$Builder;"
        )
    )
    private static BindGroupLayout.Builder atomicdawn$registerVolume(
        BindGroupLayout.Builder builder,
        String name,
        UniformType type,
        Operation<BindGroupLayout.Builder> original
    ) {
        var result = original.call(builder, name, type);
        if ("Globals".equals(name) && LightingBackend.canInstallNative()) {
            result.withUniform("AtomicDawnLightVolume", UniformType.TEXEL_BUFFER, GpuFormat.RGBA8_UNORM);
        }
        return result;
    }
}
