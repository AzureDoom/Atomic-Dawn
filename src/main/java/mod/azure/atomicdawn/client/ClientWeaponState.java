package mod.azure.atomicdawn.client;

import net.minecraft.client.Minecraft;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.weapon.definition.WeaponDefinition;
import mod.azure.atomicdawn.weapon.legendary.FourthStarCombat;

@SuppressWarnings("unused")
public final class ClientWeaponState {

    private static double nextShotTime = Double.NEGATIVE_INFINITY;

    private static double lastShotTime = Double.NEGATIVE_INFINITY;

    private static float bloom;

    private static double bufferedShotUntil = Double.NEGATIVE_INFINITY;

    private static double drawReadyTime = Double.NEGATIVE_INFINITY;

    private static double nextBashTime = Double.NEGATIVE_INFINITY;

    private static double bashRecoveryTime = Double.NEGATIVE_INFINITY;

    private static double reloadStartTime = -1;

    private static int reloadDurationTicks;

    private static double armShotTime = Double.NEGATIVE_INFINITY;

    private static int armReloadPhase;

    private static int armReloadTicks;

    private static double armReloadStart;

    private static final double SHOT_ANIMATION_TICKS = 10;

    private static final double BASH_ANIMATION_TICKS = 15;

    private static final double INSPECT_ANIMATION_TICKS = 63;

    private static double animationBusyUntil = Double.NEGATIVE_INFINITY;

    private static final float AIM_BLEND_TICKS = 7.6F;

    private static float aimBlend;

    private static float aimBlendO;

    public static void tickAim(boolean aiming) {
        aimBlendO = aimBlend;
        var step = 1F / AIM_BLEND_TICKS;
        aimBlend = Math.clamp(aimBlend + (aiming ? step : -step), 0F, 1F);
    }

    public static float aimBlend() {
        var partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var t = aimBlendO + (aimBlend - aimBlendO) * partial;
        return t * t * (3F - 2F * t);
    }

    private static double inspectUntil = Double.NEGATIVE_INFINITY;

    public static boolean isAnimationBusy(double now) {
        return now < animationBusyUntil;
    }

    public static boolean isInspecting(double now) {
        return now < inspectUntil;
    }

    public static void onInspect(double now) {
        if (!isReloading() && now >= drawReadyTime) {
            inspectUntil = now + INSPECT_ANIMATION_TICKS;
        }
    }

    private static void holdAnimation(double now, double ticks) {
        animationBusyUntil = Math.max(animationBusyUntil, now + ticks);
        inspectUntil = Double.NEGATIVE_INFINITY;
    }

    public static void onReloadPhase(int totalTicks, int phase, int ticks) {
        if (totalTicks >= 0)
            onReloadStatus(totalTicks);
        armReloadPhase = phase;
        armReloadTicks = ticks;
        armReloadStart = now();
    }

    public static int armReloadPhase() {
        return isReloading() ? armReloadPhase : 0;
    }

    public static float armReloadProgress() {
        return (float) Math.clamp((now() - armReloadStart) / Math.max(1, armReloadTicks), 0.0, 1.0);
    }

    public static float shotAgeSeconds() {
        return (float) ((now() - armShotTime) / 20.0);
    }

    private static boolean triggerDown;

    private static double triggerPressTime;

    private static int burstKicksRemaining;

    private ClientWeaponState() {}

    public static double now() {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null) {
            return 0;
        }
        return level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    public static boolean canShootAt(double now, boolean interruptReload) {
        return (!isReloading() || interruptReload) && now >= nextShotTime && now >= drawReadyTime;
    }

    public static boolean canShootAt(double now) {
        return canShootAt(now, false);
    }

    public static boolean canBash(double now) {
        return now >= nextBashTime && now >= drawReadyTime;
    }

    public static void onBash(double now, WeaponDefinition.Bash bash) {
        nextBashTime = now + bash.cooldownTicks();
        holdAnimation(now, BASH_ANIMATION_TICKS);
        bashRecoveryTime = now + bash.recoveryTicks();
        nextShotTime = Math.max(nextShotTime, bashRecoveryTime);
        bufferedShotUntil = Double.NEGATIVE_INFINITY;
        if (isReloading() && AtomicDawn.CONFIG.common.combat.bash.BASH_INTERRUPTS_RELOAD) {
            onReloadStatus(0);
        }
    }

    public static void bufferShot(double now) {
        bufferedShotUntil = now + 4;
    }

    public static boolean consumeBufferedShot(double now) {
        if (now <= bufferedShotUntil) {
            bufferedShotUntil = Double.NEGATIVE_INFINITY;
            return true;
        }
        return false;
    }

    public static void onShotRequested(double now, WeaponDefinition definition, boolean predictedHit) {
        var player = Minecraft.getInstance().player;
        var bonus = player == null || !definition.isMelee()
            ? 0F
            : FourthStarCombat.speed(player, player.getMainHandItem());
        nextShotTime = Math.max(nextShotTime, now) + definition.firing().intervalTicks() / (1F + bonus);
        holdAnimation(now, SHOT_ANIMATION_TICKS);
        if (isReloading()) {
            onReloadStatus(0);
        }
        if (predictedHit) {
            lastShotTime = now;
            armShotTime = now;
            var accuracy = definition.accuracy();
            bloom = Math.min(accuracy.maxBloom(), bloom + accuracy.bloomPerShot());
        }
    }

    public static void startBurst(WeaponDefinition definition) {
        burstKicksRemaining = definition.firing().burst().count() - 1;
    }

    public static boolean pollBurstKick(double now, WeaponDefinition definition) {
        if (burstKicksRemaining <= 0 || now < nextShotTime) {
            return false;
        }
        burstKicksRemaining--;
        onShotRequested(now, definition, true);
        if (burstKicksRemaining == 0) {
            nextShotTime += definition.firing().burst().cooldownTicks();
        }
        return true;
    }

    public static void onDraw(double now, WeaponDefinition definition) {
        drawReadyTime = now + definition.drawTicks();
        animationBusyUntil = drawReadyTime;
        aimBlend = 0F;
        aimBlendO = 0F;
        inspectUntil = Double.NEGATIVE_INFINITY;
        bufferedShotUntil = Double.NEGATIVE_INFINITY;
        reloadDurationTicks = 0;
        reloadStartTime = -1;
        armReloadPhase = 0;
        armShotTime = Double.NEGATIVE_INFINITY;
        triggerDown = false;
        burstKicksRemaining = 0;
    }

    public static void tickBloom(double now, WeaponDefinition.Accuracy accuracy) {
        if (bloom > 0F && now - lastShotTime > 2) {
            bloom = Math.max(0F, bloom - accuracy.bloomRecoveryPerTick());
        }
    }

    public static float bloom() {
        return bloom;
    }

    public static boolean isTriggerDown() {
        return triggerDown;
    }

    public static void pressTrigger(double now) {
        triggerDown = true;
        triggerPressTime = now;
    }

    public static double releaseTrigger(double now) {
        triggerDown = false;
        return now - triggerPressTime;
    }

    public static double triggerHeldTicks(double now) {
        return triggerDown ? now - triggerPressTime : 0;
    }

    public static boolean isReloading() {
        return reloadDurationTicks > 0;
    }

    public static float reloadProgress() {
        if (!isReloading()) {
            return -1F;
        }
        var elapsed = now() - reloadStartTime;
        return (float) Math.clamp(elapsed / reloadDurationTicks, 0.0, 1.0);
    }

    public static void onReloadStatus(int durationTicks) {
        if (durationTicks == 0)
            armReloadPhase = 0;
        reloadDurationTicks = Math.max(0, durationTicks);
        reloadStartTime = durationTicks > 0 ? now() : -1;
        if (durationTicks == 0) {
            nextShotTime = Math.clamp(now(), bashRecoveryTime, nextShotTime);
        }
    }

    public static void reset() {
        nextShotTime = Double.NEGATIVE_INFINITY;
        lastShotTime = Double.NEGATIVE_INFINITY;
        armShotTime = Double.NEGATIVE_INFINITY;
        armReloadPhase = 0;
        bufferedShotUntil = Double.NEGATIVE_INFINITY;
        drawReadyTime = Double.NEGATIVE_INFINITY;
        animationBusyUntil = Double.NEGATIVE_INFINITY;
        inspectUntil = Double.NEGATIVE_INFINITY;
        aimBlend = 0F;
        aimBlendO = 0F;
        nextBashTime = Double.NEGATIVE_INFINITY;
        bashRecoveryTime = Double.NEGATIVE_INFINITY;
        bloom = 0F;
        reloadStartTime = -1;
        reloadDurationTicks = 0;
        triggerDown = false;
        burstKicksRemaining = 0;
    }
}
