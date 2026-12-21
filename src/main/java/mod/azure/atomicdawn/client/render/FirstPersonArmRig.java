package mod.azure.atomicdawn.client.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.network.ReloadStatusPayload;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class FirstPersonArmRig {

    private static final String PREFIX = "arm_rigs/";

    private static final Pose DEFAULT = new Pose(
        new Segment(new Point(-1, 0, 1), new Point(-5, -4, 8), 0.7F, 0),
        new Segment(new Point(1, 0, -5), new Point(5, -4, 2), 0.7F, 0)
    );

    private static final FirstPersonArmRig FALLBACK = new FirstPersonArmRig(
        DEFAULT,
        DEFAULT,
        DEFAULT,
        DEFAULT,
        null,
        null,
        Map.of(),
        0F
    );

    private static volatile Map<Identifier, FirstPersonArmRig> profiles = Map.of();

    private final Map<String, List<Frame>> tracks;

    private final Pose hip;

    private final Pose ads;

    private final Pose armorHip;

    private final Pose armorAds;

    private final Pose reload;

    private final Pose armorReload;

    private final float frameYaw;

    private FirstPersonArmRig(
        Pose hip,
        Pose ads,
        Pose armorHip,
        Pose armorAds,
        Pose reload,
        Pose armorReload,
        Map<String, List<Frame>> tracks,
        float frameYaw
    ) {
        this.tracks = tracks;
        this.frameYaw = frameYaw;
        this.hip = hip;
        this.ads = ads;
        this.armorHip = armorHip;
        this.armorAds = armorAds;
        this.reload = reload;
        this.armorReload = armorReload;
    }

    @SubscribeEvent
    public static void register(AddClientReloadListenersEvent event) {
        event.addListener(AtomicDawn.id("arm_rigs"), (ResourceManagerReloadListener) manager -> {
            var loaded = new HashMap<Identifier, FirstPersonArmRig>();
            manager.listResources(PREFIX.substring(0, PREFIX.length() - 1), id -> id.getPath().endsWith(".json"))
                .forEach((id, resource) -> {
                    try (var reader = resource.openAsReader()) {
                        var json = JsonParser.parseReader(reader).getAsJsonObject();
                        var hip = pose(json, "hip", DEFAULT);
                        var ads = pose(json, "ads", hip);
                        var armorHip = pose(json, "power_armor_hip", hip);
                        var armorAds = pose(json, "power_armor_ads", ads);
                        var reload = json.has("reload") ? pose(json, "reload", hip) : null;
                        loaded.put(
                            id.withPath(path -> path.substring(PREFIX.length(), path.length() - 5)),
                            new FirstPersonArmRig(
                                hip,
                                ads,
                                armorHip,
                                armorAds,
                                reload,
                                json.has("power_armor_reload") ? pose(json, "power_armor_reload", armorHip) : reload,
                                tracks(json),
                                number(json, "frame_yaw", 0F)
                            )
                        );
                    } catch (Exception ex) {
                        LogUtils.getLogger().warn("Invalid arm rig {}", id, ex);
                    }
                });
            profiles = Map.copyOf(loaded);
        });
    }

    public static FirstPersonArmRig get(ItemStack stack) {
        return profiles.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), FALLBACK);
    }

    public void applyFrame(PoseStack pose) {
        if (frameYaw != 0F) {
            pose.rotate(Axis.YP.rotationDegrees(frameYaw));
        }
    }

    public Segment sample(HumanoidArm side, boolean aiming, boolean armor) {
        var base = (armor ? (aiming ? armorAds : armorHip) : (aiming ? ads : hip)).side(side);
        var phase = ClientWeaponState.armReloadPhase();
        if (phase != 0) {
            var name = switch (phase) {
                case ReloadStatusPayload.START -> "reload_start";
                case ReloadStatusPayload.INSERT -> "reload_insert";
                case ReloadStatusPayload.END -> "reload_end";
                case ReloadStatusPayload.EMPTY -> "reload_empty";
                default -> "reload";
            };
            var track = tracks.get(name);
            if (track == null && name.equals("reload_empty"))
                track = tracks.get("reload");
            if (track != null)
                return animate(base, side, track, ClientWeaponState.armReloadProgress());
        }
        if (!ClientWeaponState.isReloading()) {
            var track = tracks.get("fire");
            var age = ClientWeaponState.shotAgeSeconds();
            if (track != null && age >= 0 && age <= track.getLast().time) {
                return animate(base, side, track, age);
            }
            return base;
        }
        var progress = ClientWeaponState.reloadProgress();
        var target = armor ? armorReload : reload;
        if (target == null || progress < 0)
            return base;
        return base.lerp(target.side(side), (float) Math.sin(Math.PI * progress));
    }

    private record Frame(
        float time,
        Point right,
        Point left
    ) {

        Point side(HumanoidArm side) {
            return side == HumanoidArm.RIGHT ? right : left;
        }
    }

    private static Map<String, List<Frame>> tracks(JsonObject json) {
        var result = new HashMap<String, List<Frame>>();
        if (!json.has("tracks"))
            return Map.of();
        for (var entry : json.getAsJsonObject("tracks").entrySet()) {
            var frames = new ArrayList<Frame>();
            float previous = -1;
            var zero = new Point(0, 0, 0);
            for (var element : entry.getValue().getAsJsonArray()) {
                var frame = element.getAsJsonObject();
                var time = number(frame, "time", -1);
                if (time < 0 || time <= previous)
                    throw new IllegalArgumentException("Unordered arm track");
                frames.add(new Frame(time, point(frame, "right", zero), point(frame, "left", zero)));
                previous = time;
            }
            if (
                frames.size() < 2 || frames.getFirst().time != 0
                    || (!entry.getKey().equals("fire") && previous != 1)
            ) {
                throw new IllegalArgumentException("Invalid arm track endpoints");
            }
            result.put(entry.getKey(), List.copyOf(frames));
        }
        return Map.copyOf(result);
    }

    private static Segment animate(Segment base, HumanoidArm side, List<Frame> frames, float time) {
        var a = frames.getFirst();
        var offset = a.side(side);
        for (var b : frames.subList(1, frames.size())) {
            if (time <= b.time) {
                var t = Math.clamp((time - a.time) / (b.time - a.time), 0F, 1F);
                offset = a.side(side).lerp(b.side(side), t);
                break;
            }
            a = b;
            offset = b.side(side);
        }
        return new Segment(
            new Point(base.hand.x + offset.x, base.hand.y + offset.y, base.hand.z + offset.z),
            base.shoulder,
            base.width,
            base.roll
        );
    }

    private static Pose pose(JsonObject json, String key, Pose fallback) {
        if (!json.has(key))
            return fallback;
        var value = json.getAsJsonObject(key);
        return new Pose(segment(value, "right", fallback.right), segment(value, "left", fallback.left));
    }

    private static Segment segment(JsonObject json, String key, Segment fallback) {
        if (!json.has(key))
            return fallback;
        var value = json.getAsJsonObject(key);
        var result = new Segment(
            point(value, "hand", fallback.hand),
            point(value, "shoulder", fallback.shoulder),
            number(value, "width", fallback.width),
            number(value, "roll", fallback.roll)
        );
        if (
            result.width < 0.1F || result.width > 2F || result.hand.vector().distance(result.shoulder.vector()) < 0.25F
        ) {
            throw new IllegalArgumentException("Invalid arm dimensions");
        }
        return result;
    }

    private static float number(JsonObject json, String key, float fallback) {
        var value = json.has(key) ? json.get(key).getAsFloat() : fallback;
        if (!Float.isFinite(value) || Math.abs(value) > 360F)
            throw new IllegalArgumentException(key);
        return value;
    }

    private static Point point(JsonObject json, String key, Point fallback) {
        if (!json.has(key))
            return fallback;
        var array = json.getAsJsonArray(key);
        if (array.size() != 3)
            throw new IllegalArgumentException(key);
        var result = new Point(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
        if (!result.vector().isFinite() || result.vector().length() > 128F)
            throw new IllegalArgumentException(key);
        return result;
    }

    private record Pose(
        Segment right,
        Segment left
    ) {

        Segment side(HumanoidArm side) {
            return side == HumanoidArm.RIGHT ? right : left;
        }
    }

    public record Point(
        float x,
        float y,
        float z
    ) {

        Vector3f vector() {
            return new Vector3f(x, y, z);
        }

        Point lerp(Point to, float t) {
            return new Point(x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t);
        }
    }

    public record Segment(
        Point hand,
        Point shoulder,
        float width,
        float roll
    ) {

        boolean apply(PoseStack pose, boolean armor) {
            var direction = shoulder.vector().sub(hand.vector());
            var length = direction.length();
            if (length < 0.25F)
                return false;
            pose.translate(hand.x / 16F, hand.y / 16F, hand.z / 16F);

            pose.rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), direction.normalize()));
            pose.rotate(Axis.YP.rotationDegrees(roll));
            pose.scale(width, length / (armor ? 9.35F : 10F), width);
            return true;
        }

        Segment lerp(Segment to, float t) {
            return new Segment(
                hand.lerp(to.hand, t),
                shoulder.lerp(to.shoulder, t),
                width + (to.width - width) * t,
                roll + (to.roll - roll) * t
            );
        }
    }
}
