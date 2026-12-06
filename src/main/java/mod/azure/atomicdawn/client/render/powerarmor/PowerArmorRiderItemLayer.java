package mod.azure.atomicdawn.client.render.powerarmor;

import com.mojang.math.Axis;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzBlockAndItemLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

import mod.azure.atomicdawn.client.effect.LaserBeamRenderer;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

public class PowerArmorRiderItemLayer extends AzBlockAndItemLayer<UUID, PowerArmorEntity> {

    public static final String RIGHT_HAND = "rider_right_hand_item";

    public static final String LEFT_HAND = "rider_left_hand_item";

    @Override
    public ItemStack itemStackForBone(AzBone bone, PowerArmorEntity armor) {
        var right = RIGHT_HAND.equals(bone.getName());
        if (!right && !LEFT_HAND.equals(bone.getName())) {
            return null;
        }
        var pilot = PowerArmorRiderLayer.pilot(armor);
        if (pilot == null || armor.isTransitioning() || !PowerArmorRiderLayer.visible(armor, pilot)) {
            return null;
        }
        var mainRight = pilot.getMainArm() == HumanoidArm.RIGHT;
        var stack = right == mainRight ? pilot.getMainHandItem() : pilot.getOffhandItem();
        return stack.isEmpty() ? null : stack;
    }

    @Override
    protected ItemDisplayContext getTransformTypeForStack(AzBone bone, ItemStack stack, PowerArmorEntity armor) {
        return LEFT_HAND.equals(bone.getName())
            ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    @Override
    protected void renderItemForBone(
        AzRendererPipelineContext<UUID, PowerArmorEntity> context,
        AzBone bone,
        ItemStack itemStack,
        PowerArmorEntity armor
    ) {
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(-90F));
        LaserBeamRenderer.registerHeldWeapon(PowerArmorRiderLayer.pilot(armor), itemStack);
        super.renderItemForBone(context, bone, itemStack, armor);
        poseStack.popPose();
    }
}
