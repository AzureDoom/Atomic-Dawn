package mod.azure.atomicdawn.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import mod.azure.atomicdawn.client.powerarmor.PowerArmorInventoryPreview;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

@SuppressWarnings("unused")
@Mixin(EntityPortraitWidget.class)
public abstract class InventoryScreenMixin {

    @Inject(
        method = "extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void atomicdawn$previewPowerArmor(
        GuiGraphicsExtractor graphics,
        int x0,
        int y0,
        int x1,
        int y1,
        float size,
        float offsetY,
        Entity entity,
        CallbackInfo ci
    ) {
        if (
            !(entity instanceof LivingEntity pilot)
                || pilot != Minecraft.getInstance().player
                || !(pilot.getVehicle() instanceof PowerArmorEntity armor)
        ) {
            return;
        }

        var rendered = PowerArmorInventoryPreview.render(
            graphics,
            x0,
            y0,
            x1,
            y1,
            Math.round(size),
            offsetY,
            graphics.mouseX(),
            graphics.mouseY(),
            pilot,
            armor
        );

        if (rendered) {
            ci.cancel();
        }
    }
}
