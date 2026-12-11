package mod.azure.atomicdawn.client.render;

import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.item.AzItemRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import mod.azure.azurelib.util.client.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.UUID;

import mod.azure.atomicdawn.client.effect.LaserBeamRenderer;

public final class LaserMuzzleLayer implements AzRenderLayer<UUID, ItemStack> {

    private static final String MUZZLE_BONE = "laser_muzzle";

    private static final double HAND_FOV = 70D;

    private static final double SPACE_MARGIN = 0.2D;

    private static boolean worldSpace = true;

    @Override
    public void preRender(AzRendererPipelineContext<UUID, ItemStack> context) {}

    @Override
    public void render(AzRendererPipelineContext<UUID, ItemStack> context) {}

    @Override
    public void renderForBone(AzRendererPipelineContext<UUID, ItemStack> context, AzBone bone) {
        if (!bone.getName().equals(MUZZLE_BONE) || !(context instanceof AzItemRendererPipelineContext item)) {
            return;
        }
        var transform = item.getTransformType();
        boolean first = transform == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
            || transform == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (
            !first && transform != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && transform != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
        ) {
            return;
        }
        var source = context.multiBufferSource();
        if (source == null || Minecraft.getInstance().level == null) {
            return;
        }
        var stack = context.animatable();
        var pose = context.poseStack();
        pose.pushPose();
        try {
            RenderUtils.translateToPivotPoint(pose, bone);
            source.defer(
                pose,
                (resolved, collector) -> capture(
                    stack,
                    first,
                    resolved.last().pose().transformPosition(new Vector3f())
                )
            );
        } finally {
            pose.popPose();
        }
    }

    private static void capture(ItemStack stack, boolean first, Vector3f point) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        LaserBeamRenderer.captureMuzzle(stack, first, worldPosition(first, point));
    }

    static Vec3 worldPosition(boolean first, Vector3f point) {
        var minecraft = Minecraft.getInstance();
        var camera = minecraft.gameRenderer.mainCamera();
        Vec3 offset;
        if (first && minecraft.player != null) {
            var forward = minecraft.player.getViewVector(1F).normalize();
            var yaw = Math.toRadians(minecraft.player.getYRot());
            var right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            var up = right.cross(forward).normalize();
            var raw = new Vec3(point.x, point.y, point.z);
            var length = Math.max(1.0E-4D, raw.length());
            var worldDepth = raw.dot(forward);
            var viewDepth = -raw.z;
            var worldRatio = worldDepth / length;
            var viewRatio = viewDepth / length;
            if (Math.abs(worldRatio - viewRatio) > SPACE_MARGIN) {
                worldSpace = worldRatio > viewRatio;
            }
            double x;
            double y;
            double depth;
            if (worldSpace) {
                x = raw.dot(right);
                y = raw.dot(up);
                depth = worldDepth;
            } else {
                x = raw.x;
                y = raw.y;
                depth = viewDepth;
            }
            var scale = Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2D)
                / Math.tan(Math.toRadians(HAND_FOV) / 2D);
            offset = forward.scale(Math.max(0.05D, depth)).add(right.scale(x * scale)).add(up.scale(y * scale));
        } else {
            offset = new Vec3(point.x, point.y, point.z);
        }
        return camera.position().add(offset);
    }
}
