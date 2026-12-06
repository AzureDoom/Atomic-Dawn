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
        if (set != null && PowerArmorArmMesh.hasSet(set)) {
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
        if (set != null && PowerArmorArmMesh.hasSet(set)) {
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
