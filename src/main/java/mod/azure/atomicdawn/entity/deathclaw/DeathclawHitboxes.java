package mod.azure.atomicdawn.entity.deathclaw;

import mod.azure.azurelib.hitbox.AzHitboxSet;

public final class DeathclawHitboxes {

    public static final String ATTACK_LEFT_ANCHOR = "attack_left_anchor";

    public static final String ATTACK_RIGHT_ANCHOR = "attack_right_anchor";

    public static final String ATTACK_BITE_ANCHOR = "attack_bite_anchor";

    public static final AzHitboxSet SET = AzHitboxSet.builder()
        .add(
            "head",
            "gHead",
            h -> h.size(8F, 6.25F, 11F)
                .offset(0.5F, 0.27F, -2.84F)
                .anchorAtPivot()
                .damageMultiplier(2.0F)
                .tag("vats:head")
        )
        .add("muzzle", "gFace", h -> h.damageMultiplier(2.0F).tag("vats:head"))
        .add("jaw", "gBottomJaw", h -> h.damageMultiplier(2.0F).tag("vats:head"))
        .add("neck", "gNeck", h -> h.damageMultiplier(1.25F).tag("vats:torso"))
        .add("chest", "gChest", h -> h.tag("vats:torso"))
        .add("abdomen", "gStomach", h -> h.damageMultiplier(1.2F).tag("vats:torso"))
        .add("pelvis", "gWaist", h -> h.tag("vats:torso"))
        .add("back", "gBack", h -> h.damageMultiplier(0.8F).tag("vats:torso"))
        .add("left_shoulder", "gLeftShoulder", h -> h.damageMultiplier(0.85F).tag("vats:left_arm"))
        .add("left_upper_arm", "gLeftLeg2", h -> h.damageMultiplier(0.85F).tag("vats:left_arm"))
        .add("left_forearm", "gLeftShin2", h -> h.damageMultiplier(0.85F).tag("vats:left_arm"))
        .add("left_hand", "gLeftFoot2", h -> h.damageMultiplier(0.75F).tag("vats:left_arm"))
        .add("left_thigh", "gLeftLeg", h -> h.damageMultiplier(0.9F).tag("vats:left_leg"))
        .add("left_shin", "gLeftShin", h -> h.damageMultiplier(0.9F).tag("vats:left_leg"))
        .add("left_hock", "gLeftAnkle", h -> h.damageMultiplier(0.9F).tag("vats:left_leg"))
        .add(
            "left_foot",
            "gLeftFoot",
            h -> h.size(4.5F, 3.2F, 6.4F)
                .offset(0F, 0F, -1.9F)
                .anchorAtPivot()
                .damageMultiplier(0.75F)
                .tag("vats:left_leg")
        )
        .add("left_claw_middle", "gLeftMiddleToeClaw2", h -> h.damageMultiplier(0.5F).tag("vats:left_arm"))
        .add("left_claw_inner", "gLeftMiddleToeClaw5", h -> h.damageMultiplier(0.5F).tag("vats:left_arm"))
        .add("left_claw_outer", "gLeftMiddleToeClaw6", h -> h.damageMultiplier(0.5F).tag("vats:left_arm"))
        .add("left_claw_thumb", "gLeftMiddleToeClaw7", h -> h.damageMultiplier(0.5F).tag("vats:left_arm"))
        .add("right_shoulder", "gRightShoulder", h -> h.damageMultiplier(0.85F).tag("vats:right_arm"))
        .add("right_upper_arm", "gRightLeg2", h -> h.damageMultiplier(0.85F).tag("vats:right_arm"))
        .add("right_forearm", "gRightShin2", h -> h.damageMultiplier(0.85F).tag("vats:right_arm"))
        .add("right_hand", "gRightFoot2", h -> h.damageMultiplier(0.75F).tag("vats:right_arm"))
        .add("right_thigh", "gRightLeg", h -> h.damageMultiplier(0.9F).tag("vats:right_leg"))
        .add("right_shin", "gRightShin", h -> h.damageMultiplier(0.9F).tag("vats:right_leg"))
        .add("right_hock", "gRightAnkle", h -> h.damageMultiplier(0.9F).tag("vats:right_leg"))
        .add(
            "right_foot",
            "gRightFoot",
            h -> h.size(4.5F, 3.2F, 6.4F)
                .offset(0F, 0F, -1.9F)
                .anchorAtPivot()
                .damageMultiplier(0.75F)
                .tag("vats:right_leg")
        )
        .add("right_claw_middle", "gRightMiddleToeClaw2", h -> h.damageMultiplier(0.5F).tag("vats:right_arm"))
        .add("right_claw_inner", "gRightMiddleToeClaw5", h -> h.damageMultiplier(0.5F).tag("vats:right_arm"))
        .add("right_claw_outer", "gRightMiddleToeClaw6", h -> h.damageMultiplier(0.5F).tag("vats:right_arm"))
        .add("right_claw_thumb", "gRightMiddleToeClaw7", h -> h.damageMultiplier(0.5F).tag("vats:right_arm"))
        .add("tail_1", "gTail1", h -> h.damageMultiplier(0.6F).tag("vats:torso"))
        .add("tail_2", "gTail2", h -> h.damageMultiplier(0.6F).tag("vats:torso"))
        .add("tail_3", "gTail3", h -> h.damageMultiplier(0.6F).tag("vats:torso"))
        .add("tail_4", "gTail4", h -> h.damageMultiplier(0.6F).tag("vats:torso"))
        .add(
            ATTACK_LEFT_ANCHOR,
            "gLeftMiddleToeClaw2",
            h -> h.size(0.5F).offset(0F, 0F, 7.5F).anchorAtPivot().anchor().tag("attack_anchor").tag("vats:left_arm")
        )
        .add(
            ATTACK_RIGHT_ANCHOR,
            "gRightMiddleToeClaw2",
            h -> h.size(0.5F).offset(0F, 0F, 7.5F).anchorAtPivot().anchor().tag("attack_anchor").tag("vats:right_arm")
        )
        .add(
            ATTACK_BITE_ANCHOR,
            "gFace",
            h -> h.size(0.5F).offset(1F, -0.6F, -2.4F).anchorAtPivot().anchor().tag("attack_anchor").tag("vats:head")
        )
        .maxReach(5)
        .build();

    private DeathclawHitboxes() {}
}
