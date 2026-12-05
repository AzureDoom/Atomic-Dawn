package mod.azure.atomicdawn.legendary;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;

import mod.azure.atomicdawn.AtomicDawn;

public final class LegendaryTags {

    public static final TagKey<EntityType<?>> ELIGIBLE = entity("eligible");

    public static final TagKey<EntityType<?>> EVENT_ONLY = entity("event_only");

    public static final TagKey<EntityType<?>> EXCLUDED = entity("excluded");

    public static final TagKey<EntityType<?>> ALWAYS_LEGENDARY = entity("always_legendary");

    public static final TagKey<EntityType<?>> FOUR_STAR_ELIGIBLE = entity("four_star_eligible");

    public static final TagKey<EntityType<?>> BOSS_BAR = entity("boss_bar");

    public static final TagKey<Biome> HIGH_THREAT = biome("high_threat");

    public static final TagKey<Biome> NO_NATURAL = biome("no_natural");

    public static final TagKey<Item> LOOT_RANGED = item("ranged_weapons");

    public static final TagKey<Item> LOOT_MELEE = item("melee_weapons");

    public static final TagKey<Item> LOOT_ARMOR = item("armor");

    public static final TagKey<Item> LOOT_POWER_ARMOR = item("power_armor");

    public static final TagKey<Item> LOOT_EXCLUDED = item("excluded");

    private LegendaryTags() {}

    static TagKey<EntityType<?>> entity(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, AtomicDawn.id("legendary/" + path));
    }

    private static TagKey<Biome> biome(String path) {
        return TagKey.create(Registries.BIOME, AtomicDawn.id("legendary/" + path));
    }

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, AtomicDawn.id("legendary_loot/" + path));
    }
}
