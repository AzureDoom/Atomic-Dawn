package mod.azure.atomicdawn.legendary;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.registry.ADRegistries;

public final class LegendaryProfiles {

    private static final Map<EntityType<?>, LegendaryProfile> CACHE = new ConcurrentHashMap<>();

    private LegendaryProfiles() {}

    public static void invalidate() {
        CACHE.clear();
    }

    public static LegendaryProfile of(Entity entity) {
        return CACHE.computeIfAbsent(entity.getType(), type -> lookup(entity, type));
    }

    private static LegendaryProfile lookup(Entity entity, EntityType<?> type) {
        var holder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type);
        var best = LegendaryProfile.DEFAULT;
        var registry = ADRegistryUtil.optionalRegistry(
            entity.level().registryAccess(),
            ADRegistries.LEGENDARY_PROFILE
        );
        if (registry.isEmpty()) {
            return best;
        }
        for (var profile : registry.get().listElements().toList()) {
            var value = profile.value();
            if (value.priority() >= best.priority() && value.entities().contains(holder)) {
                best = value;
            }
        }
        return best;
    }
}
