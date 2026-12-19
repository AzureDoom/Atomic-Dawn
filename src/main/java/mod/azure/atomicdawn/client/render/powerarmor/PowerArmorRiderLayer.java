package mod.azure.atomicdawn.client.render.powerarmor;

import com.mojang.math.Axis;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRenderContext;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import mod.azure.azurelib.util.client.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import mod.azure.atomicdawn.client.ghoul.GhoulClient;
import mod.azure.atomicdawn.client.helper.ADPlayerRenderUtil;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

public final class PowerArmorRiderLayer implements AzRenderLayer<UUID, PowerArmorEntity> {

    public static final String HEAD = "rider_head";

    private static final float MAX_HEAD_YAW = 75F;

    @Nullable
    public static AbstractClientPlayer pilot(PowerArmorEntity armor) {
        return armor.getControllingPassenger() instanceof AbstractClientPlayer player ? player : null;
    }

    public static boolean visible(PowerArmorEntity armor, AbstractClientPlayer pilot) {
        if (!AzRenderContext.isGuiRender() && PowerArmorModelParts.isFirstPersonRider(armor)) {
            return false;
        }
        return !pilot.isInvisible() || armor.hasAllPieces();
    }

    @Override
    public void preRender(AzRendererPipelineContext<UUID, PowerArmorEntity> context) {}

    @Override
    public void render(AzRendererPipelineContext<UUID, PowerArmorEntity> context) {}

    @Override
    public void renderForBone(AzRendererPipelineContext<UUID, PowerArmorEntity> context, AzBone bone) {
        var segments = PowerArmorRiderMesh.segments(bone.getName());
        if (segments.isEmpty()) {
            return;
        }
        var armor = context.animatable();
        var pilot = pilot(armor);
        if (pilot == null || !visible(armor, pilot)) {
            return;
        }
        var partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var sealed = PowerArmorRiderParts.sealed(armor, partialTick);
        var skin = ADPlayerRenderUtil.skinTexture(pilot);
        var slim = ADPlayerRenderUtil.isSlim(pilot);
        var appearance = GhoulClient.appearance(pilot);
        var skinType = RenderTypes.entityTranslucent(skin);
        var light = context.packedLight();
        var pose = context.poseStack();
        pose.pushPose();
        try {
            RenderUtils.translateToPivotPoint(pose, bone);
            pose.scale(-1F, -1F, 1F);
            if (HEAD.equals(bone.getName()) && !armor.isTransitioning()) {
                var bodyYaw = Mth.rotLerp(partialTick, armor.yBodyRotO, armor.yBodyRot);
                var headYaw = Mth.rotLerp(partialTick, pilot.yHeadRotO, pilot.yHeadRot);
                var yaw = Math.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -MAX_HEAD_YAW, MAX_HEAD_YAW);
                var pitch = Mth.lerp(partialTick, pilot.xRotO, pilot.getXRot());
                pose.rotate(Axis.YP.rotationDegrees(yaw));
                pose.rotate(Axis.XP.rotationDegrees(pitch));
            }
            for (var segment : segments) {
                var part = segment.part();
                if (sealed && !armor.getPiece(part.slot()).isEmpty()) {
                    continue;
                }
                var buffer = context.multiBufferSource().getBuffer(skinType);
                PowerArmorRiderMesh.emit(pose.last(), buffer, segment, false, slim, light, OverlayTexture.NO_OVERLAY);
                if (appearance != null) {
                    var ghoulBuffer = context.multiBufferSource()
                        .getBuffer(
                            RenderTypes.entityTranslucent(GhoulClient.skin(appearance.variant()))
                        );
                    PowerArmorRiderMesh.emit(
                        pose.last(),
                        ghoulBuffer,
                        segment,
                        false,
                        slim,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        0.02F,
                        -1
                    );
                    if (appearance.fullGlow()) {
                        var glowBuffer = context.multiBufferSource()
                            .getBuffer(
                                RenderTypes.entityTranslucent(GhoulClient.GLOW_TEXTURE)
                            );
                        var pulse = 0.75F + 0.25F * Mth.sin((pilot.tickCount + partialTick) * 0.15F);
                        var green = Math.round(255 * pulse);
                        var color = 0xFF000000 | (Math.round(green * 0.55F) << 16) | (green << 8) | Math.round(
                            green * 0.35F
                        );
                        PowerArmorRiderMesh.emit(
                            pose.last(),
                            glowBuffer,
                            segment,
                            false,
                            slim,
                            0xF000F0,
                            OverlayTexture.NO_OVERLAY,
                            0.06F,
                            color
                        );
                    }
                }
                if (pilot.isModelPartShown(part.overlay())) {
                    PowerArmorRiderMesh.emit(
                        pose.last(),
                        context.multiBufferSource().getBuffer(skinType),
                        segment,
                        true,
                        slim,
                        light,
                        OverlayTexture.NO_OVERLAY
                    );
                }
            }
        } finally {
            pose.popPose();
        }
    }
}
