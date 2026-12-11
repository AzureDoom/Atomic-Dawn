package mod.azure.atomicdawn.client.effect;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.helper.ADGuiGraphics;
import mod.azure.atomicdawn.client.helper.ADHudLayer;
import mod.azure.atomicdawn.network.NukeExplosionPayload;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class NukeEffects {

    private static final List<Blast> ACTIVE = new ArrayList<>();

    private static ClientLevel activeLevel;

    private static float flash;

    private static float shake;

    private NukeEffects() {}

    private static final class Blast {

        final Vec3 center;

        final float radius;

        int age;

        Blast(Vec3 center, float radius) {
            this.center = center;
            this.radius = radius;
        }
    }

    public static void onDetonation(NukeExplosionPayload payload) {
        syncLevel(Minecraft.getInstance().level);
        ACTIVE.add(new Blast(payload.position(), Math.max(2F, payload.radius())));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        syncLevel(level);
        if (level == null || player == null || minecraft.isPaused()) {
            if (level == null) {
                ACTIVE.clear();
                flash = 0F;
                shake = 0F;
            }
            return;
        }
        flash = 0F;
        shake = 0F;
        var iterator = ACTIVE.iterator();
        while (iterator.hasNext()) {
            var blast = iterator.next();
            var distance = player.position().distanceTo(blast.center);
            if (blast.age < 40F) {
                var strength = (float) Mth.clamp(1.0 - distance / 384.0D, 0.0, 1.0);
                flash = Math.max(flash, strength * (1F - blast.age / (float) 40));
            }
            if (blast.age < 60F) {
                var strength = (float) Mth.clamp(1.0 - distance / 192.0D, 0.0, 1.0);
                shake = Math.max(shake, strength * (1F - blast.age / 60F));
            }
            if (++blast.age >= 116) {
                iterator.remove();
            }
        }
    }

    private static void syncLevel(ClientLevel level) {
        if (activeLevel != level) {
            ACTIVE.clear();
            flash = 0F;
            shake = 0F;
            activeLevel = level;
        }
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        if (activeLevel == null || activeLevel != Minecraft.getInstance().level) {
            return;
        }
        for (var blast : ACTIVE) {
            FatmanImpactRenderer.submit(event, blast.center, blast.radius, blast.age);
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shake <= 0F) {
            return;
        }
        var random = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getRandom();
        if (random == null) {
            return;
        }
        var amplitude = shake * 4F;
        event.setPitch(event.getPitch() + (random.nextFloat() - 0.5F) * amplitude);
        event.setYaw(event.getYaw() + (random.nextFloat() - 0.5F) * amplitude);
        event.setRoll(event.getRoll() + (random.nextFloat() - 0.5F) * amplitude * 0.5F);
    }

    public static final class FlashLayer implements ADHudLayer {

        @Override
        public void draw(ADGuiGraphics graphics, DeltaTracker deltaTracker) {
            if (flash <= 0.01F) {
                return;
            }
            var window = Minecraft.getInstance().getWindow();
            var alpha = Math.round(Mth.clamp(flash, 0F, 1F) * 255F);
            graphics.fill(0, 0, window.getGuiScaledWidth(), window.getGuiScaledHeight(), (alpha << 24) | 0xFFF6E0);
        }
    }
}
