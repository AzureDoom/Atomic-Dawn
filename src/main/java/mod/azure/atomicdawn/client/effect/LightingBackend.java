package mod.azure.atomicdawn.client.effect;

import net.neoforged.fml.ModList;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.config.ADConfig.Client.Effects.DynamicLightingBackend;

public final class LightingBackend {

    private static volatile boolean terrainPatched;

    private static volatile boolean sodiumPatched;

    private LightingBackend() {}

    public static boolean disabled() {
        return AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND == DynamicLightingBackend.DISABLED;
    }

    public static boolean canInstallNative() {
        var mods = ModList.get();
        return !mods.isLoaded("coloredlight") && !mods.isLoaded("iris") && !mods.isLoaded("sodium")
            && !mods.isLoaded("embeddium") && !mods.isLoaded("firelight");
    }

    public static boolean nativeRgb() {
        return canInstallNative() && terrainPatched && !disabled()
            && AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND != DynamicLightingBackend.VANILLA;
    }

    public static boolean canInstallIris() {
        var mods = ModList.get();
        return AtomicDawn.CONFIG != null && AtomicDawn.CONFIG.client.effects.IRIS_RGB_LIGHTING
            && mods.isLoaded("iris") && !mods.isLoaded("firelight")
            && !disabled()
            && AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND != DynamicLightingBackend.VANILLA;
    }

    public static boolean canInstallIrisPack() {
        var mods = ModList.get();
        return AtomicDawn.CONFIG != null && mods.isLoaded("iris") && !mods.isLoaded("firelight") && !disabled()
            && AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND != DynamicLightingBackend.VANILLA;
    }

    public static boolean irisRgb() {
        return canInstallIris() && IrisRgbShader.patched() && !IrisRgbVolume.failed();
    }

    public static boolean canInstallSodium() {
        var mods = ModList.get();
        return mods.isLoaded("sodium") && !mods.isLoaded("firelight");
    }

    public static boolean sodiumRgb() {
        return canInstallSodium() && sodiumPatched && AtomicDawn.CONFIG != null && !disabled()
            && AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND != DynamicLightingBackend.VANILLA;
    }

    public static void sodiumPatched() {
        sodiumPatched = true;
    }

    static boolean rgbVolume() {
        return nativeRgb() || irisRgb() || sodiumRgb();
    }

    public static boolean suppressColoredLight() {
        var mods = ModList.get();
        return mods.isLoaded("iris") || mods.isLoaded("sodium");
    }

    public static boolean coloredLight() {
        return ModList.get().isLoaded("coloredlight") && !suppressColoredLight() && AtomicDawn.CONFIG != null
            && !disabled()
            && AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND != DynamicLightingBackend.VANILLA;
    }

    public static void terrainPatched() {
        terrainPatched = true;
    }
}
