package mod.azure.atomicdawn.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.network.LaserBeamPayload;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class LaserBeamRenderer {

    private static final int LIFETIME = 4;

    private static final int LIMIT = 256;

    private static final List<Beam> BEAMS = new ArrayList<>();

    private static ClientLevel level;

    private static final List<MuzzleSample> MUZZLES = new ArrayList<>();

    private record MuzzleSample(
        ItemStack stack,
        boolean firstPerson,
        Vec3 position,
        long tick,
        int ownerId
    ) {}

    private record HeldWeapon(
        int ownerId,
        long tick
    ) {}

    private static final Map<ItemStack, HeldWeapon> OWNERS = new IdentityHashMap<>();

    public static void registerHeldWeapon(LivingEntity owner, ItemStack stack) {
        var current = Minecraft.getInstance().level;
        if (current != null && owner != null && stack == owner.getMainHandItem()) {
            OWNERS.put(stack, new HeldWeapon(owner.getId(), current.getGameTime()));
        }
    }

    public static void registerHeldWeapon(int ownerId, ItemStack stack) {
        var current = Minecraft.getInstance().level;
        if (current != null && !stack.isEmpty()) {
            OWNERS.put(stack, new HeldWeapon(ownerId, current.getGameTime()));
        }
    }

    public static void captureMuzzle(ItemStack stack, boolean firstPerson, Vec3 position) {
        var minecraft = Minecraft.getInstance();
        var current = minecraft.level;
        if (current == null) {
            return;
        }
        if (level != current) {
            BEAMS.clear();
            MUZZLES.clear();
            OWNERS.clear();
            level = current;
        }
        int ownerId = -1;
        if (firstPerson && minecraft.player != null) {
            ownerId = minecraft.player.getId();
        } else {
            var owner = OWNERS.get(stack);
            if (owner != null) {
                ownerId = owner.ownerId();
            }
        }
        final int id = ownerId;
        MUZZLES.removeIf(
            sample -> sample.stack() == stack && sample.firstPerson() == firstPerson
                && sample.ownerId() == id
        );
        if (MUZZLES.size() >= LIMIT) {
            MUZZLES.removeFirst();
        }
        MUZZLES.add(new MuzzleSample(stack, firstPerson, position, current.getGameTime(), id));
    }

    private static Vec3 muzzle(LaserBeamPayload data) {
        var minecraft = Minecraft.getInstance();
        if (!(level.getEntity(data.shooterId()) instanceof LivingEntity shooter)) {
            return null;
        }
        boolean first = shooter == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
        var stack = shooter.getMainHandItem();
        for (int i = MUZZLES.size() - 1; i >= 0; i--) {
            var sample = MUZZLES.get(i);
            if (sample.firstPerson() != first || level.getGameTime() - sample.tick() > 2) {
                continue;
            }
            if (sample.ownerId() == shooter.getId() || (sample.ownerId() == -1 && sample.stack() == stack)) {
                return sample.position();
            }
        }
        return null;
    }

    private static final class Beam {

        private final LaserBeamPayload payload;

        private final long born;

        private long visibleSince = -1;

        private Beam(LaserBeamPayload payload, long born) {
            this.payload = payload;
            this.born = born;
        }

        private LaserBeamPayload payload() {
            return payload;
        }

        private long born() {
            return born;
        }
    }

    private LaserBeamRenderer() {}

    public static void add(LaserBeamPayload payload) {
        var current = Minecraft.getInstance().level;
        if (current == null) {
            return;
        }
        if (level != current) {
            BEAMS.clear();
            MUZZLES.clear();
            OWNERS.clear();
            level = current;
        }
        if (BEAMS.size() >= LIMIT) {
            BEAMS.removeFirst();
        }
        BEAMS.add(new Beam(payload, current.getGameTime()));
        var origin = muzzle(payload);
        DynamicLights.beam(origin == null ? payload.start() : origin, payload.end(), payload.color());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var current = Minecraft.getInstance().level;
        if (current == null || current != level) {
            BEAMS.clear();
            MUZZLES.clear();
            OWNERS.clear();
            level = current;
            return;
        }
        MUZZLES.removeIf(sample -> current.getGameTime() - sample.tick() > 2);
        OWNERS.values().removeIf(owner -> current.getGameTime() - owner.tick() > 2);
        BEAMS.removeIf(
            beam -> beam.visibleSince >= 0
                ? current.getGameTime() - beam.visibleSince >= LIFETIME
                : current.getGameTime() - beam.born() >= LIFETIME
        );
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        BEAMS.clear();
        MUZZLES.clear();
        OWNERS.clear();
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
        var texture = AtomicDawn.id("textures/misc/camp_white.png");
        var glowType = RenderTypes.entityTranslucentEmissive(texture);
        var coreType = RenderTypes.entityTranslucent(texture);
        for (var beam : BEAMS) {
            var data = beam.payload();
            var origin = muzzle(data);
            if (origin == null) {
                continue;
            }
            if (beam.visibleSince < 0) {
                beam.visibleSince = level.getGameTime();
            }
            float age = Math.max(0F, state.gameTime - beam.visibleSince + state.worldPartialTicks);
            float fade = Math.clamp(1F - age / LIFETIME, 0F, 1F);
            if (fade <= 0F) {
                continue;
            }
            var delta = data.end().subtract(origin);
            if (delta.lengthSqr() < 0.0001) {
                continue;
            }
            var axis = delta.normalize();
            var reference = Math.abs(axis.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            var u = axis.cross(reference).normalize();
            var v = axis.cross(u).normalize();
            float width = Math.clamp(data.size() * 0.09F, 0.025F, 0.18F);
            int red = data.color() >> 16 & 255;
            int green = data.color() >> 8 & 255;
            int blue = data.color() & 255;
            float coreWidth = width * (0.35F + 0.65F * fade);
            pose.pushPose();
            var start = origin.subtract(camera);
            pose.translate(start.x, start.y, start.z);
            collector.submitCustomGeometry(
                pose,
                glowType,
                (transform, consumer) -> tube(
                    consumer,
                    transform,
                    delta,
                    u,
                    v,
                    width * 2.0F,
                    red,
                    green,
                    blue,
                    Math.round(75 * fade)
                )
            );
            collector.submitCustomGeometry(pose, coreType, (transform, consumer) -> {
                tube(consumer, transform, delta, u, v, coreWidth, red, green, blue, 235);
                tube(
                    consumer,
                    transform,
                    delta,
                    u,
                    v,
                    coreWidth * 0.38F,
                    (red + 765) / 4,
                    (green + 765) / 4,
                    (blue + 765) / 4,
                    255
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
