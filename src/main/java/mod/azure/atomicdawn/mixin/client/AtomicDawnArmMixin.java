package mod.azure.atomicdawn.mixin.client;

import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzModelRenderer;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.item.AzItemArmRenderUtil;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

import mod.azure.atomicdawn.item.WeaponItem;

@Mixin(value = AzItemArmRenderUtil.class, remap = false)
public abstract class AtomicDawnArmMixin {

    @Inject(method = "renderArmForBone", at = @At("HEAD"), cancellable = true)
    private static void atomicdawn$useIndependentArms(
        AzRendererPipelineContext<UUID, ItemStack> context,
        AzBone bone,
        AzModelRenderer<UUID, ItemStack> modelRenderer,
        CallbackInfo ci
    ) {
        if (context.animatable().getItem() instanceof WeaponItem) {
            ci.cancel();
        }
    }
}
