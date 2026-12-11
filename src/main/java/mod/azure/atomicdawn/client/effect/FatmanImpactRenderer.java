package mod.azure.atomicdawn.client.effect;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;

final class FatmanImpactRenderer {

    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static ResourceManager loadedResources;

    private static List<List<Sprite>> frames = List.of();

    private record Sprite(
        boolean ground,
        Vec3 center,
        float width,
        float height,
        float u0,
        float v0,
        float u1,
        float v1
    ) {}

    private record Quad(
        Sprite sprite,
        Vec3 center,
        Vec3 right,
        Vec3 up,
        Vec3 normal,
        double distance
    ) {}

    private FatmanImpactRenderer() {}

    private static void load() {
        var resources = Minecraft.getInstance().getResourceManager();
        if (loadedResources == resources) {
            return;
        }
        loadedResources = resources;
        frames = List.of();
        try (
            var reader = resources.getResource(AtomicDawn.id("effects/fatman_impact.json")).orElseThrow().openAsReader()
        ) {
            var result = new ArrayList<List<Sprite>>();
            for (var frame : JsonParser.parseReader(reader).getAsJsonArray()) {
                var sprites = createSprites(frame);
                result.add(List.copyOf(sprites));
            }
            frames = List.copyOf(result);
        } catch (Exception exception) {
            com.mojang.logging.LogUtils.getLogger().error("Unable to load Fatman impact animation", exception);
        }
    }

    private static @NonNull ArrayList<Sprite> createSprites(JsonElement frame) {
        var sprites = new ArrayList<Sprite>();
        for (var entry : frame.getAsJsonArray()) {
            var row = entry.getAsJsonArray();
            sprites.add(
                new Sprite(
                    row.get(0).getAsInt() == 1,
                    new Vec3(row.get(1).getAsDouble(), row.get(2).getAsDouble(), row.get(3).getAsDouble()),
                    row.get(4).getAsFloat(),
                    row.get(5).getAsFloat(),
                    row.get(6).getAsFloat() / 512F,
                    row.get(7).getAsFloat() / 512F,
                    row.get(8).getAsFloat() / 512F,
                    row.get(9).getAsFloat() / 512F
                )
            );
        }
        return sprites;
    }

    static void submit(SubmitCustomGeometryEvent event, Vec3 origin, float radius, int age) {
        load();
        var state = event.getLevelRenderState();
        var partial = Minecraft.getInstance().isPaused() ? 0F : state.worldPartialTicks;
        int index = Math.max(0, (int) ((age + partial) * 2F));
        if (index >= frames.size()) {
            return;
        }
        var camera = state.cameraRenderState.pos;
        var scale = radius * 2.8F / 143.146F;
        var quads = new ArrayList<Quad>();
        for (var sprite : frames.get(index)) {
            var center = sprite.center().scale(scale);
            var toCamera = camera.subtract(origin.add(center));
            var normal = toCamera.lengthSqr() < 0.000001 ? new Vec3(0, 0, 1) : toCamera.normalize();
            var right = UP.cross(normal).normalize();
            if (right.lengthSqr() < 0.000001) {
                right = new Vec3(1, 0, 0);
            }
            var up = normal.cross(right).normalize();
            if (sprite.ground()) {
                normal = UP;
                right = new Vec3(1, 0, 0);
                up = new Vec3(0, 0, -1);
            }
            quads.add(
                new Quad(
                    sprite,
                    center,
                    right.scale(sprite.width() * scale * 0.5),
                    up.scale(sprite.height() * scale * 0.5),
                    normal,
                    toCamera.lengthSqr()
                )
            );
        }
        quads.sort(Comparator.comparingDouble(Quad::distance).reversed());
        var pose = event.getPoseStack();
        pose.pushPose();
        var offset = origin.subtract(camera);
        pose.translate(offset.x, offset.y, offset.z);
        event.getSubmitNodeCollector()
            .submitCustomGeometry(
                pose,
                RenderTypes.entityTranslucentEmissive(AtomicDawn.id("textures/effect/fatman_impact.png")),
                (transform, consumer) -> {
                    for (var quad : quads) {
                        draw(consumer, transform, quad);
                    }
                }
            );
        pose.popPose();
    }

    private static void draw(VertexConsumer consumer, PoseStack.Pose pose, Quad quad) {
        var sprite = quad.sprite();
        var center = quad.center();
        var right = quad.right();
        var up = quad.up();
        var normal = quad.normal();
        vertex(consumer, pose, center.subtract(right).subtract(up), normal, sprite.u0(), sprite.v1());
        vertex(consumer, pose, center.add(right).subtract(up), normal, sprite.u1(), sprite.v1());
        vertex(consumer, pose, center.add(right).add(up), normal, sprite.u1(), sprite.v0());
        vertex(consumer, pose, center.subtract(right).add(up), normal, sprite.u0(), sprite.v0());
    }

    private static void vertex(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        Vec3 point,
        Vec3 normal,
        float u,
        float v
    ) {
        consumer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0x00F000F0)
            .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
