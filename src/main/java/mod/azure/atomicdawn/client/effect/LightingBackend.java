package mod.azure.atomicdawn.client.effect;

import net.neoforged.fml.ModList;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.config.ADConfig.Client.Effects.DynamicLightingBackend;

public final class LightingBackend {

    private static volatile boolean terrainPatched;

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

    public static boolean coloredLight() {
        return ModList.get().isLoaded("coloredlight") && !disabled()
            && AtomicDawn.CONFIG.client.effects.DYNAMIC_LIGHTING_BACKEND != DynamicLightingBackend.VANILLA;
    }

    public static void terrainPatched() {
        terrainPatched = true;
    }
}
