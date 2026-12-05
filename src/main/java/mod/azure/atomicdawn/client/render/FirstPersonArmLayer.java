package mod.azure.atomicdawn.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzBufferSource;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.item.AzItemRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import mod.azure.azurelib.util.client.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.client.ghoul.GhoulClient;
import mod.azure.atomicdawn.client.helper.ADPlayerRenderUtil;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorClient;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorFirstPerson;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorArmMesh;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorRiderMesh;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorTextures;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPaint;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.weapon.action.WeaponActions;

public final class FirstPersonArmLayer implements AzRenderLayer<UUID, ItemStack> {

    private static final PlayerModel[] SKINS = new PlayerModel[2];

    private static final String FIST_BONE = "fist";

    private record Pending(
        Matrix4f pose,
        Matrix3f normal,
        AbstractClientPlayer player,
        PowerArmorEntity armor,
        HumanoidArm side,
        int light
    ) {}

    private final boolean fist;

    private final List<Pending> pending = new ArrayList<>();

    private boolean layerRendered;

    public FirstPersonArmLayer(boolean fist) {
        this.fist = fist;
    }

    private static boolean firstPerson(AzRendererPipelineContext<UUID, ItemStack> context) {
        if (!(context instanceof AzItemRendererPipelineContext item)) {
            return false;
        }
        return item.getTransformType() == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
            || item.getTransformType() == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
    }

    @Override
    public void preRender(AzRendererPipelineContext<UUID, ItemStack> context) {
        pending.clear();
        layerRendered = false;
        for (var bone : context.bakedModel().getBonesByName().values()) {
            var name = bone.getName();
            if (!fist && (name.equals("rightArm") || name.equals("leftArm") || name.startsWith("pa_"))) {
                bone.setHidden(true);
                if (name.equals("rightArm") || name.equals("leftArm")) {
                    bone.setChildrenHidden(false);
                }
            } else if (fist && firstPerson(context) && name.startsWith("fist_")) {
                bone.setHidden(true);
            }
        }
    }

    @Override
    public void render(AzRendererPipelineContext<UUID, ItemStack> context) {
        layerRendered = true;
        var player = Minecraft.getInstance().player;
        var armor = PowerArmorClient.current();
        if (
            fist && pending.isEmpty() && armor != null && player != null && !player.isInvisible()
                && firstPerson(context)
        ) {
            var bone = context.bakedModel().getBoneOrNull(FIST_BONE);
            if (bone != null) {
                var pose = context.poseStack();
                pose.pushPose();
                try {
                    pose.rotate(Axis.ZP.rotation(bone.getRotZ()));
                    pose.rotate(Axis.YP.rotation(bone.getRotY()));
                    pose.rotate(Axis.XP.rotation(bone.getRotX()));
                    RenderUtils.translateToPivotPoint(pose, bone);
                    draw(context, player, armor, mainArm(context), true);
                } finally {
                    pose.popPose();
                }
            }
        }
        if (pending.isEmpty()) {
            return;
        }
        var buffers = context.multiBufferSource();
        try {
            for (var entry : pending) {
                var pose = new PoseStack();
                pose.last().pose().set(entry.pose());
                pose.last().normal().set(entry.normal());
                drawArmor(pose, buffers, entry.player(), entry.armor(), entry.side(), entry.light());
            }
        } finally {
            pending.clear();
            context.setVertexConsumer(buffers.getBuffer(context.renderType()));
        }
    }

    private static HumanoidArm mainArm(AzRendererPipelineContext<UUID, ItemStack> context) {
        return ((AzItemRendererPipelineContext) context).getTransformType() == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
            ? HumanoidArm.LEFT
            : HumanoidArm.RIGHT;
    }

    @Override
    public void renderForBone(AzRendererPipelineContext<UUID, ItemStack> context, AzBone bone) {
        var player = Minecraft.getInstance().player;
        if (!firstPerson(context) || player == null || player.isInvisible()) {
            return;
        }
        var armor = PowerArmorClient.current();
        var main = mainArm(context);
        var pose = context.poseStack();
        if (fist) {
            if (armor != null && bone.getName().equals(FIST_BONE)) {
                pose.pushPose();
                try {
                    RenderUtils.translateToPivotPoint(pose, bone);
                    draw(context, player, armor, main, true);
                } finally {
                    pose.popPose();
                }
            }
            return;
        }

        if (bone != root(context)) {
            return;
        }
        for (var logical : HumanoidArm.values()) {
            var physical = main == HumanoidArm.RIGHT ? logical : logical.getOpposite();
            pose.pushPose();
            try {
                var profile = FirstPersonArmRig.get(context.animatable());
                var aim = WeaponActions.isAiming(player, context.animatable());
                // All three layers must share the same hand and shoulder anchors.
                // The armor meshes are authored around the rider, not a second grip.
                var segment = profile.sample(logical, aim, false);
                if (segment.apply(pose, false)) {
                    draw(context, player, null, physical, false);
                    if (armor != null) {
                        draw(context, player, armor, physical, false);
                    }
                }
            } finally {
                pose.popPose();
            }
        }
    }

    private static AzBone root(AzRendererPipelineContext<UUID, ItemStack> context) {
        var model = context.bakedModel();
        var root = model.getBoneOrNull("weapon");
        if (root == null) {
            root = model.getBoneOrNull("pistol");
        }
        return root != null ? root : model.getTopLevelBones().stream().findFirst().orElse(null);
    }

    private static void drawSkin(
        PoseStack pose,
        AzBufferSource buffers,
        AbstractClientPlayer player,
        HumanoidArm side,
        int light
    ) {
        var slim = ADPlayerRenderUtil.isSlim(player);
        var buffer = buffers.getBuffer(
            RenderTypes.entityTranslucent(
                ADPlayerRenderUtil.skinTexture(player)
            )
        );

        for (var segment : PowerArmorRiderMesh.firstPerson(side)) {
            PowerArmorRiderMesh.emit(
                pose.last(),
                buffer,
                segment,
                false,
                slim,
                light,
                OverlayTexture.NO_OVERLAY
            );

            if (player.isModelPartShown(segment.part().overlay())) {
                PowerArmorRiderMesh.emit(
                    pose.last(),
                    buffer,
                    segment,
                    true,
                    slim,
                    light,
                    OverlayTexture.NO_OVERLAY
                );
            }
        }
    }

    private static void drawArmor(
        PoseStack pose,
        AzBufferSource buffers,
        AbstractClientPlayer player,
        PowerArmorEntity armor,
        HumanoidArm side,
        int light
    ) {
        var slot = PowerArmorFirstPerson.slot(side);
        var set = armor.getPiece(slot).getItem() instanceof PowerArmorPieceItem piece ? piece.set() : null;
        PowerArmorArmMesh.renderFrame(
            pose,
            buffers.getBuffer(RenderTypes.entityCutout(PowerArmorTextures.texture(armor))),
            side,
            light,
            OverlayTexture.NO_OVERLAY
        );
        if (PowerArmorArmMesh.hasSet(set)) {
            var texture = PowerArmorTextures.texture(PowerArmorTextures.sheet(set), PowerArmorPaint.colors(armor));
            PowerArmorArmMesh.renderSet(
                pose,
                buffers.getBuffer(RenderTypes.entityCutout(texture)),
                side,
                set,
                light,
                OverlayTexture.NO_OVERLAY
            );
        }
    }

    private void draw(
        AzRendererPipelineContext<UUID, ItemStack> context,
        AbstractClientPlayer player,
        PowerArmorEntity armor,
        HumanoidArm side,
        boolean fist
    ) {
        var pose = context.poseStack();
        var buffers = context.multiBufferSource();
        var light = context.packedLight();

        var age = ClientWeaponState.shotAgeSeconds();

        if (!fist && age >= 0F && age < 0.2F) {
            var block = Math.max(
                (light >> 4) & 15,
                Math.round(
                    15F * (1F - Math.max(0F, age - 0.1F) / 0.1F)
                )
            );

            light = (light & ~0xF0) | (block << 4);
        }

        if (armor != null) {
            pose.pushPose();
            try {
                if (!fist) {
                    // Align the rider's grip, rather than the bottom of the frame,
                    // with the weapon rig origin. Center the chassis around the skin arm.
                    pose.scale(1.15F, 1F, 1.15F);
                    pose.translate(0F, -PowerArmorArmMesh.WEAPON_HAND_OFFSET / 16F, -1F / 16F);
                }
                // Emit at the same bone stage as the working player skin arm.
                drawArmor(pose, buffers, player, armor, side, light);
                context.setVertexConsumer(buffers.getBuffer(context.renderType()));
            } finally {
                pose.popPose();
            }
            return;
        }

        var slim = ADPlayerRenderUtil.isSlim(player);
        var index = slim ? 1 : 0;

        if (SKINS[index] == null) {
            SKINS[index] = ADPlayerRenderUtil.bakePlayerModel(
                CubeDeformation.NONE,
                slim
            );
        }

        var model = SKINS[index];
        var arm = ADPlayerRenderUtil.arm(model, side);
        var sleeve = ADPlayerRenderUtil.sleeve(model, side);
        var skin = ADPlayerRenderUtil.skinTexture(player);

        pose.pushPose();

        try {
            pose.rotate(Axis.ZP.rotationDegrees(180F));

            arm.resetPose();
            arm.setPos(
                (side == HumanoidArm.RIGHT ? 1F : -1F)
                    * (slim ? 0.5F : 1F),
                -8F,
                0F
            );

            arm.setRotation(0F, 0F, 0F);
            arm.visible = true;
            arm.skipDraw = false;
            sleeve.visible = false;

            arm.render(
                pose,
                buffers.getBuffer(RenderTypes.entitySolid(skin)),
                light,
                OverlayTexture.NO_OVERLAY
            );

            var appearance = GhoulClient.appearance(player);
            if (appearance != null) {
                pose.pushPose();
                try {
                    pose.scale(1.005F, 1.005F, 1.005F);
                    arm.render(
                        pose,
                        buffers.getBuffer(
                            RenderTypes.entityTranslucent(
                                GhoulClient.skin(appearance.variant())
                            )
                        ),
                        light,
                        OverlayTexture.NO_OVERLAY
                    );
                    if (appearance.fullGlow()) {
                        pose.scale(1.005F, 1.005F, 1.005F);
                        arm.render(
                            pose,
                            buffers.getBuffer(RenderTypes.entityTranslucent(GhoulClient.GLOW_TEXTURE)),
                            0xF000F0,
                            OverlayTexture.NO_OVERLAY
                        );
                    }
                } finally {
                    pose.popPose();
                }
            }

            if (ADPlayerRenderUtil.sleeveShown(player, side)) {
                sleeve.visible = true;
                arm.skipDraw = true;

                arm.render(
                    pose,
                    buffers.getBuffer(
                        RenderTypes.entityTranslucent(skin)
                    ),
                    light,
                    OverlayTexture.NO_OVERLAY
                );
            }
        } finally {
            arm.skipDraw = false;
            sleeve.visible = true;
            pose.popPose();
        }
    }
}
