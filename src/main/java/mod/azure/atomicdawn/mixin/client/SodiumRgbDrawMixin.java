package mod.azure.atomicdawn.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import mod.azure.atomicdawn.client.effect.LightingBackend;
import mod.azure.atomicdawn.client.effect.RgbLightVolume;
import mod.azure.atomicdawn.client.effect.SodiumRgbState;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer", remap = false)
public abstract class SodiumRgbDrawMixin {

    @WrapOperation(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V"
        ),
        require = 0
    )
    private void atomicdawn$bindVolume(RenderPass pass, String name, GpuBuffer buffer, Operation<Void> original) {
        original.call(pass, name, buffer);
        if (
            "u_SectionTimeInfo".equals(name) && SodiumRgbState.isLayoutInstalled()
                && LightingBackend.canInstallSodium()
        ) {
            pass.setUniform(SodiumRgbState.UNIFORM, RgbLightVolume.bind());
        }
    }
}
