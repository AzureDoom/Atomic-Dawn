package mod.azure.atomicdawn.client.render.powerarmor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mod.azure.atomicdawn.powerarmor.PowerArmorSlot;

@SuppressWarnings("unused")
public final class PowerArmorRiderMesh {

    public enum Part {

        HEAD(0, 0, 32, 0, 8, 8, 8, 0.5F, PlayerModelPart.HAT, PowerArmorSlot.HELMET, false),
        BODY(16, 16, 16, 32, 8, 12, 4, 0.25F, PlayerModelPart.JACKET, PowerArmorSlot.TORSO, false),
        RIGHT_ARM(40, 16, 40, 32, 4, 12, 4, 0.25F, PlayerModelPart.RIGHT_SLEEVE, PowerArmorSlot.RIGHT_ARM, true),
        LEFT_ARM(32, 48, 48, 48, 4, 12, 4, 0.25F, PlayerModelPart.LEFT_SLEEVE, PowerArmorSlot.LEFT_ARM, true),
        RIGHT_LEG(0, 16, 0, 32, 4, 12, 4, 0.25F, PlayerModelPart.RIGHT_PANTS_LEG, PowerArmorSlot.RIGHT_LEG, false),
        LEFT_LEG(16, 48, 0, 48, 4, 12, 4, 0.25F, PlayerModelPart.LEFT_PANTS_LEG, PowerArmorSlot.LEFT_LEG, false);

        final int u;

        final int v;

        final int overlayU;

        final int overlayV;

        final int width;

        final int height;

        final int depth;

        final float inflate;

        final PlayerModelPart overlay;

        final PowerArmorSlot slot;

        final boolean arm;

        Part(
            int u,
            int v,
            int overlayU,
            int overlayV,
            int width,
            int height,
            int depth,
            float inflate,
            PlayerModelPart overlay,
            PowerArmorSlot slot,
            boolean arm
        ) {
            this.u = u;
            this.v = v;
            this.overlayU = overlayU;
            this.overlayV = overlayV;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.inflate = inflate;
            this.overlay = overlay;
            this.slot = slot;
            this.arm = arm;
        }

        public PlayerModelPart overlay() {
            return overlay;
        }

        public PowerArmorSlot slot() {
            return slot;
        }
    }

    public record Segment(
        String bone,
        Part part,
        int rowStart,
        int rowEnd,
        float minX,
        float minY,
        float minZ,
        float maxX,
        float maxY,
        float maxZ
    ) {}

    private static final Segment[] SEGMENTS = {
        new Segment("rider_waist", Part.BODY, 5, 12, -4F, -6.55F, -2.75F, 4F, 0.06F, 1.25F),
        new Segment("rider_body", Part.BODY, 0, 5, -4F, -5.39F, -2.5F, 4F, 0F, 1.5F),
        new Segment("rider_head", Part.HEAD, 0, 8, -4F, -8F, -4F, 4F, 0F, 4F),
        new Segment("rider_right_arm", Part.RIGHT_ARM, 0, 7, -3.0646F, -3.39F, -1.95F, 0.2F, 3.2F, 1.0946F),
        new Segment("rider_right_forearm", Part.RIGHT_ARM, 7, 12, -1.5646F, 0F, -3.7F, 1.7F, 5.41F, -0.6554F),
        new Segment("rider_left_arm", Part.LEFT_ARM, 0, 7, -0.2F, -3.39F, -1.95F, 3.0646F, 3.2F, 1.0946F),
        new Segment("rider_left_forearm", Part.LEFT_ARM, 7, 12, -1.7F, 0F, -3.7F, 1.5646F, 5.41F, -0.6554F),
        new Segment("rider_right_leg", Part.RIGHT_LEG, 0, 7, -1.7833F, -1.94F, -1.6667F, 1.6167F, 4.9F, 2.3333F),
        new Segment("rider_right_shin", Part.RIGHT_LEG, 7, 12, -1.6167F, 0F, 0.4333F, 1.7833F, 5.16F, 4.4333F),
        new Segment("rider_left_leg", Part.LEFT_LEG, 0, 7, -1.6167F, -1.94F, -1.6667F, 1.7833F, 4.9F, 2.3333F),
        new Segment("rider_left_shin", Part.LEFT_LEG, 7, 12, -1.7833F, 0F, 0.4333F, 1.6167F, 5.16F, 4.4333F),
        new Segment("first_person_right", Part.RIGHT_ARM, 7, 12, -1.5646F, 2.75F, -0.7F, 1.7F, 8.16F, 2.3446F),
        new Segment("first_person_left", Part.LEFT_ARM, 7, 12, -1.7F, 2.75F, -0.7F, 1.5646F, 8.16F, 2.3446F)
    };

    private static final Map<String, List<Segment>> BY_BONE = new HashMap<>();

    static {
        for (var segment : SEGMENTS) {
            BY_BONE.computeIfAbsent(segment.bone(), ignored -> new ArrayList<>()).add(segment);
        }
    }

    private static final int[][] FACES = {
        { 5, 4, 0, 1 },
        { 2, 3, 7, 6 },
        { 0, 4, 7, 3 },
        { 1, 0, 3, 2 },
        { 5, 1, 2, 6 },
        { 4, 5, 6, 7 } };

    private static final float[][] NORMALS = {
        { 0F, -1F, 0F },
        { 0F, 1F, 0F },
        { -1F, 0F, 0F },
        { 0F, 0F, -1F },
        { 1F, 0F, 0F },
        { 0F, 0F, 1F } };

    private PowerArmorRiderMesh() {}

    public static List<Segment> segments(String bone) {
        return BY_BONE.getOrDefault(bone, List.of());
    }

    public static List<Segment> firstPerson(HumanoidArm side) {
        return segments(side == HumanoidArm.RIGHT ? "first_person_right" : "first_person_left");
    }

    public static void emit(
        PoseStack.Pose pose,
        VertexConsumer consumer,
        Segment segment,
        boolean overlay,
        boolean slim,
        int light,
        int overlayCoords
    ) {
        emit(pose, consumer, segment, overlay, slim, light, overlayCoords, overlay ? segment.part().inflate : 0F, -1);
    }

    public static void emit(
        PoseStack.Pose pose,
        VertexConsumer consumer,
        Segment segment,
        boolean overlay,
        boolean slim,
        int light,
        int overlayCoords,
        float grow,
        int color
    ) {
        var part = segment.part();
        var width = part.arm && slim ? 3 : part.width;
        var minX = segment.minX();
        var maxX = segment.maxX();
        if (part.arm && slim) {
            if (part == Part.RIGHT_ARM) {
                minX += 1F;
            } else {
                maxX -= 1F;
            }
        }
        var x0 = (minX - grow) / 16F;
        var x1 = (maxX + grow) / 16F;
        var y0 = (segment.minY() - grow) / 16F;
        var y1 = (segment.maxY() + grow) / 16F;
        var z0 = (segment.minZ() - grow) / 16F;
        var z1 = (segment.maxZ() + grow) / 16F;
        float[][] corners = {
            { x0, y0, z0 },
            { x1, y0, z0 },
            { x1, y1, z0 },
            { x0, y1, z0 },
            { x0, y0, z1 },
            { x1, y0, z1 },
            { x1, y1, z1 },
            { x0, y1, z1 } };
        var u = overlay ? part.overlayU : part.u;
        var v = overlay ? part.overlayV : part.v;
        var d = part.depth;
        var w = width;
        var sideTop = v + d + segment.rowStart();
        var sideBottom = v + d + segment.rowEnd();
        float[][] uvs = new float[6][];
        uvs[0] = segment.rowStart() == 0
            ? new float[] { u + d, v, u + d + w, v + d }
            : new float[] { u + d, sideTop, u + d + w, sideTop + 1 };
        uvs[1] = segment.rowEnd() == part.height
            ? new float[] { u + d + w, v + d, u + d + w + w, v }
            : new float[] { u + d, sideBottom - 1, u + d + w, sideBottom };
        uvs[2] = new float[] { u, sideTop, u + d, sideBottom };
        uvs[3] = new float[] { u + d, sideTop, u + d + w, sideBottom };
        uvs[4] = new float[] { u + d + w, sideTop, u + d + w + d, sideBottom };
        uvs[5] = new float[] { u + d + w + d, sideTop, u + d + w + d + w, sideBottom };
        for (var face = 0; face < 6; face++) {
            var uv = uvs[face];
            float[][] corner = {
                { uv[2], uv[1] },
                { uv[0], uv[1] },
                { uv[0], uv[3] },
                { uv[2], uv[3] } };
            var normal = NORMALS[face];
            for (var i = 0; i < 4; i++) {
                var c = corners[FACES[face][i]];
                consumer.addVertex(pose, c[0], c[1], c[2])
                    .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, (color >>> 24) & 255)
                    .setUv(corner[i][0] / 64F, corner[i][1] / 64F)
                    .setOverlay(overlayCoords)
                    .setLight(light)
                    .setNormal(pose, normal[0], normal[1], normal[2]);
            }
        }
    }
}
