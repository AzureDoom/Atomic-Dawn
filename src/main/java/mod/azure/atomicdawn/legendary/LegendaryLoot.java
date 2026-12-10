package mod.azure.atomicdawn.legendary;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.armor.ArmorPieceItem;
import mod.azure.atomicdawn.armor.upgrade.ArmorLegendary;
import mod.azure.atomicdawn.item.WeaponItem;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorLegendary;
import mod.azure.atomicdawn.progression.LegendaryRolls;
import mod.azure.atomicdawn.util.ItemAvailability;
import mod.azure.atomicdawn.weapon.instance.Weapons;

public final class LegendaryLoot {

    private static final Map<Category, Map<Integer, List<Item>>> CACHE = new EnumMap<>(Category.class);

    private static final Set<Integer> WARNED = ConcurrentHashMap.newKeySet();

    public enum Category {

        RANGED(LegendaryTags.LOOT_RANGED),
        MELEE(LegendaryTags.LOOT_MELEE),
        ARMOR(LegendaryTags.LOOT_ARMOR),
        POWER_ARMOR(LegendaryTags.LOOT_POWER_ARMOR);

        private final TagKey<Item> tag;

        Category(TagKey<Item> tag) {
            this.tag = tag;
        }

        int weight() {
            var config = AtomicDawn.CONFIG.server.legendaryEnemies.loot;
            return Math.max(
                0,
                switch (this) {
                    case RANGED -> config.RANGED_WEIGHT;
                    case MELEE -> config.MELEE_WEIGHT;
                    case ARMOR -> config.ARMOR_WEIGHT;
                    case POWER_ARMOR -> config.POWER_ARMOR_WEIGHT;
                }
            );
        }
    }

    private LegendaryLoot() {}

    public static synchronized void invalidate() {
        CACHE.clear();
        WARNED.clear();
    }

    public static ItemStack roll(ServerLevel level, int stars, RandomSource random) {
        var available = new ArrayList<Category>();
        var total = 0;
        for (var category : Category.values()) {
            if (category.weight() > 0 && !candidates(level, category, stars).isEmpty()) {
                available.add(category);
                total += category.weight();
            }
        }
        if (total <= 0) {
            if (WARNED.add(stars)) {
                AtomicDawn.LOGGER.warn("No legendary equipment is available for {}-star rewards.", stars);
            }
            return ItemStack.EMPTY;
        }
        var pick = random.nextInt(total);
        var chosen = available.getLast();
        for (var category : available) {
            pick -= category.weight();
            if (pick < 0) {
                chosen = category;
                break;
            }
        }
        var items = candidates(level, chosen, stars);
        var item = items.get(random.nextInt(items.size()));
        return switch (chosen) {
            case RANGED, MELEE -> LegendaryRolls.legendaryWeapon(level, item, stars, random);
            case ARMOR -> LegendaryRolls.legendaryArmor(level, item, stars, random);
            case POWER_ARMOR -> LegendaryRolls.legendaryPowerArmor(level, item, stars, random);
        };
    }

    public static synchronized List<Item> candidates(ServerLevel level, Category category, int stars) {
        return CACHE.computeIfAbsent(category, ignored -> new ConcurrentHashMap<>())
            .computeIfAbsent(stars, ignored -> lookup(level, category, stars));
    }

    private static List<Item> lookup(ServerLevel level, Category category, int stars) {
        var items = new ArrayList<Item>();
        for (var item : BuiltInRegistries.ITEM) {
            var stack = new ItemStack(item);
            if (
                !stack.isEmpty() && ItemAvailability.available(stack) && stack.is(category.tag) && !stack.is(
                    LegendaryTags.LOOT_EXCLUDED
                ) && supports(
                    level,
                    category,
                    stack,
                    stars
                )
            ) {
                items.add(item);
            }
        }
        return List.copyOf(items);
    }

    private static boolean supports(ServerLevel level, Category category, ItemStack stack, int stars) {
        var access = level.registryAccess();
        switch (category) {
            case RANGED, MELEE -> {
                if (!(stack.getItem() instanceof WeaponItem)) {
                    return false;
                }
                var definition = Weapons.baseDefinition(level, stack);
                if (definition == null) {
                    return false;
                }
                var melee = definition.isMelee() || definition.category().melee();
                if (melee != (category == Category.MELEE)) {
                    return false;
                }
                for (var star = 1; star <= stars; star++) {
                    if (LegendaryRolls.weaponEffects(level, definition.category(), star).isEmpty()) {
                        return false;
                    }
                }
                return true;
            }
            case ARMOR -> {
                if (!(stack.getItem() instanceof ArmorPieceItem)) {
                    return false;
                }
                for (var star = 1; star <= stars; star++) {
                    if (ArmorLegendary.all(access, star).isEmpty()) {
                        return false;
                    }
                }
                return true;
            }
            case POWER_ARMOR -> {
                if (!(stack.getItem() instanceof PowerArmorPieceItem)) {
                    return false;
                }
                for (var star = 1; star <= stars; star++) {
                    if (PowerArmorLegendary.all(access, star).isEmpty()) {
                        return false;
                    }
                }
                return true;
            }
        }
        return false;
    }

    public static void validate(ServerLevel level) {
        for (var stars = 1; stars <= LegendaryRank.MAX_STARS; stars++) {
            var any = false;
            for (var category : Category.values()) {
                var count = candidates(level, category, stars).size();
                if (count > 0) {
                    any = true;
                } else if (category.weight() > 0) {
                    AtomicDawn.LOGGER.debug("Legendary loot category {} has no {}-star equipment.", category, stars);
                }
            }
            if (!any) {
                AtomicDawn.LOGGER.warn("Legendary loot pools have no valid equipment for {}-star enemies.", stars);
            }
        }
    }
}
