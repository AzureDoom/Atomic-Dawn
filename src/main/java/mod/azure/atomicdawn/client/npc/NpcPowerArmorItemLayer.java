package mod.azure.atomicdawn.client.npc;

import com.mojang.math.Axis;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzBlockAndItemLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

import mod.azure.atomicdawn.client.effect.LaserBeamRenderer;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorRiderItemLayer;
import mod.azure.atomicdawn.npc.NpcEntity;

public class NpcPowerArmorItemLayer extends AzBlockAndItemLayer<UUID, NpcEntity> {

    @Override
    public ItemStack itemStackForBone(AzBone bone, NpcEntity npc) {
        var right = PowerArmorRiderItemLayer.RIGHT_HAND.equals(bone.getName());
        if (!right && !PowerArmorRiderItemLayer.LEFT_HAND.equals(bone.getName())) {
            return null;
        }
        var mainRight = npc.getMainArm() == HumanoidArm.RIGHT;
        var stack = right == mainRight ? npc.getMainHandItem() : npc.getOffhandItem();
        return stack.isEmpty() ? null : stack;
    }

    @Override
    protected ItemDisplayContext getTransformTypeForStack(AzBone bone, ItemStack stack, NpcEntity npc) {
        return PowerArmorRiderItemLayer.LEFT_HAND.equals(bone.getName())
            ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    @Override
    protected void renderItemForBone(
        AzRendererPipelineContext<UUID, NpcEntity> context,
        AzBone bone,
        ItemStack itemStack,
        NpcEntity npc
    ) {
        var poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(-90F));
        LaserBeamRenderer.registerHeldWeapon(npc, itemStack);
        super.renderItemForBone(context, bone, itemStack, npc);
        poseStack.popPose();
    }
}
