package mod.azure.atomicdawn.progression;

import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.armor.upgrade.ArmorLegendary;
import mod.azure.atomicdawn.armor.upgrade.ArmorUpgrades;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorLegendary;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorUpgrades;
import mod.azure.atomicdawn.registry.ADDataComponents;
import mod.azure.atomicdawn.registry.ADItems;
import mod.azure.atomicdawn.util.ItemAvailability;
import mod.azure.atomicdawn.weapon.definition.WeaponCategory;
import mod.azure.atomicdawn.weapon.instance.Weapons;
import mod.azure.atomicdawn.weapon.legendary.LegendaryEffect;
import mod.azure.atomicdawn.weapon.legendary.WeaponLegendary;
import mod.azure.atomicdawn.weapon.modification.ModificationResolver;

public final class LegendaryRolls {

    private LegendaryRolls() {}

    public static ItemStack randomLegendaryWeapon(Level level, RandomSource random) {
        var weapons = ADItems.weapons().toList();
        if (weapons.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return legendaryWeapon(level, weapons.get(random.nextInt(weapons.size())), randomStars(random), random);
    }

    public static ItemStack randomLegendaryArmor(Level level, RandomSource random) {
        var pieces = ADItems.armorPieces().filter(ItemAvailability::available).toList();
        if (pieces.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return legendaryArmor(level, pieces.get(random.nextInt(pieces.size())), randomStars(random), random);
    }

    private static int randomStars(RandomSource random) {
        return 1 + (random.nextFloat() < 0.25F ? 1 + (random.nextFloat() < 0.25F ? 1 : 0) : 0);
    }

    public static List<Holder.Reference<LegendaryEffect>> weaponEffects(
        Level level,
        WeaponCategory category,
        int star
    ) {
        var candidates = new ArrayList<Holder.Reference<LegendaryEffect>>();
        for (var effect : ModificationResolver.legendaryEffectsForStar(level.registryAccess(), star)) {
            if (effect.value().appliesTo(category)) {
                candidates.add(effect);
            }
        }
        return candidates;
    }

    public static ItemStack legendaryWeapon(Level level, Item item, int stars, RandomSource random) {
        var stack = Weapons.createNew(level, item);
        var base = Weapons.baseDefinition(level, stack);
        if (base == null) {
            return stack;
        }
        var effects = new ArrayList<Holder.Reference<LegendaryEffect>>();
        for (var star = 1; star <= stars; star++) {
            var candidates = weaponEffects(level, base.category(), star);
            if (!candidates.isEmpty()) {
                effects.add(candidates.get(random.nextInt(candidates.size())));
            }
        }
        if (!effects.isEmpty()) {
            stack.set(
                ADDataComponents.LEGENDARY.get(),
                new WeaponLegendary(effects.stream().map(Holder.Reference::key).toList())
            );
            var effective = Weapons.definition(level, stack);
            if (effective != null) {
                Weapons.setState(
                    stack,
                    Weapons.state(stack, effective).withLoadedAmmo(effective.ammo().magazineSize())
                );
                Weapons.ensureState(stack, effective);
            }
        }
        return stack;
    }

    public static ItemStack legendaryArmor(Level level, Item item, int stars, RandomSource random) {
        if (!ItemAvailability.available(item)) {
            return ItemStack.EMPTY;
        }
        var stack = new ItemStack(item);
        var access = level.registryAccess();
        var upgrades = ArmorUpgrades.EMPTY;
        for (var star = 1; star <= stars; star++) {
            var candidates = ArmorLegendary.all(access, star);
            if (!candidates.isEmpty()) {
                var pick = candidates.get(random.nextInt(candidates.size()));
                upgrades = upgrades.withLegendary(access, star, pick.key().identifier());
            }
        }
        ArmorUpgrades.set(stack, upgrades);
        wear(stack, random);
        return stack;
    }

    public static ItemStack legendaryPowerArmor(Level level, Item item, int stars, RandomSource random) {
        var stack = new ItemStack(item);
        var access = level.registryAccess();
        var upgrades = PowerArmorUpgrades.EMPTY;
        for (var star = 1; star <= stars; star++) {
            var candidates = PowerArmorLegendary.all(access, star);
            if (!candidates.isEmpty()) {
                var pick = candidates.get(random.nextInt(candidates.size()));
                upgrades = upgrades.withLegendary(access, star, pick.key().identifier());
            }
        }
        stack.set(ADDataComponents.POWER_ARMOR_UPGRADES.get(), upgrades);
        wear(stack, random);
        return stack;
    }

    private static void wear(ItemStack stack, RandomSource random) {
        if (stack.isDamageableItem()) {
            stack.setDamageValue(random.nextInt(Math.max(1, stack.getMaxDamage() / 2)));
        }
    }

    public static int stars(ItemStack stack) {
        var legendary = stack.get(ADDataComponents.LEGENDARY.get());
        return legendary == null ? 0 : legendary.effects().size();
    }
}
