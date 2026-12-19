package mod.azure.atomicdawn.client.powerarmor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.world.entity.LivingEntity;

import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

public final class PowerArmorInventoryPreview {

    private static boolean rendering;

    private PowerArmorInventoryPreview() {}

    public static boolean render(
        GuiGraphicsExtractor graphics,
        int x0,
        int y0,
        int x1,
        int y1,
        int scale,
        float yOffset,
        float mouseX,
        float mouseY,
        LivingEntity pilot,
        PowerArmorEntity armor
    ) {
        if (rendering) {
            return false;
        }
        rendering = true;
        var bodyRot = armor.yBodyRot;
        var bodyRotO = armor.yBodyRotO;
        var yRot = armor.getYRot();
        var yRotO = armor.yRotO;
        try {
            var pilotHeight = pilot.getBbHeight();
            var armorHeight = Math.max(pilotHeight, armor.getBbHeight());
            var fitted = Math.max(1, Math.round(scale * pilotHeight / armorHeight));
            var angleX = (float) Math.atan(((x0 + x1) / 2F - mouseX) / 40F);
            var angleY = (float) Math.atan(((y0 + y1) / 2F - mouseY) / 40F);
            var previewYaw = 180F + angleX * 20F;
            armor.yBodyRot = previewYaw;
            armor.yBodyRotO = previewYaw;
            armor.setYRot(previewYaw);
            armor.yRotO = previewYaw;
            EntityPortraitWidget.renderEntityInInventoryFollowsAngle(
                graphics,
                x0,
                y0,
                x1,
                y1,
                fitted,
                yOffset,
                angleX,
                angleY,
                Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(armor, graphics.partialTicks())
            );
            return true;
        } finally {
            armor.yBodyRot = bodyRot;
            armor.yBodyRotO = bodyRotO;
            armor.setYRot(yRot);
            armor.yRotO = yRotO;
            rendering = false;
        }
    }
}
