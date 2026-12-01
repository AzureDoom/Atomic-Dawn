package mod.azure.atomicdawn.client.render;

import com.mojang.math.Axis;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.item.AzItemRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import mod.azure.azurelib.util.client.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.client.helper.ADPlayerRenderUtil;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorClient;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorFirstPerson;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorTextures;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.weapon.action.WeaponActions;

public final class FirstPersonArmLayer implements AzRenderLayer<UUID, ItemStack> {

    private static final PlayerModel[] SKINS = new PlayerModel[2];

    private static final ModelPart[][] ARMOR = new ModelPart[2][2];

    private final boolean fist;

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
    public void render(AzRendererPipelineContext<UUID, ItemStack> context) {}

    @Override
    public void renderForBone(AzRendererPipelineContext<UUID, ItemStack> context, AzBone bone) {
        var player = Minecraft.getInstance().player;
        if (!firstPerson(context) || player == null || player.isInvisible()) {
            return;
        }
        var armor = PowerArmorClient.current();
        var item = (AzItemRendererPipelineContext) context;
        var main = item.getTransformType() == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
            ? HumanoidArm.LEFT
            : HumanoidArm.RIGHT;
        var pose = context.poseStack();
        if (fist) {
            if (armor != null && bone.getName().equals("fist")) {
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
                var segment = profile.sample(logical, aim, armor != null);
                if (segment.apply(pose, armor != null)) {
                    draw(context, player, armor, physical, false);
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

    private static void draw(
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
            var block = Math.max((light >> 4) & 15, Math.round(15F * (1F - Math.max(0F, age - 0.1F) / 0.1F)));
            light = (light & ~0xF0) | (block << 4);
        }
        if (armor != null) {
            var slot = PowerArmorFirstPerson.slot(side);
            var index = side.ordinal();
            var installed = armor.getPiece(slot).getItem() instanceof PowerArmorPieceItem piece
                && piece.set().equals("t45");
            var variant = installed ? 1 : 0;
            if (ARMOR[index][variant] == null) {
                ARMOR[index][variant] = bakeArmor(side, installed);
            }
            pose.pushPose();
            try {
                if (!fist) {

                    pose.rotate(Axis.ZP.rotationDegrees(180F));
                    pose.translate(0F, -(installed ? 9.5F : 7F) / 16F, 0F);
                }
                ARMOR[index][variant].render(
                    pose,
                    buffers.getBuffer(RenderTypes.entityCutout(PowerArmorTextures.texture(armor))),
                    light,
                    OverlayTexture.NO_OVERLAY
                );
            } finally {
                pose.popPose();
            }
            return;
        }
        var slim = ADPlayerRenderUtil.isSlim(player);
        var index = slim ? 1 : 0;
        if (SKINS[index] == null) {
            SKINS[index] = ADPlayerRenderUtil.bakePlayerModel(CubeDeformation.NONE, slim);
        }
        var model = SKINS[index];
        var arm = ADPlayerRenderUtil.arm(model, side);
        var sleeve = ADPlayerRenderUtil.sleeve(model, side);
        var skin = ADPlayerRenderUtil.skinTexture(player);
        pose.pushPose();
        try {

            pose.rotate(Axis.ZP.rotationDegrees(180F));
            arm.resetPose();
            arm.setPos((side == HumanoidArm.RIGHT ? 1F : -1F) * (slim ? 0.5F : 1F), -8F, 0F);
            arm.setRotation(0F, 0F, 0F);
            arm.visible = true;
            arm.skipDraw = false;
            sleeve.visible = false;
            arm.render(pose, buffers.getBuffer(RenderTypes.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY);
            if (ADPlayerRenderUtil.sleeveShown(player, side)) {
                sleeve.visible = true;
                arm.skipDraw = true;
                arm.render(
                    pose,
                    buffers.getBuffer(RenderTypes.entityTranslucent(skin)),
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

    private static ModelPart bakeArmor(HumanoidArm side, boolean installed) {
        var right = side == HumanoidArm.RIGHT;
        var mesh = new MeshDefinition();
        var cubes = CubeListBuilder.create()
            .texOffs(right ? 58 : 120, 19)
            .addBox(-1F, -3F, -1F, 2F, 12F, 2F);
        if (installed) {
            cubes.texOffs(right ? 96 : 30, right ? 19 : 39)
                .addBox(-3F, -4F, -3F, 6F, 10F, 6F)
                .texOffs(right ? 66 : 0, right ? 19 : 39)
                .addBox(-3.5F, 6F, -4F, 7F, 7F, 8F);
        }
        mesh.getRoot().addOrReplaceChild("arm", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128).bakeRoot().getChild("arm");
    }
}
