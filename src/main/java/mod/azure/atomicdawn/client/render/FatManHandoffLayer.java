package mod.azure.atomicdawn.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.item.AzItemRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import mod.azure.azurelib.util.client.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.UUID;

import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.entity.ExplosiveProjectileEntity;
import mod.azure.atomicdawn.registry.ADItems;

public final class FatManHandoffLayer implements AzRenderLayer<UUID, ItemStack> {

    private static ClientLevel level;

    private static Vec3 releasePosition;

    private static double sampledAt;

    private static int projectileId = -1;

    private static Vec3 correction = Vec3.ZERO;

    private static double blendStart;

    @Override
    public void preRender(AzRendererPipelineContext<UUID, ItemStack> context) {}

    @Override
    public void render(AzRendererPipelineContext<UUID, ItemStack> context) {}

    @Override
    public void renderForBone(AzRendererPipelineContext<UUID, ItemStack> context, AzBone bone) {
        if (!bone.getName().equals("munition_release") || !(context instanceof AzItemRendererPipelineContext item)) {
            return;
        }
        var transform = item.getTransformType();
        if (
            transform != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                && transform != ItemDisplayContext.FIRST_PERSON_LEFT_HAND
        ) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        var source = context.multiBufferSource();
        if (
            source == null || minecraft.level == null || minecraft.player == null
                || !minecraft.player.getMainHandItem().is(ADItems.FAT_MAN.get())
        ) {
            return;
        }
        var pose = context.poseStack();
        pose.pushPose();
        try {
            RenderUtils.translateToPivotPoint(pose, bone);
            source.defer(
                pose,
                (resolved, _) -> capture(resolved.last().pose().transformPosition(new Vector3f()))
            );
        } finally {
            pose.popPose();
        }
    }

    private static void capture(Vector3f point) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        resetIfNeeded(minecraft.level);
        releasePosition = LaserMuzzleLayer.worldPosition(true, point);
        sampledAt = ClientWeaponState.now();
    }

    private static void resetIfNeeded(ClientLevel current) {
        if (level != current) {
            level = current;
            releasePosition = null;
            projectileId = -1;
            correction = Vec3.ZERO;
        }
    }

    public static void align(ExplosiveProjectileEntity projectile, PoseStack pose, float partialTick) {
        var minecraft = Minecraft.getInstance();
        resetIfNeeded(minecraft.level);
        if (
            minecraft.player == null || minecraft.level == null || projectile.getOwner() != minecraft.player
                || !minecraft.options.getCameraType().isFirstPerson()
        ) {
            return;
        }
        var now = ClientWeaponState.now();
        if (projectileId != projectile.getId()) {
            if (
                projectile.tickCount > 3 || releasePosition == null || now - sampledAt > 2.0
                    || !minecraft.player.getMainHandItem().is(ADItems.FAT_MAN.get())
            ) {
                return;
            }
            projectileId = projectile.getId();
            var position = new Vec3(
                projectile.xo + (projectile.getX() - projectile.xo) * partialTick,
                projectile.yo + (projectile.getY() - projectile.yo) * partialTick + 0.25,
                projectile.zo + (projectile.getZ() - projectile.zo) * partialTick
            );
            correction = releasePosition.subtract(position);
            if (correction.lengthSqr() > 16.0) {
                correction = Vec3.ZERO;
            }
            blendStart = now;
        }
        var weight = Math.clamp(1.0 - (now - blendStart) / 2.0, 0.0, 1.0);
        if (weight > 0.0) {
            var offset = correction.scale(weight);
            pose.translate(offset.x, offset.y, offset.z);
        }
    }
}
