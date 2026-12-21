package mod.azure.atomicdawn.client.render.powerarmor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mod.azure.azurelib.render.AzBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.client.powerarmor.PowerArmorFirstPerson;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPaint;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;

public final class PowerArmorFirstPersonArms {

    private PowerArmorFirstPersonArms() {}

    @Nullable
    private static String installedSet(PowerArmorEntity armor, HumanoidArm arm) {
        return armor.getPiece(PowerArmorFirstPerson.slot(arm)).getItem() instanceof PowerArmorPieceItem piece
            ? piece.set()
            : null;
    }

    public static boolean hasArmor(PowerArmorEntity armor, HumanoidArm arm) {
        return PowerArmorArmMesh.hasSet(installedSet(armor, arm));
    }

    public static void applyEmptyHandPose(PoseStack pose, HumanoidArm arm, float equip, float swing) {
        var side = arm == HumanoidArm.RIGHT ? 1F : -1F;
        var root = Mth.sqrt(swing);
        var dx = -0.3F * Mth.sin(root * Mth.PI);
        var dy = 0.4F * Mth.sin(root * Mth.PI * 2F);
        var dz = -0.4F * Mth.sin(swing * Mth.PI);
        pose.translate(side * (dx + 0.56F), dy - 0.52F - equip * 0.6F, dz - 0.92F);
        pose.rotate(Axis.YP.rotationDegrees(side * -25F));
        pose.rotate(Axis.XP.rotationDegrees(70F));
        pose.rotate(Axis.ZP.rotationDegrees(side * -10F));
        pose.translate(0F, -PowerArmorArmMesh.HAND_OFFSET / 16F, 0F);
    }

    public static void applyPunchPose(PoseStack pose, HumanoidArm arm, float equip, float seconds) {
        var side = arm == HumanoidArm.RIGHT ? 1F : -1F;
        float windup;
        float strike;
        if (seconds < 0.5F) {
            windup = smooth(seconds / 0.5F);
            strike = 0F;
        } else if (seconds < 0.7F) {
            var t = (seconds - 0.5F) / 0.2F;
            windup = 1F - t;
            strike = 1F - (1F - t) * (1F - t) * (1F - t);
        } else if (seconds < 0.8F) {
            windup = 0F;
            strike = 1F - 0.12F * Mth.sin((seconds - 0.7F) / 0.1F * Mth.PI);
        } else {
            windup = 0F;
            strike = 1F - smooth(Math.min(1F, (seconds - 0.8F) / 0.85F));
        }
        pose.translate(
            side * (0.56F + 0.1F * windup - 0.2F * strike),
            -0.52F - equip * 0.6F - 0.14F * windup + 0.1F * strike,
            -0.92F + 0.24F * windup - 0.55F * strike
        );
        pose.rotate(Axis.YP.rotationDegrees(side * (-25F - 10F * windup + 22F * strike)));
        pose.rotate(Axis.XP.rotationDegrees(70F + 14F * windup - 12F * strike));
        pose.rotate(Axis.ZP.rotationDegrees(side * (-10F - 18F * windup + 6F * strike)));
        pose.translate(0F, -PowerArmorArmMesh.HAND_OFFSET / 16F, 0F);
    }

    private static float smooth(float t) {
        return t * t * (3F - 2F * t);
    }

    public static void applyWeaponGrip(PoseStack pose) {
        pose.scale(1.15F, 1F, 1.15F);
        pose.rotate(Axis.ZP.rotationDegrees(180F));
        pose.translate(0F, -PowerArmorArmMesh.HAND_OFFSET / 16F, 0F);
    }

    public static void draw(
        PoseStack pose,
        AzBufferSource source,
        PowerArmorEntity armor,
        HumanoidArm arm,
        int light
    ) {
        var set = installedSet(armor, arm);
        var frameTexture = PowerArmorTextures.texture(armor);
        PowerArmorArmMesh.renderFrame(
            pose,
            source.getBuffer(RenderTypes.entityCutout(frameTexture)),
            arm,
            light,
            OverlayTexture.NO_OVERLAY
        );
        if (PowerArmorArmMesh.hasSet(set)) {
            var texture = PowerArmorTextures.texture(PowerArmorTextures.sheet(set), PowerArmorPaint.colors(armor));
            source.defer(
                pose,
                (resolved, collector) -> collector.submitCustomGeometry(
                    resolved,
                    RenderTypes.entitySolid(texture),
                    (transform, consumer) -> PowerArmorArmMesh.renderSet(
                        transform,
                        consumer,
                        arm,
                        set,
                        light,
                        OverlayTexture.NO_OVERLAY
                    )
                )
            );
        }
    }

    public static void submit(
        PoseStack pose,
        SubmitNodeCollector collector,
        PowerArmorEntity armor,
        HumanoidArm arm,
        int light
    ) {
        var set = installedSet(armor, arm);
        var frameTexture = PowerArmorTextures.texture(armor);
        collector.submitCustomGeometry(
            pose,
            RenderTypes.entityCutout(frameTexture),
            (transform, consumer) -> PowerArmorArmMesh.renderFrame(
                transform,
                consumer,
                arm,
                light,
                OverlayTexture.NO_OVERLAY
            )
        );
        if (PowerArmorArmMesh.hasSet(set)) {
            var texture = PowerArmorTextures.texture(PowerArmorTextures.sheet(set), PowerArmorPaint.colors(armor));
            collector.submitCustomGeometry(
                pose,
                RenderTypes.entityCutout(texture),
                (transform, consumer) -> PowerArmorArmMesh.renderSet(
                    transform,
                    consumer,
                    arm,
                    set,
                    light,
                    OverlayTexture.NO_OVERLAY
                )
            );
        }
    }
}
