package mod.azure.atomicdawn.client.npc;

import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzEntityAnimator;
import mod.azure.azurelib.model.AzBakedModel;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorAnimator;
import mod.azure.atomicdawn.npc.NpcAnimations;
import mod.azure.atomicdawn.npc.NpcEntity;

public class NpcPowerArmorAnimator extends AzEntityAnimator<NpcEntity> {

    private static final float HOLD_PITCH = 0.31F;

    private static final float AIM_PITCH = 1.45F;

    public NpcPowerArmorAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<NpcEntity> container) {
        container.add(AzAnimationController.builder(this, NpcAnimations.BASE).setTransitionLength(4).build());
    }

    @Override
    public void setCustomAnimations(NpcEntity npc, float partialTicks) {
        super.setCustomAnimations(npc, partialTicks);
        if (npc.getMainHandItem().isEmpty()) {
            return;
        }
        var model = context().boneCache().getBakedModel();
        if (model == null) {
            return;
        }
        if (npc.isAggressive()) {
            poseArm(model, "right", AIM_PITCH, 0.1F);
            poseArm(model, "left", AIM_PITCH, -0.5F);
        } else {
            poseArm(model, "right", HOLD_PITCH, 0F);
        }
    }

    private static void poseArm(AzBakedModel model, String side, float pitch, float yaw) {
        for (var prefix : new String[] { "", "rider_" }) {
            var arm = model.getBoneOrNull(prefix + side + "_arm");
            var forearm = model.getBoneOrNull(prefix + side + "_forearm");
            if (arm != null) {
                arm.setRotX(pitch);
                arm.setRotY(yaw);
                arm.setRotZ(0F);
            }
            if (forearm != null) {
                forearm.setRotX(0F);
                forearm.setRotY(0F);
                forearm.setRotZ(0F);
            }
        }
    }

    @Override
    public @NotNull Identifier getAnimationLocation(NpcEntity npc) {
        return PowerArmorAnimator.ANIMATIONS;
    }
}
