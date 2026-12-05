package mod.azure.atomicdawn.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.network.LaserBeamPayload;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class LaserBeamRenderer {

    private static final int LIFETIME = 4;

    private static final int LIMIT = 256;

    private static final List<Beam> BEAMS = new ArrayList<>();

    private static ClientLevel level;

    private record Beam(
        LaserBeamPayload payload,
        long born
    ) {}

    private LaserBeamRenderer() {}

    public static void add(LaserBeamPayload payload) {
        var current = Minecraft.getInstance().level;
        if (current == null) {
            return;
        }
        if (level != current) {
            BEAMS.clear();
            level = current;
        }
        if (BEAMS.size() >= LIMIT) {
            BEAMS.removeFirst();
        }
        BEAMS.add(new Beam(payload, current.getGameTime()));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var current = Minecraft.getInstance().level;
        if (current == null || current != level) {
            BEAMS.clear();
            level = current;
            return;
        }
        BEAMS.removeIf(beam -> current.getGameTime() - beam.born() >= LIFETIME);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        BEAMS.clear();
        level = null;
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        if (level == null || level != Minecraft.getInstance().level || BEAMS.isEmpty()) {
            return;
        }
        var state = event.getLevelRenderState();
        var camera = state.cameraRenderState.pos;
        var pose = event.getPoseStack();
        var collector = event.getSubmitNodeCollector();
        var type = RenderTypes.entityTranslucent(AtomicDawn.id("textures/misc/camp_white.png"));
        for (var beam : BEAMS) {
            var data = beam.payload();
            float age = Math.max(0F, state.gameTime - beam.born() + state.worldPartialTicks);
            float fade = Math.clamp(1F - age / LIFETIME, 0F, 1F);
            if (fade <= 0F) {
                continue;
            }
            var delta = data.end().subtract(data.start());
            var axis = delta.normalize();
            var reference = Math.abs(axis.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            var u = axis.cross(reference).normalize();
            var v = axis.cross(u).normalize();
            float width = Math.clamp(data.size() * 0.09F, 0.025F, 0.18F);
            int red = data.color() >> 16 & 255;
            int green = data.color() >> 8 & 255;
            int blue = data.color() & 255;
            pose.pushPose();
            var start = data.start().subtract(camera);
            pose.translate(start.x, start.y, start.z);
            collector.submitCustomGeometry(pose, type, (transform, consumer) -> {
                tube(consumer, transform, delta, u, v, width * 2.0F, red, green, blue, Math.round(75 * fade));
                tube(consumer, transform, delta, u, v, width, red, green, blue, Math.round(220 * fade));
                tube(
                    consumer,
                    transform,
                    delta,
                    u,
                    v,
                    width * 0.38F,
                    (red + 765) / 4,
                    (green + 765) / 4,
                    (blue + 765) / 4,
                    Math.round(255 * fade)
                );
            });
            pose.popPose();
        }
    }

    private static void tube(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        Vec3 end,
        Vec3 u,
        Vec3 v,
        float radius,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            double b = (i + 1) * Math.PI / 4;
            var p = u.scale(Math.cos(a) * radius).add(v.scale(Math.sin(a) * radius));
            var q = u.scale(Math.cos(b) * radius).add(v.scale(Math.sin(b) * radius));
            var normal = p.add(q).normalize();
            vertex(consumer, pose, p, normal, red, green, blue, alpha, 0F, 0F);
            vertex(consumer, pose, q, normal, red, green, blue, alpha, 1F, 0F);
            vertex(consumer, pose, end.add(q), normal, red, green, blue, alpha, 1F, 1F);
            vertex(consumer, pose, end.add(p), normal, red, green, blue, alpha, 0F, 1F);
        }
    }

    private static void vertex(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        Vec3 point,
        Vec3 normal,
        int red,
        int green,
        int blue,
        int alpha,
        float u,
        float v
    ) {
        consumer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
            .setColor(red, green, blue, alpha)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0x00F000F0)
            .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
