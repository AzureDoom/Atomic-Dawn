package mod.azure.atomicdawn.client.render.powerarmor;

import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzEntityAnimator;
import mod.azure.azurelib.model.AzBakedModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.helper.ADPlayerRenderUtil;
import mod.azure.atomicdawn.powerarmor.PowerArmorAnimations;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

public class PowerArmorAnimator extends AzEntityAnimator<PowerArmorEntity> {

    public static final Identifier ANIMATIONS = AtomicDawn.id("animations/entity/power_armor.animation.json");

    public PowerArmorAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<PowerArmorEntity> container) {
        container.add(AzAnimationController.builder(this, PowerArmorAnimations.BASE).setTransitionLength(4).build());
    }

    private PlayerModel poseModel;

    @Override
    public void setCustomAnimations(PowerArmorEntity armor, float partialTicks) {
        super.setCustomAnimations(armor, partialTicks);

        var pilot = PowerArmorRiderLayer.pilot(armor);
        if (pilot == null || armor.isTransitioning()) {
            return;
        }

        var emptyHanded = pilot.getMainHandItem().isEmpty()
            && pilot.getOffhandItem().isEmpty();

        var renderer = Minecraft.getInstance()
            .getEntityRenderDispatcher()
            .getRenderer(pilot);

        var state = renderer.createRenderState(pilot, partialTicks);
        if (!(state instanceof AvatarRenderState avatar)) {
            return;
        }

        if (emptyHanded && avatar.swingAnimation <= 0F) {
            return;
        }

        avatar.isPassenger = false;

        var walk = armor.riderWalk();
        avatar.walkAnimationPos = walk.position;
        avatar.walkAnimationSpeed = emptyHanded
            ? 0F
            : Mth.lerp(
                partialTicks,
                walk.speedOld,
                walk.speed
            );

        if (poseModel == null) {
            poseModel = ADPlayerRenderUtil.bakePlayerModel(
                CubeDeformation.NONE,
                false
            );
        }

        poseModel.setupAnim(avatar);

        var model = context().boneCache().getBakedModel();
        if (model == null) {
            return;
        }

        poseArm(
            model,
            "right",
            poseModel.rightArm.xRot,
            poseModel.rightArm.yRot,
            poseModel.rightArm.zRot
        );

        poseArm(
            model,
            "left",
            poseModel.leftArm.xRot,
            poseModel.leftArm.yRot,
            poseModel.leftArm.zRot
        );
    }

    private static void poseArm(AzBakedModel model, String side, float x, float y, float z) {
        for (var prefix : new String[] { "", "rider_" }) {
            var arm = model.getBoneOrNull(prefix + side + "_arm");
            var forearm = model.getBoneOrNull(prefix + side + "_forearm");
            if (arm != null) {
                arm.setRotX(-x);
                arm.setRotY(-y);
                arm.setRotZ(z);
            }
            if (forearm != null) {
                forearm.setRotX(0F);
                forearm.setRotY(0F);
                forearm.setRotZ(0F);
            }
        }
    }

    @Override
    public @NotNull Identifier getAnimationLocation(PowerArmorEntity animatable) {
        return ANIMATIONS;
    }
}
