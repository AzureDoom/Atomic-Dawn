package mod.azure.atomicdawn.client.render.armor;

import mod.azure.azurelib.render.armor.AzArmorRenderer;
import mod.azure.azurelib.render.armor.AzArmorRendererConfig;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.pipboy.PipBoyArmLayer;

public final class NcrRangerRenderer extends AzArmorRenderer {

    public NcrRangerRenderer() {
        super(
            AzArmorRendererConfig.builder(
                AtomicDawn.id("geo/armor/ncr_ranger_armor.geo.json"),
                AtomicDawn.id("textures/armor/ncr_ranger.png")
            ).setPrerenderEntry(context -> {
                var arm = context.currentEntity() instanceof Player player
                    && !player.getItemBySlot(EquipmentSlot.CHEST).is(PipBoyArmLayer.HIDES_PIPBOY)
                        ? PipBoyArmLayer.deviceArm(player, player.getMainArm(), player.isInvisible())
                        : null;
                var model = context.bakedModel();
                var left = model.getBoneOrNull("ncrLeftCuff");
                var right = model.getBoneOrNull("ncrRightCuff");
                if (left != null) {
                    left.setHidden(arm == HumanoidArm.LEFT);
                }
                if (right != null) {
                    right.setHidden(arm == HumanoidArm.RIGHT);
                }
                return context;
            }).build()
        );
    }
}
