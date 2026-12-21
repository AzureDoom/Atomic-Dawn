package mod.azure.atomicdawn.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import mod.azure.atomicdawn.client.effect.LightingBackend;
import mod.azure.atomicdawn.client.effect.SodiumRgbState;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines", remap = false)
public abstract class SodiumRgbLayoutMixin {

    @WrapOperation(
        method = "<clinit>",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/pipeline/BindGroupLayout$Builder;withUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/pipeline/UniformType;Lcom/mojang/renderpearl/api/GpuFormat;)Lcom/mojang/renderpearl/api/pipeline/BindGroupLayout$Builder;"
        ),
        require = 0
    )
    private static BindGroupLayout.Builder atomicdawn$registerVolume(
        BindGroupLayout.Builder builder,
        String name,
        UniformType type,
        GpuFormat format,
        Operation<BindGroupLayout.Builder> original
    ) {
        var result = original.call(builder, name, type, format);
        if ("u_SectionTimeInfo".equals(name) && LightingBackend.canInstallSodium()) {
            result.withUniform(SodiumRgbState.UNIFORM, UniformType.TEXEL_BUFFER, GpuFormat.RGBA8_UNORM);
            SodiumRgbState.markLayoutInstalled();
        }
        return result;
    }
}
