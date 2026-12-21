package mod.azure.atomicdawn.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mod.azure.atomicdawn.client.effect.DynamicLights;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class SodiumDynamicLightMixin {

    @Shadow
    @Final
    private ClientLevel level;

    @Inject(method = "getBrightness", at = @At("RETURN"), cancellable = true, require = 0)
    private void atomicdawn$dynamicBlockLight(
        LightLayer layer,
        BlockPos pos,
        CallbackInfoReturnable<Integer> cir
    ) {
        if (layer == LightLayer.BLOCK) {
            int original = cir.getReturnValueI();
            int combined = DynamicLights.sampleMesh(level, pos, original);
            if (combined != original) {
                cir.setReturnValue(combined);
            }
        }
    }

    @Inject(method = "getRawBrightness", at = @At("RETURN"), cancellable = true, require = 0)
    private void atomicdawn$dynamicRawLight(BlockPos pos, int darkness, CallbackInfoReturnable<Integer> cir) {
        int original = cir.getReturnValueI();
        int combined = DynamicLights.sampleMesh(level, pos, original);
        if (combined != original) {
            cir.setReturnValue(combined);
        }
    }
}
