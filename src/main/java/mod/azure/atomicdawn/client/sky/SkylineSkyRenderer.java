package mod.azure.atomicdawn.client.sky;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.network.SkylineStormPayload;
import mod.azure.atomicdawn.worldgen.ADBiomes;
import mod.azure.atomicdawn.worldgen.SkylineStormSites;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class SkylineSkyRenderer {

    private static final float FADE_PER_TICK = 1F / 60F;

    private static final int RINGS = 32;

    private static final int SEGMENTS = 96;

    private static final double CLOUD_HEIGHT = 192.33;

    private static final double CEILING_GAP = 8.0;

    private static final float EDGE_FADE_START = 0.5F;

    private static final float MIN_RADIUS = 96F;

    private static final float MAX_RADIUS = 768F;

    private static final float MAX_DOME_RADIUS = 384F;

    private static float strength;

    private static float previousStrength;

    private static float localStrength;

    private static float previousLocalStrength;

    private static ClientLevel sampledLevel;

    private static @Nullable SkylineStormSites.Site site;

    private static @Nullable SkylineStormSites.Site pendingSite;

    private static boolean swapPending;

    private static double ceiling = Double.NaN;

    private SkylineSkyRenderer() {}

    public static double ceiling() {
        return ceiling;
    }

    public static void onSite(SkylineStormPayload payload) {
        var incoming = payload.present()
            ? new SkylineStormSites.Site(payload.x(), payload.z(), payload.radius())
            : null;
        if (swapPending ? Objects.equals(incoming, pendingSite) : Objects.equals(incoming, site)) {
            return;
        }
        if (site == null || strength <= 0F) {
            site = incoming;
            pendingSite = null;
            swapPending = false;
            return;
        }
        pendingSite = incoming;
        swapPending = true;
    }

    private static double stormY(ClientLevel level) {
        return CLOUD_HEIGHT;
    }

    private static RenderType type(Identifier texture) {
        return RenderTypes.eyes(texture);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        previousStrength = strength;
        previousLocalStrength = localStrength;
        if (sampledLevel != minecraft.level) {
            sampledLevel = minecraft.level;
            strength = 0F;
            previousStrength = 0F;
            localStrength = 0F;
            previousLocalStrength = 0F;
            ceiling = Double.NaN;
        }
        if (swapPending && strength <= 0F) {
            site = pendingSite;
            pendingSite = null;
            swapPending = false;
        }
        var target = 0F;
        var localTarget = 0F;
        if (minecraft.level != null && AtomicDawn.CONFIG.client.effects.skyline.SKYLINE_SKY) {
            var camera = minecraft.gameRenderer.mainCamera();
            var stormY = stormY(minecraft.level);
            ceiling = stormY - CEILING_GAP;
            if (site != null && !swapPending) {
                target = 1F;
            }
            if (
                camera.position().y < ceiling
                    && ADWorldgenUtil.biomeIs(minecraft.level, camera.blockPosition(), ADBiomes.SKYLINE_VALLEY)
            ) {
                localTarget = 1F;
            }
        } else {
            ceiling = Double.NaN;
        }
        strength = approach(strength, target);
        localStrength = approach(localStrength, localTarget);
        if (strength > 0F) {
            SkylineVortexTextures.ready();
        }
    }

    private static float approach(float value, float target) {
        return value < target ? Math.min(target, value + FADE_PER_TICK) : Math.max(target, value - FADE_PER_TICK);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        strength = 0F;
        previousStrength = 0F;
        localStrength = 0F;
        previousLocalStrength = 0F;
        sampledLevel = null;
        ceiling = Double.NaN;
        site = null;
        pendingSite = null;
        swapPending = false;
        SkylineVortexTextures.release();
    }

    @SubscribeEvent
    public static void onExtractSky(ExtractLevelRenderStateEvent event) {
        var partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var fade = Math.clamp(Mth.lerp(partialTick, previousLocalStrength, localStrength), 0F, 1F);
        if (fade <= 0F) {
            return;
        }
        var state = event.getRenderState();
        var color = state.cloudColor;
        var alpha = Math.round((color >>> 24) * (1F - fade));
        state.cloudColor = alpha == 0 ? 0 : (color & 0x00FFFFFF) | (alpha << 24);
    }

    @SubscribeEvent
    public static void onSubmitSky(SubmitCustomGeometryEvent event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var current = site;
        if (level == null || current == null) {
            return;
        }

        var partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var stormY = stormY(level);
        var fade = Mth.lerp(partialTick, previousStrength, strength);
        if (fade <= 0.001F || !SkylineVortexTextures.ready()) {
            return;
        }

        var radius = Math.clamp(current.radius() * 1.15F, MIN_RADIUS, MAX_RADIUS);
        var height = 48F * (float) Math.sqrt(Math.min(radius, MAX_DOME_RADIUS) / 72F);
        var time = (level.getGameTime() + partialTick)
            * AtomicDawn.CONFIG.client.effects.skyline.SKYLINE_SKY_SPIN;
        var flash = 1F + 0.45F * level.getThunderLevel(partialTick);

        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(current.x() - camera.x, stormY - height - camera.y, current.z() - camera.z);

        var collector = event.getSubmitNodeCollector();
        var vortexRotation = (float) (time * 0.0007F);
        var innerRotation = (float) (-time * 0.0013F);
        var outerRotation = (float) (time * 0.0017F + 1.9F);
        var below = camera.y < stormY;
        collector.submitCustomGeometry(
            pose,
            type(SkylineVortexTextures.STORM),
            (transform, consumer) -> {
                if (below) {
                    drawDisk(
                        consumer,
                        transform,
                        height,
                        radius,
                        SkylineVortexTextures.VORTEX_U,
                        vortexRotation,
                        fade,
                        flash
                    );
                    drawDisk(
                        consumer,
                        transform,
                        height * 0.985F,
                        radius * 0.985F,
                        SkylineVortexTextures.WISPS_U,
                        outerRotation,
                        fade * 0.35F,
                        flash * 0.85F
                    );
                    drawDisk(
                        consumer,
                        transform,
                        height * 0.94F,
                        radius * 0.96F,
                        SkylineVortexTextures.WISPS_U,
                        innerRotation,
                        fade * 0.67F,
                        flash
                    );
                } else {
                    drawDisk(
                        consumer,
                        transform,
                        height * 0.94F,
                        radius * 0.96F,
                        SkylineVortexTextures.WISPS_U,
                        innerRotation,
                        fade * 0.67F,
                        flash
                    );
                    drawDisk(
                        consumer,
                        transform,
                        height * 0.985F,
                        radius * 0.985F,
                        SkylineVortexTextures.WISPS_U,
                        outerRotation,
                        fade * 0.35F,
                        flash * 0.85F
                    );
                    drawDisk(
                        consumer,
                        transform,
                        height,
                        radius,
                        SkylineVortexTextures.VORTEX_U,
                        vortexRotation,
                        fade,
                        flash
                    );
                }
            }
        );

        var lightningTime = level.getGameTime() + partialTick;
        var phase = lightningTime % 109F;
        if (phase < 8F) {
            var strikeAlpha = fade * (phase < 2F ? 1F : phase < 4F ? 0.12F : (8F - phase) / 4F);
            var scale = Math.min(radius, MAX_DOME_RADIUS) / 72F;
            collector.submitCustomGeometry(
                pose,
                type(SkylineVortexTextures.HAZE),
                (transform, consumer) -> drawLightning(consumer, transform, lightningTime, strikeAlpha, scale)
            );
        }

        pose.popPose();
    }

    private static void drawDisk(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        float height,
        float radius,
        float uOffset,
        float rotation,
        float alpha,
        float brightness
    ) {
        var shade = Math.min(255, Math.round(255 * brightness));
        var base = 255 * Math.clamp(alpha, 0F, 1F);
        for (var ring = 0; ring < RINGS; ring++) {
            var r0 = ring / (float) RINGS;
            var r1 = (ring + 1) / (float) RINGS;
            var inner = Math.round(base * edgeFade(r0));
            var outer = Math.round(base * edgeFade(r1));
            if (inner == 0 && outer == 0) {
                continue;
            }
            for (var segment = 0; segment < SEGMENTS; segment++) {
                var a0 = segment / (float) SEGMENTS * Mth.TWO_PI;
                var a1 = (segment + 1) / (float) SEGMENTS * Mth.TWO_PI;
                diskVertex(consumer, pose, height, radius, uOffset, r0, a0, rotation, shade, inner);
                diskVertex(consumer, pose, height, radius, uOffset, r1, a0, rotation, shade, outer);
                diskVertex(consumer, pose, height, radius, uOffset, r1, a1, rotation, shade, outer);
                diskVertex(consumer, pose, height, radius, uOffset, r0, a1, rotation, shade, inner);
            }
        }
    }

    private static void diskVertex(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        float height,
        float radius,
        float uOffset,
        float r,
        float angle,
        float rotation,
        int shade,
        int alpha
    ) {
        var x = Mth.cos(angle) * r * radius;
        var z = Mth.sin(angle) * r * radius;
        var u = uOffset + 0.25F + 0.25F * r * Mth.cos(angle + rotation);
        var v = 0.5F + 0.5F * r * Mth.sin(angle + rotation);
        var dip = r * r * height * 0.2F;
        vertex(consumer, pose, x, height - dip, z, u, v, shade, shade, shade, alpha);
    }

    private static float edgeFade(float r) {
        return 1F - smooth(Math.clamp((r - EDGE_FADE_START) / (1F - EDGE_FADE_START), 0F, 1F));
    }

    private static float smooth(float t) {
        return t * t * (3F - 2F * t);
    }

    private static void drawLightning(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        float time,
        float alpha,
        float scale
    ) {
        var cycle = (int) (time / 109F);
        var angle = cycle * 2.39996F;
        var startRadius = (15F + (cycle & 3) * 3F) * scale;
        var endRadius = startRadius + 25F * scale;
        var x0 = Mth.cos(angle) * startRadius;
        var z0 = Mth.sin(angle) * startRadius;
        var x1 = Mth.cos(angle + 0.45F) * endRadius;
        var z1 = Mth.sin(angle + 0.45F) * endRadius;
        var y = 36F * (float) Math.sqrt(scale);
        lightningPath(consumer, pose, x0, z0, x1, z1, y, 2.4F, 107, 65, 210, alpha * 0.38F, cycle);
        lightningPath(consumer, pose, x0, z0, x1, z1, y - 0.06F, 0.68F, 217, 174, 255, alpha, cycle);
        var bx = (x0 + x1) * 0.5F;
        var bz = (z0 + z1) * 0.5F;
        lightningPath(
            consumer,
            pose,
            bx,
            bz,
            bx + Mth.cos(angle + 1.3F) * 15F * scale,
            bz + Mth.sin(angle + 1.3F) * 15F * scale,
            y - 0.12F,
            0.48F,
            177,
            120,
            255,
            alpha * 0.7F,
            cycle + 17
        );
    }

    private static void lightningPath(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        float startX,
        float startZ,
        float endX,
        float endZ,
        float height,
        float width,
        int red,
        int green,
        int blue,
        float alpha,
        int seed
    ) {
        final int steps = 11;
        var prevX = startX;
        var prevZ = startZ;
        for (int i = 1; i <= steps; i++) {
            var t = i / (float) steps;
            var jitter = Mth.sin(t * Mth.PI) * 2.1F;
            var x = Mth.lerp(t, startX, endX) + jitter * Mth.sin(seed * 7.1F + i * 3.7F);
            var z = Mth.lerp(t, startZ, endZ) + jitter * Mth.cos(seed * 3.9F + i * 5.2F);
            var dx = x - prevX;
            var dz = z - prevZ;
            var inv = Mth.invSqrt(dx * dx + dz * dz + 0.00001F) * width * 0.5F;
            var nx = -dz * inv;
            var nz = dx * inv;
            var a = Math.round(255 * Math.clamp(alpha, 0F, 1F));
            vertex(consumer, pose, prevX - nx, height, prevZ - nz, 0F, 0F, red, green, blue, a);
            vertex(consumer, pose, x - nx, height, z - nz, 1F, 0F, red, green, blue, a);
            vertex(consumer, pose, x + nx, height, z + nz, 1F, 0F, red, green, blue, a);
            vertex(consumer, pose, prevX + nx, height, prevZ + nz, 0F, 0F, red, green, blue, a);
            prevX = x;
            prevZ = z;
        }
    }

    private static void vertex(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        float x,
        float y,
        float z,
        float u,
        float v,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        consumer.addVertex(pose, x, y, z)
            .setColor(red, green, blue, alpha)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0x00F000F0)
            .setNormal(pose, 0F, -1F, 0F);
    }
}
