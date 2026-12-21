package mod.azure.atomicdawn.client.effect;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.network.DynamicLightPayload;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class DynamicLights {

    private static final int MAX_SOURCES = 96;

    private static final int MAX_FLASHES = 192;

    private static final Map<Integer, Timed> FOLLOWING = new HashMap<>();

    private static final List<Timed> FLASHES = new ArrayList<>();

    private static ClientLevel level;

    private static volatile Frame frame = new Frame(null, new Long2ByteOpenHashMap(), List.of());

    private static volatile boolean meshLighting;

    private record Timed(
        DynamicLightPayload payload,
        long expires
    ) {}

    record Source(
        BlockPos pos,
        int strength,
        int color
    ) {}

    private record Node(
        BlockPos pos,
        int strength
    ) {}

    private record Frame(
        Object engine,
        Long2ByteOpenHashMap light,
        List<Source> sources
    ) {}

    private DynamicLights() {}

    private static ClientLevel current() {
        var current = Minecraft.getInstance().level;
        if (level != current) {
            RgbLightVolume.clear();
            FOLLOWING.clear();
            FLASHES.clear();
            frame = new Frame(null, new Long2ByteOpenHashMap(), List.of());
            level = current;
        }
        return current;
    }

    public static void accept(DynamicLightPayload payload) {
        var current = current();
        if (current == null) {
            return;
        }
        if (payload.entityId() >= 0) {
            if (payload.strength() <= 0) {
                FOLLOWING.remove(payload.entityId());
            } else {
                FOLLOWING.put(payload.entityId(), new Timed(payload, current.getGameTime() + payload.duration()));
            }
        } else if (payload.strength() > 0) {
            if (FLASHES.size() >= MAX_FLASHES) {
                FLASHES.removeFirst();
            }
            FLASHES.add(new Timed(payload, current.getGameTime() + payload.duration()));
        }
    }

    public static void beam(Vec3 start, Vec3 end, int color) {
        int steps = Math.clamp((int) Math.ceil(start.distanceTo(end) / 4D), 1, 32);
        for (int i = 0; i <= steps; i++) {
            accept(new DynamicLightPayload(-1, start.lerp(end, i / (double) steps * 0.999), 12, 4, color & 0xFFFFFF));
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var current = current();
        if (current == null) {
            return;
        }
        var mesh = !LightingBackend.sodiumRgb() || IrisCompat.shaderPackInUse();
        if (mesh != meshLighting) {
            meshLighting = mesh;
            markDirty(frame.light());
        }
        long now = current.getGameTime();
        FOLLOWING.values().removeIf(entry -> entry.expires() <= now);
        FLASHES.removeIf(entry -> entry.expires() <= now);
        var sources = new ArrayList<Source>();
        for (var entry : FOLLOWING.values()) {
            var payload = entry.payload();
            var entity = current.getEntity(payload.entityId());
            if (entity != null && entity.isAlive()) {
                sources.add(
                    new Source(
                        BlockPos.containing(entity.getEyePosition()),
                        Math.clamp(payload.strength(), 1, 15),
                        payload.color()
                    )
                );
            }
        }
        for (var entry : FLASHES) {
            var payload = entry.payload();
            sources.add(
                new Source(
                    BlockPos.containing(payload.position()),
                    Math.clamp(payload.strength(), 1, 15),
                    payload.color()
                )
            );
        }
        for (var entity : current.entitiesForRendering()) {
            if (
                entity instanceof PowerArmorEntity armor && armor.isJetpackActive() && armor.isAlive() && !armor
                    .onGround() && !armor.isTransitioning()
            ) {
                var forward = Vec3.directionFromRotation(0F, armor.yBodyRot);
                var exhaust = armor.position().add(0, 1.1, 0).add(forward.scale(-0.7));
                sources.add(new Source(BlockPos.containing(exhaust), 13, 0xFFAB45));
            }
        }
        var player = Minecraft.getInstance().player;
        if (player != null) {
            var eye = player.getEyePosition();
            sources.sort(Comparator.comparingDouble(source -> Vec3.atCenterOf(source.pos()).distanceToSqr(eye)));
        }
        var selected = LightingBackend.disabled()
            ? List.<Source>of()
            : sources.stream().distinct().limit(MAX_SOURCES).toList();
        var old = frame;
        if (
            selected.equals(old.sources()) && (selected.isEmpty() || now % 5 != 0) && old.engine() == current
                .getLightEngine()
                .getLayerListener(LightLayer.BLOCK) && !RgbLightVolume.needsUpdate(current)
        ) {
            return;
        }
        RgbLightVolume.update(current, selected);
        var light = LightingBackend.nativeRgb() ? new Long2ByteOpenHashMap() : propagate(current, selected);
        frame = new Frame(current.getLightEngine().getLayerListener(LightLayer.BLOCK), light, selected);
        var dirty = new LongOpenHashSet();
        for (var entry : old.light().long2ByteEntrySet()) {
            if (light.get(entry.getLongKey()) != entry.getByteValue()) {
                dirty.add(SectionPos.asLong(BlockPos.of(entry.getLongKey())));
            }
        }
        for (var entry : light.long2ByteEntrySet()) {
            if (old.light().get(entry.getLongKey()) != entry.getByteValue()) {
                dirty.add(SectionPos.asLong(BlockPos.of(entry.getLongKey())));
            }
        }
        for (long section : dirty) {
            var pos = SectionPos.of(section);
            Minecraft.getInstance().levelExtractor.setSectionDirtyWithNeighbors(pos.x(), pos.y(), pos.z());
        }
    }

    static Long2ByteOpenHashMap propagate(ClientLevel level, List<Source> sources) {
        var light = new Long2ByteOpenHashMap();
        var queue = new ArrayDeque<Node>();
        for (var source : sources) {
            if (level.hasChunkAt(source.pos()) && level.isInWorldBounds(source.pos())) {
                offer(light, queue, source.pos(), source.strength());
            }
        }
        while (!queue.isEmpty()) {
            var node = queue.removeFirst();
            if (node.strength() <= 1 || light.get(node.pos().asLong()) != node.strength()) {
                continue;
            }
            var from = level.getBlockState(node.pos());
            for (var direction : Direction.values()) {
                var pos = node.pos().relative(direction);
                if (
                    !level.isInWorldBounds(pos) || !level.hasChunkAt(pos) || light.get(pos.asLong()) >= node.strength()
                        - 1
                ) {
                    continue;
                }
                var to = level.getBlockState(pos);
                int loss = Math.max(1, LightEngine.getLightDampeningInto(from, to, direction, to.getLightDampening()));
                int strength = node.strength() - loss;
                if (strength > 0) {
                    offer(light, queue, pos, strength);
                }
            }
        }
        return light;
    }

    private static void offer(Long2ByteOpenHashMap light, ArrayDeque<Node> queue, BlockPos pos, int strength) {
        if (strength > light.get(pos.asLong())) {
            light.put(pos.asLong(), (byte) strength);
            queue.addLast(new Node(pos, strength));
        }
    }

    public static int sampleMesh(ClientLevel level, BlockPos pos, int original) {
        var current = frame;
        if (
            !meshLighting || current.light().isEmpty() || current.engine() != level.getLightEngine()
                .getLayerListener(LightLayer.BLOCK)
        ) {
            return original;
        }
        return Math.max(original, current.light().get(pos.asLong()));
    }

    private static void markDirty(Long2ByteOpenHashMap light) {
        var sections = new LongOpenHashSet();
        for (long key : light.keySet()) {
            sections.add(SectionPos.asLong(BlockPos.of(key)));
        }
        for (long section : sections) {
            var pos = SectionPos.of(section);
            Minecraft.getInstance().levelExtractor.setSectionDirtyWithNeighbors(pos.x(), pos.y(), pos.z());
        }
    }

    public static int sample(Object engine, BlockPos pos, int original) {
        var current = frame;
        return current.engine() == engine ? Math.max(original, current.light().get(pos.asLong())) : original;
    }

    public static boolean hasColoredEmitters() {
        return LightingBackend.coloredLight() && Minecraft.getInstance().level != null
            && Minecraft.getInstance().level == level && !frame.sources().isEmpty();
    }

    static List<Source> shaderSources() {
        var currentLevel = Minecraft.getInstance().level;
        return currentLevel == null || currentLevel != level ? List.of() : frame.sources();
    }

    public static int[] appendColored(int[] original) {
        var current = frame.sources();
        var currentLevel = Minecraft.getInstance().level;
        if (!LightingBackend.coloredLight() || currentLevel == null || currentLevel != level || current.isEmpty()) {
            return original;
        }
        var result = Arrays.copyOf(original, original.length + current.size() * 5);
        int index = original.length;
        for (var source : current) {
            result[index++] = source.pos().getX();
            result[index++] = source.pos().getY();
            result[index++] = source.pos().getZ();
            result[index++] = 256 | source.strength();
            result[index++] = source.color() & 0xFFFFFF;
        }
        return result;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        RgbLightVolume.clear();
        FOLLOWING.clear();
        FLASHES.clear();
        level = null;
        frame = new Frame(null, new Long2ByteOpenHashMap(), List.of());
    }
}
